package io.bivr.core.ui.tokens.shaders

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext

/**
 * Subscribes to the device's tilt and exposes it as a normalised `Offset`:
 *  - `x` ∈ [-1, 1] — side-to-side tilt (negative = left, positive = right)
 *  - `y` ∈ [-1, 1] — front-back tilt
 *
 * **Works in every orientation.** Instead of Euler angles (`getOrientation`,
 * which suffers gimbal lock near vertical and flips sign when the screen faces
 * down), this projects the **gravity vector onto the screen plane**: the
 * in-plane components (gx, gy) describe which way the screen is tilted relative
 * to "down". Only the out-of-plane component changes when you flip the phone
 * face-down, so the in-plane tilt — and therefore the shimmer — stays correct
 * and continuous at any attitude.
 *
 * The in-plane vector is also remapped to the current display rotation, so a
 * "rightward" tilt reads as rightward on screen whether held portrait or
 * landscape.
 *
 * Prefers `TYPE_GRAVITY` (fused, already gravity-isolated) and falls back to a
 * low-pass-filtered `TYPE_ACCELEROMETER`. With neither sensor it returns
 * [Offset.Zero] forever (graceful no-op). Auto-registers with the composition
 * lifecycle.
 */
@Composable
fun rememberTiltState(): State<Offset> {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gravitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val sensor = gravitySensor ?: accelerometer

        fun currentRotation(): Int {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
            }
            return display?.rotation ?: Surface.ROTATION_0
        }

        val listener = object : SensorEventListener {
            // Low-pass accumulator that isolates gravity from raw accelerometer
            // readings (which also contain linear acceleration / hand jitter).
            private val gravity = FloatArray(3)
            private var hasGravity = false

            override fun onSensorChanged(event: SensorEvent) {
                val gx: Float
                val gy: Float
                if (event.sensor.type == Sensor.TYPE_GRAVITY) {
                    gx = event.values[0]
                    gy = event.values[1]
                } else {
                    val a = 0.8f
                    if (!hasGravity) {
                        gravity[0] = event.values[0]
                        gravity[1] = event.values[1]
                        gravity[2] = event.values[2]
                        hasGravity = true
                    } else {
                        gravity[0] = a * gravity[0] + (1 - a) * event.values[0]
                        gravity[1] = a * gravity[1] + (1 - a) * event.values[1]
                        gravity[2] = a * gravity[2] + (1 - a) * event.values[2]
                    }
                    gx = gravity[0]
                    gy = gravity[1]
                }

                // Remap the in-plane gravity to the CURRENT screen orientation so
                // "right" is screen-right in any rotation (portrait or landscape).
                val sx: Float
                val sy: Float
                when (currentRotation()) {
                    Surface.ROTATION_90 -> { sx = -gy; sy = gx }
                    Surface.ROTATION_180 -> { sx = -gx; sy = -gy }
                    Surface.ROTATION_270 -> { sx = gy; sy = -gx }
                    else -> { sx = gx; sy = gy } // ROTATION_0
                }

                val g = SensorManager.GRAVITY_EARTH
                tilt.value = Offset(
                    (-sx / g).coerceIn(-1f, 1f),
                    (-sy / g).coerceIn(-1f, 1f),
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (sensorManager != null && sensor != null) {
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    return tilt
}
