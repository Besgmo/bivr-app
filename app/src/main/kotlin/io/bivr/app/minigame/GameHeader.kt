package io.bivr.app.minigame

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.bivr.app.R
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography

/**
 * Header of a lesson: close, how far the current card is, the points and the
 * "report a problem" flag. While [approved] is up, a green praise bar takes its
 * place (the caller controls the timing).
 */
@Composable
fun GameHeader(
    steps: Int,
    done: Int,
    score: Int,
    onClose: () -> Unit,
    onReport: () -> Unit,
    modifier: Modifier = Modifier,
    approved: Boolean = false,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(HeaderHeight)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = approved,
            // One goes before the other comes: they never read through each other.
            transitionSpec = { fadeIn(tween(160, delayMillis = 90)) togetherWith fadeOut(tween(90)) },
            label = "header",
        ) { celebrating ->
            if (celebrating) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 6.dp)
                        .clip(CircleShape)
                        .background(BivrPalette.CelebrationGreen),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.game_praise),
                        style = BivrTypography.bodySemiBold,
                        color = Color.Black,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HeaderButton(Icons.Filled.Close, stringResource(R.string.game_back), onClose)
                    StepBar(steps, done, Modifier.weight(1f))
                    Text(
                        text = "★ $score",
                        style = BivrTypography.label,
                        color = BivrPalette.Ink,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                    HeaderButton(Icons.Outlined.Flag, stringResource(R.string.report_action), onReport)
                }
            }
        }
    }
}

/** Header of the finished session: how long it took, and the way out. */
@Composable
fun GameDoneHeader(duration: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(HeaderHeight)
            .padding(horizontal = 12.dp),
    ) {
        Text(
            text = duration,
            style = BivrTypography.bodySemiBold,
            color = BivrPalette.Ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center),
        )
        Box(Modifier.align(Alignment.CenterEnd)) {
            HeaderButton(Icons.Filled.Close, stringResource(R.string.game_close), onClose)
        }
    }
}

/** One segment per step of the card; the finished ones fill with green. */
@Composable
private fun StepBar(steps: Int, done: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(steps) { index ->
            val color by animateColorAsState(
                targetValue = if (index < done) BivrPalette.CelebrationGreen else Color.Black.copy(alpha = 0.08f),
                animationSpec = spring(stiffness = 200f),
                label = "step",
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun HeaderButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = BivrPalette.Ink,
            modifier = Modifier.size(20.dp),
        )
    }
}

private val HeaderHeight = 56.dp
