package io.bivr.app.stake

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.chain.SprintInfo
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import io.bivr.core.ui.organisms.BivrModalDialog
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography

/** Asks before giving up, showing what it costs and what comes back. */
@Composable
fun QuitSheet(
    sprint: SprintInfo,
    fee: Long,
    busy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    BivrModalDialog(
        onDismiss = onDismiss,
        surfaceColor = BivrPalette.Surface,
        modifier = Modifier.padding(top = 12.dp, start = 24.dp, end = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.stake_quit_title),
                style = BivrTypography.title,
                color = BivrPalette.Ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = onDismiss, enabled = !busy) {
                Icon(Icons.Default.Close, stringResource(R.string.report_close_cd), tint = Color.Gray)
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.stake_quit_body),
            color = BivrPalette.Ink.copy(alpha = 0.8f),
            fontSize = 15.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(32.dp))
        Box(
            modifier = Modifier
                .background(StakeRed, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.stake_quit_fee, gnot(fee)),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(Modifier.height(40.dp))
        Text(
            text = "${gnot(sprint.left - fee)} GNOT",
            color = BivrPalette.Ink,
            fontSize = 48.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(text = stringResource(R.string.stake_quit_back), color = Color.Gray, fontSize = 14.sp)

        Spacer(Modifier.height(40.dp))
        BivrHeroButton(
            text = stringResource(R.string.stake_quit_confirm),
            onClick = {
                BivrHaptics.error(context)
                onConfirm()
            },
            color = StakeRed,
            textColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        )
    }
}
