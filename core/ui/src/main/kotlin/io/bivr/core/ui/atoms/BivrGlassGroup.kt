package io.bivr.core.ui.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.bivr.core.ui.tokens.SmoothCornerShape

/** Divider inset aligning with text after a 40dp leading icon tile. */
val IconRowDividerStart: Dp = 70.dp

/** Atom: translucent squircle container grouping list rows on dark panels. */
@Composable
fun BivrGlassGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SmoothCornerShape(24.dp, smoothing = 1f))
            .background(Color.White.copy(alpha = 0.08f)),
        content = content,
    )
}

/** Atom: hairline divider between rows inside a [BivrGlassGroup]. */
@Composable
fun BivrGlassDivider(start: Dp = 16.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = start, end = 16.dp),
        thickness = 1.dp,
        color = Color.White.copy(alpha = 0.08f),
    )
}
