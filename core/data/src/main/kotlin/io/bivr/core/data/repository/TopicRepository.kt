package io.bivr.core.data.repository

import io.bivr.core.model.Topic
import io.bivr.core.network.supabase.TopicsRemoteDataSource
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Curated theme registry (the `topics` table) with each topic's hand-authored
 * companion edges (`topic_relations`) merged into [Topic.relatedSlugs].
 *
 * Small data — fetched whole into an in-memory cache (warmed by the content
 * prefetcher at startup). Offline before the first fetch it's simply empty, and the
 * recommendation engine falls back to the raw card topics, so nothing breaks.
 */
@Singleton
class TopicRepository @Inject constructor(
    private val remote: TopicsRemoteDataSource,
) {
    @Volatile
    private var cache: List<Topic> = emptyList()

    /** Pull topics + relations from Supabase and cache them (relations merged). */
    suspend fun refresh(): List<Topic> {
        val topics = remote.fetchTopics()
        val relationsByTopic = remote.fetchRelations().groupBy { it.topicSlug }
        val merged = topics.map { topic ->
            val related = relationsByTopic[topic.slug]
                .orEmpty()
                .sortedBy { it.sortOrder }
                .map { it.relatedSlug }
            topic.copy(relatedSlugs = related)
        }
        cache = merged
        return merged
    }

    /** Cached topics (empty until the first [refresh]). */
    fun topics(): List<Topic> = cache
}
