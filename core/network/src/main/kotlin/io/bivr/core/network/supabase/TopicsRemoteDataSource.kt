package io.bivr.core.network.supabase

import io.bivr.core.model.Topic
import io.bivr.core.model.TopicRelation
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Reads the curated theme registry: the `topics` table and the hand-authored
 * `topic_relations` (which themes are companions of which). Tiny tables — fetched
 * whole. Throws on network failure; the caller falls back to its cache.
 */
@Singleton
class TopicsRemoteDataSource @Inject constructor(
    private val client: SupabaseClient,
) {
    /** Every topic (without relations merged — see [fetchRelations]). */
    suspend fun fetchTopics(): List<Topic> =
        client.from(TOPICS).select().decodeList<TopicDto>().map { it.toDomain() }

    /** Every curated companion edge. */
    suspend fun fetchRelations(): List<TopicRelation> =
        client.from(RELATIONS).select().decodeList<TopicRelationDto>().map { it.toDomain() }

    companion object {
        const val TOPICS = "topics"
        const val RELATIONS = "topic_relations"
        val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }
    }
}

@Serializable
internal data class TopicDto(
    val slug: String,
    @SerialName("name_translations") val nameTranslations: JsonElement? = null,
    @SerialName("description_translations") val descriptionTranslations: JsonElement? = null,
    val icon: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("is_primary") val isPrimary: Boolean = false,
) {
    fun toDomain() = Topic(
        slug = slug,
        nameTranslations = nameTranslations.toStringMap(),
        descriptionTranslations = descriptionTranslations.toStringMap(),
        icon = icon,
        sortOrder = sortOrder,
        isPrimary = isPrimary,
    )

    companion object {
        private fun JsonElement?.toStringMap(): Map<String, String> = when (this) {
            null -> emptyMap()
            is JsonObject -> entries.mapNotNull { (k, v) ->
                val key = k.trim().lowercase().ifBlank { return@mapNotNull null }
                val value = (v as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                value?.let { key to it }
            }.toMap()
            is JsonPrimitive -> {
                val raw = contentOrNull?.trim().orEmpty()
                if (raw.startsWith("{")) {
                    runCatching { TopicsRemoteDataSource.lenientJson.parseToJsonElement(raw) }.getOrNull().toStringMap()
                } else emptyMap()
            }
            else -> emptyMap()
        }
    }
}

@Serializable
internal data class TopicRelationDto(
    @SerialName("topic_slug") val topicSlug: String,
    @SerialName("related_slug") val relatedSlug: String,
    @SerialName("sort_order") val sortOrder: Int = 0,
) {
    fun toDomain() = TopicRelation(topicSlug = topicSlug, relatedSlug = relatedSlug, sortOrder = sortOrder)
}
