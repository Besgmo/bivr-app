package io.bivr.app.home

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import io.bivr.app.R
import io.bivr.core.ui.organisms.FlyingStickerActor
import io.bivr.core.ui.organisms.HomeBreathingBackdrop
import io.bivr.core.ui.organisms.StickerFlyer
import io.bivr.core.ui.organisms.StuckSticker
import io.bivr.core.ui.organisms.computeStickerPlacement
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.GeistFontFamily
import io.bivr.core.ui.tokens.shaders.StickerOutlineTransformation
import kotlin.math.absoluteValue
import kotlin.math.sign
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NewHomeScreen(
    onStartChallenge: () -> Unit,
    onStartReview: () -> Unit = {},
    onStartTopic: (String) -> Unit = {},
    onNavigateStake: () -> Unit = {},
    onNavigateAchievements: () -> Unit = {},
    onNavigateSettings: () -> Unit = {},
    pageIndicator: () -> Float = { 1f },
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    val densityVal = density.density
    val gluedOutlinePx = with(density) { 3.dp.toPx() }

    LaunchedEffect(Unit) { viewModel.refresh() }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BivrPalette.Surface),
    ) {
        val flyers = remember { mutableStateListOf<StickerFlyer>() }
        var flyerSeq by remember { mutableLongStateOf(0L) }
        var lastFlyAt by remember { mutableLongStateOf(0L) }
        val arrivedSlugs = remember { mutableStateListOf<String>() }
        var stickersAreaCenter by remember { mutableStateOf(Offset.Zero) }
        var numbersBlockSize by remember { mutableStateOf(IntSize.Zero) }
        val gluedStickers = remember { mutableStateMapOf<String, StuckSticker>() }

        LaunchedEffect(state.topics, flyers.size) {
            val addedSlugs = state.topics.filter { it.added }.map { it.slug }.toSet()
            val flyingSlugs = flyers.map { it.slug }.toSet()
            addedSlugs.forEach { slug ->
                if (slug !in arrivedSlugs && slug !in flyingSlugs) arrivedSlugs.add(slug)
            }
            arrivedSlugs.removeAll { it !in addedSlugs }
        }

        LaunchedEffect(state.topics, numbersBlockSize, densityVal) {
            if (numbersBlockSize == IntSize.Zero) return@LaunchedEffect
            val addedSlugs = state.topics.filter { it.added }.map { it.slug }.toSet()
            gluedStickers.keys.toList().forEach { slug ->
                if (slug !in addedSlugs) gluedStickers.remove(slug)
            }
            state.topics.filter { it.added && !gluedStickers.containsKey(it.slug) }.forEach { topic ->
                val placed = computeStickerPlacement(
                    slug = topic.slug,
                    imageUrl = topic.exampleImageUrl,
                    areaSize = numbersBlockSize,
                    existing = gluedStickers.values.toList(),
                    densityVal = densityVal,
                    avoidCenterText = true,
                )
                gluedStickers[topic.slug] = placed.copy(scale = 0.65f + Random.nextFloat() * 0.06f)
            }
        }

        HomeBreathingBackdrop(
            modifier = Modifier
                .fillMaxWidth()
                .height(maxHeight * 0.48f),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = navBottom + 24.dp),
        ) {
            Spacer(Modifier.height(statusBarTop + 16.dp))

            HomeHeader(
                unlockedAchievementsCount = state.unlockedAchievementsCount,
                onNavigateAchievements = onNavigateAchievements,
                onNavigateSettings = onNavigateSettings,
                onNavigateStake = onNavigateStake,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onGloballyPositioned {
                        stickersAreaCenter = it.boundsInRoot().center
                        numbersBlockSize = it.size
                    },
                contentAlignment = Alignment.Center,
            ) {
                arrivedSlugs.forEach { slug ->
                    val sticker = gluedStickers[slug]
                    if (sticker != null && sticker.imageUrl != null) {
                        val req = remember(sticker.imageUrl, gluedOutlinePx) {
                            ImageRequest.Builder(context)
                                .data(sticker.imageUrl)
                                .crossfade(false)
                                .transformations(StickerOutlineTransformation(outlineWidthPx = gluedOutlinePx))
                                .build()
                        }
                        AsyncImage(
                            model = req,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(120.dp)
                                .graphicsLayer {
                                    translationX = sticker.offsetX * densityVal
                                    translationY = sticker.offsetY * densityVal
                                    rotationZ = sticker.rotation
                                    scaleX = sticker.scale
                                    scaleY = sticker.scale
                                },
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = stringResource(R.string.home_tasks_today),
                        color = Color.Black.copy(alpha = 0.6f),
                        fontFamily = GeistFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${state.progressPercent}%",
                        color = Color.Black,
                        fontFamily = GeistFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 64.sp,
                        letterSpacing = (-2).sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                contentAlignment = Alignment.Center,
            ) {
                if (state.topics.isNotEmpty()) {
                    val virtualCount = Int.MAX_VALUE
                    val initialPage = (virtualCount / 2) - ((virtualCount / 2) % state.topics.size)
                    val pagerState = rememberPagerState(
                        initialPage = initialPage,
                        pageCount = { virtualCount },
                    )
                    val fling = PagerDefaults.flingBehavior(
                        state = pagerState,
                        snapAnimationSpec = spring(dampingRatio = 0.75f, stiffness = 50f),
                    )
                    val scope = rememberCoroutineScope()

                    LaunchedEffect(pagerState.isScrollInProgress) {
                        if (!pagerState.isScrollInProgress) {
                            while (true) {
                                delay(4000L)
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = pagerState.currentPage + 1,
                                        animationSpec = spring(dampingRatio = 0.75f, stiffness = 50f),
                                    )
                                }
                            }
                        }
                    }

                    val swoopEasing = remember { CubicBezierEasing(0.2f, 0.8f, 0.2f, 1.0f) }

                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 64.dp, vertical = 32.dp),
                        flingBehavior = fling,
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight(),
                    ) { page ->
                        val actualPage = page % state.topics.size
                        val topic = state.topics[actualPage]
                        val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                        val absOffset = pageOffset.absoluteValue

                        val scale = 1f - (absOffset * 0.15f).coerceAtMost(0.3f)
                        val alpha = 1f - (absOffset * 0.1f).coerceAtMost(0.2f)
                        val rotationZ = -pageOffset * 10f
                        val dimFactor = (absOffset * 0.4f).coerceIn(0f, 0.6f)

                        TopicCard3D(
                            topic = topic,
                            onToggle = { viewModel.toggleTopic(topic.slug) },
                            onAddFly = { imageUrl, start ->
                                val now = System.currentTimeMillis()
                                if (imageUrl != null && stickersAreaCenter != Offset.Zero && now - lastFlyAt >= 110L) {
                                    lastFlyAt = now
                                    val placed = computeStickerPlacement(
                                        slug = topic.slug,
                                        imageUrl = imageUrl,
                                        areaSize = numbersBlockSize,
                                        existing = gluedStickers.values.toList(),
                                        densityVal = densityVal,
                                        avoidCenterText = true,
                                    ).copy(scale = 0.65f + Random.nextFloat() * 0.06f)
                                    gluedStickers[topic.slug] = placed

                                    val finalOffset = stickersAreaCenter +
                                        Offset(placed.offsetX * densityVal, placed.offsetY * densityVal)
                                    flyers += StickerFlyer(
                                        id = (flyerSeq++).toString(),
                                        slug = topic.slug,
                                        imageUrl = imageUrl,
                                        start = start,
                                        arcLift = 0.7f + Random.nextFloat() * 1.0f,
                                        lateral = (Random.nextFloat() - 0.5f) * 180f,
                                        spinDeg = placed.rotation,
                                        stiffness = 110f + Random.nextFloat() * 90f,
                                        targetOffset = finalOffset,
                                        targetScale = placed.scale,
                                    )
                                }
                            },
                            dimFactor = dimFactor,
                            modifier = Modifier
                                .zIndex(1f - absOffset)
                                .graphicsLayer {
                                    this.scaleX = scale
                                    this.scaleY = scale
                                    this.alpha = alpha
                                    this.rotationZ = rotationZ

                                    val safeOffset = absOffset.coerceIn(0f, 1f)
                                    val offsetDiff = swoopEasing.transform(safeOffset) - safeOffset
                                    val restingParallaxX = pageOffset * 40f * densityVal
                                    val swoopTranslationX = -sign(pageOffset) * offsetDiff * 60f * densityVal

                                    this.translationX = restingParallaxX + swoopTranslationX
                                    this.translationY = absOffset * 20f * densityVal
                                    this.cameraDistance = 12f * densityVal
                                },
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Button(
                    onClick = onStartChallenge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(color = BivrPalette.Ink, shape = RoundedCornerShape(32.dp)),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_estimated_minutes, state.estimatedMinutes),
                        color = Color.White,
                        fontFamily = GeistFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Button(
                    onClick = onNavigateStake,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(color = BivrPalette.SettingsPurple, shape = RoundedCornerShape(28.dp)),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(
                        text = stringResource(R.string.stake_title),
                        color = Color.White,
                        fontFamily = GeistFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
            }
        }

        flyers.forEach { flyer ->
            key(flyer.id) {
                FlyingStickerActor(
                    flyer = flyer,
                    onArrived = { arrivedSlugs.add(flyer.slug) },
                    onFinished = { flyers.remove(flyer) },
                )
            }
        }
    }
}
