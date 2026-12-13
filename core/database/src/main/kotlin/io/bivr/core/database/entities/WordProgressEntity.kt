package io.bivr.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row per distinct vocabulary word the learner has touched in the game —
 * the durable "which words have I learned?" ledger.
 *
 * Distinct from [WordAttemptEntity], which is an append-only journal of every
 * single tap. This table is the *aggregate*: one row per word, flipped to
 * [STATUS_LEARNED] the first time the learner guesses it correctly. The
 * counters + [firstLearnedAt] give a foundation for spaced-repetition tests
 * later without re-scanning the whole journal.
 *
 * [word] is the primary key, stored lowercased + trimmed so the same word
 * across different cards collapses into one record.
 */
@Entity(tableName = "word_progress")
data class WordProgressEntity(
    @PrimaryKey val word: String,
    val translation: String?,
    val pos: String?,
    val status: String,
    /** Times the learner guessed this word correctly, all-time. */
    val correctCount: Int,
    /** Times the learner picked a wrong option for this word, all-time. */
    val wrongCount: Int,
    /** UNIX ms of the first correct guess — null until learned. */
    val firstLearnedAt: Long?,
    /** UNIX ms of the most recent interaction. */
    val lastSeenAt: Long,
    /** Exponential moving average of deliberation time (ms) over correct
     *  guesses — the "slowness" signal for the struggle score. 0 until the
     *  first timed correct guess. */
    val avgSolveMs: Long = 0L,
) {
    companion object {
        /** Seen but not yet correctly guessed. */
        const val STATUS_LEARNING = "learning"

        /** Guessed correctly at least once. */
        const val STATUS_LEARNED = "learned"
    }
}
