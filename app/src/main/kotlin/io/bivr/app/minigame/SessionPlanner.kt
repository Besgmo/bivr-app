package io.bivr.app.minigame

import io.bivr.core.data.preferences.GamePreferences

import io.bivr.core.data.preferences.AppClock
import io.bivr.core.data.preferences.SessionCounter
import io.bivr.core.model.GameplayConfig
import io.bivr.core.data.repository.MiniGameProgressRepository
import io.bivr.core.data.repository.WordStat
import io.bivr.core.model.Card
import io.bivr.core.model.CefrLevel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gathers the CEFR level signals and runs [SessionBuilder] to produce the
 * daily session pack. Shared by the mini-game (which plays the pack) and the
 * home screen (which only needs [SessionBuilder.Pack.wordCount] to size the
 * "minutes" estimate), so the estimate and the real session never drift.
 *
 * Pure orchestration over the progress repo — no UI state.
 */
@Singleton
class SessionPlanner @Inject constructor(
    private val sessionBuilder: SessionBuilder,
    private val progressRepo: MiniGameProgressRepository,
    private val clock: AppClock,
    private val sessionCounter: SessionCounter,
    private val gamePrefs: io.bivr.core.data.preferences.GamePreferences,
) {

    data class Plan(
        val pack: SessionBuilder.Pack,
        val currentLevel: CefrLevel?,
        /** New words learned so far in the current (virtual) day. */
        val learnedToday: Int,
        /** The fixed daily new-word goal — denominator for the progress bar. */
        val dailyNewGoal: Int,
    )

    suspend fun plan(cards: List<Card>, mainTopics: Set<String>, extraTopics: Set<String>): Plan {
        val stats = runCatching { progressRepo.wordStats() }.getOrDefault(emptyList())

        // Filter cards by max CEFR level from settings
        val maxLevelStr = gamePrefs.maxCefrLevel.value
        val maxLevel = runCatching { CefrLevel.valueOf(maxLevelStr) }.getOrDefault(CefrLevel.C2)
        val filteredCards = cards.filter { card ->
            val cardLevel = card.level
            if (cardLevel == null) true
            else cardLevel <= maxLevel
        }

        // Daily budget: how many NEW words remain before today's fixed goal is
        // met. Once met, the build serves no new material (the day is "done").
        val dailyGoal = gamePrefs.dailyWordGoal.value
        val learnedToday = runCatching {
            progressRepo.learnedCountSince(startOfDayMs(clock.now()))
        }.getOrDefault(0)
        val maxNewWords = (dailyGoal - learnedToday).coerceAtLeast(0)

        val seenCardIds = runCatching { progressRepo.seenCardIds() }.getOrDefault(emptySet())
        val levelPlan = gatherLevelPlan(filteredCards, stats)
        val pack = sessionBuilder.build(
            cards = filteredCards,
            stats = stats,
            nowMs = clock.now(),
            mainTopics = effectiveMainTopics(filteredCards, mainTopics, extraTopics),
            extraTopics = extraTopics,
            levelPlan = levelPlan,
            maxNewWords = maxNewWords,
            sessionNumber = sessionCounter.current(),
            seenCardIds = seenCardIds,
        )
        return Plan(
            pack = pack,
            currentLevel = levelPlan.primary,
            learnedToday = learnedToday,
            dailyNewGoal = dailyGoal,
        )
    }

    /** Bonus short session from a single [topic] — outside the daily budget. */
    suspend fun planTopic(cards: List<Card>, topic: String): SessionBuilder.Pack {
        val stats = runCatching { progressRepo.wordStats() }.getOrDefault(emptyList())
        val maxLevelStr = gamePrefs.maxCefrLevel.value
        val maxLevel = runCatching { CefrLevel.valueOf(maxLevelStr) }.getOrDefault(CefrLevel.C2)
        val filteredCards = cards.filter { card ->
            val cardLevel = card.level
            if (cardLevel == null) true
            else cardLevel <= maxLevel
        }

        val seenCardIds = runCatching { progressRepo.seenCardIds() }.getOrDefault(emptySet())
        val levelPlan = gatherLevelPlan(filteredCards, stats)
        return sessionBuilder.buildTopicSession(
            cards = filteredCards,
            stats = stats,
            topic = topic,
            levelPlan = levelPlan,
            maxCards = GameplayConfig.Session.TopicSessionCards,
            seenCardIds = seenCardIds,
        )
    }

    /** Endless review pool of all learned words ([round] = how many loops so
     *  far, escalating hardened-card intensity). */
    suspend fun planReview(cards: List<Card>, round: Int = 0): SessionBuilder.Pack {
        val stats = runCatching { progressRepo.wordStats() }.getOrDefault(emptyList())
        return sessionBuilder.buildReviewSession(cards, stats, round)
    }

    /**
     * Recompute just the current CEFR level from the latest progress. Used to
     * evaluate "level reached" achievements against fresh state mid-session,
     * instead of the level captured when the session was built (which lags a
     * level-up by a whole session).
     */
    suspend fun currentLevel(cards: List<Card>): CefrLevel {
        val stats = runCatching { progressRepo.wordStats() }.getOrDefault(emptyList())
        return gatherLevelPlan(cards, stats).primary
    }

    /** Gather the CEFR signals → [LevelPlan] (shared by daily + topic builds). */
    private suspend fun gatherLevelPlan(cards: List<Card>, stats: List<WordStat>): LevelPlan {
        val completedIds = runCatching { progressRepo.completedCardIds() }
            .getOrDefault(emptySet())
        val completedPerLevel = cards
            .filter { it.id in completedIds }
            .mapNotNull { it.level }
            .groupingBy { it }
            .eachCount()
        val accuracyPerLevel = CefrLevel.entries.associateWith { level ->
            runCatching {
                progressRepo.recentAccuracyAtLevel(level.name, GameplayConfig.Cefr.RecentAccuracyWindow)
            }.getOrNull()
        }
        // Speed signal only matters (and is only queried) when the adaptive band
        // is on — otherwise it's an empty map and the plain gate is used.
        val speedPerLevel = if (GameplayConfig.Cefr.AdaptiveProgression) {
            CefrLevel.entries.associateWith { level ->
                runCatching {
                    progressRepo.recentAvgSolveMsAtLevel(level.name, GameplayConfig.Cefr.RecentAccuracyWindow)
                }.getOrNull()
            }
        } else {
            emptyMap()
        }
        return CefrProgression.plan(completedPerLevel, accuracyPerLevel, speedPerLevel)
    }

    companion object {
        /**
         * The topics that fill the daily goal. A learner who picked none gets
         * every topic, so there is always a task to play.
         */
        fun effectiveMainTopics(
            cards: List<Card>,
            mainTopics: Set<String>,
            extraTopics: Set<String>,
        ): Set<String> = mainTopics.ifEmpty {
            cards.mapNotNull { it.topic }.toSet() - extraTopics
        }
    }

    private fun startOfDayMs(nowMs: Long): Long {
        val zone = ZoneId.systemDefault()
        return Instant.ofEpochMilli(nowMs)
            .atZone(zone)
            .toLocalDate()
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    }
}
