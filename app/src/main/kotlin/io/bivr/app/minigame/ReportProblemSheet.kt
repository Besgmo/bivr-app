package io.bivr.app.minigame

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.organisms.BivrModalDialog
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography

/**
 * Bottom-sheet "report a problem" popup, opened from the mini-game header. Built
 * on the shared [BivrModalDialog] (scrim, blur, swipe/back dismiss, drag handle).
 * The learner picks one [MiniGameReportReason] via radio buttons and taps send;
 * [onSubmit] forwards the choice (the screen attaches the current card context
 * and ships it to Crashlytics). Mount conditionally: `if (show) ReportProblemSheet(...)`.
 */
@Composable
fun ReportProblemSheet(
    onDismiss: () -> Unit,
    onSubmit: (MiniGameReportReason) -> Unit,
) {
    var selected by remember { mutableStateOf<MiniGameReportReason?>(null) }

    BivrModalDialog(
        onDismiss = onDismiss,
        surfaceColor = BivrPalette.Surface,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.report_close_cd),
                    tint = Color.Gray,
                )
            }
        }

        Text(
            text = stringResource(R.string.report_title),
            style = BivrTypography.title,
            color = BivrPalette.Ink,
            textAlign = TextAlign.Center,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.report_subtitle),
            style = BivrTypography.body,
            color = BivrPalette.Ink.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
            fontSize = 14.sp,
        )

        Spacer(Modifier.height(24.dp))

        MiniGameReportReason.entries.forEach { reason ->
            ReasonRow(
                label = stringResource(reason.labelRes),
                selected = selected == reason,
                onSelect = { selected = reason },
            )
        }

        Spacer(Modifier.height(32.dp))

        BivrHeroButton(
            onClick = { selected?.let(onSubmit) },
            modifier = Modifier.fillMaxWidth(),
            enabled = selected != null,
            color = BivrPalette.Ink,
        ) {
            Text(
                text = stringResource(R.string.report_send),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ReasonRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSelect,
            )
            .background(
                if (selected) BivrPalette.Ink.copy(alpha = 0.06f) else Color.Transparent,
            )
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(
                selectedColor = BivrPalette.Ink,
                unselectedColor = Color.Gray,
            ),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = label,
            style = BivrTypography.body,
            color = BivrPalette.Ink,
            fontSize = 16.sp,
        )
    }
}
