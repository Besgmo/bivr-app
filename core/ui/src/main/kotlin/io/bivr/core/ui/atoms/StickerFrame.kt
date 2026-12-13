package io.bivr.core.ui.atoms

import io.bivr.core.ui.tokens.shaders.buildHolographicRenderEffect
import io.bivr.core.ui.tokens.shaders.createHolographicShader
import io.bivr.core.ui.tokens.shaders.rememberTiltState

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun StickerFrame(
    modifier: Modifier = Modifier,
    appearanceKey: Any = Unit,
    onTap: (() -> Unit)? = null,
    /** The foil shine that follows the phone's tilt. */
    shimmer: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val hoverLiftPx = with(density) { HoverLift.toPx() }
    val scope = rememberCoroutineScope()

    val holographicShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) createHolographicShader() else null
    }

    // ── Appearance (scale-up from centre + twist + bounce) ────────────────
    // Starts fully shown so the FIRST sticker (e.g. when the game launches) is
    // simply present — no pop-in. Every later [appearanceKey] change (next
    // card) replays the scale-up + twist.
    val scaleAnim = remember { Animatable(1f) }
    val rotationZAnim = remember { Animatable(0f) }
    val firstAppearance = remember { mutableStateOf(true) }

    LaunchedEffect(appearanceKey) {
        if (firstAppearance.value) {
            firstAppearance.value = false
            scaleAnim.snapTo(1f)
            rotationZAnim.snapTo(0f)
            return@LaunchedEffect
        }

        scaleAnim.snapTo(AppearanceStartScale)
        rotationZAnim.snapTo(AppearanceTwistDeg)

        launch {
            rotationZAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.5f, stiffness = 200f),
            )
        }
        scaleAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = 280f),
        )
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // ── Press hover (0 = resting, 1 = fully popped) ─────────────────────────
    val hover = remember { Animatable(0f) }

    // ── Device-tilt shimmer + parallax ─────────────────────────────────────
    val tiltState = rememberTiltState()
    val rawTilt by tiltState
    val shimmerX by animateFloatAsState(
        targetValue = rawTilt.x,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "shimmer-x",
    )
    val shimmerY by animateFloatAsState(
        targetValue = rawTilt.y,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "shimmer-y",
    )

    var shimmerStrength by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var prev = tiltState.value
        var energy = 0f
        var displayed = 0f
        while (isActive) {
            withFrameMillis { }
            val cur = tiltState.value
            val speed = hypot((cur.x - prev.x).toDouble(), (cur.y - prev.y).toDouble()).toFloat()
            prev = cur

            val movement = ((speed - MotionDeadZone) / MotionRange).coerceIn(0f, 1f)
            energy = maxOf(movement, energy * MotionDecayPerFrame)
            displayed += (energy - displayed) * MotionSmoothing
            shimmerStrength = displayed
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                val popScale = 1f + hover.value * HoverScaleBoost
                scaleX = scaleAnim.value * popScale
                scaleY = scaleAnim.value * popScale
                rotationZ = rotationZAnim.value
                translationY = -hover.value * hoverLiftPx

                rotationY = shimmerX * MaxParallaxTiltDeg
                rotationX = -shimmerY * MaxParallaxTiltDeg
                cameraDistance = ParallaxCameraDistance * this.density

                val shaderActive = shimmer && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    holographicShader != null && shimmerStrength > 0.01f
                if (shaderActive) {
                    renderEffect = buildHolographicRenderEffect(
                        shader = holographicShader,
                        tiltX = shimmerX,
                        tiltY = shimmerY,
                        width = size.width,
                        height = size.height,
                        strength = shimmerStrength * ShimmerIntensity,
                    )
                    compositingStrategy = CompositingStrategy.Offscreen
                } else {
                    renderEffect = null
                    compositingStrategy = CompositingStrategy.Auto
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        val pressTime = System.currentTimeMillis()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        val pressJob = scope.launch {
                            hover.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                            )
                        }
                        val released = tryAwaitRelease()
                        pressJob.cancel()

                        val held = System.currentTimeMillis() - pressTime
                        if (released && held >= HoldThresholdMs) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }

                        scope.launch {
                            hover.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.45f, stiffness = 320f),
                            )
                        }
                        if (released) onTap?.invoke()
                    },
                )
            },
    ) {
        Box(modifier = Modifier.fillMaxSize(), content = content)
    }
}

private const val AppearanceStartScale = 0.15f
private const val AppearanceTwistDeg = -14f
private const val HoverScaleBoost = 0.05f
private val HoverLift = 10.dp
private const val HoldThresholdMs = 400L
private const val MotionDeadZone = 0.004f
private const val MotionRange = 0.045f
private const val MotionDecayPerFrame = 0.92f
private const val MotionSmoothing = 0.18f
private const val MaxParallaxTiltDeg = 6f
private const val ParallaxCameraDistance = 14f
private const val ShimmerIntensity = 0.70f
