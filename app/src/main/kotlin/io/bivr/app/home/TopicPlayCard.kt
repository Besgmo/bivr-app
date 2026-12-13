package io.bivr.app.home

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import io.bivr.core.ui.tokens.shaders.StickerOutlineTransformation
import io.bivr.core.ui.tokens.GeistFontFamily
import io.bivr.core.ui.tokens.SmoothCornerShape
import kotlinx.coroutines.launch

/** Continuous 32dp corners (full Figma-style smoothing) shared by topic cards. */
val TopicCardShape = SmoothCornerShape(32.dp, smoothing = 1f)

/** The largest the sticker gets drawn; the card itself takes [StickerShare] of its width. */
private val StickerSize = 80.dp
private const val StickerShare = 0.46f
private val StickerSink = 8.dp
private val StickerOutline = 4.dp
private const val StickerTiltDeg = -8f

/**
 * Shared visual + interaction frame for every topic card (the "+ add" card and
 * the Play card). The only differences callers pass in are the [chipText] (e.g.
 * "+12 слів" vs "2 хвилини"), the [trailing] button (toggle vs Play) and the
 * tap behaviour — so there's a SINGLE card component, not two.
 *
 * Press gives a springy scale; the **haptic + [onTap] fire only on a confirmed
 * tap (release)**, never on a touch that turns into a scroll — so scrolling past
 * the grid doesn't buzz.
 */
@Composable
fun TopicCardFrame(
    title: String,
    chipText: String,
    chipTextColor: Color,
    gradient: List<Long>,
    imageUrl: String?,
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    tappable: Boolean = true,
    dimmed: Boolean = false,
    lighten: Float = 0f,
    onStickerCenter: (Offset) -> Unit = {},
    onTap: () -> Unit = {},
) {
    val outlinePx = with(LocalDensity.current) { StickerOutline.toPx() }
    val stickerPx = with(LocalDensity.current) { StickerSize.roundToPx() }
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val onTapState = rememberUpdatedState(onTap)
    val lightenAnim by animateFloatAsState(
        targetValue = lighten,
        animationSpec = tween(220),
        label = "card-lighten",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = if (dimmed) 0.5f else 1f
            }
            .aspectRatio(1f)
            .clip(TopicCardShape)
            .background(Brush.verticalGradient(gradient.map { Color(it) }))
            .border(3.dp, Color.White.copy(alpha = 0.4f), TopicCardShape)
            .then(
                if (!tappable) Modifier
                else Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            scope.launch {
                                scale.animateTo(0.95f, tween(110, easing = FastOutSlowInEasing))
                            }
                            val released = tryAwaitRelease()
                            scope.launch {
                                scale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 320f))
                            }
                            // Only a real tap (not a scroll) buzzes + acts.
                            if (released) {
                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                onTapState.value()
                            }
                        },
                    )
                },
            ),
    ) {
        if (lightenAnim > 0f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.White.copy(alpha = lightenAnim)),
            )
        }

        if (imageUrl != null) {
            AsyncImage(
                model = ImageRequest.Builder(view.context)
                    .data(imageUrl)
                    .size(coil3.size.Size.ORIGINAL)
                    .crossfade(true)
                    .transformations(StickerOutlineTransformation(outlineWidthPx = outlinePx, fitPx = stickerPx))
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    // A share of the card, so a narrower card never has its title covered.
                    .fillMaxWidth(StickerShare)
                    .aspectRatio(1f)
                    .offset(x = -StickerSink, y = StickerSink)
                    .graphicsLayer { rotationZ = StickerTiltDeg }
                    .onGloballyPositioned { onStickerCenter(it.boundsInRoot().center) },
            )
        }

        Column(
            modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color.Black.copy(alpha = 0.1f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = chipText,
                    color = chipTextColor,
                    fontFamily = GeistFontFamily,
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                color = Color.Black,
                fontFamily = GeistFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                lineHeight = 21.sp,
                letterSpacing = (-0.4).sp,
            )
        }

        Box(modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
            trailing()
        }
    }
}

/**
 * Topic card with a **Play** action — reuses [TopicCardFrame]. Shown on the home
 * grid once the daily session is done, and on the session-complete screen.
 */
@Composable
fun TopicPlayCard(
    title: String,
    imageUrl: String?,
    minutes: Int,
    scheme: TopicCardScheme,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopicCardFrame(
        title = title,
        chipText = androidx.compose.ui.res.pluralStringResource(
            io.bivr.app.R.plurals.minutes, minutes, minutes,
        ),
        chipTextColor = Color(scheme.chipText),
        gradient = scheme.gradient,
        imageUrl = imageUrl,
        trailing = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color.Black.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color(scheme.chipText),
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        modifier = modifier,
        onTap = onPlay,
    )
}
