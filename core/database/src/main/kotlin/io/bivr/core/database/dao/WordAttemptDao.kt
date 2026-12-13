package io.bivr.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import io.bivr.core.database.entities.WordAttemptEntity

@Dao
interface WordAttemptDao {

    @Insert
    suspend fun insert(row: WordAttemptEntity): Long

    @Query("SELECT COUNT(*) FROM word_attempts WHERE outcome = :outcome")
    suspend fun countByOutcome(outcome: String): Int

    @Query("SELECT * FROM word_attempts WHERE outcome = :outcome ORDER BY timestamp DESC LIMIT :limit")
    suspend fun recentByOutcome(outcome: String, limit: Int): List<WordAttemptEntity>

    @Query(
        """
        SELECT keyword FROM word_attempts
        WHERE outcome = :outcome
        GROUP BY keyword
        ORDER BY COUNT(*) DESC
        LIMIT :limit
        """,
    )
    suspend fun topWordsByOutcome(outcome: String, limit: Int): List<String>

    /**
     * Last-N guess outcomes at a given CEFR [level] — feeds the per-level
     * recent-accuracy gate that decides CEFR promotion. Intro rows are excluded
     * (they're always "correct" and would inflate accuracy); only real guesses
     * count. [level] is the card's level stamped on the row at insert time.
     */
    @Query(
        """
        SELECT outcome FROM word_attempts
        WHERE cefrLevel = :level AND phase = 'guess'
        ORDER BY timestamp DESC LIMIT :limit
        """,
    )
    suspend fun recentOutcomesAtLevel(level: String, limit: Int): List<String>

    /**
     * Average deliberation time (ms) over the last [limit] CORRECT guesses at a
     * CEFR [level] — the per-level "speed" signal for the adaptive band. Null
     * when there are no timed correct guesses at the level yet.
     */
    @Query(
        """
        SELECT AVG(solveMs) FROM (
            SELECT solveMs FROM word_attempts
            WHERE cefrLevel = :level AND phase = 'guess'
                  AND outcome = 'correct' AND solveMs > 0
            ORDER BY timestamp DESC LIMIT :limit
        )
        """,
    )
    suspend fun recentAvgSolveMsAtLevel(level: String, limit: Int): Double?

    /** Most recent activity timestamps (ms) — the achievements snapshot folds
     *  these into a consecutive-day streak. Capped by [limit]. */
    @Query("SELECT timestamp FROM word_attempts ORDER BY timestamp DESC LIMIT :limit")
    suspend fun recentTimestamps(limit: Int): List<Long>

    /** Number of distinct local calendar days with any activity — the "play
     *  day" that gates daily difficulty escalation. */
    @Query(
        "SELECT COUNT(DISTINCT date(timestamp / 1000, 'unixepoch', 'localtime')) FROM word_attempts",
    )
    suspend fun activityDayCount(): Int

    /** Full wipe — settings' "apply & reset progress" path. */
    @Query("DELETE FROM word_attempts")
    suspend fun clear()
}
