package io.bivr.core.achievements

import io.bivr.core.achievements.model.AchievementSnapshot
import io.bivr.core.database.dao.CardCacheDao
import io.bivr.core.database.dao.WordAttemptDao
import io.bivr.core.database.dao.WordProgressDao
import io.bivr.core.database.entities.WordProgressEntity
import io.bivr.core.model.CefrLevel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Assembles an [AchievementSnapshot] from the existing progress tables. The
 * current CEFR level is supplied by the caller (that rule lives in the app
 * module), everything else is read here.
 *
 * Strictly read-only.
 */
@Singleton
class AchievementSnapshotProvider @Inject constructor(
    private val wordProgressDao: WordProgressDao,
    private val cardCacheDao: CardCacheDao,
    private val wordAttemptDao: WordAttemptDao,
) {

    suspend fun build(currentLevel: CefrLevel?): AchievementSnapshot {
        val learned = wordProgressDao
            .wordsByStatus(WordProgressEntity.STATUS_LEARNED)
            .map { it.lowercase().trim() }
            .toSet()

        // A topic is complete when every keyword (by stable English anchor) across
        // its cards is learned. Anchors are language-neutral, so this is correct
        // regardless of which study language progress was made in.
        val catalogue = cardCacheDao.loadAll().map { it.toBundle() }
        val completedTopics = catalogue
            .filter { !it.topic.isNullOrBlank() && it.anchors.isNotEmpty() }
            .groupBy { it.topic!! }
            .filter { (_, bundles) ->
                bundles.flatMap { it.anchors }
                    .map { it.word.lowercase().trim() }
                    .filter { it.isNotEmpty() }
                    .all { it in learned }
            }
            .keys

        val streak = longestDayStreak(wordAttemptDao.recentTimestamps(StreakScanLimit))

        return AchievementSnapshot(
            totalWordsLearned = learned.size,
            cefrLevel = currentLevel,
            completedTopicSlugs = completedTopics,
            bestDayStreak = streak,
        )
    }

    /** Longest run of consecutive calendar days present in [timestamps]. */
    private fun longestDayStreak(timestamps: List<Long>): Int {
        if (timestamps.isEmpty()) return 0
        val zone = ZoneId.systemDefault()
        val days = timestamps
            .map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            .toSortedSet()

        var best = 1
        var run = 1
        var prev: LocalDate? = null
        for (day in days) {
            val p = prev
            if (p != null) {
                run = if (day == p.plusDays(1)) run + 1 else 1
            }
            if (run > best) best = run
            prev = day
        }
        return best
    }

    private companion object {
        /** How many recent attempts to scan for the streak (plenty of days). */
        const val StreakScanLimit = 3000
    }
}
