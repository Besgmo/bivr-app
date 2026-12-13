package io.bivr.app.home

import androidx.annotation.ColorInt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import io.bivr.app.R
import io.bivr.core.ui.tokens.Radius
import io.bivr.core.ui.tokens.SmoothCornerShape
import io.bivr.core.ui.tokens.shaders.StickerOutlineTransformation

private val TitleLineHeight = 29.sp

/**
 * Feature Organism: 3D carousel topic card shared between [NewHomeScreen] and
 * Onboarding [io.bivr.app.onboarding.TopicStep].
 */
@Composable
fun TopicCard3D(
    topic: TopicCard,
    onToggle: () -> Unit,
    onAddFly: (imageUrl: String?, start: Offset) -> Unit,
    modifier: Modifier = Modifier,
    dimFactor: Float = 0f,
    showWordCount: Boolean = true,
    fitHeight: Boolean = false,
) {
    val context = LocalContext.current
    val outlinePx = with(LocalDensity.current) { 6.dp.toPx() }
    val mainArgb = topic.scheme.gradient.last().toInt()
    val topArgb = remember(mainArgb) { lightenHslL(mainArgb, 0.10f) }
    val cardShape = remember { SmoothCornerShape(48.dp) }
    val dim = (dimFactor * 1.2f).coerceAtMost(1f)
    val gradientColors = remember(topArgb, mainArgb, dim) {
        listOf(
            lerp(Color(topArgb), Color.White, dim),
            lerp(Color(mainArgb), Color.White, dim),
        )
    }

    Column(
        modifier = modifier
            .width(286.dp)
            .border(width = 4.dp, color = Color.White.copy(alpha = 0.4f), shape = cardShape)
            .background(brush = Brush.verticalGradient(gradientColors), shape = cardShape)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val contentAlpha = 1f - (dimFactor * 1.5f).coerceAtMost(0.8f)

        if (showWordCount) {
            Box(
                modifier = Modifier
                    .background(Color.White, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .alpha(contentAlpha),
            ) {
                Text(
                    text = pluralStringResource(R.plurals.topic_words, topic.wordCount, topic.wordCount),
                    color = Color(topic.scheme.chipText),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Every card shows the name only, in a box two lines tall, so a long name
        // does not make its card higher than the others. Descriptions are not shown yet.
        Box(
            modifier = Modifier.height(with(LocalDensity.current) { (TitleLineHeight * 2).toDp() }),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = topic.title,
                color = Color.Black,
                fontSize = 24.sp,
                lineHeight = TitleLineHeight,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.alpha(contentAlpha),
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        var stickerCenter by remember { mutableStateOf(Offset.Zero) }
        val request = remember(topic.exampleImageUrl, outlinePx) {
            ImageRequest.Builder(context)
                .data(topic.exampleImageUrl)
                .crossfade(true)
                .transformations(StickerOutlineTransformation(outlineWidthPx = outlinePx))
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = (if (fitHeight) Modifier.weight(1f, fill = false) else Modifier)
                .fillMaxWidth(0.88f)
                .aspectRatio(1f)
                .alpha(contentAlpha)
                .onGloballyPositioned { stickerCenter = it.boundsInRoot().center },
        )

        Spacer(modifier = Modifier.height(24.dp))

        val btnContainerColor = when {
            topic.locked -> Color.Black
            topic.added -> Color.White.copy(alpha = 0.3f)
            else -> Color.White.copy(alpha = 0.5f)
        }
        val btnContentColor = when {
            topic.locked -> Color.White
            topic.added -> Color.Black.copy(alpha = 0.5f)
            else -> Color.Black
        }

        Button(
            onClick = {
                if (!topic.locked) {
                    if (!topic.added) onAddFly(topic.exampleImageUrl, stickerCenter)
                    onToggle()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .alpha(contentAlpha),
            colors = ButtonDefaults.buttonColors(containerColor = btnContainerColor),
            shape = RoundedCornerShape(Radius.pill),
        ) {
            Text(
                text = when {
                    topic.locked -> stringResource(R.string.home_topic_selected)
                    topic.added -> stringResource(R.string.home_topic_added)
                    else -> stringResource(R.string.home_topic_add)
                },
                color = btnContentColor,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
        }
    }
}

@ColorInt
private fun lightenHslL(@ColorInt argb: Int, deltaL: Float): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    hsl[2] = (hsl[2] + deltaL).coerceIn(0f, 1f)
    return ColorUtils.HSLToColor(hsl)
}
