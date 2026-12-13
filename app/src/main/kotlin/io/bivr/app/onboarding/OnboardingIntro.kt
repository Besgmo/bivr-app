package io.bivr.app.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.ui.atoms.noOrphans
import io.bivr.core.ui.organisms.MorphingBreathingBackdrop
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.GeistFontFamily
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MorphPeak = 0.70f
private const val MorphForwardMs = 1300
private const val MorphBackMs = 760

private val LanguageFlags = listOf(
    R.drawable.flag_usa,
    R.drawable.flag_spain,
    R.drawable.flag_poland,
    R.drawable.flag_germany,
    R.drawable.flag_france,
    R.drawable.flag_ukraine,
)

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Combined splash + language step. The gradient morph is the star: it plays out
 * fully first, and only once it settles do the language elements come in — the
 * title and subtitle fade, the cards stagger up from below with a micro-tick
 * each. "Back" hides the language UI immediately, then reverses the morph.
 *
 * @param initialAtLanguage start already settled on the language layer (used
 *   when returning from a later step).
 */
@Composable
fun IntroScene(
    nativeLanguage: String,
    initialAtLanguage: Boolean,
    onReachedLanguage: () -> Unit,
    onBackToSplash: () -> Unit,
    onNext: (String) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val progress = remember { Animatable(if (initialAtLanguage) 1f else 0f) }
    var goingForward by remember { mutableStateOf(false) }
    // The text block appears the moment the morph finishes; the cards follow a
    // beat later, one after another.
    var languageRevealed by remember { mutableStateOf(initialAtLanguage) }
    var cardsRevealed by remember { mutableStateOf(initialAtLanguage) }
    
    val allLanguages = listOf(
        stringResource(R.string.onboarding_lang_english),
        stringResource(R.string.onboarding_lang_spanish),
        stringResource(R.string.onboarding_lang_polish),
        stringResource(R.string.onboarding_lang_german),
        stringResource(R.string.onboarding_lang_french),
        stringResource(R.string.onboarding_lang_ukrainian),
    )
    // Nobody learns the language the app already speaks to them: it would only
    // repeat itself, so it is left out of the choice.
    val offered = listOf("en", "es", "pl", "de", "fr", "uk")
        .withIndex()
        .filter { it.value != nativeLanguage }
    val languages = offered.map { allLanguages[it.index] }
    val languageCodes = offered.map { it.value }
    val flags = offered.map { LanguageFlags.getOrNull(it.index) }

    var selectedLanguage by remember { mutableStateOf<String?>(languages[0]) }
    
    var selectedCardBounds by remember { mutableStateOf<Rect?>(null) }
    val cardBoundsMap = remember { mutableStateMapOf<String, Rect>() }
    var primaryButtonBounds by remember { mutableStateOf<Rect?>(null) }
    val transitionProgress = remember { Animatable(0f) }
    val buttonScale = remember { Animatable(1f) }
    val isTransitioning = transitionProgress.isRunning || transitionProgress.value > 0f || buttonScale.isRunning
    val mainUiAlpha = (1f - transitionProgress.value * 3f).coerceIn(0f, 1f)

    val p = progress.value
    val splashAlpha = 1f - smoothstep(0f, 0.30f, p)
    val languageAlpha by animateFloatAsState(
        targetValue = if (languageRevealed) 1f else 0f,
        animationSpec = tween(340),
        label = "language_alpha",
    )
    val cardSlidePx = with(density) { 56.dp.toPx() }

    fun goForward() {
        if (progress.isRunning) return
        goingForward = true
        BivrHaptics.onboardingMorph(context)
        scope.launch {
            // Text fades in while the morph is *almost* done (its last ~220 ms),
            // so it's settled by the time the gradient lands.
            launch {
                delay((MorphForwardMs.toLong() - 220L).coerceAtLeast(0L))
                languageRevealed = true
            }
            progress.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = MorphForwardMs
                    0f at 0
                    MorphPeak at 950 with LinearOutSlowInEasing  // slow, visible stretch up
                    1f at MorphForwardMs with FastOutLinearInEasing  // fast collapse
                },
            )
            onReachedLanguage()
            // The instant the morph finishes, the cards begin rolling in.
            cardsRevealed = true
            languages.indices.forEach { i ->
                if (i > 0) delay(110)
                BivrHaptics.onboardingCardTick(context)
            }
        }
    }

    fun goBackToSplash() {
        if (progress.isRunning) return
        goingForward = false
        languageRevealed = false  // drop the UI before the gradient flows back
        cardsRevealed = false
        scope.launch {
            progress.animateTo(0f, tween(MorphBackMs, easing = FastOutSlowInEasing))
            onBackToSplash()
        }
    }

    // On the language layer, system-back returns to the splash; on the splash
    // there is nowhere further to go, so we simply consume the event.
    BackHandler(enabled = true) {
        if ((languageRevealed || p > 0.5f) && !progress.isRunning && !isTransitioning) goBackToSplash()
    }

    // As the chosen flag flies up (first half of the flight), the gradient
    // pre-warms green → warm, so the topic screen arrives already warm.
    val flightWarmth = (transitionProgress.value / 0.5f).coerceIn(0f, 1f)

    Box(modifier = Modifier.fillMaxSize()) {
        MorphingBreathingBackdrop(
            progress = { progress.value },
            warmth = { (transitionProgress.value / 0.5f).coerceIn(0f, 1f) },
        )

        // ── Splash layer ──────────────────────────────────────────────────
        if (splashAlpha > 0.02f) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = splashAlpha },
            ) {
                Spacer(modifier = Modifier.weight(1f))
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
                    Text(
                        text = stringResource(R.string.onboarding_splash_title).noOrphans(),
                        color = Color.Black,
                        fontFamily = GeistFontFamily,
                        fontSize = 32.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.onboarding_intro_subtitle),
                        color = Color.Black,
                        fontFamily = GeistFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal,
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                OnboardingBottomBar(
                    primaryText = stringResource(R.string.onboarding_continue),
                    onPrimaryClick = { goForward() },
                    onSecondaryClick = null,
                    primaryEnabled = splashAlpha > 0.9f,
                )
            }
        }

        if (transitionProgress.value > 0f && selectedCardBounds != null && primaryButtonBounds != null && selectedLanguage != null) {
            val selectedIndex = languages.indexOf(selectedLanguage)
            FlyingLanguageCard(
                name = selectedLanguage!!,
                flagRes = flags.getOrNull(selectedIndex),
                initialBounds = selectedCardBounds!!,
                targetBounds = primaryButtonBounds!!,
                progress = transitionProgress.value,
            )
        }

        // ── Language layer (revealed only after the morph) ────────────────
        if (languageAlpha > 0.02f) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 72.dp)
                    .graphicsLayer { alpha = languageAlpha },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp).graphicsLayer { alpha = mainUiAlpha }) {
                    Text(
                        text = stringResource(R.string.onboarding_language_title).noOrphans(),
                        color = Color.Black,
                        fontFamily = GeistFontFamily,
                        fontSize = 32.sp,
                        lineHeight = 42.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.onboarding_language_subtitle),
                        color = Color.Black,
                        fontFamily = GeistFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Scrolling list of languages — keeps the bottom buttons pinned.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    languages.forEachIndexed { index, lang ->
                        val cardAnim by animateFloatAsState(
                            targetValue = if (cardsRevealed) 1f else 0f,
                            animationSpec = tween(
                                durationMillis = 440,
                                delayMillis = if (cardsRevealed) index * 110 else 0,
                                easing = LinearOutSlowInEasing,
                            ),
                            label = "card_$index",
                        )

                        LanguageCard(
                            name = lang,
                            flagRes = flags.getOrNull(index),
                            isSelected = selectedLanguage == lang,
                            onClick = {
                                BivrHaptics.onboardingClick(context)
                                selectedLanguage = lang
                            },
                            modifier = Modifier
                                .graphicsLayer {
                                    translationY = (1f - cardAnim) * cardSlidePx
                                    alpha = cardAnim * (if (selectedLanguage == lang) (1f - transitionProgress.value * 5f).coerceIn(0f, 1f) else mainUiAlpha)
                                }
                                .onGloballyPositioned { coordinates ->
                                    cardBoundsMap[lang] = coordinates.boundsInRoot()
                                },
                        )
                    }
                }

                // Pinned bottom bar shared with the other onboarding steps.
                OnboardingNavBar(
                    primaryText = stringResource(R.string.onboarding_continue),
                    onPrimaryClick = {
                        val bounds = cardBoundsMap[selectedLanguage]
                        val index = languages.indexOf(selectedLanguage)
                        val code = if (index in languageCodes.indices) languageCodes[index] else "en"
                        if (selectedLanguage != null && bounds != null && primaryButtonBounds != null && !isTransitioning) {
                            selectedCardBounds = bounds
                            BivrHaptics.onboardingFlight(context)
                            scope.launch {
                                transitionProgress.animateTo(1f, tween(700, easing = LinearEasing))
                                onNext(code)
                            }
                        } else if (!isTransitioning) {
                            BivrHaptics.onboardingStepChange(context)
                            onNext(code)
                        }
                    },
                    onBackClick = { goBackToSplash() },
                    primaryEnabled = selectedLanguage != null && !isTransitioning,
                    primaryButtonModifier = Modifier
                        .graphicsLayer {
                            scaleX = buttonScale.value
                            scaleY = buttonScale.value
                        }
                        .onGloballyPositioned { coordinates ->
                            primaryButtonBounds = coordinates.boundsInRoot()
                        }
                )
            }
        }
    }
}

@Composable
private fun FlyingLanguageCard(
    name: String,
    @androidx.annotation.DrawableRes flagRes: Int?,
    initialBounds: Rect,
    targetBounds: Rect,
    progress: Float,
) {
    val density = LocalDensity.current

    // Shrink with bounce (0.0 to 0.35 of progress)
    val shrinkProgress = (progress / 0.35f).coerceIn(0f, 1f)
    val bounceShrink = if (shrinkProgress < 0.75f) {
        // Fast shrink past the end size (overshoot)
        androidx.compose.ui.util.lerp(0f, 1.15f, shrinkProgress / 0.75f)
    } else {
        // Bounce back to end size
        androidx.compose.ui.util.lerp(1.15f, 1f, (shrinkProgress - 0.75f) / 0.25f)
    }

    val contentAlpha = (1f - progress * 4.5f).coerceIn(0f, 1f)

    val startWidth = with(density) { initialBounds.width.toDp() }
    val startHeight = with(density) { initialBounds.height.toDp() }
    val endSize = startHeight

    // coerceAtLeast(0): the bounce overshoots the size, which on a wide card can
    // drive the lerp negative → a negative corner radius crashes RoundedCornerShape.
    val currentWidth = androidx.compose.ui.util.lerp(startWidth.value, endSize.value, bounceShrink).coerceAtLeast(0f).dp

    val startRadius = 24.dp
    val endRadius = currentWidth / 2f
    val currentRadius = androidx.compose.ui.util.lerp(startRadius.value, endRadius.value, shrinkProgress).coerceAtLeast(0f).dp

    // Roller coaster flight T
    val flightT = if (progress < 0.35f) {
        // Fast fly up to 0.48
        val p = progress / 0.35f
        0.48f * (1f - (1f - p) * (1f - p))
    } else if (progress < 0.65f) {
        // Slow hang from 0.48 to 0.52
        val p = (progress - 0.35f) / 0.30f
        0.48f + 0.04f * p
    } else {
        // Thrilling fast drop from 0.52 to 1.0
        val p = (progress - 0.65f) / 0.35f
        0.52f + 0.48f * (p * p * p)
    }

    // Small 2D tilt
    val tilt = if (progress < 0.35f) {
        androidx.compose.ui.util.lerp(0f, 10f, progress / 0.35f)
    } else if (progress < 0.65f) {
        10f
    } else {
        androidx.compose.ui.util.lerp(10f, 0f, (progress - 0.65f) / 0.35f)
    }


    val startX = initialBounds.left
    val startY = initialBounds.top
    val startCenterY = startY + initialBounds.height / 2f
    val startCenterX = startX + initialBounds.width / 2f

    val screenHpx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }

    // End off the bottom at the button's X — absolute, so every card finishes the
    // same way regardless of where it started.
    val targetCenterY = screenHpx + with(density) { 200.dp.toPx() }
    val targetCenterX = targetBounds.left + targetBounds.width / 2f

    val p0 = Offset(startCenterX, startCenterY)
    val p2 = Offset(targetCenterX, targetCenterY)

    // Apex pinned to ~screen centre (never higher), but always at least a little
    // above the card — so low cards rise just as high as the top one instead of
    // darting straight into the button, and they all travel a similar arc/speed.
    val minRise = with(density) { 120.dp.toPx() }
    val apexY = minOf(screenHpx * 0.42f, startCenterY - minRise)
    val p1 = Offset(
        androidx.compose.ui.util.lerp(p0.x, p2.x, 0.5f),
        2f * apexY - 0.5f * p0.y - 0.5f * p2.y,
    )

    val t = flightT
    val currentCenter = Offset(
        x = (1 - t) * (1 - t) * p0.x + 2 * (1 - t) * t * p1.x + t * t * p2.x,
        y = (1 - t) * (1 - t) * p0.y + 2 * (1 - t) * t * p1.y + t * t * p2.y
    )

    Box(
        modifier = Modifier
            .offset {
                androidx.compose.ui.unit.IntOffset(
                    (currentCenter.x - with(density) { currentWidth.toPx() } / 2f).toInt(),
                    (currentCenter.y - initialBounds.height / 2f).toInt()
                )
            }
            .size(width = currentWidth, height = startHeight)
            .graphicsLayer {
                shape = androidx.compose.foundation.shape.RoundedCornerShape(currentRadius)
                clip = true
                rotationZ = tilt
            }
            .background(Color.White)
            .border(1.dp, Color.Black.copy(alpha = 0.08f), androidx.compose.foundation.shape.RoundedCornerShape(currentRadius))
            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .graphicsLayer {
                    shape = androidx.compose.foundation.shape.CircleShape
                    clip = true
                }
                .border(1.5.dp, io.bivr.core.ui.tokens.BivrPalette.Outline, androidx.compose.foundation.shape.CircleShape)
        ) {
            if (flagRes != null) {
                Image(
                    painter = painterResource(flagRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (contentAlpha > 0.01f) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = contentAlpha },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(62.dp))
                Text(
                    text = name,
                    fontFamily = GeistFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.Black,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            shape = androidx.compose.foundation.shape.CircleShape
                            clip = true
                        }
                        .background(io.bivr.core.ui.tokens.BivrPalette.CelebrationGreen),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(14.dp)) {
                        val stroke = 1.6.dp.toPx()
                        val w = size.width
                        val h = size.height
                        val p1a = Offset(w * 0.16f, h * 0.54f)
                        val p2a = Offset(w * 0.42f, h * 0.76f)
                        val p3a = Offset(w * 0.84f, h * 0.26f)
                        drawLine(Color.Black, p1a, p2a, strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        drawLine(Color.Black, p2a, p3a, strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    }
                }
            }
        }
    }
}
