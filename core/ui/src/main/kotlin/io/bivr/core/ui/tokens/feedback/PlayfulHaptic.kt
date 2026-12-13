package io.bivr.core.ui.tokens.feedback

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Plays a short rhythmic vibration pattern — "tun-tu-tu-tun" — so the tooltip
 * reveal feels punchy and characterful rather than a generic click.
 *
 * Pattern (ms): [delay, on, off, on, off, on, off, on]
 *   - tun (60ms, strong) → 35ms gap
 *   - tu  (25ms, light)  → 35ms gap
 *   - tu  (25ms, light)  → 35ms gap
 *   - tun (60ms, strong)
 *
 * No-op when the device has no vibrator or amplitude support is unavailable
 * — we'd rather skip than emit a flat buzz that doesn't match the intent.
 */
fun playRevealHaptic(context: Context) {
    val vibrator = obtainVibrator(context) ?: return
    if (!vibrator.hasVibrator()) return

    val timings = longArrayOf(0, 60, 35, 25, 35, 25, 35, 60)
    val amplitudes = intArrayOf(0, 220, 0, 110, 0, 110, 0, 220)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator.hasAmplitudeControl()) {
        val effect = VibrationEffect.createWaveform(timings, amplitudes, -1)
        vibrator.vibrate(effect)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        // No amplitude control — fall back to a plain rhythm, same timings.
        val effect = VibrationEffect.createWaveform(timings, -1)
        vibrator.vibrate(effect)
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(timings, -1)
    }
}

private fun obtainVibrator(context: Context): Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
} else {
    @Suppress("DEPRECATION")
    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
}
