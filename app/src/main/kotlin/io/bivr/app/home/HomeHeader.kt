package io.bivr.app.home

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.ui.tokens.BivrPalette

@Composable
fun HomeHeader(
    unlockedAchievementsCount: Int,
    onNavigateAchievements: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateStake: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Achievements (Left) — same round 48dp button as Settings.
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(Color.White.copy(alpha = 0.5f))
                .clickable { onNavigateAchievements() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_medal_ribbon),
                contentDescription = stringResource(R.string.achievements_title),
                tint = Color.Black,
                modifier = Modifier.size(24.dp)
            )
        }

        // Dynamic Timer Block (Center)
        HomeDynamicTimerBlock(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            onClick = onNavigateStake
        )

        // Settings (Right)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(Color.White.copy(alpha = 0.5f))
                .clickable { onNavigateSettings() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = stringResource(R.string.settings_title),
                tint = Color.Black,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
