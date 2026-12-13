package io.bivr.app.minigame

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import android.view.HapticFeedbackConstants
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import android.content.Intent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import io.bivr.app.GameLaunch
import io.bivr.app.R
import io.bivr.core.model.GameplayConfig
import io.bivr.app.home.TopicCardScheme
import io.bivr.app.home.TopicPlayCard
import io.bivr.core.model.Keyword
import io.bivr.core.ui.organisms.ConfettiOverlay
import io.bivr.core.ui.organisms.SpoilerOverlay
import io.bivr.core.ui.tokens.feedback.BivrSound
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import io.bivr.core.ui.atoms.StickerFrame
import io.bivr.core.ui.tokens.shaders.StickerOutlineTransformation
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography
import io.bivr.core.ui.tokens.SmoothCornerShape

/**
 * Mini-game tab. Three vertical zones over a black backdrop:
 *
 *  1. **Header** — black; turns green with a praise message while a solved
 *     guess is celebrated.
 *  2. **Content surface** — F6F6F6 squircle-top sheet. On Крок 1 it shows the
 *     Ukrainian prompt + sticker; on guess steps the prompt hides and the
 *     sticker rides higher.
 *  3. **Bottom card** — sentence chips; on guess steps also a divider + the
 *     answer options. CTA stays disabled until the step is solved.
 *
 * Confetti renders over everything in the root Box.
 */
@Composable
fun MiniGameScreen(
    launch: GameLaunch = GameLaunch.Daily,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onBack: () -> Unit = {},
    viewModel: MiniGameViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues()
    val context = LocalContext.current

    // Drive the session from how the screen was entered: Play → daily (resumes
    // an in-progress one), Replay → endless review of learned words.
    LaunchedEffect(launch) {
        when (launch) {
            GameLaunch.Daily -> viewModel.startDaily()
            GameLaunch.CheckIn -> viewModel.startForCheckIn()
            GameLaunch.Review -> viewModel.startReview()
            is GameLaunch.Topic -> viewModel.startTopicSession(launch.slug)
        }
    }

    // Warm the SFX so the first tap doesn't hit cold-load latency.
    LaunchedEffect(Unit) { BivrSound.preload(context) }

    // Celebration choreography: confetti + green chrome + success haptic for
    // a couple of seconds after each solved guess. The timing window lives in
    // the VM (survives tab switches); this composable only mirrors it. The
    // whole black backdrop — header AND the strip behind the white card —
    // flips green in sync.
    val celebration by viewModel.celebration.collectAsStateWithLifecycle()
    val headerApproved = celebration.active
    var confettiTrigger by remember { mutableIntStateOf(0) }

    // "Report a problem" sheet, opened from the header action pill during play.
    var showReport by remember { mutableStateOf(false) }
    LaunchedEffect(celebration.nonce) {
        if (celebration.nonce > 0 && celebration.active) {
            confettiTrigger++
            BivrHaptics.success(context)
            BivrSound.win(context)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BivrPalette.Surface)
            .padding(contentPadding),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(Modifier.height(statusBarPadding.calculateTopPadding() + 16.dp))

            when (val current = state) {
                is MiniGameState.Ready -> {
                    val phase = current.phase
                    GameHeader(
                        steps = current.shownCard.keywords.size + 1,
                        done = when (phase) {
                            GamePhase.Intro -> 0
                            is GamePhase.Guess -> phase.keywordIndex + if (phase.solved) 2 else 1
                        },
                        score = progress.totalPoints,
                        onClose = onBack,
                        onReport = { showReport = true },
                        approved = headerApproved,
                    )
                }
                is MiniGameState.SessionComplete -> {
                    val mm = current.sessionDurationSeconds / 60
                    val ss = current.sessionDurationSeconds % 60
                    GameDoneHeader(duration = String.format("%02d:%02d", mm, ss), onClose = onBack)
                }
                else -> Unit
            }
            Spacer(Modifier.height(8.dp))

            when (val s = state) {
                MiniGameState.Loading -> CenteredLoading()
                MiniGameState.LoadFailed -> CenteredLoadFailed(onRetry = { viewModel.retry() })
                MiniGameState.Empty -> CenteredEmpty()
                is MiniGameState.SessionComplete -> {
                    SessionCompleteStub(
                        state = s,
                        onPlayTopic = { viewModel.startTopicSession(it) },
                        onDone = onBack,
                    )
                }
                is MiniGameState.Ready -> Ready(
                    state = s,
                    onNext = { viewModel.nextStep() },
                    onTooltipOpened = { viewModel.onTooltipOpened(it) },
                    onOptionTap = { viewModel.onOptionTapped(it) },
                    onTimeUp = { viewModel.onTimeUp() },
                    bottomInsetDp = navBarPadding.calculateBottomPadding(),
                )
            }
        }

        // Confetti above everything; the canvas never consumes touches.
        ConfettiOverlay(
            trigger = confettiTrigger,
            modifier = Modifier.fillMaxSize(),
        )

        // Report-a-problem bottom sheet, above the whole game.
        if (showReport) {
            ReportProblemSheet(
                onDismiss = { showReport = false },
                onSubmit = { reason ->
                    viewModel.submitMiniGameReport(reason)
                    showReport = false
                },
            )
        }
    }
}

@Composable
private fun Ready(
    state: MiniGameState.Ready,
    onNext: () -> Unit,
    onTooltipOpened: (Keyword) -> Unit,
    onOptionTap: (String) -> Unit,
    onTimeUp: () -> Unit,
    bottomInsetDp: Dp,
) {
    val context = LocalContext.current
    val outlinePx = with(LocalDensity.current) { StickerOutlineWidth.toPx() }
    val card = state.shownCard
    val words = card.phrase.split(" ")
    val guess = state.phase as? GamePhase.Guess

    // Wrong-answer buzz + buzzer follow the shake animation.
    LaunchedEffect(guess?.shakeNonce) {
        if ((guess?.shakeNonce ?: 0) > 0) {
            BivrHaptics.error(context)
            BivrSound.error(context)
        }
    }

    // The Ukrainian prompt is masked by spoiler dust on every guess step.
    // Re-armed per step (and per card) so each new word re-hides it; tapping
    // peeks, and solving the step reveals it too. `spoilerGone` latches once
    // the dust has finished flying away so we stop drawing it.
    val isGuess = guess != null
    val solved = guess?.solved == true
    val spoilerKey = state.animationKey to (guess?.keywordIndex ?: -1)
    var peeked by remember(spoilerKey) { mutableStateOf(false) }
    var spoilerGone by remember(spoilerKey) { mutableStateOf(false) }

    // Next-step arrow: inert until solved; once a guess is solved it runs a
    // self-advancing countdown, which a tap anywhere on screen cancels (leaving
    // a plain active arrow). Re-armed per step. Intro has no countdown.
    var countdownCancelled by remember(spoilerKey) { mutableStateOf(false) }
    val nextState = when {
        isGuess && !solved -> NextButtonState.Disabled
        solved && !countdownCancelled -> NextButtonState.Countdown
        else -> NextButtonState.Active
    }

    // Per-guess countdown (timer difficulty). Re-armed each step; on expiry the
    // VM reveals the answer (no penalty). Stops the moment the step is solved.
    val timerTotal = state.difficulty.timerSeconds
    var remainingSec by remember(spoilerKey) { mutableIntStateOf(timerTotal) }
    LaunchedEffect(spoilerKey) {
        if (timerTotal > 0 && isGuess && !solved) {
            remainingSec = timerTotal
            while (remainingSec > 0) {
                kotlinx.coroutines.delay(1000)
                remainingSec--
            }
            onTimeUp()
        }
    }
    val showTimer = timerTotal > 0 && isGuess && !solved

    // Every guess step hides ALL still-unsolved keywords (solved ones stay
    // revealed as earned); a solved step reveals everything until advance.
    // The fog over filler words (HiddenSentenceFraction) is handled by
    // SentenceChipRow — together they stop "read the sentence, tap the only
    // fitting option" walkthroughs.
    val hiddenKeywords: Set<Keyword> = guess?.let { g ->
        val from = if (g.solved) g.keywordIndex + 1 else g.keywordIndex
        card.keywords.drop(from).toSet()
    } ?: emptySet()

    // The slot being guessed right now — accent-dashed in the sentence row.
    val targetKeyword: Keyword? = guess?.takeIf { !it.solved }
        ?.let { card.keywords.getOrNull(it.keywordIndex) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // While the win-countdown runs, the FIRST tap anywhere cancels the
            // auto-advance. Observed in the Initial pass without consuming, so
            // the tap still reaches its target: tapping the Next arrow advances
            // (and the cancel just stops the auto-fire); tapping elsewhere only
            // stops the timer and leaves a plain active arrow.
            .pointerInput(nextState) {
                if (nextState != NextButtonState.Countdown) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.changedToDownIgnoreConsumed() }) {
                            countdownCancelled = true
                        }
                    }
                }
            },
    ) {
        // Long sentences take a tighter panel so the picture keeps its room.
        val dense = words.size > DenseWords || card.phrase.length > DenseChars

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          // The picture is the point of a card: whatever the length of the
          // sentence, the words get at most what is left of this share.
          val panelMax = maxHeight * (1f - StageShare) - bottomInsetDp
          Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The prompt stays put across every step (so the sticker never
                // jumps) — on guess steps it's simply masked by the spoiler dust.
                Spacer(Modifier.height(if (dense) 12.dp else 18.dp))
                TranslationPrompt(
                    text = card.meaning,
                    dense = dense,
                    spoilered = isGuess && !spoilerGone,
                    revealed = peeked || solved,
                    onPeek = {
                        peeked = true
                        BivrHaptics.tick(context)
                    },
                    onRevealComplete = { spoilerGone = true },
                    modifier = Modifier.fillMaxWidth(),
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(if (dense) 8.dp else 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    StickerFrame(
                        shimmer = false,
                        modifier = Modifier.fillMaxSize(),
                        // First sticker (game just launched) shows instantly; every
                        // later card change bumps `animationKey` and pops in.
                        appearanceKey = state.animationKey,
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(card.versionedImageUrl)
                                .size(coil3.size.Size.ORIGINAL)
                                .crossfade(true)
                                .transformations(
                                    StickerOutlineTransformation(outlineWidthPx = outlinePx, fitPx = StagePicturePx),
                                )
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .build(),
                            contentDescription = card.phrase,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            GameBottomCard(
                dense = dense,
                hint = when {
                    !isGuess -> stringResource(R.string.game_hint_tap)
                    !solved -> stringResource(R.string.game_hint_pick)
                    else -> ""
                },
                timerSeconds = if (showTimer) remainingSec else null,
                nextButton = {
                    GameNextButton(
                        state = nextState,
                        onClick = onNext,
                        onAutoAdvance = onNext,
                        countdownMillis = guess?.autoAdvanceMillis
                            ?: GameplayConfig.AutoAdvance.MaxMs,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    // Card grows/shrinks as guess options appear → animate the
                    // height change with a spring so the sticker above springs
                    // up instead of snapping between steps.
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = StickerSpringDamping,
                            stiffness = StickerSpringStiffness,
                        ),
                    )
                    .heightIn(max = panelMax)
                    .padding(horizontal = 12.dp),
            ) {
                io.bivr.core.ui.organisms.SentenceChipRow(
                    words = words,
                    keywords = card.keywords,
                    sentenceTranslation = card.meaning,
                    hiddenKeywords = hiddenKeywords,
                    targetKeyword = targetKeyword,
                    hiddenSentenceFraction = if (guess != null && !guess.solved) {
                        GameplayConfig.Difficulty.HiddenSentenceFraction
                    } else {
                        0f
                    },
                    fogSeed = card.id.hashCode(),
                    dense = dense,
                    wordTranscriptions = card.wordTranscriptions,
                    onTooltipOpened = onTooltipOpened,
                )

                if (guess?.options != null) {
                    androidx.compose.material3.HorizontalDivider(
                        color = io.bivr.core.ui.tokens.BivrPalette.Outline,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = if (dense) 10.dp else 14.dp),
                    )

                    val correctWord = card.keywords.getOrNull(guess.keywordIndex)?.word
                    io.bivr.core.ui.organisms.OptionChipRow(
                        options = guess.options,
                        disabledWords = guess.let { phase ->
                            if (phase.solved) {
                                phase.options.filter { !it.equals(correctWord, ignoreCase = true) }.toSet()
                            } else {
                                phase.wrongTried
                            }
                        },
                        onTap = onOptionTap,
                        shakeWord = guess.shakeWord,
                        shakeNonce = guess.shakeNonce,
                        // On a timed-out reveal, paint the correct word orange.
                        highlightWord = if (guess.timedOut) correctWord else null,
                        highlightColor = if (guess.timedOut) BivrPalette.TimedOutReveal else null,
                        dense = dense,
                    )
                }
            }

            Spacer(Modifier.height(8.dp + bottomInsetDp))
          }
        }
    }
}

/**
 * The Ukrainian translation prompt, optionally masked by [SpoilerOverlay] dust.
 *
 * The text always occupies its slot (keeping the layout — and the sticker above
 * — stable between steps). The dust hugs only the text glyphs (not the full
 * row), and the word underneath is held fully transparent while masked: tapping
 * fires [onPeek], which both flies the dust up ([revealed]) and fades the word
 * in from transparency. [onRevealComplete] latches once the dust has gone so the
 * caller can drop the overlay.
 */
@Composable
private fun TranslationPrompt(
    text: String,
    spoilered: Boolean,
    revealed: Boolean,
    onPeek: () -> Unit,
    onRevealComplete: () -> Unit,
    modifier: Modifier = Modifier,
    dense: Boolean = false,
) {
    // Word is invisible under the dust, then fades up from transparency as the
    // dust clears on reveal. Hiding is INSTANT (snap) — otherwise a new step
    // would briefly fade the phrase 1→0 and flash it before the dust covers it
    // (visible esp. in endless review). Only the reveal (0→1) animates.
    val wordAlpha by animateFloatAsState(
        targetValue = if (spoilered && !revealed) 0f else 1f,
        animationSpec = if (revealed) tween(durationMillis = 360) else snap(),
        label = "prompt-word-alpha",
    )

    // Per-line glyph rects (overlay-local px) so the dust follows the sentence
    // shape — hugging each line — instead of the full bounding rectangle.
    var lineRects by remember { mutableStateOf<List<Rect>>(emptyList()) }

    // Outer box fills the row (centring); the inner box hugs the text so the
    // spoiler covers only the word, not the whole-width block.
    Box(
        modifier = modifier.padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = if (dense) BivrTypography.title.copy(fontSize = 19.sp, lineHeight = 24.sp) else BivrTypography.title,
                color = BivrPalette.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(wordAlpha),
                onTextLayout = { layout ->
                    lineRects = (0 until layout.lineCount).map { line ->
                        Rect(
                            left = layout.getLineLeft(line),
                            top = layout.getLineTop(line),
                            right = layout.getLineRight(line),
                            bottom = layout.getLineBottom(line),
                        )
                    }
                },
            )
            if (spoilered) {
                SpoilerOverlay(
                    revealed = revealed,
                    regions = lineRects,
                    onRevealComplete = onRevealComplete,
                    modifier = Modifier
                        .matchParentSize()
                        .pointerInput(Unit) { detectTapGestures { onPeek() } },
                )
            }
        }
    }
}

/** Spring for the sticker's "stick up" as the guess card grows/shrinks. */
private const val StickerSpringDamping = 0.8f
private const val StickerSpringStiffness = 220f

private val StickerOutlineWidth = 6.dp

/** The least of the lesson the picture and its prompt keep. Short sentences
 *  leave them far more; long ones may push them down to this so every word fits. */
private const val StageShare = 0.38f

/** Longer side the card picture is prepared at, in pixels. */
private const val StagePicturePx = 960

/** Beyond either of these a sentence counts as long. */
private const val DenseWords = 6
private const val DenseChars = 30
