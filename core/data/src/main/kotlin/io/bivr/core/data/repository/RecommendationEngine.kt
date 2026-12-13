package io.bivr.core.data.repository

import io.bivr.core.model.Topic
import kotlin.random.Random

/**
 * Picks which **companion** themes to suggest next to the learner's main topic(s).
 * Recommendations are a daily-rotating mix:
 *
 *  1. **Relevant** — the hand-authored [Topic.relatedSlugs] companions of the chosen
 *     main topics (shuffled per day so the order varies).
 *  2. **Random** — a sprinkle of other companion themes (non-[Topic.isPrimary])
 *     that have cards, for serendipity.
 *
 * Seeded by [daySeed] (epoch-day), so within a day the picks are stable but they
 * change day to day. Only themes that actually have cards are returned, and never
 * one already in the learner's pool — the UI then mixes just a couple of its cards
 * into the session (not the whole topic).
 *
 * Works before any relations are authored: with no companions it just rotates the
 * available non-primary (and, failing that, any) themes.
 */
object RecommendationEngine {

    fun recommend(
        selectedMain: Set<String>,
        excluded: Set<String>,
        topics: List<Topic>,
        availableTopicSlugs: Set<String>,
        daySeed: Long,
        max: Int,
    ): List<String> {
        val bySlug = topics.associateBy { it.slug }
        val rng = Random(daySeed)

        fun usable(slug: String) = slug !in excluded && slug in availableTopicSlugs

        // 1) Relevant companions of the chosen main topics, de-duplicated, shuffled
        //    for the day.
        val relevant = LinkedHashSet<String>()
        selectedMain.forEach { main ->
            bySlug[main]?.relatedSlugs?.forEach { if (usable(it)) relevant.add(it) }
        }
        val relevantForDay = relevant.toList().shuffled(rng)

        // 2) Random companions: available non-primary themes not already relevant.
        val randomPool = topics
            .filter { !it.isPrimary && usable(it.slug) && it.slug !in relevant }
            .map { it.slug }
            .ifEmpty {
                // Fallback so it's never empty before relations/flags are set:
                // any available theme that isn't already chosen or relevant.
                availableTopicSlugs.filter { it !in excluded && it !in relevant }
            }
            .shuffled(rng)

        return (relevantForDay + randomPool).distinct().take(max)
    }
}
