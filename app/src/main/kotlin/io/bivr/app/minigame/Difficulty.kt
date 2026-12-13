package io.bivr.app.minigame

import io.bivr.core.model.GameplayConfig

/**
 * Per-card difficulty modifier. Replaces the old global flags: each shown card
 * now carries its own [Difficulty], decided by [DifficultyDirector] (or forced
 * globally via [io.bivr.core.model.GameplayConfig.Difficulty] for testing).
 *
 * @property hideAllKeywords skip Крок 1 (intro) and go straight to guessing —
 *   the "hard" mode. Hiding itself is no longer exclusive to this flag: every
 *   guess step hides all unsolved keywords + fogs filler words (see
 *   [io.bivr.core.model.GameplayConfig.Difficulty.HiddenSentenceFraction]).
 * @property timerSeconds per-guess countdown; 0 = no timer.
 */
data class Difficulty(
    val hideAllKeywords: Boolean = false,
    val timerSeconds: Int = 0,
) {
    /** True when this card plays normally (no modifiers). */
    val isPlain: Boolean get() = !hideAllKeywords && timerSeconds <= 0

    companion object {
        val None = Difficulty()
    }
}
