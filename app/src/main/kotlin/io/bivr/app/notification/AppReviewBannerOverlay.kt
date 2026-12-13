package io.bivr.app.notification

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
 * "Rate the app" prompt on the shared [BivrModalDialog] (scrim, blur,
 * swipe/back dismiss, drag handle). Mount conditionally:
 * `if (visible) AppReviewBannerOverlay(...)`.
 */
@Composable
fun AppReviewBannerOverlay(
    onDismiss: () -> Unit,
    onRateClicked: () -> Unit,
) {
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
                    contentDescription = stringResource(R.string.review_request_close_cd),
                    tint = Color.Gray,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.review_request_title),
            style = BivrTypography.title,
            color = BivrPalette.Ink,
            textAlign = TextAlign.Center,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )

        Spacer(modifier = Modifier.height(32.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(5) {
                Icon(
                    imageVector = Icons.Default.StarOutline,
                    contentDescription = null,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onRateClicked,
                        ),
                    tint = Color.LightGray,
                )
            }
        }

        Spacer(modifier = Modifier.height(48.dp))

        BivrHeroButton(
            onClick = onRateClicked,
            modifier = Modifier.fillMaxWidth(),
            color = BivrPalette.Ink,
        ) {
            Text(
                text = stringResource(R.string.review_request_action),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
