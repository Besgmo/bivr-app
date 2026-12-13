package io.bivr.core.ui.atoms

import io.bivr.core.ui.tokens.shaders.buildMedalRenderEffect
import io.bivr.core.ui.tokens.shaders.createMedalShader

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import io.bivr.core.ui.tokens.shaders.rememberTiltState
import kotlin.math.hypot
import kotlinx.coroutines.isActive

/**
 * Wraps [content] (a badge image) with the tilt-driven metallic glint from
 * [MedalShimmer]. Unlike the sticker's `StickerFrame`, the badge itself does
 * **not** rotate or parallax — only the highlight sweeps across it, so it
 * reads like light glinting off a still medal.
 *
 * A faint [restingGlint] is always present so the badge looks polished even at
 * rest; tilting the device adds motion energy on top, making it flare.
 *
 * On devices below Android 13 (no [android.graphics.RuntimeShader]) the badge
 * renders plainly with no glint (graceful no-op).
 */
@Composable
fun BadgeFrame(
    modifier: Modifier = Modifier,
    restingGlint: Float = DefaultRestingGlint,
    content: @Composable BoxScope.() -> Unit,
) {
    val medalShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) createMedalShader() else null
    }

    val tiltState = rememberTiltState()
    val rawTilt by tiltState
    // Spring (not a fixed-duration tween) so the glint's roll speed scales with
    // how far you tilt: a big tilt change covers more distance at higher
    // velocity (rolls quickly), a small one drifts gently. Critically damped so
    // the band glides into place without bouncing.
    val glintX by animateFloatAsState(
        targetValue = rawTilt.x,
        animationSpec = spring(dampingRatio = 1f, stiffness = 300f),
        label = "glint-x",
    )
    val glintY by animateFloatAsState(
        targetValue = rawTilt.y,
        animationSpec = spring(dampingRatio = 1f, stiffness = 300f),
        label = "glint-y",
    )

    // Motion energy: rises while the phone is being tilted, decays when still.
    // Resting glint keeps a baseline sheen so the medal never looks fully flat.
    var glintStrength by remember { mutableFloatStateOf(restingGlint) }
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
            glintStrength = (restingGlint + displayed).coerceAtMost(1f)
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            val shaderActive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                medalShader != null
            if (shaderActive) {
                renderEffect = buildMedalRenderEffect(
                    shader = medalShader,
                    tiltX = glintX,
                    tiltY = glintY,
                    width = size.width,
                    height = size.height,
                    strength = glintStrength,
                )
                compositingStrategy = CompositingStrategy.Offscreen
            } else {
                renderEffect = null
                compositingStrategy = CompositingStrategy.Auto
            }
        },
    ) {
        Box(modifier = Modifier.fillMaxSize(), content = content)
    }
}

private const val DefaultRestingGlint = 0.35f
private const val MotionDeadZone = 0.004f
private const val MotionRange = 0.045f
private const val MotionDecayPerFrame = 0.93f
private const val MotionSmoothing = 0.18f
