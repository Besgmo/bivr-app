package io.bivr.app.home

import io.bivr.core.data.preferences.LanguagePreferences
import io.bivr.core.data.repository.CardRepository
import io.bivr.core.data.repository.TopicRepository
import io.bivr.core.model.GameplayConfig
import io.bivr.core.model.coverImageUrl
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

/**
 * Loads the available topic cards localised for the active interface language.
 * Shared by Onboarding and Game Session Settings so topic aggregation lives in one place.
 */
@Singleton
class TopicCatalogLoader @Inject constructor(
    private val cardRepo: CardRepository,
    private val topicRepo: TopicRepository,
    private val languagePrefs: LanguagePreferences,
) {
    suspend fun loadAvailableTopics(): List<TopicCard> {
        val cards = runCatching { cardRepo.getCards() }.getOrDefault(emptyList())
        val allTopics = topicRepo.topics()
            .ifEmpty { runCatching { topicRepo.refresh() }.getOrDefault(emptyList()) }
        val nativeLang = languagePrefs.currentNative()
        return cards.filter { !it.topic.isNullOrBlank() }
            .groupBy { it.topic!! }
            .entries
            .sortedBy { it.key }
            .mapIndexed { index, (slug, topicCards) ->
                val domainTopic = allTopics.firstOrNull { it.slug == slug }
                val quickWords = topicCards
                    .take(GameplayConfig.Session.TopicSessionCards)
                    .sumOf { it.keywords.size }
                TopicCard(
                    slug = slug,
                    title = domainTopic?.displayName(nativeLang)
                        ?: slug.split('_', '-')
                            .filter { it.isNotBlank() }
                            .joinToString(" ") { it.replaceFirstChar(Char::uppercase) },
                    description = domainTopic?.displayDescription(nativeLang),
                    wordCount = topicCards
                        .take(GameplayConfig.Session.AddedCardsPerTopic)
                        .sumOf { it.keywords.size },
                    minutes = ceil(quickWords / GameplayConfig.Home.WordsPerMinute)
                        .toInt()
                        .coerceAtLeast(1),
                    exampleImageUrl = topicCards.coverImageUrl(),
                    scheme = TopicCardScheme.entries[index % TopicCardScheme.entries.size],
                    added = false,
                    isBase = false,
                    locked = false,
                )
            }
    }
}
