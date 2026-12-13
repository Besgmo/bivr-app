package io.bivr.app.achievements

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.core.achievements.model.Achievement
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.GeistFontFamily
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import io.bivr.app.R

/** Flat grey a locked badge is tinted to — a single monolithic silhouette. */
private val LockedGrey = BivrPalette.LockedGrey

/** Section heading on the achievements page — shared by the blocks. */
@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text,
        color = Color.White,
        fontFamily = GeistFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/**
 * A flat wall of achievement badges — no category sections, just the art laid
 * out 3-across. Unlocked cells show the badge in full colour; locked cells show
 * a single flat-grey silhouette of it with a lock on top. Tapping any cell opens
 * the detail modal (which explains how a locked one is earned).
 */
@Composable
fun AchievementGrids(
    catalog: List<Achievement>,
    unlockedIds: Set<String>,
    unlockedAt: Map<String, Long> = emptyMap(),
    modifier: Modifier = Modifier,
) {
    var selected by remember { mutableStateOf<Achievement?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        // Only show achievements that have illustrated badge art — the
        // placeholder/emoji ones are hidden until they get a picture.
        catalog.filter { badgeResFor(it.id) != null }.chunked(3).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                row.forEach { ach ->
                    Box(modifier = Modifier.weight(1f)) {
                        AchievementCell(
                            achievement = ach,
                            unlocked = ach.id in unlockedIds,
                            badgeRes = badgeResFor(ach.id),
                            onClick = { selected = ach },
                        )
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

    selected?.let { ach ->
        val context = LocalContext.current
        val shareTextTemplate = stringResource(R.string.share_achievement_text)
        val appLink = stringResource(R.string.app_link)
        val achievementTitle = stringResource(ach.titleRes)
        val shareText = String.format(shareTextTemplate, achievementTitle, appLink)

        AchievementDetailDialog(
            title = achievementTitle,
            description = stringResource(ach.descriptionRes),
            badgeRes = badgeResFor(ach.id),
            emoji = ach.display.emoji,
            unlocked = ach.id in unlockedIds,
            unlockedAt = unlockedAt[ach.id],
            onDismiss = { selected = null },
            onShare = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(intent, null))
            }
        )
    }
}

@Composable
private fun AchievementCell(
    achievement: Achievement,
    unlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes badgeRes: Int? = null,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (badgeRes != null) {
                Image(
                    painter = painterResource(badgeRes),
                    contentDescription = stringResource(achievement.titleRes),
                    contentScale = ContentScale.Fit,
                    // Locked → flatten every opaque pixel to one grey (SrcIn keeps
                    // the silhouette), giving the "monolithic grey" look.
                    colorFilter = if (unlocked) {
                        null
                    } else {
                        ColorFilter.tint(LockedGrey, BlendMode.SrcIn)
                    },
                    modifier = Modifier.fillMaxSize(0.92f),
                )
            } else {
                Text(
                    text = achievement.display.emoji ?: "★",
                    fontSize = 40.sp,
                    modifier = Modifier.alpha(if (unlocked) 1f else 0.4f),
                )
            }
            if (!unlocked) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(28.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(achievement.titleRes),
            color = if (unlocked) Color.White else Color.White.copy(alpha = 0.5f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}
