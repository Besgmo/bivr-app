package io.bivr.app.home

import io.bivr.core.data.preferences.GamePreferences
import io.bivr.core.data.preferences.LanguagePreferences
import io.bivr.core.data.repository.RecommendationEngine
import io.bivr.core.data.repository.TopicRepository

import io.bivr.core.model.coverImageUrl
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.bivr.core.data.repository.CardRepository
import io.bivr.core.data.preferences.AppClock
import io.bivr.core.data.preferences.SelectedTopics
import io.bivr.core.data.preferences.SessionCounter
import io.bivr.core.data.preferences.SettingsApplySignal
import io.bivr.core.model.GameplayConfig
import io.bivr.app.minigame.SessionPlanner
import io.bivr.core.data.repository.MiniGameProgressRepository
import io.bivr.core.model.Card
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Drives the home / landing screen.
 *
 *  - **Greeting** — time-of-day dependent.
 *  - **Daily task header** — aggregates the topics the learner has added
 *    ([SelectedTopics]): progress = learned / total words across those topics,
 *    and a time estimate from the words still to learn. Adding a topic grows
 *    both; removing shrinks them.
 *  - **Topic cards** — every topic, each showing whether it's added (✓).
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val cardRepo: CardRepository,
    private val progressRepo: MiniGameProgressRepository,
    private val selectedTopics: SelectedTopics,
    private val applySignal: SettingsApplySignal,
    private val sessionPlanner: SessionPlanner,
    private val sessionCounter: SessionCounter,
    private val appClock: AppClock,
    private val gamePrefs: io.bivr.core.data.preferences.GamePreferences,
    private val langPrefs: io.bivr.core.data.preferences.LanguagePreferences,
    private val analytics: io.bivr.core.analytics.AnalyticsLogger,
    private val achievementRepo: io.bivr.core.achievements.AchievementRepository,
    private val topicRepo: io.bivr.core.data.repository.TopicRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        refresh()
        viewModelScope.launch { applySignal.applies.collect { refresh() } }
        // Re-derive the header whenever progress is written — the last word of a
        // session commits asynchronously, just as we return home, so a one-shot
        // refresh on entry could read it a word short. Reacting to the write
        // means the % lands on 100 immediately, with no "play again to update".
        viewModelScope.launch {
            progressRepo.progress.drop(1).conflate().collect { refresh() }
        }
        viewModelScope.launch {
            selectedTopics.extraTopics.drop(1).conflate().collect { refresh() }
        }
        viewModelScope.launch {
            selectedTopics.mainTopics.drop(1).conflate().collect { refresh() }
        }
        viewModelScope.launch {
            appClock.offsetDays.drop(1).conflate().collect { refresh() }
        }
        refresh()
    }

    /** Add/remove a topic from the daily task, then recompute the header.
     *  This only edits the in-memory draft — see [commitSelection]. */
    fun toggleTopic(slug: String) {
        if (slug in selectedTopics.persistedExtra()) return

        val isAdding = slug !in selectedTopics.currentExtra()
        analytics.logEvent(if (isAdding) "topic_added" else "topic_removed", mapOf("topic_slug" to slug))
        
        selectedTopics.toggleExtraTopic(slug)
        applySignal.notifyApplied()
    }

    /** Persist the current topic draft. Called when the learner presses Play,
     *  so the selection they start a session with survives app restarts (an
     *  un-played draft is discarded on close). */
    fun commitSelection() {
        analytics.logEvent("session_start", mapOf("est_minutes" to _state.value.estimatedMinutes))
        selectedTopics.commit()
    }

    /** Re-read cards + progress. Called on entry, on Apply, and on returning
     *  from the game (the screen pings this via a LaunchedEffect). */
    fun refresh() {
        viewModelScope.launch {
            val timeOfDay = timeOfDayFor(LocalTime.now().hour)
            val cards = runCatching { cardRepo.getCards() }.getOrDefault(emptyList())
            val stats = runCatching { progressRepo.wordStats() }.getOrDefault(emptyList())
            val selectedExtra = selectedTopics.currentExtra()
            val selectedMain = selectedTopics.currentMain()

            if (cards.isEmpty()) {
                _state.value = HomeUiState(
                    timeOfDay = timeOfDay,
                    unlockedAchievementsCount = achievementRepo.observeUnlockedIds().first().size
                )
                return@launch
            }

            val learnedSet = stats.filter { it.learned }.map { it.word }.toSet()

            // Today's plan supplies the daily goal + how many new words were
            // learned today. The minute / progress estimate itself is derived
            // deterministically further down — NOT from plan.pack, which shuffles
            // cards (and overshoots the budget by whatever card lands last), so
            // basing the estimate on it made the numbers flicker on every refresh
            // / topic toggle.
            val plan = runCatching {
                sessionPlanner.plan(cards, selectedMain, selectedExtra)
            }.getOrNull()

            // Match SessionBuilder's level filter so our estimate doesn't count 
            // words that the builder will skip.
            val maxLevelStr = gamePrefs.maxCefrLevel.value
            val maxLevel = runCatching { io.bivr.core.model.CefrLevel.valueOf(maxLevelStr) }.getOrDefault(io.bivr.core.model.CefrLevel.C2)
            val playableCards = cards.filter { card ->
                val cardLevel = card.level
                if (cardLevel == null) true
                else cardLevel <= maxLevel
            }

            // Topic cards = curated recommendations based on the main topics.
            // On a cold start the names may not be here yet.
            val allTopics = topicRepo.topics()
                .ifEmpty { runCatching { topicRepo.refresh() }.getOrDefault(emptyList()) }
            val availableTopicSlugs = playableCards.mapNotNull { it.topic }.toSet()
            val daySeed = startOfDayMs(appClock.now()) / 86_400_000L
            val nativeLang = langPrefs.currentNative()
            
            val recommendedSlugs = io.bivr.core.data.repository.RecommendationEngine.recommend(
                selectedMain = selectedMain,
                excluded = selectedMain,
                topics = allTopics,
                availableTopicSlugs = availableTopicSlugs,
                daySeed = daySeed,
                max = 4
            )

            val cardsByTopic = playableCards
                .filter { !it.topic.isNullOrBlank() }
                .groupBy { it.topic!! }

            val topics = recommendedSlugs.mapIndexedNotNull { index, slug ->
                val topicCards = cardsByTopic[slug] ?: return@mapIndexedNotNull null
                    val domainTopic = allTopics.firstOrNull { it.slug == slug }
                    val perCardUnlearned = topicCards
                        .map { card ->
                            card.keywords
                                .map { it.word.lowercase().trim() }
                                .filter { it.isNotEmpty() }
                                .distinct()
                                .count { it !in learnedSet }
                        }
                    val sessionContribution = perCardUnlearned.take(GameplayConfig.Session.AddedCardsPerTopic).sum()
                    // Quick-play estimate (shown once the daily session is done):
                    // a short topic mini-session of up to TopicSessionCards cards.
                    val quickWords = topicCards
                        .take(GameplayConfig.Session.TopicSessionCards)
                        .sumOf { card ->
                            val unlearned = card.keywords
                                .map { it.word.lowercase().trim() }
                                .filter { it.isNotEmpty() }
                                .distinct()
                                .count { it !in learnedSet }
                            if (unlearned > 0) unlearned else card.keywords.size
                        }
                    TopicCard(
                        slug = slug,
                        title = domainTopic?.displayName(nativeLang) ?: humanize(slug),
                        description = domainTopic?.displayDescription(nativeLang),
                        wordCount = sessionContribution,
                        minutes = ceil(quickWords / GameplayConfig.Home.WordsPerMinute)
                            .toInt().coerceAtLeast(1),
                        exampleImageUrl = topicCards.coverImageUrl(),
                        scheme = TopicCardScheme.entries[index % TopicCardScheme.entries.size],
                        added = slug in selectedExtra,
                        isBase = false,
                        locked = slug in selectedTopics.persistedExtra(),
                    )
                }
                .take(4)

            // Deterministic session-size estimate. Sum unlearned words from ALL 
            // selected topics, capped at today's remaining budget.
            val maxNewWords = plan?.let { (it.dailyNewGoal - it.learnedToday).coerceAtLeast(0) } ?: 0
            
            // Words from main topics, capped at today's remaining budget.
            val mainTopics = io.bivr.app.minigame.SessionPlanner
                .effectiveMainTopics(playableCards, selectedMain, selectedExtra)
            val mainCards = playableCards.filter { it.topic in mainTopics }
            val mainWordsUnlearned = mainCards.sumOf { card ->
                card.keywords.map { it.anchor.lowercase().trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .count { it !in learnedSet }
            }
            val estMainWords = mainWordsUnlearned.coerceAtMost(maxNewWords)
            
            // Words from extra topics, adding a couple of cards from each ON TOP of the base budget.
            val estExtraWords = selectedExtra.sumOf { slug ->
                val topicCards = playableCards.filter { it.topic == slug }
                val unlearnedCards = topicCards.filter { card ->
                    card.keywords.any { it.anchor.lowercase().trim() !in learnedSet }
                }
                unlearnedCards.take(GameplayConfig.Session.AddedCardsPerTopic).sumOf { card ->
                    card.keywords.map { it.word.lowercase().trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .count { it !in learnedSet }
                }
            }
            
            val estNewWords = estMainWords + estExtraWords
            val reviewShare = GameplayConfig.Session.ReviewShare
            
            val baseNaturalReviews = (estMainWords * reviewShare / (1.0 - reviewShare)).roundToInt()
            val baseReviews = if (estMainWords + baseNaturalReviews < maxNewWords) {
                maxNewWords - estMainWords
            } else {
                baseNaturalReviews
            }
            
            val extraNaturalReviews = (estExtraWords * reviewShare / (1.0 - reviewShare)).roundToInt()
            val estReviewWords = baseReviews + extraNaturalReviews
            
            val sessionWords = estNewWords + estReviewWords
            val minutes = if (sessionWords == 0) 0
                else ceil(sessionWords / GameplayConfig.Home.WordsPerMinute).toInt().coerceAtLeast(1)
            
            val dayCompleted = sessionCounter.lastCompletedMs() >= startOfDayMs(appClock.now())
            
            // Progress %: 100 the moment today's session is done (nothing left to
            // serve — same condition as the disabled Play), so finishing always
            // reads 100%. Otherwise the ratio toward the daily goal, held below
            // 100 until actually finished.
            val percent = when {
                dayCompleted -> 100
                sessionWords == 0 -> 100
                else -> {
                    val p = (plan?.learnedToday ?: 0) * 100 / (plan?.dailyNewGoal ?: 1)
                    p.coerceIn(0, 100)
                }
            }

            _state.value = HomeUiState(
                timeOfDay = timeOfDay,
                hasContent = true,
                progressPercent = percent,
                estimatedMinutes = minutes,
                topics = topics,
                // Play is live while today still has material; once the daily
                // goal is met (no new words) it disables and Replay takes over.
                canPlay = !dayCompleted && sessionWords > 0,
                // Replay (endless review) needs at least one learned word.
                canReview = learnedSet.isNotEmpty(),
                unlockedAchievementsCount = achievementRepo.observeUnlockedIds().first().size,
            )
        }
    }

    /** Hour → time-of-day bucket; the screen resolves the localized greeting. */
    private fun timeOfDayFor(hour: Int): TimeOfDay = when (hour) {
        in 5..11 -> TimeOfDay.MORNING
        in 12..16 -> TimeOfDay.AFTERNOON
        in 17..22 -> TimeOfDay.EVENING
        else -> TimeOfDay.NIGHT
    }

    private fun startOfDayMs(nowMs: Long): Long {
        val zone = ZoneId.systemDefault()
        return Instant.ofEpochMilli(nowMs)
            .atZone(zone)
            .toLocalDate()
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    }


    /** "daily_routine" → "Daily routine". */
    private fun humanize(slug: String): String = slug
        .split('_', '-')
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .replaceFirstChar { it.uppercase() }

}

@Immutable
data class HomeUiState(
    val timeOfDay: TimeOfDay = TimeOfDay.EVENING,
    /** True once the catalogue loaded — gates the daily-task title. */
    val hasContent: Boolean = false,
    val progressPercent: Int = 0,
    val estimatedMinutes: Int = 3,
    val topics: List<TopicCard> = emptyList(),
    /** Daily Play button enabled — false once today's goal is met. */
    val canPlay: Boolean = true,
    /** Replay (endless review) available — true when something's been learned. */
    val canReview: Boolean = false,
    /** Total number of unlocked achievements. */
    val unlockedAchievementsCount: Int = 0,
)

/** Greeting bucket; the localized headline + subtitle live in `strings.xml`. */
enum class TimeOfDay { MORNING, AFTERNOON, EVENING, NIGHT }

@Immutable
data class TopicCard(
    val slug: String,
    val title: String,
    val description: String? = null,
    val wordCount: Int,
    /** Estimated minutes for a quick mini-session (used by the Play card shown
     *  after the daily session is done). */
    val minutes: Int,
    val exampleImageUrl: String?,
    val scheme: TopicCardScheme,
    val added: Boolean = false,
    /** The locked main/base topic — shown inactive in the grid. */
    val isBase: Boolean = false,
    /** Already committed via Play ("in work") — added but can't be deselected. */
    val locked: Boolean = false,
)

/** Pastel card backgrounds + chip accent, cycled across the topic grid. */
enum class TopicCardScheme(
    val gradient: List<Long>,
    val chipText: Long,
) {
    Purple(gradient = listOf(0xFFEBBBF9, 0xFFC892F1, 0xFFA569E9), chipText = 0xFF7401F7),
    Blue(gradient = listOf(0xFFC4E6F5, 0xFF9FD7F1, 0xFF79C8ED), chipText = 0xFF136AB1),
    Green(gradient = listOf(0xFFCDF5C0, 0xFF9FE89E, 0xFF76E07D), chipText = 0xFF1B8A3A),
    Peach(gradient = listOf(0xFFFAE0D0, 0xFFF5C2A0, 0xFFEFA877), chipText = 0xFFB1582A),
}
