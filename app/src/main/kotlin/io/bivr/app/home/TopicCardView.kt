package io.bivr.app.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import io.bivr.app.R
import io.bivr.core.ui.tokens.BivrPalette

/**
 * Topic card with the **+ / ✓ toggle** — reuses [TopicCardFrame]. Tapping
 * toggles whether the topic is added to the daily task; an ADD also launches
 * the sticker fly-up (via [onAdd] with the sticker's root-space centre).
 */
@Composable
fun TopicCardView(
    topic: TopicCard,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit = {},
    onAdd: (stickerCenter: Offset) -> Unit = {},
) {
    // Root-space centre of this card's sticker — launch point for the fly-up.
    var stickerCenter by remember { mutableStateOf(Offset.Zero) }
    TopicCardFrame(
        title = topic.title,
        chipText = pluralStringResource(R.plurals.topic_words, topic.wordCount, topic.wordCount),
        chipTextColor = Color(topic.scheme.chipText),
        gradient = topic.scheme.gradient,
        imageUrl = topic.exampleImageUrl,
        trailing = {
            AddToggleButton(added = topic.added, accent = Color(topic.scheme.chipText))
        },
        modifier = modifier,
        // Base is locked-on + dimmed; committed ("in work") topics are locked-on
        // but not dimmed — both ignore taps.
        tappable = !topic.isBase && !topic.locked,
        dimmed = topic.isBase,
        lighten = if (topic.added) 0.45f else 0f,
        onStickerCenter = { stickerCenter = it },
        onTap = {
            val adding = !topic.added
            onToggle()
            if (adding) onAdd(stickerCenter)
        },
    )
}

/**
 * Round +/✓ indicator — turns green once added. Icons are hand-drawn so the
 * stroke is a precise 1.5dp; the check is black on the green fill, the plus uses
 * the card's accent.
 */
@Composable
private fun AddToggleButton(
    added: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (added) BivrPalette.CelebrationGreen else Color.White,
        animationSpec = tween(200),
        label = "add-btn-bg",
    )
    val iconColor = if (added) Color.Black else accent
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, Color.Black.copy(alpha = 0.08f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val stroke = 1.5.dp.toPx()
            val w = size.width
            val h = size.height
            if (added) {
                val p1 = Offset(w * 0.18f, h * 0.54f)
                val p2 = Offset(w * 0.42f, h * 0.74f)
                val p3 = Offset(w * 0.82f, h * 0.28f)
                drawLine(iconColor, p1, p2, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(iconColor, p2, p3, strokeWidth = stroke, cap = StrokeCap.Round)
            } else {
                drawLine(iconColor, Offset(w / 2f, h * 0.16f), Offset(w / 2f, h * 0.84f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(iconColor, Offset(w * 0.16f, h / 2f), Offset(w * 0.84f, h / 2f), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}
