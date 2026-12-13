package io.bivr.core.ui.atoms

import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.bivr.core.ui.tokens.BivrPalette

/** Atom: branded toggle switch used across dark and light settings rows. */
@Composable
fun BivrSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = BivrPalette.AchievementGreen,
            checkedBorderColor = BivrPalette.AchievementGreen,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = Color.White.copy(alpha = 0.2f),
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}
