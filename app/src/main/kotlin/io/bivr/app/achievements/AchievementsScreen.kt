package io.bivr.app.achievements

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.bivr.app.R
import io.bivr.core.ui.templates.OverlayPanelTemplate
import io.bivr.core.ui.tokens.GeistFontFamily

/**
 * Achievements page (left overlay panel of the home pager), built on [OverlayPanelTemplate].
 */
@Composable
fun AchievementsScreen(
    onClose: () -> Unit,
    viewModel: AchievementsViewModel = hiltViewModel(),
) {
    val unlocked by viewModel.unlockedIds.collectAsStateWithLifecycle()
    val unlockedAt by viewModel.unlockedAt.collectAsStateWithLifecycle()
    val unlockedIcons by viewModel.unlockedIconIds.collectAsStateWithLifecycle()
    val activeIconId by viewModel.activeIconId.collectAsStateWithLifecycle()

    OverlayPanelTemplate(
        header = { Header(onShare = {}, onClose = onClose) },
    ) {
        AppIconsBlock(
            icons = viewModel.icons,
            unlockedIconIds = unlockedIcons,
            activeIconId = activeIconId,
            hintFor = viewModel::unlockHintFor,
            onSelect = viewModel::selectIcon,
        )

        AchievementGrids(
            catalog = viewModel.catalog,
            unlockedIds = unlocked,
            unlockedAt = unlockedAt,
        )
    }
}

@Composable
private fun Header(onShare: () -> Unit, onClose: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
    ) {
        IconCircle(
            Icons.Filled.Share,
            stringResource(R.string.achievements_share_cd),
            onShare,
            Modifier.align(Alignment.CenterStart),
        )
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.achievements_title),
                color = Color.White,
                fontFamily = GeistFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
            Text(
                text = stringResource(R.string.achievements_subtitle),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp,
            )
        }
        IconCircle(
            Icons.Filled.Close,
            stringResource(R.string.achievements_close_cd),
            onClose,
            Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
private fun IconCircle(
    icon: ImageVector,
    cd: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = cd, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}
