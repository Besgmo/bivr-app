package io.bivr.app.achievements

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import io.bivr.app.R
import io.bivr.core.achievements.model.AppIcon
import io.bivr.core.ui.molecules.BivrTooltipBox
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.SmoothCornerShape

/** Android-style rounded square — the same shape for every icon slot. */
private val IconShape = RoundedCornerShape(16.dp)

/** macOS-dock-style panel behind the icon row — iOS continuous rounding. */
private val DockShape = SmoothCornerShape(30.dp, smoothing = 1f)

/**
 * App-icon-unlock preview row. The default slot shows the app's REAL launcher
 * icon; all slots share [IconShape]. A green dot under an icon marks the active
 * one. Locked icons show a framed lock badge (top-right) and reveal their unlock
 * condition in the shared tooltip on tap. Tapping an unlocked (non-active) icon
 * opens a confirm popup; confirming makes it the active launcher icon.
 */
@Composable
fun AppIconsBlock(
    icons: List<AppIcon>,
    unlockedIconIds: Set<String>,
    activeIconId: String,
    hintFor: (String) -> Int?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appIcon = remember {
        runCatching {
            context.packageManager.getApplicationIcon(context.packageName).toBitmap().asImageBitmap()
        }.getOrNull()
    }
    var pending by remember { mutableStateOf<AppIcon?>(null) }

    Column(modifier = modifier) {
        SectionTitle(stringResource(R.string.achievements_icons_title))
        Spacer(Modifier.height(12.dp))
        // macOS-dock-style panel behind the icon row: a translucent, iOS-rounded
        // rectangle with a thin light rim.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(DockShape)
                .background(Color.White.copy(alpha = 0.07f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), DockShape)
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                icons.forEach { icon ->
                    val isUnlocked = icon.id in unlockedIconIds
                    val isActive = icon.id == activeIconId

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (isUnlocked) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isActive) { pending = icon },
                            ) { IconArt(icon, isUnlocked = true, appIcon = appIcon) }
                        } else {
                            val hintRes = hintFor(icon.id)
                            val tooltip = if (hintRes != null) stringResource(hintRes)
                                          else stringResource(icon.displayNameRes)
                            BivrTooltipBox(
                                text = tooltip,
                                modifier = Modifier.fillMaxWidth(),
                            ) { IconArt(icon, isUnlocked = false, appIcon = appIcon) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isActive) Color(0xFF01F55F) else Color.White.copy(alpha = 0.25f),
                                ),
                        )
                    }
                }
            }
        }
    }

    pending?.let { p ->
        AlertDialog(
            onDismissRequest = { pending = null },
            icon = {
                Box(modifier = Modifier.size(72.dp)) {
                    IconArt(p, isUnlocked = true, appIcon = appIcon)
                }
            },
            title = { Text(stringResource(R.string.achievements_change_icon_title)) },
            confirmButton = {
                TextButton(onClick = {
                    onSelect(p.id)
                    pending = null
                }) { Text(stringResource(R.string.achievements_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) {
                    Text(stringResource(R.string.achievements_cancel))
                }
            },
        )
    }
}

/** Maps a catalog icon id to the launcher-icon mipmap that backs it, so the
 *  picker can render each slot's REAL adaptive icon (not a letter placeholder).
 *  The default slot resolves to the live launcher icon via PackageManager. */
private fun previewMipmapFor(id: String): Int? = when (id) {
    "icon_bronze" -> R.mipmap.ic_launcher_bronze
    "icon_silver" -> R.mipmap.ic_launcher_silver
    "icon_gold" -> R.mipmap.ic_launcher_gold
    "icon_scholar" -> R.mipmap.ic_launcher_scholar
    "icon_streak" -> R.mipmap.ic_launcher_streak
    else -> null
}

/** The icon art itself (clipped to [IconShape]) + the lock badge on top — no
 *  clickable; the caller wires tap behaviour. The wrapper is unclipped so the
 *  badge in the corner isn't cut off. */
@Composable
private fun IconArt(icon: AppIcon, isUnlocked: Boolean, appIcon: ImageBitmap?) {
    val context = LocalContext.current
    // Default slot = the live launcher icon; every other slot = its own mipmap
    // rendered to a bitmap (adaptive icon → both layers, full square).
    val art: ImageBitmap? = remember(icon.id, appIcon) {
        if (icon.isDefault) {
            appIcon
        } else {
            previewMipmapFor(icon.id)?.let { resId ->
                runCatching {
                    ContextCompat.getDrawable(context, resId)?.toBitmap()?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
        Box(
            modifier = Modifier.fillMaxSize().clip(IconShape),
            contentAlignment = Alignment.Center,
        ) {
            if (art != null) {
                Image(
                    bitmap = art,
                    contentDescription = stringResource(icon.displayNameRes),
                    contentScale = ContentScale.Fit,
                    // Dim locked slots so the lock badge stays legible on top.
                    alpha = if (isUnlocked) 1f else 0.4f,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // Last-resort fallback if the drawable can't be loaded.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (isUnlocked) Color(0xFF2A2A2A) else Color(0xFF1A1A1A)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(icon.displayNameRes).take(1).uppercase(),
                        color = if (isUnlocked) Color.White else Color.White.copy(alpha = 0.3f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    )
                }
            }
        }
        if (!isUnlocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
