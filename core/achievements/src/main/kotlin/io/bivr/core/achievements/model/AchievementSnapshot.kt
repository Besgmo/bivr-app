package io.bivr.core.achievements.model

import io.bivr.core.model.CefrLevel

/**
 * Read-only roll-up of the learner's state that every [AchievementTrigger] is
 * evaluated against. Assembled by
 * [io.bivr.core.achievements.AchievementSnapshotProvider] from the existing
 * progress tables (+ the current CEFR level supplied by the caller, since that
 * rule lives in the app module).
 */
data class AchievementSnapshot(
    /** Distinct words guessed correctly at least once, all-time. */
    val totalWordsLearned: Int,

    /** Current global CEFR level, or null when there's no level data. */
    val cefrLevel: CefrLevel?,

    /** Slugs of topics whose every word is learned. */
    val completedTopicSlugs: Set<String>,

    /** Longest run of consecutive calendar days with activity. */
    val bestDayStreak: Int,
)
