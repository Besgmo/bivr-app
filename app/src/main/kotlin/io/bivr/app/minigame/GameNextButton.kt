package io.bivr.app.minigame

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.bivr.core.ui.tokens.BivrPalette

/** Visual + behavioural state of [GameNextButton]. */
enum class NextButtonState {
    /** Step not yet solved — inert grey arrow. */
    Disabled,

    /** Step just solved — active arrow ringed by a depleting countdown that
     *  auto-advances when it empties (unless cancelled). */
    Countdown,

    /** Active arrow; tap to advance. (Intro, or after a cancelled countdown.) */
    Active,
}

/**
 * Circular "next step" arrow for the mini-game, extracted so its three states
 * live in one place.
 *
 * In [NextButtonState.Countdown] a ring sweeps backwards around the arrow like
 * a clock; when it reaches zero [onAutoAdvance] fires and the game moves on by
 * itself. Cancelling the countdown is the caller's job — flip [state] to
 * [NextButtonState.Active] (e.g. on a screen tap) and the ring vanishes,
 * leaving a normal tappable arrow wired to [onClick].
 */
@Composable
fun GameNextButton(
    state: NextButtonState,
    onClick: () -> Unit,
    onAutoAdvance: () -> Unit,
    modifier: Modifier = Modifier,
    countdownMillis: Int = CountdownMillis,
) {
    // 1f = full ring, 0f = empty. Animates only while counting down; any other
    // state snaps it back to full so a re-entered countdown starts clean.
    val progress = remember { Animatable(1f) }
    LaunchedEffect(state) {
        if (state == NextButtonState.Countdown) {
            progress.snapTo(1f)
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = countdownMillis, easing = LinearEasing),
            )
            // Reached here only if the animation wasn't cancelled by a state
            // change (tap-to-cancel relaunches this effect first).
            onAutoAdvance()
        } else {
            progress.snapTo(1f)
        }
    }

    val enabled = state != NextButtonState.Disabled

    Box(
        modifier = modifier
            .size(ButtonSize)
            .clip(CircleShape)
            .background(if (enabled) BivrPalette.Ink else BivrPalette.Muted)
            .then(if (enabled) Modifier.clickable { onClick() } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = if (enabled) Color.White else BivrPalette.Ink.copy(alpha = 0.3f),
            modifier = Modifier.size(IconSize),
        )

        if (state == NextButtonState.Countdown) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val stroke = RingStroke.toPx()
                val inset = stroke
                // Negative sweep → the ring winds down counter-clockwise
                // ("backwards like a clock") from a full circle to nothing.
                drawArc(
                    color = BivrPalette.CelebrationGreen,
                    startAngle = -90f,
                    sweepAngle = -360f * progress.value,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
    }
}

private val ButtonSize = 56.dp
private val IconSize = 20.dp
private val RingStroke = 3.dp

/** How long the auto-advance countdown runs before moving on. */
private const val CountdownMillis = 6500
