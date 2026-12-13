package io.bivr.core.achievements.model

/**
 * Runtime view of an [achievement] for the achievements page: whether it's
 * [unlocked], when, and how close the learner is ([progress], 0..1). Produced
 * by the orchestrator by combining the catalog with the persisted unlock set
 * and the current snapshot.
 */
data class AchievementState(
    val achievement: Achievement,
    val unlocked: Boolean,
    val unlockedAtMs: Long?,
    val progress: Float,
)
