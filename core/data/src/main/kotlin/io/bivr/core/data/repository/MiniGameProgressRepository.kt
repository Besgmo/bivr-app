package io.bivr.core.data.repository

import io.bivr.core.data.preferences.AppClock
import io.bivr.core.model.GameplayConfig
import io.bivr.core.database.dao.CardProgressDao
import io.bivr.core.database.dao.MiniGameProgressDao
import io.bivr.core.database.dao.WordAttemptDao
import io.bivr.core.database.dao.WordProgressDao
import io.bivr.core.database.entities.CardProgressEntity
import io.bivr.core.database.entities.MiniGameProgressEntity
import io.bivr.core.database.entities.WordAttemptEntity
import io.bivr.core.database.entities.WordProgressEntity
import io.bivr.core.model.Card
import io.bivr.core.model.Keyword
import io.bivr.core.model.LearnerProgress
import io.bivr.core.model.LearnerProgressMath
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Persistent ledger of the learner's mini-game progress. Every meaningful
 * in-game event flows through here so we can:
 *
 *  - Resume the learner where they left off (current card + keyword).
 *  - Compute a 0..100 rating + running point total they see in the UI.
 *  - Mark cards as completed to keep them out of fresh rotations.
 *  - Tag each word attempt with phase / outcome / miss count so the future
 *    orchestrator can pick exercises that hit the learner's weak spots.
 *
 * Everything is local Room for now; a separate sync job will push the
 * snapshot to Supabase once the users table exists.
 */
@Singleton
class MiniGameProgressRepository @Inject constructor(
    private val progressDao: MiniGameProgressDao,
    private val cardProgressDao: CardProgressDao,
    private val attemptsDao: WordAttemptDao,
    private val wordProgressDao: WordProgressDao,
    private val clock: AppClock,
) {

    /** Stream the latest snapshot (used by the UI for the score chip etc). */
    val progress: Flow<LearnerProgress> = progressDao
        .observe()
        .map { it?.toDomain() ?: LearnerProgress.Empty }

    suspend fun snapshot(): LearnerProgress =
        progressDao.get()?.toDomain() ?: LearnerProgress.Empty

    // ── Events ──────────────────────────────────────────────────────────────

    /**
     * Learner opened a keyword tooltip during the intro phase.
     * Awards +1, logs the discovery as a "correct intro" attempt.
     */
    suspend fun recordTooltipOpened(card: Card, keyword: Keyword) {
        val now = clock.now()
        attemptsDao.insert(
            WordAttemptEntity(
                cardId = card.id,
                keyword = keyword.anchor.lowercase(),
                keywordPos = keyword.pos,
                phase = WordAttemptEntity.PHASE_INTRO,
                outcome = WordAttemptEntity.OUTCOME_CORRECT,
                attemptedWord = null,
                missesBeforeSolve = 0,
                timestamp = now,
                cefrLevel = card.level?.name,
            ),
        )
        bumpProgress(deltaPoints = 1, addAttempt = true, addCorrect = true, now = now)
        ensureCardStarted(card, now)
    }

    /** Wrong guess on the current keyword. Logged + score -= 2 (delta-driven). */
    suspend fun recordWrongGuess(card: Card, keyword: Keyword, attempted: String, pointsDelta: Int) {
        val now = clock.now()
        attemptsDao.insert(
            WordAttemptEntity(
                cardId = card.id,
                keyword = keyword.anchor.lowercase(),
                keywordPos = keyword.pos,
                phase = WordAttemptEntity.PHASE_GUESS,
                outcome = WordAttemptEntity.OUTCOME_WRONG,
                attemptedWord = attempted.lowercase(),
                missesBeforeSolve = 0,
                timestamp = now,
                cefrLevel = card.level?.name,
            ),
        )
        bumpProgress(deltaPoints = pointsDelta, addAttempt = true, addCorrect = false, now = now)
        ensureCardStarted(card, now)
        bumpWordProgress(keyword, correct = false, solveMs = 0L, now = now)
    }

    /**
     * Correct guess. [missesBeforeSolve] = how many wrong picks happened
     * on this same keyword before the learner landed the right one.
     */
    suspend fun recordCorrectGuess(
        card: Card,
        keyword: Keyword,
        missesBeforeSolve: Int,
        pointsDelta: Int,
        solveMs: Long,
    ) {
        val now = clock.now()
        attemptsDao.insert(
            WordAttemptEntity(
                cardId = card.id,
                keyword = keyword.anchor.lowercase(),
                keywordPos = keyword.pos,
                phase = WordAttemptEntity.PHASE_GUESS,
                outcome = WordAttemptEntity.OUTCOME_CORRECT,
                attemptedWord = keyword.anchor.lowercase(),
                missesBeforeSolve = missesBeforeSolve,
                timestamp = now,
                solveMs = solveMs,
                cefrLevel = card.level?.name,
            ),
        )
        bumpProgress(deltaPoints = pointsDelta, addAttempt = true, addCorrect = true, now = now)
        ensureCardStarted(card, now)
        bumpCardCleared(card, now)
        bumpWordProgress(keyword, correct = true, solveMs = solveMs, now = now)
    }

    /** Marks the current card as completed (all keywords cleared). */
    suspend fun recordCardCompleted(card: Card) {
        val now = clock.now()
        val existing = cardProgressDao.get(card.id)
            ?: emptyCardProgress(card, now)
        cardProgressDao.upsert(
            existing.copy(
                status = CardProgressEntity.STATUS_COMPLETED,
                keywordsCleared = card.keywords.size,
                completedAt = now,
                updatedAt = now,
            ),
        )
    }

    /** Remember which keyword the learner is currently working on, on which card. */
    suspend fun setCurrentPosition(cardId: String?, keywordIndex: Int) {
        val now = clock.now()
        val current = progressDao.get() ?: seed()
        progressDao.upsert(
            current.copy(
                currentCardId = cardId,
                currentKeywordIndex = keywordIndex,
                updatedAt = now,
            ),
        )
    }

    /** Set of card ids the learner has already completed. */
    suspend fun completedCardIds(): Set<String> =
        cardProgressDao.loadIdsByStatus(CardProgressEntity.STATUS_COMPLETED).toSet()

    /** Set of card ids the learner has seen (started or completed) in any language. */
    suspend fun seenCardIds(): Set<String> =
        cardProgressDao.loadAll().map { it.cardId }.toSet()

    /**
     * Set of words (lowercased) the learner has guessed correctly at least
     * once — the durable "words I've learned" view used by the home screen
     * and, later, the sprint targets / tests.
     */
    suspend fun learnedWords(): Set<String> =
        wordProgressDao.wordsByStatus(WordProgressEntity.STATUS_LEARNED).toSet()

    /** How many words were first learned since [sinceMs] — drives the daily goal. */
    suspend fun learnedCountSince(sinceMs: Long): Int =
        wordProgressDao.learnedCountSince(sinceMs)

    /** Per-word stats for session building (new vs struggle-review selection). */
    suspend fun wordStats(): List<WordStat> = wordProgressDao.loadAll().map {
        WordStat(
            word = it.word,
            correctCount = it.correctCount,
            wrongCount = it.wrongCount,
            avgSolveMs = it.avgSolveMs,
            firstLearnedAt = it.firstLearnedAt,
            lastSeenAt = it.lastSeenAt,
            learned = it.status == WordProgressEntity.STATUS_LEARNED,
        )
    }

    /** Recent guess accuracy (0..1) at a CEFR [level] — the per-level promotion
     *  gate. Returns null when there aren't enough samples yet to judge. */
    suspend fun recentAccuracyAtLevel(level: String, window: Int): Double? {
        val outcomes = attemptsDao.recentOutcomesAtLevel(level, window)
        if (outcomes.size < GameplayConfig.Cefr.MinAttemptsForPromote) return null
        val correct = outcomes.count { it == WordAttemptEntity.OUTCOME_CORRECT }
        return correct.toDouble() / outcomes.size
    }

    /** Recent average solve time (ms) at a CEFR [level] — the per-level "speed"
     *  signal for the adaptive band. Null when there's no timed data yet. */
    suspend fun recentAvgSolveMsAtLevel(level: String, window: Int): Long? =
        attemptsDao.recentAvgSolveMsAtLevel(level, window)?.toLong()

    /** Distinct active calendar days — the "play day" for difficulty escalation
     *  (at least 1). */
    suspend fun activityDayCount(): Int = attemptsDao.activityDayCount().coerceAtLeast(1)

    /**
     * Full wipe of every progress surface — card completion, word progress,
     * attempt journal, points, rating and the resume bookmark. Backs the
     * settings screen's "apply & reset progress" button so a fresh
     * walkthrough of the chosen topic starts from a clean slate.
     */
    suspend fun resetAllProgress() {
        cardProgressDao.clear()
        attemptsDao.clear()
        wordProgressDao.clear()
        progressDao.clear()
    }

    // ── Internals ───────────────────────────────────────────────────────────

    private suspend fun bumpProgress(
        deltaPoints: Int,
        addAttempt: Boolean,
        addCorrect: Boolean,
        now: Long,
    ) {
        val current = progressDao.get() ?: seed()
        val attempts = current.totalAttempts + (if (addAttempt) 1 else 0)
        val correct = current.totalCorrect + (if (addCorrect) 1 else 0)
        val totalPoints = (current.totalPoints + deltaPoints).coerceAtLeast(0)
        val rating = LearnerProgressMath.rating(correct, attempts)
        progressDao.upsert(
            current.copy(
                totalPoints = totalPoints,
                rating = rating,
                totalAttempts = attempts,
                totalCorrect = correct,
                updatedAt = now,
            ),
        )
    }

    private suspend fun ensureCardStarted(card: Card, now: Long) {
        val existing = cardProgressDao.get(card.id)
        if (existing != null) return
        cardProgressDao.upsert(emptyCardProgress(card, now))
    }

    /**
     * Upsert the per-word ledger. A correct guess flips the word to
     * [WordProgressEntity.STATUS_LEARNED] and stamps [firstLearnedAt] once;
     * a wrong pick just bumps the miss counter and never un-learns a word.
     */
    private suspend fun bumpWordProgress(
        keyword: Keyword,
        correct: Boolean,
        solveMs: Long,
        now: Long,
    ) {
        val key = keyword.anchor.lowercase().trim()
        if (key.isEmpty()) return
        val existing = wordProgressDao.get(key)
        val learnedAt = existing?.firstLearnedAt ?: if (correct) now else null
        // Only timed correct guesses feed the slowness EMA; wrong picks and
        // intro taps carry no deliberation signal.
        val avgSolveMs = when {
            !correct || solveMs <= 0L -> existing?.avgSolveMs ?: 0L
            existing == null || existing.avgSolveMs <= 0L -> solveMs
            else -> {
                val a = GameplayConfig.Struggle.SolveEmaAlpha
                (existing.avgSolveMs * (1 - a) + solveMs * a).toLong()
            }
        }
        wordProgressDao.upsert(
            WordProgressEntity(
                word = key,
                translation = keyword.meaning ?: existing?.translation,
                pos = keyword.pos ?: existing?.pos,
                status = if (learnedAt != null) WordProgressEntity.STATUS_LEARNED
                         else WordProgressEntity.STATUS_LEARNING,
                correctCount = (existing?.correctCount ?: 0) + (if (correct) 1 else 0),
                wrongCount = (existing?.wrongCount ?: 0) + (if (correct) 0 else 1),
                firstLearnedAt = learnedAt,
                lastSeenAt = now,
                avgSolveMs = avgSolveMs,
            ),
        )
    }

    private suspend fun bumpCardCleared(card: Card, now: Long) {
        val existing = cardProgressDao.get(card.id) ?: emptyCardProgress(card, now)
        val cleared = (existing.keywordsCleared + 1).coerceAtMost(card.keywords.size)
        cardProgressDao.upsert(
            existing.copy(
                keywordsCleared = cleared,
                pointsEarned = existing.pointsEarned, // running per-card scoring TBD
                updatedAt = now,
            ),
        )
    }

    private fun emptyCardProgress(card: Card, now: Long) = CardProgressEntity(
        cardId = card.id,
        status = CardProgressEntity.STATUS_IN_PROGRESS,
        pointsEarned = 0,
        keywordsCleared = 0,
        totalKeywords = card.keywords.size,
        startedAt = now,
        completedAt = null,
        updatedAt = now,
    )

    /** Lazily creates the singleton row the very first time anything is recorded. */
    private suspend fun seed(): MiniGameProgressEntity {
        val seed = MiniGameProgressEntity.Empty.copy(updatedAt = clock.now())
        progressDao.upsert(seed)
        return seed
    }
}

/** Lightweight per-word projection for [io.bivr.app.minigame.SessionBuilder]. */
data class WordStat(
    val word: String,
    val correctCount: Int,
    val wrongCount: Int,
    /** EMA of deliberation time (ms) over correct guesses — slowness signal. */
    val avgSolveMs: Long,
    val firstLearnedAt: Long?,
    val lastSeenAt: Long,
    val learned: Boolean,
)

private fun MiniGameProgressEntity.toDomain() = LearnerProgress(
    totalPoints = totalPoints,
    rating = rating,
    totalAttempts = totalAttempts,
    totalCorrect = totalCorrect,
    currentCardId = currentCardId,
    currentKeywordIndex = currentKeywordIndex,
    updatedAt = updatedAt,
)
