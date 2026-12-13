package io.bivr.core.ui.molecules

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.Radius

/** Money-green used for positive stat highlights (bonus / winnings). Centralized
 *  here so the four call sites that hardcoded 0xFF15803D share one value. */
private val PositiveGreen = BivrPalette.Success

/** Which visual treatment the stat card uses. */
enum class BivrStatCardStyle {
    /** White surface + subtle border, value over label — the vault stat grid. */
    Outlined,

    /** Tinted fill, uppercase label over a large value + optional unit — the
     *  end-of-sprint result cards. */
    Filled,
}

/**
 * Canonical "stat card": a rounded block with a big value and a small label.
 * Replaces the twin private copies `PoolStat` (vault) and `ResultCard`
 * (sprint result) so the two never drift apart again.
 */
@Composable
fun BivrStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    style: BivrStatCardStyle = BivrStatCardStyle.Outlined,
    unit: String? = null,
    valueColor: Color = BivrPalette.Ink,
    highlight: Boolean = false,
) {
    when (style) {
        BivrStatCardStyle.Outlined -> OutlinedStatCard(label, value, valueColor, modifier)
        BivrStatCardStyle.Filled -> FilledStatCard(label, value, unit, valueColor, highlight, modifier)
    }
}

@Composable
private fun OutlinedStatCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, BivrPalette.Outline),
        shape = RoundedCornerShape(Radius.lg),
    ) {
        Column(
            modifier = Modifier
                .padding(vertical = 12.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(label, color = BivrPalette.Ink.copy(alpha = 0.6f), fontSize = 14.sp)
        }
    }
}

@Composable
private fun FilledStatCard(
    label: String,
    value: String,
    unit: String?,
    valueColor: Color,
    highlight: Boolean,
    modifier: Modifier,
) {
    val accent = if (highlight) PositiveGreen else valueColor
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Radius.lg))
            .background(
                if (highlight) PositiveGreen.copy(alpha = 0.08f)
                else BivrPalette.Ink.copy(alpha = 0.04f),
            )
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label.uppercase(),
            color = Color.Gray,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(text = value, color = accent, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            unit?.let {
                Text(
                    text = " $it",
                    color = accent.copy(alpha = 0.5f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
    }
}
