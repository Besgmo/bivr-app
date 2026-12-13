package io.bivr.app.stake

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.chain.StakePlan
import io.bivr.core.ui.tokens.BivrPalette

/**
 * The sprint as a row of squares: days for the month plan, minutes for the
 * demo. A square gets its green check when a check-in landed in it, and the
 * check pops in; the current one has a dark border.
 */
@Composable
fun SprintStripRow(plan: StakePlan, strip: SprintStrip, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(strip.current) {
        listState.animateScrollToItem((strip.current - 2).coerceAtLeast(0))
    }

    LazyRow(
        state = listState,
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(strip.total) { index ->
            val number = index + 1
            val done = number in strip.done
            val current = number == strip.current
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                UnitSquare(number, done, current)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(
                        if (plan == StakePlan.Demo) R.string.stake_strip_minute else R.string.stake_strip_day,
                        number,
                    ),
                    color = if (done || current) BivrPalette.Ink else BivrPalette.Ink.copy(alpha = 0.5f),
                    fontSize = 13.sp,
                    fontWeight = if (done || current) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun UnitSquare(number: Int, done: Boolean, current: Boolean) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(shape)
            .background(if (done) BivrPalette.AchievementGreen.copy(alpha = 0.15f) else Color.Transparent)
            .border(
                width = if (done || current) 2.dp else 1.dp,
                color = when {
                    done -> BivrPalette.AchievementGreen
                    current -> BivrPalette.Ink
                    else -> BivrPalette.Outline
                },
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            var shown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { shown = true }
            val scale by animateFloatAsState(
                targetValue = if (shown) 1f else 0f,
                animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
                label = "check",
            )
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = BivrPalette.AchievementGreen,
                modifier = Modifier.size(28.dp).scale(scale),
            )
        } else {
            Text(
                text = number.toString(),
                color = BivrPalette.Ink.copy(alpha = if (current) 0.9f else 0.5f),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
