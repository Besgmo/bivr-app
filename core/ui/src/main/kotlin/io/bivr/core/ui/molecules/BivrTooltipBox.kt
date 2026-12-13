package io.bivr.core.ui.molecules

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.SmoothCornerShape
import kotlinx.coroutines.launch

private val TooltipShape = SmoothCornerShape(16.dp, smoothing = 1f)

/** Height of the wreath slot — equals the tallest (highlighted) branch. */
private val LaurelSlotHeight = 52.dp

/** Molecule: tap-to-reveal squircle tooltip wrapper. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BivrTooltipBox(
    text: String,
    modifier: Modifier = Modifier,
    onTap: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val state = rememberTooltipState(isPersistent = false)
    val scope = rememberCoroutineScope()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip(
                shape = TooltipShape,
                containerColor = BivrPalette.Ink,
                contentColor = Color.White,
            ) { Text(text) }
        },
        state = state,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.clickable {
                onTap()
                scope.launch { state.show() }
            },
        ) { content() }
    }
}

/**
 * Molecule: numeric total framed between two mirrored laurel/palm branches.
 *
 * Resolves [painterResource] inside each [LaurelStat] invocation so highlighted
 * (52dp) and regular (36dp) wreaths never share a single [VectorPainter] DrawCache
 * bitmap across different draw sizes.
 */
@Composable
fun LaurelStat(
    value: String,
    label: String,
    @DrawableRes branchRes: Int,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    val branchPainter = painterResource(branchRes)
    val branchTint = if (highlight) BivrPalette.WarmAmber else Color.LightGray
    val branchHeight = if (highlight) 52.dp else 36.dp
    // Explicit 30:61 proportional width avoids Material3 Icon's 24.dp width cap
    // which otherwise slices off the inner leaf tips of the 52.dp golden branch.
    val branchWidth = if (highlight) 26.dp else 18.dp
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // Fixed-height slot: every wreath is centred on the same horizontal axis,
        // so numbers and labels of neighbouring stats share exact baselines.
        Row(
            modifier = Modifier.height(LaurelSlotHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = branchPainter,
                contentDescription = null,
                colorFilter = ColorFilter.tint(branchTint),
                contentScale = ContentScale.Fit,
                modifier = Modifier.requiredSize(width = branchWidth, height = branchHeight),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = value,
                color = BivrPalette.Ink,
                fontSize = if (highlight) 28.sp else 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.width(6.dp))
            Image(
                painter = branchPainter,
                contentDescription = null,
                colorFilter = ColorFilter.tint(branchTint),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .requiredSize(width = branchWidth, height = branchHeight)
                    .graphicsLayer { scaleX = -1f },
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            color = Color.Gray,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
