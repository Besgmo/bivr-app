package io.bivr.core.ui.organisms

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.SmoothCornerShape
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** iPhone-style sheet: large continuous top corners, square at the bottom edge. */
private val CardShape = SmoothCornerShape(
    topLeft = 40.dp,
    topRight = 40.dp,
    bottomRight = 0.dp,
    bottomLeft = 0.dp,
    smoothing = 1f,
)

/** Flat dark surface — the base for modals. */
private val DialogSurface = BivrPalette.DarkSurface

private const val MaxDimAmount = 0.55f
private const val MaxBlurRadiusPx = 36

@Composable
private fun BlurDimBackdrop(progress: () -> Float) {
    val view = LocalView.current
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.getSystemService(WindowManager::class.java)?.isCrossWindowBlurEnabled == true
        if (blurSupported) window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        snapshotFlow { progress() }.collect { p ->
            window.setDimAmount(MaxDimAmount * p)
            if (blurSupported) {
                window.attributes = window.attributes.apply {
                    blurBehindRadius = (MaxBlurRadiusPx * p).toInt()
                }
            }
        }
    }
}

/**
 * Universal animated bottom sheet dialog with spring enter/exit, blur backdrop,
 * and optional top glow (for achievements).
 *
 * @param onDismiss Called when the dialog is dismissed via back button or swipe.
 * @param modifier Passed to the inner Column. Useful for setting fixed height (e.g., fillMaxHeight(0.66f))
 *                 or padding. Note that system navigation bar padding is already handled.
 * @param surfaceColor The base background color of the sheet.
 * @param glowColor If non-null, the sheet will have a vertical gradient fading from this color
 *                  at the top to the standard dark surface at the bottom.
 * @param showDragHandle Whether to show the pill-shaped drag indicator at the top.
 * @param dismissEnabled When false, back / scrim tap / swipe-down can't close the
 *                       sheet and the drag handle is hidden — for a sheet that
 *                       must stay put during an in-flight operation (e.g. a stake
 *                       confirmation the user shouldn't abandon mid-flight).
 */
@Composable
fun BivrModalDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    surfaceColor: Color = BivrPalette.DarkSurface,
    glowColor: Color? = null,
    showDragHandle: Boolean = true,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val context = LocalContext.current
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val dismissThresholdPx = with(density) { 140.dp.toPx() }

    val enterSpring = remember { spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow) }
    val exitSpring = remember { spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow) }

    val offsetY = remember { Animatable(screenHeightPx) }
    LaunchedEffect(Unit) {
        BivrHaptics.tick(context)
        offsetY.animateTo(0f, enterSpring)
    }
    val backdropProgress = { (1f - offsetY.value / screenHeightPx).coerceIn(0f, 1f) }

    fun close(after: () -> Unit) {
        scope.launch {
            offsetY.animateTo(screenHeightPx, exitSpring)
            after()
        }
    }

    val topGradientColor = remember(glowColor, surfaceColor) {
        if (glowColor != null) lerp(surfaceColor, glowColor, 0.18f) else surfaceColor
    }

    Dialog(
        onDismissRequest = { if (dismissEnabled) close(onDismiss) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BlurDimBackdrop(progress = backdropProgress)

        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Box(
            modifier = Modifier
                .fillMaxSize()
                // The sheet rides above the keyboard, so typed text stays visible.
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { if (dismissEnabled) close(onDismiss) },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, offsetY.value.roundToInt()) }
                    .clip(CardShape)
                    .background(
                        if (glowColor != null) {
                            Brush.verticalGradient(
                                0.0f to topGradientColor,
                                0.4f to surfaceColor,
                                1.0f to surfaceColor
                            )
                        } else {
                            Brush.verticalGradient(
                                0.0f to surfaceColor,
                                1.0f to surfaceColor
                            )
                        }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {} // Consume taps
                    .pointerInput(dismissEnabled) {
                        if (!dismissEnabled) return@pointerInput
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dy ->
                                scope.launch { offsetY.snapTo((offsetY.value + dy).coerceAtLeast(0f)) }
                            },
                            onDragEnd = {
                                if (offsetY.value > dismissThresholdPx) close(onDismiss)
                                else scope.launch { offsetY.animateTo(0f, enterSpring) }
                            },
                        )
                    }
                    .padding(bottom = navBottom + 24.dp)
                    .then(modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (showDragHandle && dismissEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(BivrPalette.Muted.copy(alpha = 0.5f)),
                    )
                }

                content(this)
            }
        }
    }
}
