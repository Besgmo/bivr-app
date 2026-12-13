package io.bivr.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.dp
import kotlin.math.absoluteValue
import android.content.Intent
import android.net.Uri
import io.bivr.app.achievements.AchievementsScreen
import io.bivr.app.home.HomeScreen
import io.bivr.app.minigame.MiniGameScreen
import io.bivr.app.notification.reminders.inAppLanguage
import io.bivr.app.settings.SettingsScreen
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import kotlinx.coroutines.launch
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.mutableIntStateOf
import io.bivr.core.ui.organisms.ConfettiOverlay

/**
 * App shell. The home screen is the root; the settings gear and the play /
 * topic actions push the user into [SettingsScreen] / [MiniGameScreen]
 * respectively. System back (and an on-screen back) returns home.
 *
 * The game enters with a springy, iOS-sheet-style slide-up from the bottom
 * (a touch of settle, no overshoot) plus a soft fade; settings cross-fades.
 */
private enum class AppScreen { Home, Game, Onboarding, Stake }

/** How the game was entered — daily session, endless review, or a quick
 *  mini-session for one tapped topic (the Play cards shown once the daily
 *  session is done). */
sealed interface GameLaunch {
    data object Daily : GameLaunch
    data object CheckIn : GameLaunch
    data object Review : GameLaunch
    data class Topic(val slug: String) : GameLaunch
}

private const val FADE_MS = 200

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun MainScreen() {
    val notificationViewModel: io.bivr.app.notification.NotificationViewModel = hiltViewModel()
    val settingsViewModel: io.bivr.app.settings.SettingsViewModel = hiltViewModel()
    val onboardingCompleted by settingsViewModel.onboardingCompleted.collectAsStateWithLifecycle()

    // Hoisted so the home pill, the stake sheet and the stake screen share it.
    val stakeViewModel: io.bivr.app.stake.StakeViewModel = hiltViewModel()
    val stakeState by stakeViewModel.state.collectAsStateWithLifecycle()

    var screen by remember(onboardingCompleted) {
        mutableStateOf(if (onboardingCompleted) AppScreen.Home else AppScreen.Onboarding)
    }
    var gameLaunch by remember { mutableStateOf<GameLaunch>(GameLaunch.Daily) }
    // Non-null while the stake sheet is showing over a play action the learner
    // clears by staking or skipping.
    var pendingGamePlay by remember { mutableStateOf<GameLaunch?>(null) }
    // The sheet opened from the stake screen: closing it starts no game.
    var stakeSheet by remember { mutableStateOf(false) }

    LaunchedEffect(screen) {
        if (screen == AppScreen.Stake || screen == AppScreen.Home) stakeViewModel.refresh()
        // A lesson whose window opened later goes out the next time we pass by.
        if (screen == AppScreen.Home) stakeViewModel.sendPendingLesson()
    }

    /** Route a play tap: offer a stake first while there is none to protect. */
    fun requestPlay(launch: GameLaunch) {
        if (stakeState.offersStake) {
            pendingGamePlay = launch
        } else {
            gameLaunch = launch
            screen = AppScreen.Game
        }
    }

    val appContext = LocalContext.current
    var confetti by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        stakeViewModel.events.collect { event ->
            if (event is io.bivr.app.stake.StakeEvent.CheckedIn ||
                event is io.bivr.app.stake.StakeEvent.Claimed
            ) {
                confetti++
                io.bivr.core.ui.tokens.feedback.BivrHaptics.success(appContext)
            }
            val (title, message) = stakeNotice(appContext, event)
            notificationViewModel.show(
                io.bivr.core.ui.organisms.AppNotification(
                    title = title,
                    message = message,
                    durationMs = 4000,
                ),
            )
            if (event is io.bivr.app.stake.StakeEvent.Joined) {
                // Drop the learner into the game they were about to start.
                val launch = pendingGamePlay
                pendingGamePlay = null
                stakeSheet = false
                if (launch != null) {
                    gameLaunch = launch
                    screen = AppScreen.Game
                }
            }
        }
    }

    // Handle deep links from Push Notifications
    val activity = LocalActivity.current as? MainActivity
    LaunchedEffect(activity?.intent?.action) {
        if (activity?.intent?.action == io.bivr.app.notification.SystemNotifier.ACTION_OPEN_STAKE) {
            screen = AppScreen.Stake
            activity.intent.action = null // Consume the intent
        }
    }

    // True while an overlay panel (achievements / settings) is open over home.
    var sidePanelActive by remember { mutableStateOf(false) }
    val useNewHomeDesign by settingsViewModel.useNewHomeDesign.collectAsStateWithLifecycle()
    val currentNotification by notificationViewModel.currentNotification.collectAsStateWithLifecycle()
    val showReviewBanner by notificationViewModel.showReviewBanner.collectAsStateWithLifecycle()
    // The overlay panels are dark → notification overlay uses its light-on-dark variant.
    val isDarkScreen = screen == AppScreen.Home && sidePanelActive

    // The app is light whatever the phone's theme is, so the system bar icons
    // follow what is drawn under them: white only over the black game header
    // and the dark panels.
    val barsView = LocalView.current
    SideEffect {
        val window = activity?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, barsView).apply {
            isAppearanceLightStatusBars = !isDarkScreen
            isAppearanceLightNavigationBars = !isDarkScreen
        }
    }

    // Ask once for notification permission (Android 13+) so system pushes can be
    // delivered. SystemNotifier no-ops without it; the rules for WHEN we push
    // live at the call sites, not here.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val permissionContext = LocalContext.current
        val launcher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { /* result ignored — posting simply stays disabled if denied */ }
        LaunchedEffect(Unit) {
            val granted = ContextCompat.checkSelfPermission(
                permissionContext, Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {

    AnimatedContent(
        targetState = screen,
        transitionSpec = {
            // iOS-sheet feel: a lively spring with a gentle settle (low bounce).
            val enterSpring = spring<IntOffset>(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow,
            )
            val exitSpring = spring<IntOffset>(
                dampingRatio = 1f, // no bounce on dismiss
                stiffness = Spring.StiffnessMediumLow,
            )
            when {
                // Entering the game: spring up from the bottom over a held home.
                targetState == AppScreen.Game ->
                    (slideInVertically(enterSpring) { it } + fadeIn(tween(FADE_MS))) togetherWith
                        fadeOut(tween(FADE_MS))

                // Leaving the game: spring back down; home fades in beneath.
                initialState == AppScreen.Game ->
                    fadeIn(tween(FADE_MS)) togetherWith
                        (slideOutVertically(exitSpring) { it } + fadeOut(tween(FADE_MS)))

                // Onboarding → Home: the onboarding finishes on the very same
                // green gradient as home, so let home fade in *over* a held
                // onboarding (it only fades out once home is mostly in) — it
                // materialises smoothly instead of a quick dim cross-fade.
                initialState == AppScreen.Onboarding ->
                    fadeIn(tween(560)) togetherWith fadeOut(tween(320, delayMillis = 420))

                // Settings (and anything else): a simple cross-fade.
                else -> fadeIn(tween(220)) togetherWith fadeOut(tween(220))
            }.using(SizeTransform(clip = false))
        },
        label = "screen",
    ) { target ->
        when (target) {
            AppScreen.Home -> HomePager(
                onStartChallenge = { requestPlay(GameLaunch.Daily) },
                onStartReview = { requestPlay(GameLaunch.Review) },
                onStartTopic = { slug -> requestPlay(GameLaunch.Topic(slug)) },
                onNavigateStake = { screen = AppScreen.Stake },
                onPanelActiveChange = { sidePanelActive = it },
                useNewHomeDesign = useNewHomeDesign,
            )

            AppScreen.Game -> {
                BackHandler { screen = AppScreen.Home }
                MiniGameScreen(
                    launch = gameLaunch,
                    contentPadding = PaddingValues(0.dp),
                    onBack = { screen = AppScreen.Home },
                )
            }

            AppScreen.Onboarding -> {
                io.bivr.app.onboarding.OnboardingScreen(
                    onComplete = { settingsViewModel.setOnboardingCompleted(true) }
                )
            }

            AppScreen.Stake -> {
                BackHandler { screen = AppScreen.Home }
                io.bivr.app.stake.StakeScreen(
                    state = stakeState,
                    actions = io.bivr.app.stake.StakeActions(
                        createWallet = stakeViewModel::createWallet,
                        refresh = stakeViewModel::refresh,
                        stake = { stakeSheet = true },
                        learn = { gameLaunch = GameLaunch.CheckIn; screen = AppScreen.Game },
                        checkIn = stakeViewModel::checkInNow,
                        sendPendingLesson = stakeViewModel::sendPendingLesson,
                        quit = stakeViewModel::quit,
                        claim = stakeViewModel::claim,
                        withdraw = stakeViewModel::withdraw,
                        close = { screen = AppScreen.Home },
                    ),
                )
            }
        }
    }

    // The stake sheet, over home before a game or over the stake screen.
    if (pendingGamePlay != null || stakeSheet) {
        fun closeSheet() {
            val launch = pendingGamePlay
            pendingGamePlay = null
            stakeSheet = false
            if (launch != null) {
                gameLaunch = launch
                screen = AppScreen.Game
            }
        }
        io.bivr.app.stake.StakeGateSheet(
            state = stakeState,
            showRulesFirst = !stakeSheet,
            onPlan = stakeViewModel::setPlan,
            onStake = stakeViewModel::join,
            onSetUpWallet = {
                pendingGamePlay = null
                stakeSheet = false
                screen = AppScreen.Stake
            },
            onSkip = {
                // Skipping before a game is remembered, so it asks only once.
                if (pendingGamePlay != null) stakeViewModel.skipGate()
                closeSheet()
            },
        )
    }

    // A survived sprint: full screen, above everything.
    stakeState.result?.let { result ->
        io.bivr.app.stake.SprintResultScreen(
            result = result,
            claiming = stakeState.busy == io.bivr.app.stake.StakeAction.Claiming,
            error = stakeState.error,
            onClaim = stakeViewModel::claim,
            onDone = stakeViewModel::dismissResult,
        )
    }

    io.bivr.core.ui.organisms.NotificationOverlay(
        notification = currentNotification,
        isDarkScreen = isDarkScreen,
        onDismiss = { notificationViewModel.dismiss(it) }
    )

    ConfettiOverlay(trigger = confetti, modifier = Modifier.fillMaxSize())

    val context = LocalContext.current
    if (showReviewBanner) {
        io.bivr.app.notification.AppReviewBannerOverlay(
            onDismiss = { notificationViewModel.dismissReview() },
            onRateClicked = {
                notificationViewModel.markReviewed()
                val packageName = context.packageName
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                } else {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
                }
            }
        )
    }
    }
}

/** The in-app notification for something that just happened on chain. */
private fun stakeNotice(
    context: android.content.Context,
    event: io.bivr.app.stake.StakeEvent,
): Pair<String, String> {
    val localized = context.inAppLanguage()
    fun text(id: Int, vararg args: Any) = localized.getString(id, *args)
    return when (event) {
        io.bivr.app.stake.StakeEvent.Joined ->
            text(R.string.stake_joined_title) to text(R.string.stake_joined_body)
        io.bivr.app.stake.StakeEvent.CheckedIn ->
            text(R.string.stake_checked_in_title) to text(R.string.stake_checked_in_body)
        is io.bivr.app.stake.StakeEvent.Quit ->
            text(R.string.stake_quit_done_title) to
                text(R.string.stake_returned_body, io.bivr.app.stake.gnot(event.returned))
        is io.bivr.app.stake.StakeEvent.Claimed ->
            text(R.string.stake_claimed_title) to
                text(R.string.stake_returned_body, io.bivr.app.stake.gnot(event.amount))
        is io.bivr.app.stake.StakeEvent.Sent ->
            text(R.string.stake_sent_title) to
                text(R.string.stake_sent_body, io.bivr.app.stake.gnot(event.amount))
    }
}

/**
 * Home with achievements / settings as **overlay panels**: home stays put as the
 * base and progressively blurs + dims as a panel is dragged over it; the panel
 * content rides on a transparent background, so the dimmed/blurred home shows
 * through. Drag right → achievements (in from the left); drag left → settings (in
 * from the right). The settings gear and the panels' close both animate the same
 * offset; system back closes an open panel.
 */
@Composable
private fun HomePager(
    onStartChallenge: () -> Unit,
    onStartReview: () -> Unit,
    onStartTopic: (String) -> Unit,
    onNavigateStake: () -> Unit,
    onPanelActiveChange: (Boolean) -> Unit,
    useNewHomeDesign: Boolean,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        // 0 = home; +width = achievements fully in; −width = settings fully in.
        // 1px visibilityThreshold avoids ~400ms of invisible sub-pixel spring tail.
        val offset = remember { Animatable(0f, visibilityThreshold = 1f) }
        var panelOpen by remember { mutableStateOf(false) }
        // True while a panel's sub-screen (e.g. settings → Developer) is open —
        // disables the swipe so back returns to the panel's own menu, not home.
        var subScreenOpen by remember { mutableStateOf(false) }
        // The current resting anchor, so settling back onto it (e.g. swiping
        // further right while already on achievements) doesn't re-buzz.
        var settledAt by remember { mutableStateOf(0f) }
        val snapSpring = remember {
            spring<Float>(
                dampingRatio = 0.9f,
                stiffness = Spring.StiffnessMediumLow,
                visibilityThreshold = 1f,
            )
        }

        fun settleTo(target: Float, immediateHaptic: Boolean = false) {
            val changed = target != settledAt
            settledAt = target
            panelOpen = target != 0f
            if (changed && immediateHaptic) {
                BivrHaptics.swipeSettle(context)
            }
            scope.launch {
                var buzzed = !changed || immediateHaptic
                offset.animateTo(target, snapSpring) {
                    if (!buzzed && (value - target).absoluteValue <= 8f) {
                        buzzed = true
                        BivrHaptics.swipeSettle(context)
                    }
                }
                if (!buzzed) {
                    BivrHaptics.swipeSettle(context)
                }
            }
        }

        LaunchedEffect(panelOpen) { onPanelActiveChange(panelOpen) }
        BackHandler(enabled = panelOpen) { settleTo(0f, immediateHaptic = true) }

        // Read in the draw phase so blur / dim / translation track the drag with
        // no recomposition.
        val progress = { (offset.value.absoluteValue / widthPx).coerceIn(0f, 1f) }
        val pageIndicator = { 1f - (offset.value / widthPx) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = !subScreenOpen,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            offset.snapTo((offset.value + delta).coerceIn(-widthPx, widthPx))
                        }
                    },
                    onDragStarted = {
                        BivrHaptics.swipeStart(context)
                    },
                    onDragStopped = { velocity ->
                        val o = offset.value
                        // A fling moves ONE anchor step in its direction (so a
                        // flick back from a panel reliably reaches home, even if
                        // it didn't pass the halfway point); otherwise snap to the
                        // nearest of settings(−w) · home(0) · achievements(+w).
                        val target = when {
                            velocity <= -FlingVelocity -> if (o > 0f) 0f else -widthPx
                            velocity >= FlingVelocity -> if (o < 0f) 0f else widthPx
                            o > widthPx / 2f -> widthPx
                            o < -widthPx / 2f -> -widthPx
                            else -> 0f
                        }
                        settleTo(target)
                    },
                ),
        ) {
            // ── Base: home, blurred as a panel comes over it ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val o = progress()
                        renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && o > 0.01f) {
                            val r = o * MaxSwipeBlur.toPx()
                            BlurEffect(r, r, TileMode.Clamp)
                        } else {
                            null
                        }
                    },
            ) {
                if (useNewHomeDesign) {
                    io.bivr.app.home.NewHomeScreen(
                        onStartChallenge = onStartChallenge,
                        onStartReview = onStartReview,
                        onStartTopic = onStartTopic,
                        onNavigateStake = onNavigateStake,
                        onNavigateAchievements = { settleTo(widthPx, immediateHaptic = true) },
                        onNavigateSettings = { settleTo(-widthPx, immediateHaptic = true) },
                        pageIndicator = pageIndicator,
                    )
                } else {
                    HomeScreen(
                        onStartChallenge = onStartChallenge,
                        onStartReview = onStartReview,
                        onStartTopic = onStartTopic,
                        onNavigateStake = onNavigateStake,
                        onNavigateAchievements = { settleTo(widthPx, immediateHaptic = true) },
                        onNavigateSettings = { settleTo(-widthPx, immediateHaptic = true) },
                        pageIndicator = pageIndicator,
                    )
                }
            }

            // ── Dim over the home, under the panels ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val a = (progress() * MaxSwipeDim).coerceIn(0f, 1f)
                        if (a > 0.001f) drawRect(color = Color.Black, alpha = a)
                    },
            )

            // ── Achievements panel — slides in from the left (transparent bg) ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = offset.value - widthPx },
            ) {
                AchievementsScreen(onClose = { settleTo(0f, immediateHaptic = true) })
            }

            // ── Settings panel — slides in from the right (transparent bg) ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = offset.value + widthPx },
            ) {
                SettingsScreen(
                    onClose = { settleTo(0f, immediateHaptic = true) },
                    isOpen = settledAt < 0f,
                    onSubScreenChange = { subScreenOpen = it },
                )
            }
        }
    }
}

/** Max blur radius the home reaches when a panel is fully open (API 31+ only). */
private val MaxSwipeBlur = 30.dp

/** Black overlay over the home — reaches fully opaque when a panel is fully
 *  open, so the open achievements/settings screen sits on solid black. */
private const val MaxSwipeDim = 1f

/** Fling speed (px/s) past which a flick moves one anchor in its direction. */
private const val FlingVelocity = 400f
