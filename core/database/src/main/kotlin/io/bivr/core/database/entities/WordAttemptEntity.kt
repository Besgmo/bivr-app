package io.bivr.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Append-only log of every word the learner interacted with. Used to compute
 * the rating, to derive "topics I struggle with" reports and, later, to feed
 * the orchestrator's task picker.
 *
 * [phase] = "intro" (tooltip discovery) or "guess" (multiple-choice answer).
 * [outcome] = "correct" or "wrong"; intro-phase rows are always "correct".
 * [missesBeforeSolve] is non-zero only when the learner finally guessed a
 * keyword after one or more wrong picks on the same step.
 * [solveMs] = deliberation time on a guess step (options shown → correct pick,
 * incl. wrong tries); 0 for intro/wrong rows. [cefrLevel] = the card's CEFR
 * level stamped at insert time, so per-level accuracy is a trivial WHERE.
 */
@Entity(tableName = "word_attempts")
data class WordAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val cardId: String,
    val keyword: String,
    val keywordPos: String?,
    val phase: String,
    val outcome: String,
    val attemptedWord: String?,
    val missesBeforeSolve: Int,
    val timestamp: Long,
    val solveMs: Long = 0L,
    val cefrLevel: String? = null,
) {
    companion object {
        const val PHASE_INTRO = "intro"
        const val PHASE_GUESS = "guess"
        const val OUTCOME_CORRECT = "correct"
        const val OUTCOME_WRONG = "wrong"
    }
}
