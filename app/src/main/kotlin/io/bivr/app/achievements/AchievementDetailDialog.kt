package io.bivr.app.achievements

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.palette.graphics.Palette
import io.bivr.app.R
import io.bivr.core.ui.atoms.BadgeFrame
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.organisms.BivrModalDialog
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.GeistFontFamily
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.absoluteValue

/**
 * Full-width modal that celebrates a single PNG-badge achievement. Opened by
 * tapping a badge cell on the achievements page.
 *
 * Uses the generic BivrModalDialog with a vibrant glow derived from the badge.
 */
@Composable
fun AchievementDetailDialog(
    title: String,
    description: String,
    @DrawableRes badgeRes: Int? = null,
    emoji: String? = null,
    unlocked: Boolean,
    unlockedAt: Long?,
    onDismiss: () -> Unit,
    onShare: () -> Unit = {},
) {
    val neonColors = remember {
        listOf(
            Color(0xFFFF007F), // Neon Pink
            Color(0xFF00E5FF), // Neon Cyan
            Color(0xFFB000FF), // Neon Purple
            Color(0xFF39FF14), // Neon Green
            Color(0xFFFFD700)  // Gold
        )
    }
    
    // Fallback stable color based on title
    val fallbackGlow = remember(title) { neonColors[title.hashCode().absoluteValue % neonColors.size] }
    val glowColor = rememberBadgeVibrantColor(badgeRes = badgeRes, defaultColor = fallbackGlow)

    BivrModalDialog(
        onDismiss = onDismiss,
        glowColor = glowColor,
        modifier = Modifier.fillMaxHeight(0.66f)
    ) {
        Spacer(Modifier.height(20.dp))

        Box(
            modifier = Modifier.fillMaxWidth(0.64f).aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (badgeRes != null) {
                if (unlocked) {
                    BadgeFrame(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(badgeRes),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    // Locked → one flat grey silhouette (monolithic look).
                    Image(
                        painter = painterResource(badgeRes),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(Color(0xFF4D4D4D), BlendMode.SrcIn),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else if (emoji != null) {
                Text(
                    text = emoji,
                    fontSize = 120.sp,
                    modifier = Modifier.alpha(if (unlocked) 1f else 0.4f)
                )
            }
            
            if (!unlocked) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(56.dp),
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = title,
            color = Color.White,
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = metaLine(unlocked, unlockedAt, description),
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )

        Spacer(Modifier.weight(1f))

        // Share button — bottom of the screen.
        if (unlocked) {
            BivrHeroButton(
                onClick = onShare,
                color = Color.White,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            ) {
                Icon(
                    Icons.Filled.Share,
                    contentDescription = null,
                    tint = BivrPalette.Ink,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.achievements_share_cd),
                    color = BivrPalette.Ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = { onDismiss() })
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.achievements_close_cd),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Localized unlock date + description when unlocked; the how-to hint otherwise. */
@Composable
private fun metaLine(unlocked: Boolean, unlockedAt: Long?, description: String): String {
    if (!unlocked) return "${stringResource(R.string.achievements_how_to_unlock)}: $description"
    val locales = LocalConfiguration.current.locales
    val activeLocale = if (!locales.isEmpty) locales[0] else Locale.ENGLISH
    val date = remember(unlockedAt, activeLocale) {
        unlockedAt?.let { millis ->
            DateTimeFormatter.ofPattern("d MMM yyyy", activeLocale)
                .withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochMilli(millis))
        }
    }
    return if (date != null) "$date · $description" else description
}

@Composable
private fun rememberBadgeVibrantColor(@DrawableRes badgeRes: Int?, defaultColor: Color): Color {
    val context = LocalContext.current
    return remember(badgeRes) {
        if (badgeRes == null) return@remember defaultColor
        
        val drawable = ContextCompat.getDrawable(context, badgeRes) ?: return@remember defaultColor
        val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 100
        val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 100
        
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        
        val palette = Palette.from(bitmap).generate()
        val colorInt = palette.getVibrantColor(
            palette.getDominantColor(android.graphics.Color.TRANSPARENT)
        )
        if (colorInt == android.graphics.Color.TRANSPARENT) defaultColor else Color(colorInt)
    }
}
