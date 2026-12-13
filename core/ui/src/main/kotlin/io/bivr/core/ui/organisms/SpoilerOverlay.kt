package io.bivr.core.ui.organisms

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin
import kotlin.random.Random

/**
 * Telegram-style "spoiler" dust that hides whatever sits beneath it.
 *
 * A cloud of tiny grey dots drifts gently in place, twinkling, so the content
 * underneath reads as obscured. When [revealed] flips true the dots accelerate
 * upward and fade — "flying away" — and [onRevealComplete] fires once they've
 * cleared, so the caller can stop composing the overlay.
 *
 * This is a self-contained visual element: it knows nothing about *why* it's
 * shown or revealed. Place it as a sibling on top of the content you want to
 * mask (e.g. inside a [androidx.compose.foundation.layout.Box] with
 * `Modifier.matchParentSize()`), and drive [revealed] from your own state.
 *
 * @param color base grey; each dot is a randomised shade around it.
 * @param density dots per 1000 px² of *covered* area.
 * @param regions optional sub-rectangles (in overlay-local pixels) to confine
 *   the dust to — e.g. per-line text bounds, so the cloud follows the sentence
 *   shape instead of filling the whole block. `null`/empty fills the bounds.
 */
@Composable
fun SpoilerOverlay(
    revealed: Boolean,
    modifier: Modifier = Modifier,
    color: Color = SpoilerGrey,
    density: Float = DefaultDensity,
    regions: List<Rect>? = null,
    onRevealComplete: () -> Unit = {},
) {
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    val dots = remember(sizePx, density, color, regions) {
        if (sizePx.width == 0 || sizePx.height == 0) {
            emptyList()
        } else {
            generateDots(sizePx, density, color, regions, Random(sizePx.width * 31 + sizePx.height))
        }
    }

    // Continuous seconds clock driving the in-place drift + twinkle. Runs only
    // while there are dots to animate and they haven't fully flown away.
    var time by remember { mutableFloatStateOf(0f) }
    val reveal = remember { Animatable(0f) }
    val settled = revealed && reveal.value >= 1f

    LaunchedEffect(dots.isEmpty(), settled) {
        if (dots.isEmpty() || settled) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            time = (withFrameNanos { it } - start) / 1_000_000_000f
        }
    }

    LaunchedEffect(revealed) {
        if (revealed) {
            reveal.animateTo(1f, animationSpec = tween(RevealMs, easing = LinearEasing))
            onRevealComplete()
        } else {
            reveal.snapTo(0f)
        }
    }

    Canvas(modifier = modifier.onSizeChanged { sizePx = it }) {
        if (dots.isEmpty()) return@Canvas
        val r = reveal.value
        // r² → an eased, accelerating lift, so the dust drifts up smoothly
        // before clearing the top edge.
        val rise = r * r * (size.height + RiseMarginPx)
        dots.forEach { d ->
            val driftX = sin(time * d.freqX + d.phaseX) * d.driftPx
            val driftY = sin(time * d.freqY + d.phaseY) * d.driftPx
            val twinkle = TwinkleFloor +
                (1f - TwinkleFloor) * (0.5f + 0.5f * sin(time * d.twinkleFreq + d.twinklePhase))

            var x = d.x + driftX
            var y = d.y + driftY
            var alpha = d.alpha * twinkle
            if (r > 0f) {
                y -= rise * d.escapeFactor
                x += d.escapeDriftPx * r
                alpha *= (1f - r)
            }
            if (alpha <= 0.01f) return@forEach

            drawCircle(
                color = d.color,
                radius = d.radius,
                center = Offset(x, y),
                alpha = alpha.coerceIn(0f, 1f),
            )
        }
    }
}

private class SpoilerDot(
    val x: Float,
    val y: Float,
    val radius: Float,
    val color: Color,
    val driftPx: Float,
    val freqX: Float,
    val freqY: Float,
    val phaseX: Float,
    val phaseY: Float,
    val twinkleFreq: Float,
    val twinklePhase: Float,
    val alpha: Float,
    /** Per-dot lift multiplier so the cloud doesn't escape as a rigid block. */
    val escapeFactor: Float,
    /** Sideways spread while flying away. */
    val escapeDriftPx: Float,
)

private fun generateDots(
    size: IntSize,
    density: Float,
    base: Color,
    regions: List<Rect>?,
    rng: Random,
): List<SpoilerDot> {
    val rects = regions?.filter { it.width > 0f && it.height > 0f }?.takeIf { it.isNotEmpty() }
    val coveredArea = rects?.fold(0f) { acc, r -> acc + r.width * r.height }
        ?: (size.width.toFloat() * size.height.toFloat())
    val count = (coveredArea / 1000f * density).toInt().coerceIn(MinDots, MaxDots)

    // Grey ramp the per-dot shades are drawn from.
    val dark = lerp(base, Color.Black, 0.25f)
    val light = lerp(base, Color.White, 0.45f)

    return List(count) {
        val px: Float
        val py: Float
        if (rects != null) {
            val rect = pickByArea(rects, coveredArea, rng)
            px = rect.left + rng.nextFloat() * rect.width
            py = rect.top + rng.nextFloat() * rect.height
        } else {
            px = rng.nextFloat() * size.width
            py = rng.nextFloat() * size.height
        }
        SpoilerDot(
            x = px,
            y = py,
            radius = MinRadiusPx + rng.nextFloat() * (MaxRadiusPx - MinRadiusPx),
            color = lerp(dark, light, rng.nextFloat()),
            driftPx = MinDriftPx + rng.nextFloat() * (MaxDriftPx - MinDriftPx),
            freqX = 0.6f + rng.nextFloat() * 1.8f,
            freqY = 0.6f + rng.nextFloat() * 1.8f,
            phaseX = rng.nextFloat() * TwoPi,
            phaseY = rng.nextFloat() * TwoPi,
            twinkleFreq = 1.4f + rng.nextFloat() * 2.8f,
            twinklePhase = rng.nextFloat() * TwoPi,
            alpha = 0.7f + rng.nextFloat() * 0.3f,
            escapeFactor = 0.7f + rng.nextFloat() * 0.6f,
            escapeDriftPx = (rng.nextFloat() - 0.5f) * 2f * MaxEscapeDriftPx,
        )
    }
}

/** Pick a rect with probability proportional to its area. */
private fun pickByArea(rects: List<Rect>, totalArea: Float, rng: Random): Rect {
    var threshold = rng.nextFloat() * totalArea
    rects.forEach { r ->
        threshold -= r.width * r.height
        if (threshold <= 0f) return r
    }
    return rects.last()
}

private const val TwoPi = 6.2831855f

/** Base grey; per-dot shades fan out lighter/darker around it. */
private val SpoilerGrey = Color(0xFF8C8C8C)

/** Default dust density — dots per 1000 px² of covered area. */
private const val DefaultDensity = 16f
private const val MinDots = 30
private const val MaxDots = 2200

private const val MinRadiusPx = 2.0f
private const val MaxRadiusPx = 4.0f

/** In-place wander amplitude. */
private const val MinDriftPx = 1.8f
private const val MaxDriftPx = 4.6f

/** Dots never fully wink out while masking — keep at least this fraction. */
private const val TwinkleFloor = 0.5f

/** How long the dust takes to fly up and clear once revealed. */
private const val RevealMs = 720

/** Extra travel past the top edge so every dot fully exits. */
private const val RiseMarginPx = 120f
private const val MaxEscapeDriftPx = 26f
