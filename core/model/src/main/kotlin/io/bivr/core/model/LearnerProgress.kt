package io.bivr.core.model

/**
 * Aggregate snapshot of the learner's mini-game progress. Mirrors the
 * `minigame_progress` Room row but consumable outside the database module.
 *
 * Will be the payload we sync to the Supabase `users` table once it exists.
 */
data class LearnerProgress(
    val totalPoints: Int,
    /** Normalised 0..100 skill rating — see [LearnerProgressMath.rating]. */
    val rating: Int,
    val totalAttempts: Int,
    val totalCorrect: Int,
    val currentCardId: String?,
    val currentKeywordIndex: Int,
    val updatedAt: Long,
) {
    companion object {
        val Empty = LearnerProgress(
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

/** Static rating math kept separate so other layers can reproduce it. */
object LearnerProgressMath {
    /**
     * Maps (correct, attempts) → 0..100. Returns 0 below
     * [MinAttemptsForRating] so a one-tap streak doesn't inflate the score.
     */
    fun rating(correct: Int, attempts: Int): Int {
        if (attempts < MinAttemptsForRating || attempts == 0) return 0
        val raw = (correct * 100.0 / attempts).coerceIn(0.0, 100.0)
        return raw.toInt()
    }

    /** Below this many attempts the rating stays at 0 — too noisy otherwise. */
    const val MinAttemptsForRating = 5
}
