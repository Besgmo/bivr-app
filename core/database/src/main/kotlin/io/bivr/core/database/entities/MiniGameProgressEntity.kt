package io.bivr.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Single-row global progress for the mini-game (PK fixed at [SINGLETON_ID]).
 *
 * Holds the values the future orchestrator and the user-profile sync will
 * read: running total of points, derived 0..100 rating, and a bookmark to
 * the card / keyword the learner was on so the next session can resume.
 */
@Entity(tableName = "minigame_progress")
data class MiniGameProgressEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    /** Sum of every reward earned ever — uncapped. */
    val totalPoints: Int,
    /**
     * Normalised 0..100 skill rating. Currently computed as the rolling
     * accuracy across [totalCorrect] vs [totalAttempts] but expected to grow
     * weighting later (recency, difficulty, etc).
     */
    val rating: Int,
    val totalAttempts: Int,
    val totalCorrect: Int,
    /** Bookmark: which card the learner is currently on. */
    val currentCardId: String?,
    /** Bookmark: which keyword inside that card is next to guess (0-based). */
    val currentKeywordIndex: Int,
    val updatedAt: Long,
) {
    companion object {
        const val SINGLETON_ID: Int = 1

        val Empty = MiniGameProgressEntity(
            totalPoints = 10,
            rating = 0,
            totalAttempts = 0,
            totalCorrect = 0,
            currentCardId = null,
            currentKeywordIndex = 0,
            updatedAt = 0L,
        )
    }
}
