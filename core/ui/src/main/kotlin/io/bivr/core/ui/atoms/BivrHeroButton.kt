package io.bivr.core.ui.atoms

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import io.bivr.core.ui.tokens.BivrPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Primary CTA engine — a pill that reacts to touch with four dimensions:
 *
 *  1. **Tap anchor** — scales up by [PressScale] with [TransformOrigin] locked
 *     to the touch coordinate (grows from under the finger).
 *  2. **Hold → bounce** — the release spring's damping/stiffness slide with how
 *     long the press was held, up to [MaxHoldForBounceMs].
 *  3. **Haptics** — `VIRTUAL_KEY` micro-tick on quick taps, `LONG_PRESS` on
 *     held releases.
 *  4. **Click timing** — [onClick] fires not on release but on the frame the
 *     release-bounce lands back at ≈1.0, so navigation lands in sync.
 *
 * This is the slot-based core: pass any [content] (icon + label, etc.) and
 * optionally a [shape], fill [color] and [border]. A text convenience overload
 * is provided below.
 */
@Composable
fun BivrHeroButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(9999.dp),
    color: Color = BivrPalette.Ink,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 64.dp, vertical = 16.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val scaleAnim = remember { Animatable(1f) }
    val tapAnchorState = remember { mutableStateOf(TransformOrigin.Center) }
    val activeJob = remember { mutableStateOf<Job?>(null) }

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .graphicsLayer {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
                transformOrigin = tapAnchorState.value
            }
            .clip(shape)
            .background(color = color, shape = shape)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = { offset ->
                        activeJob.value?.cancel()

                        tapAnchorState.value = TransformOrigin(
                            offset.x / size.width.toFloat(),
                            offset.y / size.height.toFloat(),
                        )

                        activeJob.value = scope.launch {
                            scaleAnim.animateTo(
                                targetValue = PressScale,
                                animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                            )
                        }

                        val pressStart = System.currentTimeMillis()
                        val released = tryAwaitRelease()

                        val duration = (System.currentTimeMillis() - pressStart).coerceAtLeast(0L)
                        val bounceFactor = (duration.coerceAtMost(MaxHoldForBounceMs).toFloat() /
                            MaxHoldForBounceMs.toFloat()).coerceIn(0f, 1f)
                        val releaseDamping = lerp(BaseDamping, MaxBounceDamping, bounceFactor)
                        val releaseStiffness = lerp(BaseStiffness, MaxBounceStiffness, bounceFactor)
                        val releaseSpring = spring<Float>(
                            dampingRatio = releaseDamping,
                            stiffness = releaseStiffness,
                        )

                        if (released) {
                            view.performHapticFeedback(
                                if (duration < QuickTapThresholdMs) HapticFeedbackConstants.VIRTUAL_KEY
                                else HapticFeedbackConstants.LONG_PRESS,
                            )
                            activeJob.value = scope.launch {
                                var clicked = false
                                scaleAnim.animateTo(targetValue = 1f, animationSpec = releaseSpring) {
                                    if (!clicked && value <= ClickFireScaleThreshold) {
                                        clicked = true
                                        onClick()
                                    }
                                }
                            }
                        } else {
                            activeJob.value = scope.launch {
                                scaleAnim.animateTo(targetValue = 1f, animationSpec = releaseSpring)
                            }
                        }
                    },
                )
            }
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/** Text convenience: solid Ink pill, 220×56dp, white 16sp SemiBold label. */
@Composable
fun BivrHeroButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = BivrPalette.Ink,
    textColor: Color = BivrPalette.OnInk,
    contentPadding: PaddingValues = PaddingValues(horizontal = 64.dp, vertical = 16.dp),
) {
    BivrHeroButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minWidth = 220.dp, minHeight = 56.dp),
        enabled = enabled,
        color = color,
        contentPadding = contentPadding,
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private const val PressScale: Float = 1.06f

/** Scale crossing at which [onClick] fires during the release-bounce. */
private const val ClickFireScaleThreshold: Float = 1.001f

/** Below this hold time the release uses light haptics. */
private const val QuickTapThresholdMs: Long = 200L

/** Holds longer than this don't grow the bounce any further. */
private const val MaxHoldForBounceMs: Long = 800L

private const val BaseDamping: Float = 0.5f
private const val BaseStiffness: Float = 400f
private const val MaxBounceDamping: Float = 0.38f
private const val MaxBounceStiffness: Float = 280f
