package io.bivr.core.ui.atoms

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Horizontal pager position indicator. [count] equal-size dots, fixed in place;
 * their colour cross-fades with the live [position] (0..count-1) — the dot
 * you're leaving loses colour while the one you're heading to gains it,
 * proportional to the swipe (and reversed on the way back).
 *
 * [position] is a lambda read inside the draw phase so the indicator tracks the
 * swipe per-frame WITHOUT recomposing the host — pass e.g.
 * `{ pagerState.currentPage + pagerState.currentPageOffsetFraction }`.
 */
@Composable
fun PageDots(
    count: Int,
    position: () -> Float,
    modifier: Modifier = Modifier,
    dotSize: Dp = 7.dp,
    gap: Dp = 8.dp,
    color: Color = Color.Black,
    minAlpha: Float = 0.2f,
    maxAlpha: Float = 0.95f,
) {
    if (count <= 0) return
    Canvas(
        modifier = modifier.size(
            width = dotSize * count + gap * (count - 1).coerceAtLeast(0),
            height = dotSize,
        ),
    ) {
        val r = size.height / 2f
        val step = if (count > 1) (size.width - size.height) / (count - 1) else 0f
        val pos = position().coerceIn(0f, (count - 1).toFloat())
        for (i in 0 until count) {
            val nearness = (1f - abs(i - pos)).coerceIn(0f, 1f)
            drawCircle(
                color = color.copy(alpha = minAlpha + (maxAlpha - minAlpha) * nearness),
                radius = r,
                center = Offset(r + i * step, r),
            )
        }
    }
}
