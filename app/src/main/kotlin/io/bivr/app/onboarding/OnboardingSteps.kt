package io.bivr.app.onboarding

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import io.bivr.app.R
import io.bivr.app.home.TopicCard
import io.bivr.app.home.TopicCard3D
import io.bivr.core.ui.molecules.RulerSlider
import io.bivr.core.ui.organisms.FlyingStickerActor
import io.bivr.core.ui.organisms.MorphingBreathingBackdrop
import io.bivr.core.ui.organisms.StickerFlyer
import io.bivr.core.ui.organisms.StuckSticker
import io.bivr.core.ui.organisms.computeStickerPlacement
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import io.bivr.core.ui.tokens.GeistFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.zIndex

/** The title block of the topic step with its top gap. */
private const val TitleSpaceDp = 270
private val NavBarSpace = 92.dp

@Composable
fun TopicStep(
    availableTopics: List<TopicCard>,
    alreadySelectedTopics: Set<String>,
    onTopicSelected: (String) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    // True when arriving via the language→topic flag flight, which already
    // warmed the gradient — so we skip the warmth morph and go straight to text.
    prewarmed: Boolean = false,
) {
    val context = LocalContext.current
    val densityVal = LocalDensity.current.density
    val transitionScope = rememberCoroutineScope()

    // Choreography: gradient warms stop-by-stop → text fades in → cards reveal
    // (centre first, then sides). On leaving, it plays back: cards out, then text.
    val warmth = remember { Animatable(if (prewarmed) 1f else 0f) }
    var contentVisible by remember { mutableStateOf(false) }
    val cardsReveal = remember { Animatable(0f) }
    val contentAlpha by animateFloatAsState(
        targetValue = if (contentVisible) 1f else 0f,
        animationSpec = tween(360),
        label = "topic_content_alpha",
    )

    LaunchedEffect(Unit) {
        // Forward (via the flag flight) the gradient is already warm; only morph
        // it here when entering some other way (e.g. back from the words step).
        if (!prewarmed) {
            delay(120)
            warmth.animateTo(1f, tween(720))
        }
        contentVisible = true
        BivrHaptics.onboardingClick(context)
        delay(140)

        launch {
            // "Chick chick chick" for the 3 main cards arriving smoothly
            delay(600)
            BivrHaptics.onboardingClick(context)
            delay(300)
            BivrHaptics.onboardingClick(context)
            delay(300)
            BivrHaptics.onboardingClick(context)
        }

        cardsReveal.animateTo(1f, tween(1200, easing = androidx.compose.animation.core.LinearEasing))
    }

    // Play the screen out before navigating: the cards fly back out to the LEFT
    // in reverse order, the gradient cools warm → green, then the text fades.
    fun exitThen(action: () -> Unit) {
        transitionScope.launch {
            launch { warmth.animateTo(0f, tween(560)) }
            cardsReveal.animateTo(0f, tween(420))
            contentVisible = false
            delay(220)
            action()
        }
    }

    val displayTopics = remember(availableTopics, alreadySelectedTopics) {
        availableTopics.map { topic -> 
            topic.copy(added = topic.slug in alreadySelectedTopics) 
        }
    }

    // Stickers state
    val flyingStickers = remember { mutableStateListOf<StickerFlyer>() }
    val arrivedSlugs = remember { mutableStateListOf<String>() }
    val gluedStickers = remember { mutableStateMapOf<String, StuckSticker>() }
    var stickersAreaSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    var stickersAreaCenter by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(alreadySelectedTopics, stickersAreaSize, displayTopics) {
        // Remove stickers for topics that were de-selected.
        val removedSlugs = arrivedSlugs.filter { it !in alreadySelectedTopics }
        removedSlugs.forEach { slug ->
            arrivedSlugs.remove(slug)
            gluedStickers.remove(slug)
            flyingStickers.removeAll { it.slug == slug }
        }
        // Re-entering the screen: topics added earlier are still selected, but
        // their stickers were lost with the screen state — glue them straight on
        // (no fly). Live taps already set gluedStickers via onAddFly, so they're
        // skipped here.
        if (stickersAreaSize != androidx.compose.ui.unit.IntSize.Zero) {
            alreadySelectedTopics.forEach { slug ->
                if (slug !in arrivedSlugs && gluedStickers[slug] == null) {
                    val imageUrl = displayTopics.firstOrNull { it.slug == slug }?.exampleImageUrl
                    if (imageUrl != null) {
                        gluedStickers[slug] = computeStickerPlacement(
                            slug = slug,
                            imageUrl = imageUrl,
                            areaSize = stickersAreaSize,
                            existing = gluedStickers.values.toList(),
                            densityVal = densityVal,
                            avoidCenterText = false,
                        )
                        arrivedSlugs.add(slug)
                    }
                }
            }
        }
    }

    // What is left for the cards under the title and above the buttons.
    val pagerMaxHeight = (LocalConfiguration.current.screenHeightDp - TitleSpaceDp).dp - NavBarSpace

    Box(modifier = Modifier.fillMaxSize()) {
        MorphingBreathingBackdrop(progress = { 1f }, warmth = { warmth.value })

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 80.dp)
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                OnboardingTitle(
                    title = stringResource(R.string.onboarding_topic_title),
                    description = stringResource(R.string.onboarding_topic_subtitle)
                )
            }
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onGloballyPositioned { 
                        stickersAreaSize = it.size
                        stickersAreaCenter = it.boundsInRoot().center
                    },
                contentAlignment = Alignment.Center
            ) {
                arrivedSlugs.forEach { slug ->
                    val sticker = gluedStickers[slug]
                    if (sticker != null && sticker.imageUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(sticker.imageUrl)
                                .crossfade(false)
                                .transformations(io.bivr.core.ui.tokens.shaders.StickerOutlineTransformation(
                                    outlineWidthPx = with(LocalDensity.current) { 3.dp.toPx() }
                                ))
                                .build(),
                            contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                            modifier = Modifier
                                .size(120.dp)
                                .graphicsLayer {
                                    translationX = sticker.offsetX * densityVal
                                    translationY = sticker.offsetY * densityVal
                                    rotationZ = sticker.rotation
                                    scaleX = sticker.scale
                                    scaleY = sticker.scale
                                }
                        )
                    }
                }
            }
            
            if (displayTopics.isNotEmpty()) {
                val virtualCount = Int.MAX_VALUE
                val initialPage = (virtualCount / 2) - ((virtualCount / 2) % displayTopics.size)
                val pagerState = androidx.compose.foundation.pager.rememberPagerState(
                    initialPage = initialPage,
                    pageCount = { virtualCount }
                )
                
                val fling = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = 0.75f,
                        stiffness = 50f
                    )
                )

                val scope = rememberCoroutineScope()
                
                LaunchedEffect(pagerState.isScrollInProgress) {
                    if (!pagerState.isScrollInProgress) {
                        while(true) {
                            kotlinx.coroutines.delay(4000L)
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page = pagerState.currentPage + 1,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = 0.75f,
                                        stiffness = 50f
                                    )
                                )
                            }
                        }
                    }
                }
                
                var lastFlyAt by remember { mutableLongStateOf(0L) }
                
                androidx.compose.foundation.pager.HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 64.dp, vertical = 16.dp),
                    flingBehavior = fling,
                    modifier = Modifier.fillMaxWidth().heightIn(max = pagerMaxHeight).wrapContentHeight()
                ) { page ->
                    val actualPage = page % displayTopics.size
                    val topic = displayTopics[actualPage]
                    val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                    val absOffset = kotlin.math.abs(pageOffset)
                    
                    val scale = 1f - (absOffset * 0.15f).coerceAtMost(0.3f)
                    val alphaLayer = 1f - (absOffset * 0.1f).coerceAtMost(0.2f)
                    val rotationZ = -pageOffset * 10f
                    val dimFactor = (absOffset * 0.4f).coerceIn(0f, 0.6f)

                    TopicCard3D(
                        topic = topic,
                        dimFactor = dimFactor,
                        showWordCount = false,
                        fitHeight = true,
                        onToggle = { onTopicSelected(topic.slug) },
                        onAddFly = { imageUrl, startOffset ->
                            val now = System.currentTimeMillis()
                            if (imageUrl != null && stickersAreaSize != androidx.compose.ui.unit.IntSize.Zero && now - lastFlyAt >= 110L) {
                                lastFlyAt = now
                                BivrHaptics.onboardingClick(context)
                                val placement = computeStickerPlacement(
                                    slug = topic.slug,
                                    imageUrl = imageUrl,
                                    areaSize = stickersAreaSize,
                                    existing = gluedStickers.values.toList(),
                                    densityVal = densityVal,
                                    avoidCenterText = false,
                                )
                                gluedStickers[topic.slug] = placement
                                val finalOffset = Offset(
                                    stickersAreaCenter.x + placement.offsetX * densityVal,
                                    stickersAreaCenter.y + placement.offsetY * densityVal
                                )
                                
                                flyingStickers.add(
                                    StickerFlyer(
                                        id = java.util.UUID.randomUUID().toString(),
                                        imageUrl = imageUrl,
                                        slug = topic.slug,
                                        start = startOffset,
                                        arcLift = 0.7f + kotlin.random.Random.nextFloat() * 1.0f,
                                        lateral = (kotlin.random.Random.nextFloat() - 0.5f) * 2f * 90f,
                                        spinDeg = placement.rotation,
                                        stiffness = 110f + kotlin.random.Random.nextFloat() * 90f,
                                        targetOffset = finalOffset,
                                        targetScale = placement.scale
                                    )
                                )
                            }
                        },
                        modifier = Modifier
                            .zIndex(1f - absOffset)
                            .graphicsLayer {
                                this.scaleX = scale
                                this.scaleY = scale
                                
                                // Cards slide in one by one from left to right (Left card first, then Center, then Right)
                                val logicalIndex = 1f - pageOffset
                                val revealDelay = (logicalIndex * 0.25f).coerceIn(0f, 0.75f)
                                val localReveal = ((cardsReveal.value - revealDelay) / 0.5f).coerceIn(0f, 1f)
                                val easedReveal = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f).transform(localReveal)
                                
                                this.alpha = alphaLayer * easedReveal
                                this.rotationZ = rotationZ
                                
                                val safeOffset = absOffset.coerceIn(0f, 1f)
                                val easedOffset = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1.0f).transform(safeOffset)
                                val offsetDiff = easedOffset - safeOffset
                                
                                val restingParallaxX = pageOffset * 40f * densityVal
                                val swoopDir = -kotlin.math.sign(pageOffset)
                                val swoopTranslationX = swoopDir * offsetDiff * 60f * densityVal
                                
                                val normalTranslationX = restingParallaxX + swoopTranslationX
                                val startOffsetX = -1000f * densityVal // Fly in from the left side
                                
                                this.translationX = androidx.compose.ui.util.lerp(startOffsetX, normalTranslationX, easedReveal)
                                this.translationY = absOffset * 20f * densityVal
                                this.cameraDistance = 12f * densityVal
                            }
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(NavBarSpace))
        }

        // 2) Flying Stickers
        flyingStickers.forEach { sticker ->
            androidx.compose.runtime.key(sticker.id) {
                FlyingStickerActor(
                    flyer = sticker,
                    onArrived = {
                        arrivedSlugs.add(sticker.slug)
                        BivrHaptics.onboardingClick(context)
                    },
                    onFinished = {
                        flyingStickers.removeAll { it.id == sticker.id }
                    }
                )
            }
        }

        OnboardingNavBar(
            primaryText = stringResource(R.string.onboarding_continue),
            onPrimaryClick = {
                BivrHaptics.onboardingTransition(context)
                exitThen(onNext)
            },
            onBackClick = {
                BivrHaptics.onboardingStepChange(context)
                exitThen(onBack)
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
fun GoalsStep(
    currentWords: Int,
    onWordsChange: (Int) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    // The topic exit already cooled the gradient back to green; just fade the
    // text block + card + slider in.
    var contentVisible by remember { mutableStateOf(false) }
    val contentAlpha by animateFloatAsState(
        targetValue = if (contentVisible) 1f else 0f,
        animationSpec = tween(420),
        label = "goals_content_alpha",
    )

    LaunchedEffect(Unit) {
        delay(80)
        contentVisible = true
        BivrHaptics.onboardingClick(context)
    }

    val monthlyWords = currentWords * 30
    val nearestStep = listOf(5, 10, 15, 20, 25).minByOrNull { kotlin.math.abs(it - currentWords) } ?: 15
    val fact = when (nearestStep) {
        5 -> stringResource(R.string.onboarding_words_fact_5)
        10 -> stringResource(R.string.onboarding_words_fact_10)
        15 -> stringResource(R.string.onboarding_words_fact_15)
        20 -> stringResource(R.string.onboarding_words_fact_20)
        else -> stringResource(R.string.onboarding_words_fact_25)
    }

    // Card reacts to the slider: while the finger is on it the card grows and
    // leans toward the thumb; on release it springs back with a little thud.
    var sliderActive by remember { mutableStateOf(false) }
    val sliderFraction = ((currentWords - 5).toFloat() / 20f).coerceIn(0f, 1f)

    val cardScale by animateFloatAsState(
        targetValue = if (sliderActive) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 380f),
        label = "card_scale",
    )
    val cardTilt by animateFloatAsState(
        targetValue = if (sliderActive) -4f + 8f * sliderFraction else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 340f),
        label = "card_tilt",
    )
    var wasActive by remember { mutableStateOf(false) }
    LaunchedEffect(sliderActive) {
        if (wasActive && !sliderActive) BivrHaptics.onboardingClick(context)  // springs back
        wasActive = sliderActive
    }

    // ── Finish outro ─────────────────────────────────────────────────────────
    // On finish the text fades, then the buttons, then the card + ruler drop
    // away — each beat punctuated by a stronger haptic. Then the gradient morphs
    // down (green → warm, glow receding) and back up (warm → green, the home
    // palette), so home arrives already wearing its gradient.
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val screenHpx = with(density) {
        androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp.toPx()
    }
    var finishing by remember { mutableStateOf(false) }
    val morphProgress = remember { Animatable(1f) }
    val morphWarmth = remember { Animatable(0f) }
    // 0 → 1 during the final up-morph: converges the gradient's geometry + colour
    // to the *exact* home backdrop so home cross-fades in seamlessly.
    val morphHomeMatch = remember { Animatable(0f) }
    var titleOut by remember { mutableStateOf(false) }
    var navOut by remember { mutableStateOf(false) }
    var dropOut by remember { mutableStateOf(false) }

    val titleAlpha by animateFloatAsState(
        targetValue = if (titleOut) 0f else 1f,
        animationSpec = tween(260),
        label = "title_out",
    )
    val navAlpha by animateFloatAsState(
        targetValue = if (navOut) 0f else 1f,
        animationSpec = tween(220),
        label = "nav_out",
    )
    val dropFrac by animateFloatAsState(
        targetValue = if (dropOut) 1f else 0f,
        animationSpec = tween(560, easing = androidx.compose.animation.core.CubicBezierEasing(0.45f, 0f, 1f, 1f)),
        label = "drop_frac",
    )

    fun runOutro() {
        if (finishing) return
        finishing = true
        scope.launch {
            BivrHaptics.tick(context)
            titleOut = true
            delay(220)
            BivrHaptics.onboardingClick(context)
            navOut = true
            delay(200)
            BivrHaptics.onboardingDrop(context)
            dropOut = true
            delay(440)
            // Morph DOWN — glow recedes, green → warm.
            BivrHaptics.onboardingMorphDown(context)
            launch { morphWarmth.animateTo(1f, tween(1000, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
            morphProgress.animateTo(0f, tween(1000, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            delay(80)
            // Morph UP — glow flows back & settles, warm → green (home palette).
            // A single decelerating ease (no fast "collapse") so it eases to rest.
            BivrHaptics.onboardingMorph(context)
            val morphUpMs = 1700L
            launch { morphWarmth.animateTo(0f, tween(morphUpMs.toInt(), easing = androidx.compose.animation.core.LinearOutSlowInEasing)) }
            launch { morphHomeMatch.animateTo(1f, tween(morphUpMs.toInt(), easing = androidx.compose.animation.core.LinearOutSlowInEasing)) }
            launch { morphProgress.animateTo(1f, tween(morphUpMs.toInt(), easing = androidx.compose.animation.core.LinearOutSlowInEasing)) }
            // Bring home in right as the morph reaches its settle — a touch before
            // the very end, so it starts materialising as the gradient lands
            // rather than after a pause. GoalsStep stays composed through the
            // cross-fade, so the morph still finishes underneath, seamlessly.
            delay(morphUpMs - 200L)
            onNext()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MorphingBreathingBackdrop(
            progress = { morphProgress.value },
            warmth = { morphWarmth.value },
            homeMatch = { morphHomeMatch.value },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 80.dp)
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.graphicsLayer { alpha = titleAlpha }) {
                OnboardingTitle(
                    title = stringResource(R.string.onboarding_goals_title),
                    description = stringResource(R.string.onboarding_goals_subtitle),
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Centre calculator card — projected monthly words + a short fact.
            WordCalculatorCard(
                monthlyWords = monthlyWords,
                perMonthLabel = stringResource(R.string.onboarding_words_per_month),
                factText = fact,
                modifier = Modifier.graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                    rotationZ = cardTilt + dropFrac * 16f
                    translationY = dropFrac * screenHpx
                },
            )

            Spacer(modifier = Modifier.weight(1f))

            // Words ruler — pinned just above the bottom button. Drives the
            // card's grow/tilt reaction via onActiveChange.
            RulerSlider(
                title = stringResource(R.string.onboarding_goals_words_per_day),
                value = currentWords,
                onValueChange = onWordsChange,
                min = 5,
                max = 25,
                step = 1,
                labelEvery = 5,
                onActiveChange = { sliderActive = it },
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 116.dp)
                    .graphicsLayer { translationY = dropFrac * screenHpx },
            )
        }

        OnboardingNavBar(
            primaryText = stringResource(R.string.onboarding_goals_finish),
            onPrimaryClick = { runOutro() },
            onBackClick = {
                if (!finishing) {
                    BivrHaptics.onboardingClick(context)
                    onBack()
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { alpha = navAlpha },
        )
    }
}
