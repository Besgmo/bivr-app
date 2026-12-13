package io.bivr.core.ui.tokens.feedback

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Game-feel vibration patterns shared across features.
 *
 * Each pattern alternates [off, on, off, on…] durations (ms) with matching
 * amplitudes (0..255). Falls back gracefully when the device lacks amplitude
 * control or runs below API 26.
 */
object BivrHaptics {

    /**
     * Celebratory "TA — ta-ra-ta — ta — TAA!" for a correct answer / round win.
     *
     * Opens with a strong "bounced-back" punch, then a light lively roll, and
     * lands on a big final accent — longer and more textured than a single
     * buzz, for a Duolingo-style "you nailed it" feel. Amplitudes ramp so the
     * bookend hits read as the strongest.
     */
    fun success(context: Context) = vibrate(
        context,
        timings = longArrayOf(0, 100, 55, 35, 40, 35, 45, 50, 70, 60, 85, 130),
        amplitudes = intArrayOf(0, 255, 0, 150, 0, 180, 0, 205, 0, 235, 0, 255),
    )

    /**
     * Single soft micro-tick — a barely-there tap acknowledgement, e.g. when
     * peeking a spoiler. Lightest pattern here; just a hint of contact.
     */
    fun tick(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibratePredefined(context, VibrationEffect.EFFECT_TICK)
        } else {
            vibrate(
                context,
                timings = longArrayOf(0, 16),
                amplitudes = intArrayOf(0, 80),
            )
        }
    }

    /** Stern double-buzz for a wrong answer. */
    fun error(context: Context) = vibrate(
        context,
        timings = longArrayOf(0, 60, 50, 60),
        amplitudes = intArrayOf(0, 220, 0, 220),
    )

    /**
     * Two soft pulses — "ні-ні" — for tapping an inert / non-clickable chip.
     * Lighter than [error]; doesn't punish, just acknowledges the touch as
     * "nothing to do here".
     */
    fun rejection(context: Context) = vibrate(
        context,
        timings = longArrayOf(0, 35, 60, 35),
        amplitudes = intArrayOf(0, 130, 0, 130),
    )

    /**
     * "Тут-ту-ту" notification for achievements.
     * Medium strength triple-pulse. Fallback for older phones is handled
     * automatically by the helper using just the timings.
     */
    fun notification(context: Context) = vibrate(
        context,
        timings = longArrayOf(0, 35, 65, 35, 65, 45),
        amplitudes = intArrayOf(0, 160, 0, 160, 0, 180),
    )

    /** Medium click for onboarding selections. */
    fun onboardingClick(context: Context) = vibrate(
        context,
        timings = longArrayOf(0, 20),
        amplitudes = intArrayOf(0, 150),
    )

    /** Slightly longer vibration for transitioning to the next onboarding step. */
    fun onboardingTransition(context: Context) = vibrate(
        context,
        timings = longArrayOf(0, 40, 20, 20),
        amplitudes = intArrayOf(0, 200, 0, 100),
    )

    /**
     * The splash → language "blob morph" cue — one continuous waveform that
     * mirrors the two-phase gradient: a soft, gently swelling rumble for ~1050 ms
     * while the gradient stretches up, then a sharp "knock" (≈120 ms @ full
     * amplitude) at ~1110 ms as the tail collapses to the top, and a quick
     * fade-out. Total ≈1290 ms — keep the morph animation duration aligned so the
     * knock lands on the collapse.
     */
    fun onboardingMorph(context: Context) = vibrate(
        context,
        timings = longArrayOf(0, 220, 220, 220, 220, 170, 120, 120),
        amplitudes = intArrayOf(0, 35, 45, 60, 75, 110, 255, 85),
    )

    /**
     * Rhythmic cue for a step cross-fade (e.g. language → topic): five evenly
     * spaced ticks of rising strength over ~330 ms, so the buzz "counts" the old
     * elements out and the new ones in. Kept a touch shorter than the cross-fade
     * so it lands as the new screen settles.
     */
    fun onboardingStepChange(context: Context) = vibrate(
        context,
        timings = longArrayOf(0, 20, 55, 20, 55, 20, 55, 20, 60, 28),
        amplitudes = intArrayOf(0, 90, 0, 105, 0, 120, 0, 140, 0, 170),
    )

    /**
     * Barely-there micro-tick fired as each language card slides into place —
     * lighter than [onboardingClick], a featherweight "tap" per card so a quick
     * stagger reads as a soft little roll rather than a machine-gun buzz.
     */
    fun onboardingCardTick(context: Context) = vibrate(
        context,
        timings = longArrayOf(0, 12),
        amplitudes = intArrayOf(0, 70),
    )

    /**
     * Haptic feedback for the flying language card:
     * A light vibration that increases as the card flies up,
     * decreases as it hangs, and a strong vibration when it falls out of the screen.
     * Total duration: exactly 700ms.
     */
    fun onboardingFlight(context: Context) = vibrate(
        context,
        timings = longArrayOf(
            0, 40, 20, 50, 20, 60, 20, 45, // fly up (increasing)
            30, 40, 20, 60, 15, 40,        // hang (decreasing)
            160, 80                        // drop and strong impact
        ),
        amplitudes = intArrayOf(
            0, 40, 0, 80, 0, 120, 0, 160,
            0, 120, 0, 80, 0, 40,
            0, 255
        )
    )

    /**
     * Onboarding finish: the card + ruler dropping off-screen. A couple of light
     * accelerating taps as they fall, then a firm full-amplitude "land" thud.
     */
    fun onboardingDrop(context: Context) = vibrate(
        context,
        timings = longArrayOf(0, 30, 40, 30, 30, 110),
        amplitudes = intArrayOf(0, 70, 0, 120, 0, 255),
    )

    /**
     * Onboarding finish: the gradient receding downward (green → warm). A soft
     * rumble of *descending* strength, mirroring the glow sinking away — the
     * gentle counterpart to [onboardingMorph]'s rising-then-knock cue used as it
     * flows back up. ~740 ms, aligned to the down-morph duration.
     */
    fun onboardingMorphDown(context: Context) = vibrate(
        context,
        timings = longArrayOf(0, 180, 140, 160, 140, 120),
        amplitudes = intArrayOf(0, 95, 0, 60, 0, 30),
    )

    /**
     * Page-swipe START cue. Uses hardware-prebaked [VibrationEffect.EFFECT_TICK] on
     * API 29+ for zero-latency LRA response without HAL waveform startup delay.
     */
    fun swipeStart(context: Context) {
        if (!hasRichHaptics(context)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibratePredefined(context, VibrationEffect.EFFECT_TICK)
        } else {
            vibrate(context, timings = longArrayOf(0, 10), amplitudes = intArrayOf(0, 55))
        }
    }

    /**
     * Page-swipe SETTLE / panel navigation cue. Uses hardware-prebaked
     * [VibrationEffect.EFFECT_CLICK] on API 29+ so menu taps and panel snaps
     * trigger instantaneously (<2ms LRA response).
     */
    fun swipeSettle(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibratePredefined(context, VibrationEffect.EFFECT_CLICK)
        } else if (hasRichHaptics(context)) {
            vibrate(context, timings = longArrayOf(0, 14), amplitudes = intArrayOf(0, 120))
        } else {
            vibrate(context, timings = longArrayOf(0, 28), amplitudes = intArrayOf(0, 255))
        }
    }

    @Volatile
    private var cachedVibrator: Vibrator? = null

    @Volatile
    private var cachedHasVibrator: Boolean? = null

    @Volatile
    private var cachedHasAmplitude: Boolean? = null

    /** Rich = has amplitude control (typically higher-end LRA actuators). */
    private fun hasRichHaptics(context: Context): Boolean {
        val vibrator = obtainVibrator(context) ?: return false
        val hasVib = cachedHasVibrator ?: vibrator.hasVibrator().also { cachedHasVibrator = it }
        if (!hasVib || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return cachedHasAmplitude ?: vibrator.hasAmplitudeControl().also { cachedHasAmplitude = it }
    }

    private fun vibratePredefined(context: Context, effectId: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val vibrator = obtainVibrator(context) ?: return
        val hasVib = cachedHasVibrator ?: vibrator.hasVibrator().also { cachedHasVibrator = it }
        if (!hasVib) return
        vibrator.vibrate(VibrationEffect.createPredefined(effectId))
    }

    private fun vibrate(context: Context, timings: LongArray, amplitudes: IntArray) {
        val vibrator = obtainVibrator(context) ?: return
        val hasVib = cachedHasVibrator ?: vibrator.hasVibrator().also { cachedHasVibrator = it }
        if (!hasVib) return

        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasRichHaptics(context) ->
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
            else -> @Suppress("DEPRECATION") vibrator.vibrate(timings, -1)
        }
    }

    private fun obtainVibrator(context: Context): Vibrator? {
        cachedVibrator?.let { return it }
        val appCtx = context.applicationContext ?: context
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (appCtx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                ?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appCtx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        cachedVibrator = resolved
        return resolved
    }
}
