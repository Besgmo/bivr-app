package io.bivr.app.common

/**
 * VM-owned celebration state shared by both mini-games.
 *
 * The green-chrome / confetti choreography used to live in the composable
 * (`LaunchedEffect` + `delay`), which broke on tab switches: the solved
 * state survives in the VM, so re-entering the tab re-fired (or froze) the
 * green backdrop. Keeping the 2.2s window in the VM makes it survive
 * navigation — the timer keeps ticking while the screen is away, and a
 * fresh composition simply renders whatever [active] currently is.
 *
 * @property nonce increments on every solve — drives one confetti burst per
 *   celebration even if two solves land inside one window.
 * @property active `true` only during the celebration window.
 */
data class Celebration(
    val nonce: Int = 0,
    val active: Boolean = false,
) {
    companion object {
        /** How long the green chrome + confetti celebration lasts. */
        const val DURATION_MS = 2200L
    }
}
