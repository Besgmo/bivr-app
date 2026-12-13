package io.bivr.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Per-card progress row. Created the first time a card is opened; kept around
 * forever so analytics / orchestrator can see what's already mastered.
 *
 * [status] uses string codes (not an enum directly) so Room migrations stay
 * trivial when we add new statuses. Allowed values are [STATUS_IN_PROGRESS]
 * and [STATUS_COMPLETED].
 */
@Entity(tableName = "card_progress")
data class CardProgressEntity(
    @PrimaryKey val cardId: String,
    val status: String,
    val pointsEarned: Int,
    /** How many keywords the learner has cleared on this card so far. */
    val keywordsCleared: Int,
    val totalKeywords: Int,
    val startedAt: Long,
    val completedAt: Long?,
    val updatedAt: Long,
) {
    companion object {
        const val STATUS_IN_PROGRESS = "in_progress"
        const val STATUS_COMPLETED = "completed"
    }
}
