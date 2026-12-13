package io.bivr.core.model

/**
 * A learning theme from the Supabase `topics` table (the curated registry every
 * `cards.topic` should reference by [slug]).
 *
 * [relatedSlugs] are the hand-authored "companion" themes — which topics are
 * interesting next to this one — resolved from the `topic_relations` table in
 * relation order. The recommendation engine uses them to suggest adjacent themes
 * instead of just listing whatever cards exist.
 */
data class Topic(
    val slug: String,
    val nameTranslations: Map<String, String>,
    val descriptionTranslations: Map<String, String>,
    val icon: String?,
    val sortOrder: Int,
    /** `true` = a **main** theme the learner can pick to study; `false` = a
     *  companion theme that only surfaces via recommendations (sprinkled in). */
    val isPrimary: Boolean = false,
    val relatedSlugs: List<String> = emptyList(),
) {
    /** Display name in the interface language (uk has its own column; else English fallback). */
    fun displayName(nativeLanguage: String): String =
        nameTranslations[nativeLanguage.lowercase()] ?: nameTranslations["en"] ?: slug

    /** Display description in the interface language for primary themes. */
    fun displayDescription(nativeLanguage: String): String? {
        if (!isPrimary) return null
        return descriptionTranslations[nativeLanguage.lowercase()] ?: descriptionTranslations["en"]
    }
}

/** One curated edge of the `topic_relations` table: [topicSlug] → [relatedSlug]. */
data class TopicRelation(
    val topicSlug: String,
    val relatedSlug: String,
    val sortOrder: Int,
)
