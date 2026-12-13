package io.bivr.core.ui.molecules

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import io.bivr.core.ui.tokens.feedback.BivrSound
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography
import io.bivr.core.ui.tokens.SmoothCornerShape

/**
 * Single word chip.
 *
 * States:
 *  - **active** — accent fill, tappable.
 *  - **muted** (default) — grey fill, inert.
 *  - **empty** — the "guess me" placeholder: white fill, rounded dashed
 *    border, the word replaced by underscores (one per letter) so the chip
 *    keeps roughly the hidden word's footprint. Never tappable.
 *
 * @param dense smaller padding and type, for long sentences.
 * @param plain a muted word drawn as text without its box, so a sentence reads
 *   as a sentence and only the words that matter look like chips.
 * @param expanded keeps the chip popped while its tooltip is open.
 * @param shakeNonce increment to play a horizontal "wrong answer" shake.
 */
@Composable
fun BivrChip(
    text: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    expanded: Boolean = false,
    empty: Boolean = false,
    shakeNonce: Int = 0,
    /** Override the default accent fill — used by grammar role chips. */
    customAccent: Color? = null,
    /** Override the default empty dash outline + placeholder text colour. */
    customDashColor: Color? = null,
    dense: Boolean = false,
    plain: Boolean = false,
    tappable: Boolean = active,
    onTap: (() -> Unit)? = null,
) {
    val bare = plain && !active && !empty
    val background = when {
        bare -> Color.Transparent
        empty -> Color.White
        active -> customAccent ?: BivrPalette.Accent
        else -> BivrPalette.Muted
    }
    val tappableState = rememberUpdatedState(tappable && !empty)
    val emptyState = rememberUpdatedState(empty)
    // pointerInput(Unit) keeps a single coroutine scope alive across recomps,
    // so it captures whatever onTap was at FIRST composition. Snapshot the
    // latest value via rememberUpdatedState so the tap handler always invokes
    // the freshest lambda.
    val onTapState = rememberUpdatedState(onTap)
    val scaleAnim = remember { Animatable(1f) }
    val shakeAnim = remember { Animatable(0f) }
    val density = LocalDensity.current
    val context = LocalContext.current
    // Internal counter — bumps when the learner taps an inert chip. Drives
    // the same "ні-ні" wobble + buzz as a wrong guess, scoped here so the
    // sentence row doesn't have to wire anything up.
    var rejectionNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(expanded) {
        if (expanded) {
            scaleAnim.animateTo(
                targetValue = PressScale,
                animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing),
            )
        } else {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.5f, stiffness = 400f),
            )
        }
    }

    // Damped left-right wobble — "that's not it". Triggered externally
    // (wrong-answer guess) via [shakeNonce] OR internally when a muted chip
    // is tapped via [rejectionNonce].
    LaunchedEffect(shakeNonce) {
        if (shakeNonce > 0) wobble(shakeAnim, density)
    }
    LaunchedEffect(rejectionNonce) {
        if (rejectionNonce > 0) wobble(shakeAnim, density)
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
                translationX = shakeAnim.value
            }
            .clip(ChipShape)
            .background(background)
            .then(
                if (empty) {
                    val dashColor = customDashColor ?: EmptyDashColor
                    Modifier.drawBehind {
                        // Inset by half the stroke so the dash isn't clipped
                        // by the shape bounds.
                        val strokeWidth = DashStrokeWidth.toPx()
                        inset(strokeWidth / 2f) {
                            val outline = ChipShape.createOutline(size, layoutDirection, this)
                            drawOutline(
                                outline = outline,
                                color = dashColor,
                                style = Stroke(
                                    width = strokeWidth,
                                    cap = StrokeCap.Round,
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(DashLength.toPx(), DashGap.toPx()),
                                        0f,
                                    ),
                                ),
                            )
                        }
                    }
                } else {
                    Modifier
                },
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        if (!tappableState.value) {
                            val released = tryAwaitRelease()
                            // Wobble + buzz only on a deliberate release —
                            // not on a press that drifted off the chip — and
                            // only for plain muted chips, not for empty
                            // placeholders (those aren't an "answer surface").
                            if (released && !emptyState.value) {
                                rejectionNonce++
                                BivrHaptics.rejection(context)
                                BivrSound.error(context)
                            }
                            return@detectTapGestures
                        }
                        val released = tryAwaitRelease()
                        if (released) onTapState.value?.invoke()
                    },
                )
            }
            .padding(
                horizontal = when {
                    bare -> 2.dp
                    dense -> 11.dp
                    else -> 20.dp
                },
                vertical = if (dense) 6.dp else 11.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (empty) placeholderFor(text) else text,
            style = if (dense) BivrTypography.subtitle.copy(fontSize = 15.sp, lineHeight = 20.sp) else BivrTypography.subtitle,
            color = if (empty) (customDashColor ?: EmptyDashColor) else BivrPalette.Ink,
        )
    }
}

/** One underscore per letter, so the empty chip hints the word's length. */
private fun placeholderFor(word: String): String {
    val letters = word.count { it.isLetter() }.coerceAtLeast(3)
    return "_".repeat(letters)
}

/**
 * Damped horizontal wobble — six 50ms keyframes with decreasing amplitude,
 * total ~300ms. Synced visually with the two-beat [BivrHaptics.rejection]
 * pattern (~130ms) so the buzz lands inside the first big swing.
 */
private suspend fun wobble(shake: Animatable<Float, *>, density: androidx.compose.ui.unit.Density) {
    val px = with(density) { ShakeAmplitude.toPx() }
    listOf(-1f, 0.85f, -0.6f, 0.4f, -0.2f, 0f).forEach { factor ->
        shake.animateTo(
            targetValue = px * factor,
            animationSpec = tween(durationMillis = 50, easing = LinearEasing),
        )
    }
}

private val ChipShape = SmoothCornerShape(12.dp)
private const val PressScale = 1.12f

/** Horizontal travel of the wrong-answer shake. */
private val ShakeAmplitude = 10.dp

/** Dashed-outline styling for the empty state. */
private val EmptyDashColor = BivrPalette.ChipPurple
private val DashStrokeWidth = 2.dp
private val DashLength = 6.dp
private val DashGap = 6.dp
