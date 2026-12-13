package io.bivr.core.achievements.orchestrator

import io.bivr.core.achievements.catalog.AchievementCatalog
import io.bivr.core.achievements.model.Achievement
import io.bivr.core.achievements.model.AchievementSnapshot
import io.bivr.core.achievements.model.AchievementState
import io.bivr.core.achievements.model.AchievementTrigger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Walks [AchievementCatalog] once, scoring every trigger against the snapshot.
 * A trigger is met → the achievement is unlocked; an already-unlocked id stays
 * unlocked even if the snapshot momentarily dips (unlocks are permanent).
 */
@Singleton
class DefaultAchievementOrchestrator @Inject constructor() : AchievementOrchestrator {

    override fun evaluate(
        snapshot: AchievementSnapshot,
        alreadyUnlocked: Map<String, Long>,
    ): AchievementOrchestrator.Evaluation {
        val states = mutableListOf<AchievementState>()
        val newlyUnlocked = mutableListOf<Achievement>()

        for (achievement in AchievementCatalog.all) {
            val met = isMet(achievement.trigger, snapshot)
            val previously = achievement.id in alreadyUnlocked
            val unlocked = previously || met
            if (met && !previously) newlyUnlocked += achievement

            states += AchievementState(
                achievement = achievement,
                unlocked = unlocked,
                unlockedAtMs = alreadyUnlocked[achievement.id],
                progress = progressOf(achievement.trigger, snapshot),
            )
        }

        return AchievementOrchestrator.Evaluation(states, newlyUnlocked)
    }

    private fun isMet(trigger: AchievementTrigger, s: AchievementSnapshot): Boolean =
        when (trigger) {
            is AchievementTrigger.WordsLearned -> s.totalWordsLearned >= trigger.count
            is AchievementTrigger.LevelReached ->
                s.cefrLevel != null && s.cefrLevel.ordinal >= trigger.level.ordinal
            is AchievementTrigger.TopicCompleted ->
                trigger.topicSlug in s.completedTopicSlugs
            is AchievementTrigger.DayStreak -> s.bestDayStreak >= trigger.days
        }

    private fun progressOf(trigger: AchievementTrigger, s: AchievementSnapshot): Float =
        when (trigger) {
            is AchievementTrigger.WordsLearned ->
                ratio(s.totalWordsLearned, trigger.count)
            is AchievementTrigger.LevelReached ->
                if (s.cefrLevel == null) 0f
                else ratio(s.cefrLevel.ordinal + 1, trigger.level.ordinal + 1)
            is AchievementTrigger.TopicCompleted ->
                if (trigger.topicSlug in s.completedTopicSlugs) 1f else 0f
            is AchievementTrigger.DayStreak ->
                ratio(s.bestDayStreak, trigger.days)
        }

    private fun ratio(current: Int, target: Int): Float =
        if (target <= 0) 1f else (current.toFloat() / target).coerceIn(0f, 1f)
}
