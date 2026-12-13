package io.bivr.app.cards

import io.bivr.core.data.repository.CardRepository
import io.bivr.core.data.repository.TopicRepository

import android.content.Context
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import io.bivr.core.data.preferences.LanguagePreferences
import io.bivr.core.data.preferences.SelectedTopics
import io.bivr.core.data.preferences.SettingsApplySignal
import io.bivr.app.minigame.SessionPlanner
import io.bivr.core.model.Card
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.coroutineScope

/**
 * Downloads content **ahead of play**, in the background, so the user never waits
 * — neither for card data nor for images.
 *
 * Staged, orchestrator-driven:
 *  1. **Catalogue + freshness** — fill the bundle cache for the active languages
 *     and pull any freshly-generated translation/transcription edits.
 *  2. **First lesson** — ask [SessionPlanner] for the next session the user will
 *     actually play and warm THOSE card images first (Coil disk cache), so the
 *     very first game opens instantly.
 *  3. **A few sessions ahead** — warm the rest of the selected-topic pool (capped)
 *     so moving between sessions / menus never blocks on a download.
 *
 * Triggered on activity start (cold start + interface-change recreate) and, via
 * [start], whenever the study language changes or settings are applied (e.g. a
 * topic is picked in onboarding). Failures are swallowed — the existing cache
 * keeps the game playable offline.
 */
@Singleton
class ContentPrefetcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cardRepository: CardRepository,
    private val topicRepository: io.bivr.core.data.repository.TopicRepository,
    private val sessionPlanner: SessionPlanner,
    private val selectedTopics: SelectedTopics,
    private val languagePrefs: LanguagePreferences,
    private val applySignal: SettingsApplySignal,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val started = AtomicBoolean(false)

    /** Wire reactive triggers once. Call from the Application. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        // Repair any leftover study==interface state before the first prefetch.
        languagePrefs.ensureDistinct()
        // Study-language change → pull the new pair ahead of play.
        scope.launch { languagePrefs.targetLanguage.drop(1).collect { prefetch() } }
        // Topic picked (onboarding/home), reset, goal change, etc.
        scope.launch { applySignal.applies.drop(1).collect { prefetch() } }
    }

    /** Kick a background prefetch now. Safe to call often — runs serialized. */
    fun prefetch() {
        scope.launch {
            mutex.withLock {
                runCatching {
                    // 1) Catalogue for the active languages + freshly-generated edits.
                    val cards = cardRepository.getCards()
                    cardRepository.syncDeltas(null)

                    // Curated themes + companion relations for recommendations.
                    runCatching { topicRepository.refresh() }

                    // 2 & 3) Warm images: the next session first, then a look-ahead.
                    warmUpcomingImages(cards)
                }
            }
        }
    }

    /**
     * Warm card images into Coil's disk cache in play order: the planned next
     * session first, then the remaining selected-topic cards up to [LOOKAHEAD_CAP].
     */
    private suspend fun warmUpcomingImages(cards: List<Card>) {
        if (cards.isEmpty()) return
        val main = selectedTopics.currentMain()
        val extra = selectedTopics.currentExtra()

        val firstSession = runCatching {
            sessionPlanner.plan(cards, main, extra).pack.items.map { it.card }
        }.getOrDefault(emptyList())

        val pool = cards.filter { it.topic in main || it.topic in extra }
        // First-session cards lead; then the rest of the pool, de-duplicated.
        val ordered = (firstSession + pool).distinctBy { it.id }.take(LOOKAHEAD_CAP)

        val loader = SingletonImageLoader.get(context)
        coroutineScope {
            val jobs = ordered.map { card ->
                async {
                    val request = ImageRequest.Builder(context)
                        .data(card.versionedImageUrl)
                        // Disk-warm only — don't hold every image in memory.
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build()
                    runCatching { loader.execute(request) }
                }
            }
            jobs.awaitAll()
        }
    }

    private companion object {
        /** How many cards' images to warm ahead — a few sessions' worth. */
        const val LOOKAHEAD_CAP = 40
    }
}
