package io.bivr.core.ui.molecules

import io.bivr.core.ui.tokens.feedback.playRevealHaptic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography
import io.bivr.core.ui.tokens.SmoothCornerShape

/**
 * Tap-to-reveal balloon for a chip word.
 *
 *  - Sits [GapDp] above the chip (flips below if there's no room above).
 *  - Mounts with a springy scale-up bounce from the chip-facing edge, exits
 *    with a similar bounce-down.
 *  - Dismisses on outside tap, but only invokes [onDismiss] once the close
 *    animation has finished — so the bounce-out plays in full.
 */
@Composable
fun WordTooltipPopup(
    sentenceTranslation: String,
    wordTranslation: String,
    transcription: String?,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val positionProvider = remember(density) {
        TooltipPositionProvider(
            gapPx = with(density) { GapDp.toPx().toInt() },
        )
    }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        visible = true
        playRevealHaptic(context)
    }

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else CollapsedScale,
        animationSpec = if (visible) {
            spring(dampingRatio = 0.55f, stiffness = 380f)
        } else {
            spring(dampingRatio = 0.7f, stiffness = 520f)
        },
        finishedListener = { settled ->
            if (!visible && settled < CollapsedScale + 0.02f) onDismiss()
        },
        label = "tooltip-scale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (visible) 120 else 140),
        label = "tooltip-alpha",
    )

    Popup(
        popupPositionProvider = positionProvider,
        properties = PopupProperties(focusable = true),
        onDismissRequest = { visible = false },
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                transformOrigin = TransformOrigin(0.5f, 1f)
            },
        ) {
            WordTooltipContent(
                sentenceTranslation = sentenceTranslation,
                wordTranslation = wordTranslation,
                transcription = transcription,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordTooltipContent(
    sentenceTranslation: String,
    wordTranslation: String,
    transcription: String?,
    modifier: Modifier = Modifier,
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val tooltipWidth = (screenWidth - SideMargin.dp * 2).coerceAtMost(MaxWidth.dp)

    // A long word and its transcription take two lines instead of squeezing.
    FlowRow(
        modifier = modifier
            .width(tooltipWidth)
            .background(BivrPalette.Accent, TooltipShape)
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = wordTranslation.replaceFirstChar { it.titlecase() },
            style = BivrTypography.h1,
            color = BivrPalette.Ink,
        )
        if (!transcription.isNullOrBlank()) {
            Text(
                text = "[${transcription.trim().trim('[', ']')}]",
                style = BivrTypography.subtitle,
                color = BivrPalette.Ink.copy(alpha = 0.45f),
            )
        }
    }
}

/**
 * Centers horizontally; positions [gapPx] above the anchor if it fits, else
 * below.
 */
private class TooltipPositionProvider(private val gapPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = ((windowSize.width - popupContentSize.width) / 2)
            .coerceAtLeast(0)

        val above = anchorBounds.top - gapPx - popupContentSize.height
        val below = anchorBounds.bottom + gapPx
        val y = if (above >= 0) above
                else if (below + popupContentSize.height <= windowSize.height) below
                else (windowSize.height - popupContentSize.height).coerceAtLeast(0)

        return IntOffset(x, y)
    }
}

/** Scale the tooltip springs out from / collapses back to. */
private const val CollapsedScale = 0.7f

/** Vertical gap between the chip and the visible balloon edge. */
private val GapDp = 16.dp

/** Side margin from screen edges. */
private const val SideMargin = 16

/** Hard cap so the tooltip doesn't go full-width on tablets. */
private const val MaxWidth = 520

private val TooltipShape = SmoothCornerShape(12.dp)
