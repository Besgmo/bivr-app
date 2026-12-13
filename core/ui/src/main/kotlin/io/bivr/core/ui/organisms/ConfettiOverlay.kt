package io.bivr.core.ui.organisms

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full-screen celebratory confetti burst.
 *
 * Increment [trigger] to fire a fresh burst; pass 0 to stay idle. Particles
 * rain from the top edge with per-particle drift, sway, spin and a fade-out
 * tail; the whole effect self-stops after ~[DurationSec] seconds. The canvas
 * never consumes touch input, so it's safe to layer over interactive UI.
 */
@Composable
fun ConfettiOverlay(
    trigger: Int,
    modifier: Modifier = Modifier,
) {
    // -1 = idle (nothing drawn). Otherwise = seconds since the burst started.
    var elapsed by remember { mutableFloatStateOf(-1f) }
    val particles = remember(trigger) {
        if (trigger > 0) generateParticles(Random(trigger)) else emptyList()
    }

    LaunchedEffect(trigger) {
        if (trigger <= 0) return@LaunchedEffect
        val startNanos = withFrameNanos { it }
        var t = 0f
        while (t < DurationSec) {
            t = (withFrameNanos { it } - startNanos) / 1_000_000_000f
            elapsed = t
        }
        elapsed = -1f
    }

    if (elapsed < 0f || particles.isEmpty()) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val gravityPx = Gravity.dp.toPx()
        particles.forEach { p ->
            val lt = elapsed - p.delay
            if (lt < 0f) return@forEach

            val x = p.xFraction * size.width +
                p.driftDp.dp.toPx() * lt +
                sin(lt * p.swayFreq + p.swayPhase) * p.swayAmpDp.dp.toPx()
            val y = p.startYDp.dp.toPx() +
                p.fallSpeedDp.dp.toPx() * lt +
                0.5f * gravityPx * lt * lt

            if (y > size.height + 40f) return@forEach

            // Hold full opacity, then fade over the last FadeTailSec.
            val alpha = ((DurationSec - elapsed) / FadeTailSec).coerceIn(0f, 1f)
            val w = p.widthDp.dp.toPx()
            val h = p.heightDp.dp.toPx()

            rotate(degrees = p.rotation0 + p.rotationSpeed * lt, pivot = Offset(x, y)) {
                drawRoundRect(
                    color = p.color.copy(alpha = alpha),
                    topLeft = Offset(x - w / 2f, y - h / 2f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(w * 0.35f),
                )
            }
        }
    }
}

private data class Particle(
    val xFraction: Float,
    val startYDp: Float,
    val fallSpeedDp: Float,
    val driftDp: Float,
    val swayFreq: Float,
    val swayPhase: Float,
    val swayAmpDp: Float,
    val rotation0: Float,
    val rotationSpeed: Float,
    val widthDp: Float,
    val heightDp: Float,
    val color: Color,
    val delay: Float,
)

private fun generateParticles(rng: Random): List<Particle> = List(ParticleCount) {
    Particle(
        xFraction = rng.nextFloat(),
        startYDp = -40f - rng.nextFloat() * 80f,
        fallSpeedDp = 120f + rng.nextFloat() * 220f,
        driftDp = (rng.nextFloat() - 0.5f) * 90f,
        swayFreq = 2f + rng.nextFloat() * 4f,
        swayPhase = rng.nextFloat() * 6.28f,
        swayAmpDp = 4f + rng.nextFloat() * 14f,
        rotation0 = rng.nextFloat() * 360f,
        rotationSpeed = (rng.nextFloat() - 0.5f) * 720f,
        widthDp = 6f + rng.nextFloat() * 6f,
        heightDp = 10f + rng.nextFloat() * 8f,
        color = Palette[rng.nextInt(Palette.size)],
        delay = rng.nextFloat() * 0.35f,
    )
}

private const val ParticleCount = 90
private const val DurationSec = 2.4f
private const val FadeTailSec = 0.6f

/** Downward acceleration, dp/s². */
private const val Gravity = 480f

private val Palette = listOf(
    Color(0xFF01F55F), // success green
    Color(0xFFEDE0FA), // accent lavender
    Color(0xFF6F49B8), // deep purple
    Color(0xFFFFC83D), // warm yellow
    Color(0xFFFF7AB6), // pink
    Color(0xFF55C1FF), // sky blue
)
