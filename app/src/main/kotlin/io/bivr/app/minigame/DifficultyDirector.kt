package io.bivr.app.minigame

import io.bivr.core.model.GameplayConfig
import kotlin.math.max

/**
 * Decides the per-card [Difficulty] — an automatic mix instead of a single global
 * toggle.
 *
 *  - **Endless review** ([forReview]): plain for the first few cards, then every
 *    so often a harder card; the longer you play, the more often AND the harder
 *    (timer → faster timer → hide-all → both).
 *  - **Daily session** ([dailyHardenedCount] + [dailyDifficulty]): from a given
 *    play-day, a proportion of the pack's new cards are hardened; the intensity
 *    grows with the day.
 *
 * The global force flags ([GameplayConfig.Difficulty.ForceHardMode] /
 * [GameplayConfig.Difficulty.ForceTimerSeconds]) are handled by the caller and
 * override everything here.
 */
object DifficultyDirector {

    /** Intensity for an endless-review loop's hardened cards, escalating with
     *  the loop [round] (0-based) — the longer you keep going, the harder. */
    fun reviewIntensity(round: Int): Difficulty {
        val cfg = GameplayConfig.Difficulty.Review
        return when (round) {
            0 -> Difficulty(timerSeconds = cfg.TimerSeconds)
            1 -> Difficulty(timerSeconds = (cfg.TimerSeconds + cfg.FastTimerSeconds) / 2)
            else -> Difficulty(hideAllKeywords = true, timerSeconds = cfg.FastTimerSeconds)
        }
    }

    /** Is [sessionNumber] (1-based) a hard session? Every Nth one is. */
    fun isHardSession(sessionNumber: Int): Boolean =
        sessionNumber > 0 &&
            sessionNumber % GameplayConfig.Difficulty.Daily.HardEverySessions == 0

    /** How many of [newCardCount] new cards to harden this session. */
    fun dailyHardenedCount(sessionNumber: Int, newCardCount: Int): Int {
        if (!isHardSession(sessionNumber) || newCardCount == 0) return 0
        return max(1, newCardCount / GameplayConfig.Difficulty.Daily.CardsPerHardened)
    }

    /** Difficulty for hardened cards of [sessionNumber] — grows each hard
     *  session (tier = sessionNumber / N): timer → faster timer → +hide-all. */
    fun dailyDifficulty(sessionNumber: Int): Difficulty {
        val cfg = GameplayConfig.Difficulty.Daily
        val tier = sessionNumber / cfg.HardEverySessions
        return when {
            tier <= 1 -> Difficulty(timerSeconds = cfg.TimerSeconds)
            tier == 2 -> Difficulty(timerSeconds = (cfg.TimerSeconds + cfg.FastTimerSeconds) / 2)
            else -> Difficulty(hideAllKeywords = true, timerSeconds = cfg.FastTimerSeconds)
        }
    }

    /** The global force override, or null when no force flag is set. */
    fun forcedOrNull(): Difficulty? {
        val forced = Difficulty(
            hideAllKeywords = GameplayConfig.Difficulty.ForceHardMode,
            timerSeconds = GameplayConfig.Difficulty.ForceTimerSeconds,
        )
        return if (forced.isPlain) null else forced
    }
}
