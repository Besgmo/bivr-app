package io.bivr.app.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import io.bivr.app.R
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.atoms.PageDots
import io.bivr.core.ui.organisms.HomeBreathingBackdrop
import io.bivr.core.ui.tokens.shaders.StickerOutlineTransformation
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.GeistFontFamily
import kotlin.random.Random

/**
 * Home / landing screen (Figma node 245:965).
 *
 *  - Circular green gradient header occupying ~40% of the screen, fading into
 *    the grey page.
 *  - Greeting (time-of-day) at the top + settings button.
 *  - Daily challenge anchored toward the bottom of the header: progress %,
 *    title, and a hug-width "glass" play pill with a time estimate.
 *  - Topic cards below: word count + name + example sticker.
 */
@Composable
fun HomeScreen(
    onStartChallenge: () -> Unit,
    onStartReview: () -> Unit = {},
    onStartTopic: (String) -> Unit = {},
    onNavigateAchievements: () -> Unit = {},
    onNavigateSettings: () -> Unit = {},
    onNavigateStake: () -> Unit = {},
    /** Live pager position (0 = achievements, 1 = home, 2 = settings) — dots. */
    pageIndicator: () -> Float = { 1f },
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Re-fetch each time Home re-enters composition (e.g. back from the game),
    // so progress % and the "not started" grid reflect what was just learned.
    LaunchedEffect(Unit) { viewModel.refresh() }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BivrPalette.Surface),
    ) {
        // The green gradient ([HomeGradientBackdrop]) is its own element below; the
        // header content (greeting → challenge → dots) sits over it, content-sized.

        // "Fly to the Play button" choreography: adding a topic launches a copy
        // of its sticker that arcs up into the Play pill. We track the pill's
        // centre (the target) and a list of in-flight stickers, both in root
        // coordinates so the overlay can position them absolutely.
        var playTarget by remember { mutableStateOf(Offset.Zero) }
        val flyers = remember { mutableStateListOf<Flyer>() }
        var flyerSeq by remember { mutableLongStateOf(0L) }
        // Bumped each time a flyer lands, so the Play pill can pop on impact.
        var landPulse by remember { mutableIntStateOf(0) }
        // Rate-limit the VISUAL flyers so spamming a card doesn't machine-gun
        // stickers (the add itself still happens on every tap).
        var lastFlyAt by remember { mutableLongStateOf(0L) }

        HomeBreathingBackdrop(
            modifier = Modifier
                .fillMaxWidth()
                .height(maxHeight * 0.48f),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, _ -> }
                }
                .padding(bottom = navBottom + 24.dp),
        ) {
            // ── Header region (sits over the green gradient backdrop) ─────────
            Column(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Spacer(Modifier.height(statusBarTop + 16.dp))

                HomeHeader(
                    unlockedAchievementsCount = state.unlockedAchievementsCount,
                    onNavigateAchievements = onNavigateAchievements,
                    onNavigateSettings = onNavigateSettings,
                    onNavigateStake = onNavigateStake
                )

                Spacer(Modifier.height(24.dp))

                ChallengeBlock(
                    progressPercent = state.progressPercent,
                    minutes = state.estimatedMinutes,
                    canPlay = state.canPlay,
                    canReview = state.canReview,
                    onPlayPositioned = { playTarget = it },
                    landPulse = landPulse,
                    onStart = {
                        // Pressing Play commits the draft selection so it
                        // persists past app restarts.
                        viewModel.commitSelection()
                        onStartChallenge()
                    },
                    onReview = onStartReview,
                )

                // Dots sit just below the challenge. The header used to be pinned
                // to 44% of the screen and overflowed on taller content, which
                // pushed the dots down into the topic list ("lost" them).
                Spacer(Modifier.height(20.dp))

                // Page dots wrapped in an iOS-style frosted capsule.
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.25f))
                        .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    PageDots(count = 3, position = pageIndicator)
                }

                Spacer(Modifier.height(10.dp))
            }

            Spacer(Modifier.height(8.dp))

            // Before the daily session is done → "+ add topic" grid; once it's
            // done → quick-play cards (tap a topic to play a bonus mini-session).
            Text(
                text = stringResource(
                    if (state.canPlay) R.string.home_add_to_task else R.string.home_quick_topics,
                ),
                color = Color.Black,
                fontFamily = GeistFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )

            Spacer(Modifier.height(16.dp))

            if (state.canPlay) {
                TopicGrid(
                    topics = state.topics,
                    onToggle = viewModel::toggleTopic,
                    onAddFly = { imageUrl, start ->
                        val now = System.currentTimeMillis()
                        // Only animate real adds with an image + known target, and no
                        // faster than [FlySpawnGapMs] so rapid taps don't machine-gun.
                        if (imageUrl != null && playTarget != Offset.Zero &&
                            now - lastFlyAt >= FlySpawnGapMs
                        ) {
                            lastFlyAt = now
                            flyers += Flyer(
                                id = flyerSeq++,
                                imageUrl = imageUrl,
                                start = start,
                                arcLift = 0.7f + Random.nextFloat() * 1.0f,
                                lateral = (Random.nextFloat() - 0.5f) * 2f * 90f,
                                spinDeg = (Random.nextFloat() - 0.5f) * 2f * 45f,
                                stiffness = 110f + Random.nextFloat() * 90f,
                            )
                        }
                    },
                )
            } else {
                PlayTopicGrid(
                    topics = state.topics.filter { !it.isBase },
                    onPlay = onStartTopic,
                )
            }
        }

        // Overlay layer (above the scrolling content) — the in-flight stickers.
        flyers.forEach { flyer ->
            key(flyer.id) {
                FlyingSticker(
                    flyer = flyer,
                    target = playTarget,
                    onArrived = { landPulse++ }, // pop the pill on impact
                    onFinished = { flyers.remove(flyer) },
                )
            }
        }
    }
}


@Composable
private fun ChallengeBlock(
    progressPercent: Int,
    minutes: Int,
    canPlay: Boolean,
    canReview: Boolean,
    onPlayPositioned: (Offset) -> Unit,
    landPulse: Int,
    onStart: () -> Unit,
    onReview: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Subtitle on top (small) — original position.
        Text(
            text = stringResource(R.string.home_today_task),
            color = Color.Black.copy(alpha = 0.6f),
            fontFamily = GeistFontFamily,
            fontSize = 16.sp,
        )
        Spacer(Modifier.height(8.dp))
        // Title below (big) — the progress %. Geist (Cyrillic-capable) so
        // "Завершено 100%" stays one typeface (Instrument Sans has no Cyrillic).
        Text(
            text = stringResource(R.string.home_completed_percent, progressPercent),
            color = Color.Black,
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 40.sp,
            letterSpacing = (-0.8).sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(40.dp))
        val positioned = Modifier.onGloballyPositioned { onPlayPositioned(it.boundsInRoot().center) }
        // Play is always in the same spot — just enabled before the daily session
        // is done, disabled once it is.
        val playText = if (progressPercent == 100) {
            stringResource(R.string.home_play_completed)
        } else {
            pluralStringResource(R.plurals.minutes, minutes, minutes)
        }
        PlayPill(
            text = playText,
            enabled = canPlay,
            onClick = onStart,
            landPulse = landPulse,
            modifier = positioned,
        )
        // Reserve the "repeat words" action's height ALWAYS, so it appearing in
        // the done-state never shifts the dots (or anything) below — the title,
        // button and dots keep fixed gaps in every scenario.
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier.height(ReplaySlotHeight),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (!canPlay && canReview) ReplayTextButton(onClick = onReview)
        }
    }
}

/** Secondary "repeat words" text action — sits under the disabled Play once the
 *  day's new words are done. */
@Composable
private fun ReplayTextButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = null,
            tint = BivrPalette.Ink,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.home_replay_label),
            color = BivrPalette.Ink,
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
        )
    }
}

/**
 * Hug-width "huge" play button — uses [BivrHeroButton] for the tap-anchored
 * scale animation + haptics, with a frosted-glass gradient rim over the dark
 * fill and a play icon + time-estimate label.
 */
@Composable
private fun PlayPill(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    landPulse: Int,
    modifier: Modifier = Modifier,
) {
    // Quick micro-pop when a flying sticker lands in the pill. Impulse-style:
    // snap to the peak and spring back, so closely-spaced landings each give a
    // crisp punch instead of fighting a half-finished ramp (no jitter).
    val bump = remember { Animatable(1f) }
    LaunchedEffect(landPulse) {
        if (landPulse > 0) {
            bump.snapTo(1.07f)
            bump.animateTo(1f, animationSpec = spring(dampingRatio = 0.45f, stiffness = 550f))
        }
    }
    BivrHeroButton(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer {
                scaleX = bump.value
                scaleY = bump.value
            }
            .height(64.dp),
        enabled = enabled,
        shape = CircleShape,
        color = BivrPalette.Ink,
        contentPadding = PaddingValues(horizontal = 52.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            color = Color.White,
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
        )
    }
}

/** Grid of quick-play topic cards — shown on home once the daily session is
 *  done. Tap a card to play a short bonus mini-session of that topic. */
@Composable
private fun PlayTopicGrid(
    topics: List<TopicCard>,
    onPlay: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        topics.chunked(2).forEach { rowTopics ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                rowTopics.forEach { topic ->
                    TopicPlayCard(
                        title = topic.title,
                        imageUrl = topic.exampleImageUrl,
                        minutes = topic.minutes,
                        scheme = topic.scheme,
                        onPlay = { onPlay(topic.slug) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowTopics.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TopicGrid(
    topics: List<TopicCard>,
    onToggle: (String) -> Unit,
    onAddFly: (imageUrl: String?, start: Offset) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        topics.chunked(2).forEach { rowTopics ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                rowTopics.forEach { topic ->
                    TopicCardView(
                        topic = topic,
                        modifier = Modifier.weight(1f),
                        onToggle = { onToggle(topic.slug) },
                        onAdd = { stickerCenter -> onAddFly(topic.exampleImageUrl, stickerCenter) },
                    )
                }
                // Keep a lone card half-width instead of stretching it full.
                if (rowTopics.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** One in-flight sticker copy: where it launched from, which image, plus
 *  per-flight randomness so repeats of the same card look different. */
private data class Flyer(
    val id: Long,
    val imageUrl: String,
    val start: Offset,
    /** Arc-height multiplier (× sticker size). */
    val arcLift: Float,
    /** Sideways drift of the control point, px (± for left/right). */
    val lateral: Float,
    /** Total rotation over the flight, degrees (± for either spin). */
    val spinDeg: Float,
    /** Spring stiffness driving the flight progress. */
    val stiffness: Float,
)

/**
 * A copy of a topic card's sticker that arcs up into the Play pill when the
 * topic is added, then shrinks and fades as it "lands". Positioned absolutely in
 * the screen's root space via [graphicsLayer] translation; the card's own
 * sticker is untouched — this is purely a celebratory overlay.
 *
 * The flight is a quadratic Bézier (lifted control point → it swoops upward) and
 * the progress is spring-driven for a lively, eased launch-and-settle.
 */
@Composable
private fun FlyingSticker(
    flyer: Flyer,
    target: Offset,
    onArrived: () -> Unit,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = with(density) { FlyingStickerSize.toPx() }
    val outlinePx = with(density) { FlyingStickerOutline.toPx() }

    val progress = remember(flyer.id) { Animatable(0f) }
    LaunchedEffect(flyer.id) {
        var arrived = false
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = flyer.stiffness),
        ) {
            // Pop the button the instant the sticker reaches it — i.e. when the
            // progress first hits the target, NOT when the spring finishes
            // settling afterwards (which lands a beat late).
            if (!arrived && value >= ArrivalThreshold) {
                arrived = true
                onArrived()
            }
        }
        if (!arrived) onArrived()
        onFinished()
    }

    val t = progress.value.coerceIn(0f, 1f)
    // Control point lifted above the higher endpoint (+ random sideways drift)
    // → each flight swoops upward on its own curved path.
    val control = Offset(
        x = (flyer.start.x + target.x) / 2f + flyer.lateral,
        y = minOf(flyer.start.y, target.y) - sizePx * flyer.arcLift,
    )
    val pos = quadraticBezier(flyer.start, control, target, t)
    val scale = lerp(1f, 0.22f, t)
    // Hold full opacity, fade out over the last stretch as it "lands".
    val alpha = if (t < 0.8f) 1f else lerp(1f, 0f, (t - 0.8f) / 0.2f)

    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(flyer.imageUrl)
            .crossfade(false)
            .transformations(StickerOutlineTransformation(outlineWidthPx = outlinePx))
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .size(FlyingStickerSize)
            .graphicsLayer {
                // Centre the image on `pos` (it's laid out at the root origin).
                translationX = pos.x - sizePx / 2f
                translationY = pos.y - sizePx / 2f
                scaleX = scale
                scaleY = scale
                rotationZ = lerp(0f, flyer.spinDeg, t)
                this.alpha = alpha
            },
    )
}

/** Quadratic Bézier point at [t] (0..1) for control points [p0]→[p1]→[p2]. */
private fun quadraticBezier(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val u = 1f - t
    return Offset(
        x = u * u * p0.x + 2f * u * t * p1.x + t * t * p2.x,
        y = u * u * p0.y + 2f * u * t * p1.y + t * t * p2.y,
    )
}

/** Reserved height for the "repeat words" action so it never shifts the dots. */
private val ReplaySlotHeight = 40.dp

private val FlyingStickerSize = 120.dp
private val FlyingStickerOutline = 5.dp

/** Progress at which the sticker counts as "arrived" — fires the button pop
 *  on visual impact, ahead of the spring's overshoot-and-settle tail. */
private const val ArrivalThreshold = 0.78f

/** Minimum gap between visual flyers, so rapid card-tapping stays calm. */
private const val FlySpawnGapMs = 110L
