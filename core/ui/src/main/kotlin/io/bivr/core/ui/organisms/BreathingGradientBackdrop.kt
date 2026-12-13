package io.bivr.core.ui.organisms

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import io.bivr.core.ui.tokens.BivrPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private val Positions = floatArrayOf(0.48f, 0.61f, 0.74f, 0.87f, 1.00f)
private const val MorphPeak = 0.70f
private const val GradientWiden = 1.6f

/**
 * Shared monotonic frame-clock [State]. Reading [State.value] **only inside
 * `Canvas` DrawScope** skips Composable recomposition completely (0 recompositions/sec
 * at 120Hz) while keeping Home and Onboarding backdrops phase-locked.
 */
@Composable
fun rememberBreathClockState(running: Boolean = true): State<Long> =
    produceState(System.nanoTime() / 1_000_000L, running) {
        if (running) {
            while (true) {
                withFrameMillis { value = it }
            }
        }
    }

/**
 * Organism: zero-recomposition, pre-allocated draw-phase breathing radial backdrop
 * for the Home header.
 */
@Composable
fun HomeBreathingBackdrop(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val clockState = rememberBreathClockState(running = animated)
    val stopsBuffer = remember { Array(Positions.size) { i -> Positions[i] to BivrPalette.GreenBreathPaletteA[i] } }
    val fadeStops = remember {
        arrayOf(
            0.00f to Color(0x00FFFFFF),
            0.81f to Color(0x00FFFFFF),
            1.00f to BivrPalette.Surface,
        )
    }

    Canvas(modifier) {
        val clock = clockState.value
        val tau = 2f * PI.toFloat()
        val shapePhase = (clock % 7000L) / 7000f
        val colorPhase = (clock % 11000L) / 11000f
        val shapePhase2 = (clock % 8500L) / 8500f

        val breath1 = if (animated) (1f - cos(shapePhase * tau)) / 2f else 0.5f
        val breath2 = if (animated) (1f - cos((shapePhase2 + 0.5f) * tau)) / 2f else 0.5f
        val sway1 = if (animated) sin(shapePhase * tau) else 0f
        val sway2 = if (animated) sin((shapePhase2 + 0.3f) * tau) else 0f
        val colorT = if (animated) (1f - cos(colorPhase * tau)) / 2f else 0f

        for (i in Positions.indices) {
            stopsBuffer[i] = Positions[i] to lerp(
                BivrPalette.GreenBreathPaletteA[i],
                BivrPalette.GreenBreathPaletteB[i],
                colorT,
            )
        }

        val w = size.width
        val h = size.height
        val centerYFactor1 = lp(1.10f, 0.90f, breath1)
        val centerYFactor2 = lp(1.20f, 1.05f, breath2)
        val radiusFactor1 = lp(0.95f, 1.35f, breath1)
        val radiusFactor2 = lp(0.85f, 1.25f, breath2)
        val greenAlpha = lp(0.55f, 0.82f, breath1) * 0.7f

        drawRect(
            brush = Brush.radialGradient(
                *stopsBuffer,
                center = Offset(w / 2f + sway1 * w * 0.15f, h * centerYFactor1),
                radius = h * radiusFactor1,
            ),
            alpha = greenAlpha,
        )
        drawRect(
            brush = Brush.radialGradient(
                *stopsBuffer,
                center = Offset(w / 2f - sway2 * w * 0.15f, h * centerYFactor2),
                radius = h * radiusFactor2,
            ),
            alpha = greenAlpha,
        )
        drawRect(
            brush = Brush.radialGradient(
                *fadeStops,
                center = Offset(w / 2f, 0f),
                radius = h,
            ),
        )
    }
}

/**
 * Organism: zero-recomposition, pre-allocated draw-phase morphing backdrop for
 * Onboarding steps — cross-fades seamlessly onto [HomeBreathingBackdrop] at `homeMatch = 1`.
 */
@Composable
fun MorphingBreathingBackdrop(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    warmth: () -> Float = { 0f },
    homeMatch: () -> Float = { 0f },
) {
    val clockState = rememberBreathClockState(running = true)
    val n = Positions.size
    val stops1 = remember { Array(n) { i -> Positions[i] to BivrPalette.GreenBreathPaletteA[i] } }
    val stops2 = remember { Array(n) { i -> Positions[i] to BivrPalette.GreenBreathPaletteA[i] } }

    Canvas(modifier.fillMaxSize()) {
        val clock = clockState.value
        val p = progress().coerceIn(0f, 1f)
        val wVal = warmth().coerceIn(0f, 1f)
        val hm = homeMatch().coerceIn(0f, 1f)

        val tau = 2f * PI.toFloat()
        val shapePhase = (clock % 7000L) / 7000f
        val shapePhase2 = (clock % 8500L) / 8500f
        val colorPhase = (clock % 8000L) / 8000f
        val homeColorPhase = (clock % 11000L) / 11000f

        val breath1 = (1f - cos(shapePhase * tau)) / 2f
        val breath2 = (1f - cos((shapePhase2 + 0.5f) * tau)) / 2f
        val sway1 = sin(shapePhase * tau)
        val sway2 = sin((shapePhase2 + 0.3f) * tau)
        val homeColorT = (1f - cos(homeColorPhase * tau)) / 2f
        val t1 = tri(colorPhase + p)
        val t2 = tri(colorPhase + p + 0.5f)

        for (i in 0 until n) {
            val sw = staggeredWarmth(wVal, i, n)
            val pA = lerp(BivrPalette.GreenBreathPaletteA[i], BivrPalette.WarmBreathPaletteA[i], sw)
            val pB = lerp(BivrPalette.GreenBreathPaletteB[i], BivrPalette.WarmBreathPaletteB[i], sw)
            val hStop = lerp(pA, pB, homeColorT)
            stops1[i] = Positions[i] to lerp(lerp(pA, pB, t1), hStop, hm)
            stops2[i] = Positions[i] to lerp(lerp(pA, pB, t2), hStop, hm)
        }

        val w = size.width
        val h = size.height
        val cy: Float; val r: Float; val fcy: Float; val fr: Float; val fi: Float
        if (p <= MorphPeak) {
            val e = (p / MorphPeak).coerceIn(0f, 1f)
            cy = lp(1.00f, 0.55f, e); r = lp(0.50f, 0.85f, e)
            fcy = lp(0.98f, 0.18f, e); fr = lp(0.55f, 1.05f, e); fi = lp(0.42f, 0.70f, e)
        } else {
            val e = ((p - MorphPeak) / (1f - MorphPeak)).coerceIn(0f, 1f)
            cy = lp(0.55f, 0.50f, e); r = lp(0.85f, 0.575f, e)
            fcy = lp(0.18f, 0.00f, e); fr = lp(1.05f, 0.50f, e); fi = lp(0.70f, 0.81f, e)
        }

        val greenAlpha = lp(0.55f, 0.82f, breath1) * 0.7f
        val driftY1 = lp(0.05f, -0.05f, breath1) * h
        val driftY2 = lp(0.05f, -0.05f, breath2) * h
        val swell1 = lp(0.85f, 1.17f, breath1)
        val swell2 = lp(0.85f, 1.17f, breath2)

        val homeH = h * 0.48f
        val l1cx = lp(w * 0.5f + sway1 * w * 0.13f, w * 0.5f + sway1 * w * 0.15f, hm)
        val l1cy = lp(h * cy + driftY1, homeH * lp(1.10f, 0.90f, breath1), hm)
        val l1r = lp(h * r * swell1, homeH * lp(0.95f, 1.35f, breath1), hm)
        val l2cx = lp(w * 0.5f - sway2 * w * 0.13f, w * 0.5f - sway2 * w * 0.15f, hm)
        val l2cy = lp(h * (cy + 0.06f) + driftY2, homeH * lp(1.20f, 1.05f, breath2), hm)
        val l2r = lp(h * r * 0.9f * swell2, homeH * lp(0.85f, 1.25f, breath2), hm)

        val fadeCy = lp(h * fcy, 0f, hm)
        val fadeR = lp(h * fr, homeH, hm)
        val fadeInner = lp(fi, 0.81f, hm)
        val widenNow = lp(GradientWiden, 1f, hm)

        drawRect(BivrPalette.Surface)
        scale(scaleX = widenNow, scaleY = 1f, pivot = Offset(w * 0.5f, 0f)) {
            drawRect(
                brush = Brush.radialGradient(*stops1, center = Offset(l1cx, l1cy), radius = l1r),
                alpha = greenAlpha,
            )
            drawRect(
                brush = Brush.radialGradient(*stops2, center = Offset(l2cx, l2cy), radius = l2r),
                alpha = greenAlpha,
            )
            drawRect(
                brush = Brush.radialGradient(
                    0.00f to Color(0x00F6F6F6),
                    fadeInner to Color(0x00F6F6F6),
                    1.00f to BivrPalette.Surface,
                    center = Offset(w * 0.5f, fadeCy),
                    radius = fadeR,
                ),
            )
        }
    }
}

private fun lp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun tri(x: Float): Float {
    val f = x - floor(x)
    return if (f < 0.5f) 2f * f else 2f - 2f * f
}

private fun staggeredWarmth(w: Float, i: Int, n: Int): Float {
    val start = if (n > 1) (i.toFloat() / (n - 1)) * 0.5f else 0f
    val t = ((w - start) / 0.5f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
