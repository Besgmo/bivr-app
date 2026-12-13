package io.bivr.app.minigame

import io.bivr.core.model.GameplayConfig
import io.bivr.core.model.CefrLevel
import kotlin.math.pow

/**
 * Weighted set of CEFR levels the new-word picker should draw from this
 * session. [primary] is the learner's working level (the accuracy+count gate
 * result); [weights] spreads selection preference across [primary] and — when
 * the adaptive band is on and momentum is high — some higher levels too. Always
 * sums to ~1 over the included levels.
 *
 * With the adaptive flag off, [weights] is just `{primary: 1.0}`, which makes
 * [SessionBuilder] behave exactly like the old single-level + spillover picker.
 */
data class LevelPlan(
    val primary: CefrLevel,
    val weights: Map<CefrLevel, Double>,
)

/**
 * CEFR progression rule (global level, A1→C2).
 *
 * **Gate (always):** the [primary] level is the first one NOT yet *cleared*.
 * Clearing needs BOTH ≥ [GameplayConfig.Cefr.PromoteCardThreshold] completed
 * cards AND per-level recent accuracy ≥
 * [GameplayConfig.Cefr.PromoteAccuracyThreshold]. Accuracy `null` (too few
 * samples) counts as not-cleared, so the learner stays until they've answered
 * enough at it. Speed never affects the gate.
 *
 * **Adaptive band (flagged):** when [GameplayConfig.Cefr.AdaptiveProgression]
 * is on, *momentum* — how many lower levels were cleared FAST (avg solve time
 * ≤ [GameplayConfig.Cefr.FastSolveMs]) — widens the mix upward, so a learner
 * who's breezing through gets harder material sprinkled in. If accuracy at the
 * primary level drops below [GameplayConfig.Cefr.PullbackAccuracyFloor] the
 * band pulls back to primary-only (symmetric demotion).
 *
 * Inputs are gathered by the caller (the VM, which has DB access) so this stays
 * trivially testable.
 */
object CefrProgression {

    /** The plain single-level gate result (first not-cleared level). */
    fun currentLevel(
        completedPerLevel: Map<CefrLevel, Int>,
        accuracyPerLevel: Map<CefrLevel, Double?>,
    ): CefrLevel {
        CefrLevel.entries.forEach { level ->
            if (!isCleared(level, completedPerLevel, accuracyPerLevel)) return level
        }
        return CefrLevel.entries.last() // C2 — fully progressed
    }

    /**
     * Full level plan for a session. [speedPerLevel] = avg correct-guess solve
     * time (ms) per level, `null` when unknown; only consulted when the
     * adaptive band is on.
     */
    fun plan(
        completedPerLevel: Map<CefrLevel, Int>,
        accuracyPerLevel: Map<CefrLevel, Double?>,
        speedPerLevel: Map<CefrLevel, Long?>,
    ): LevelPlan {
        val primary = currentLevel(completedPerLevel, accuracyPerLevel)

        if (!GameplayConfig.Cefr.AdaptiveProgression) {
            return LevelPlan(primary, mapOf(primary to 1.0))
        }

        // Momentum: lower levels that were both cleared AND cleared fast.
        val fastCleared = CefrLevel.entries.count { level ->
            level.ordinal < primary.ordinal &&
                isCleared(level, completedPerLevel, accuracyPerLevel) &&
                (speedPerLevel[level] ?: Long.MAX_VALUE) <= GameplayConfig.Cefr.FastSolveMs
        }

        // Pullback: shaky at the primary level → don't mix anything harder in.
        val primaryAccuracy = accuracyPerLevel[primary]
        val pullback = primaryAccuracy != null &&
            primaryAccuracy < GameplayConfig.Cefr.PullbackAccuracyFloor

        val extra = if (pullback) 0
            else minOf(fastCleared, GameplayConfig.Cefr.MaxBandExtraLevels)

        // Band = primary .. primary+extra (clamped to C2), decaying weights.
        val band = (0..extra).mapNotNull { step ->
            CefrLevel.entries.getOrNull(primary.ordinal + step)
        }
        val raw = band.mapIndexed { i, level ->
            level to GameplayConfig.Cefr.BandDecay.pow(i)
        }
        val sum = raw.sumOf { it.second }.takeIf { it > 0.0 } ?: 1.0
        return LevelPlan(primary, raw.associate { it.first to it.second / sum })
    }

    private fun isCleared(
        level: CefrLevel,
        completedPerLevel: Map<CefrLevel, Int>,
        accuracyPerLevel: Map<CefrLevel, Double?>,
    ): Boolean {
        val completed = completedPerLevel[level] ?: 0
        val accuracy = accuracyPerLevel[level]
        return completed >= GameplayConfig.Cefr.PromoteCardThreshold &&
            accuracy != null &&
            accuracy >= GameplayConfig.Cefr.PromoteAccuracyThreshold
    }
}
