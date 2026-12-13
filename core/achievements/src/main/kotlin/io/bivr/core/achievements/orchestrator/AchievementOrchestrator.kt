package io.bivr.core.achievements.orchestrator

import io.bivr.core.achievements.model.Achievement
import io.bivr.core.achievements.model.AchievementSnapshot
import io.bivr.core.achievements.model.AchievementState

/**
 * Pure evaluator: given the current [AchievementSnapshot] and the set of
 * already-unlocked ids, decides the full [AchievementState] list and which
 * achievements just crossed their threshold this evaluation.
 *
 * No persistence, no Android — see [DefaultAchievementOrchestrator]. The
 * repository owns side effects (saving unlocks, surfacing overlays).
 */
interface AchievementOrchestrator {

    fun evaluate(
        snapshot: AchievementSnapshot,
        alreadyUnlocked: Map<String, Long>,
    ): Evaluation

    data class Evaluation(
        /** Every achievement with its unlocked flag + progress, for the page. */
        val states: List<AchievementState>,
        /** Achievements met now but not previously unlocked — fire overlays. */
        val newlyUnlocked: List<Achievement>,
    )
}
