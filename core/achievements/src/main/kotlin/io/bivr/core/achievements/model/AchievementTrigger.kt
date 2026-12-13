package io.bivr.core.achievements.model

import io.bivr.core.model.CefrLevel

/**
 * The condition that unlocks an achievement, evaluated against an
 * [AchievementSnapshot] by the orchestrator. Each variant carries its own
 * target so the catalog stays purely declarative.
 */
sealed interface AchievementTrigger {

    /** Learn at least [count] distinct words (all-time). */
    data class WordsLearned(val count: Int) : AchievementTrigger

    /** Reach (or surpass) CEFR [level]. */
    data class LevelReached(val level: CefrLevel) : AchievementTrigger

    /** Learn every word of the topic [topicSlug]. */
    data class TopicCompleted(val topicSlug: String) : AchievementTrigger

    /** Play on [days] consecutive calendar days (best run). */
    data class DayStreak(val days: Int) : AchievementTrigger
}
