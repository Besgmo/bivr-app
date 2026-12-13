package io.bivr.core.ui.organisms

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import io.bivr.core.ui.tokens.shaders.StickerOutlineTransformation
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

@Immutable
data class StickerFlyer(
    val id: String,
    val slug: String,
    val imageUrl: String,
    val start: Offset,
    val arcLift: Float,
    val lateral: Float,
    val spinDeg: Float,
    val stiffness: Float,
    val targetOffset: Offset,
    val targetScale: Float,
)

@Immutable
data class StuckSticker(
    val id: String,
    val imageUrl: String?,
    val offsetX: Float,
    val offsetY: Float,
    val rotation: Float,
    val scale: Float,
)

/**
 * Generates non-overlapping sticker placement around a central text exclusion zone
 * (`avoidCenterText = true`, used on NewHomeScreen) or across the whole canvas
 * (`avoidCenterText = false`, used on Onboarding TopicStep).
 */
fun computeStickerPlacement(
    slug: String,
    imageUrl: String?,
    areaSize: IntSize,
    existing: List<StuckSticker>,
    densityVal: Float,
    avoidCenterText: Boolean = false,
): StuckSticker {
    val width = areaSize.width.toFloat()
    val height = areaSize.height.toFloat()
    val textW = densityVal * 220f
    val textH = densityVal * 120f
    val stickerRadius = densityVal * if (avoidCenterText) 50f else 60f
    val marginEdge = densityVal * if (avoidCenterText) 40f else 30f
    val maxX = width / 2f - marginEdge
    val maxY = height / 2f - marginEdge

    val preferSides = avoidCenterText && existing.size < 4
    val placed = existing.map { Offset(it.offsetX * densityVal, it.offsetY * densityVal) }
    var bestOffset = Offset.Zero
    var found = false

    if (maxX > 0f && maxY > 0f) {
        for (i in 0..150) {
            var x = (Random.nextFloat() - 0.5f) * 2f * maxX
            var y = (Random.nextFloat() - 0.5f) * 2f * maxY
            if (preferSides) {
                val side = if (Random.nextBoolean()) 1 else -1
                val minX = textW / 2f
                x = if (maxX > minX) side * (minX + Random.nextFloat() * (maxX - minX)) else side * minX
            } else if (avoidCenterText && abs(x) < textW / 2f && abs(y) < textH / 2f) {
                y = textH / 2f + Random.nextFloat() * (maxY - textH / 2f)
            }
            if (placed.any { sqrt((it.x - x) * (it.x - x) + (it.y - y) * (it.y - y)) < stickerRadius }) {
                continue
            }
            bestOffset = Offset(x, y)
            found = true
            break
        }
        if (!found) {
            var x = (Random.nextFloat() - 0.5f) * 2f * maxX
            var y = (Random.nextFloat() - 0.5f) * 2f * maxY
            if (avoidCenterText && abs(x) < textW / 2f && abs(y) < textH / 2f) {
                y = textH / 2f + Random.nextFloat() * (maxY - textH / 2f)
            }
            bestOffset = Offset(x, y)
        }
    }

    val xRatio = if (width > 0f) bestOffset.x / (width / 2f) else 0f
    val rotation = xRatio * 45f + (Random.nextFloat() - 0.5f) * 40f
    val scale = 0.82f + Random.nextFloat() * 0.08f

    return StuckSticker(
        id = slug,
        imageUrl = imageUrl,
        offsetX = bestOffset.x / densityVal,
        offsetY = bestOffset.y / densityVal,
        rotation = rotation,
        scale = scale,
    )
}

/**
 * Organism: animates a flying die-cut sticker along a quadratic Bezier arc onto
 * its landing target, shared by Home and Onboarding.
 */
@Composable
fun FlyingStickerActor(
    flyer: StickerFlyer,
    onArrived: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    stickerSize: Dp = 120.dp,
    outlineWidth: Dp = 5.dp,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = with(density) { stickerSize.toPx() }
    val outlinePx = with(density) { outlineWidth.toPx() }

    val progress = remember(flyer.id) { Animatable(0f) }
    LaunchedEffect(flyer.id) {
        var arrived = false
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = flyer.stiffness),
        ) {
            if (!arrived && value >= 0.78f) {
                arrived = true
                onArrived()
            }
        }
        if (!arrived) onArrived()
        onFinished()
    }

    val request = remember(flyer.imageUrl, outlinePx) {
        ImageRequest.Builder(context)
            .data(flyer.imageUrl)
            .crossfade(false)
            .transformations(StickerOutlineTransformation(outlineWidthPx = outlinePx))
            .build()
    }

    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(stickerSize)
            .graphicsLayer {
                val t = progress.value.coerceIn(0f, 1f)
                val target = flyer.targetOffset
                val control = Offset(
                    x = (flyer.start.x + target.x) / 2f + flyer.lateral,
                    y = minOf(flyer.start.y, target.y) - sizePx * flyer.arcLift,
                )
                val u = 1f - t
                val posX = u * u * flyer.start.x + 2f * u * t * control.x + t * t * target.x
                val posY = u * u * flyer.start.y + 2f * u * t * control.y + t * t * target.y
                val sc = lerp(1f, flyer.targetScale, t)
                translationX = posX - sizePx / 2f
                translationY = posY - sizePx / 2f
                scaleX = sc
                scaleY = sc
                rotationZ = lerp(0f, flyer.spinDeg, t)
                alpha = if (t < 0.8f) 1f else lerp(1f, 0f, (t - 0.8f) / 0.2f)
            },
    )
}
