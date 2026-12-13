package io.bivr.core.ui.molecules

import io.bivr.core.ui.atoms.StickerFrame

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import io.bivr.core.ui.atoms.BivrIconButton
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography
import io.bivr.core.ui.tokens.Spacing

@Composable
fun StickerCard(
    title: String,
    leftIcon: ImageVector,
    rightIcon: ImageVector,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
    modifier: Modifier = Modifier,
    appearanceKey: Any = Unit,
    stickerContent: @Composable BoxScope.() -> Unit,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            BivrIconButton(
                icon = leftIcon,
                onClick = onLeftClick,
            )

            Text(
                text = title,
                style = BivrTypography.body,
                color = BivrPalette.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )

            BivrIconButton(
                icon = rightIcon,
                onClick = onRightClick,
            )
        }

        StickerFrame(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(horizontal = Spacing.lg),
            appearanceKey = appearanceKey,
            content = stickerContent,
        )
    }
}
