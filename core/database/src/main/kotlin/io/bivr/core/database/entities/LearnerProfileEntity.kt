package io.bivr.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.bivr.core.model.LearnerProfile

@Entity(tableName = "learner_profile")
data class LearnerProfileEntity(
    @PrimaryKey val id: Long = SINGLETON_ID,
    val cefrLevel: String,
    val currentTopicSlug: String,
    /** Recently-opened topics, most-recent first, stored comma-joined. */
    val recentTopicSlugs: String = "",
) {
    fun toDomain(): LearnerProfile = LearnerProfile(
        cefrLevel = cefrLevel,
        currentTopicSlug = currentTopicSlug,
        recentTopicSlugs = recentTopicSlugs.split(',').map { it.trim() }.filter { it.isNotEmpty() },
    )

    companion object {
        const val SINGLETON_ID = 1L

        fun fromDomain(profile: LearnerProfile) = LearnerProfileEntity(
            id = SINGLETON_ID,
            cefrLevel = profile.cefrLevel,
            currentTopicSlug = profile.currentTopicSlug,
            recentTopicSlugs = profile.recentTopicSlugs.joinToString(","),
        )

        val Default: LearnerProfileEntity = fromDomain(LearnerProfile.Default)
    }
}
