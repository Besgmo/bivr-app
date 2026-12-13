package io.bivr.core.ui.molecules

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.GeistFontFamily
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val DefaultTickColor = BivrPalette.DarkElevated
private val DefaultLabelColor = Color(0xFF8A8A8A)

/**
 * Molecule: horizontal iOS-wheel-style ruler picker shared across Onboarding,
 * Game Session Settings, and Habit Stake sheets.
 */
@Composable
fun RulerSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    min: Int = 5,
    max: Int = 50,
    step: Int = 1,
    labelEvery: Int = 5,
    /** A long tick and a label every [labelEvery] steps from here. */
    labelFrom: Int = min,
    label: (Int) -> String = { "$it" },
    tickColor: Color = DefaultTickColor,
    indicatorColor: Color = BivrPalette.Ink,
    onActiveChange: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()

    val rulerValue = remember { Animatable(value.toFloat()) }
    LaunchedEffect(min, max) { rulerValue.updateBounds(min.toFloat(), max.toFloat()) }

    var dragging by remember { mutableStateOf(false) }
    var settling by remember { mutableStateOf(false) }
    var flingJob by remember { mutableStateOf<Job?>(null) }
    val velocityTracker = remember { VelocityTracker() }
    val latestValue by rememberUpdatedState(value)

    val emitOnStepCross: (Float) -> Unit = { pos ->
        val snapped = ((pos / step).roundToInt() * step).coerceIn(min, max)
        if (snapped != latestValue) {
            BivrHaptics.onboardingClick(context)
            onValueChange(snapped)
        }
    }

    LaunchedEffect(value) {
        if (!dragging && !settling) rulerValue.animateTo(value.toFloat(), spring(stiffness = 300f))
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    color = Color.Black.copy(alpha = 0.6f),
                    fontFamily = GeistFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                )
                Text(
                    text = label(value),
                    color = indicatorColor,
                    fontFamily = GeistFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .pointerInput(min, max, step) {
                    val spacingPx = 16.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            flingJob?.cancel()
                            settling = false
                            dragging = true
                            onActiveChange(true)
                            velocityTracker.resetTracking()
                        },
                        onDragEnd = {
                            dragging = false
                            onActiveChange(false)
                            val vValue = -velocityTracker.calculateVelocity().x / spacingPx
                            settling = true
                            flingJob = scope.launch {
                                if (abs(vValue) > 1f) {
                                    rulerValue.animateDecay(
                                        initialVelocity = vValue,
                                        animationSpec = exponentialDecay(frictionMultiplier = 1.1f),
                                    ) { emitOnStepCross(this.value) }
                                }
                                val snapped = ((rulerValue.value / step).roundToInt() * step)
                                    .coerceIn(min, max)
                                if (snapped != latestValue) onValueChange(snapped)
                                rulerValue.animateTo(
                                    snapped.toFloat(),
                                    spring(dampingRatio = 0.72f, stiffness = 320f),
                                )
                                settling = false
                            }
                        },
                        onDragCancel = {
                            dragging = false
                            onActiveChange(false)
                        },
                    ) { change, dragAmount ->
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val next = (rulerValue.value - dragAmount / spacingPx)
                            .coerceIn(min.toFloat(), max.toFloat())
                        scope.launch { rulerValue.snapTo(next) }
                        emitOnStepCross(next)
                    }
                },
        ) {
            val spacingPx = 16.dp.toPx()
            val centerX = size.width / 2f
            val cur = rulerValue.value
            val topY = 6.dp.toPx()
            val minorH = 8.dp.toPx()
            val majorH = 16.dp.toPx()
            val labelY = 30.dp.toPx()
            val half = size.width / 2f

            for (v in min..max) {
                val x = centerX + (v - cur) * spacingPx
                if (x < -spacingPx || x > size.width + spacingPx) continue

                val isLabel = (v - labelFrom) % labelEvery == 0
                val h = if (isLabel) majorH else minorH
                val fade = (1f - (abs(x - centerX) / half)).coerceIn(0.25f, 1f)
                drawLine(
                    color = tickColor.copy(alpha = fade),
                    start = Offset(x, topY),
                    end = Offset(x, topY + h),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                if (isLabel) {
                    val layout = textMeasurer.measure(
                        text = label(v),
                        style = TextStyle(
                            color = DefaultLabelColor.copy(alpha = fade),
                            fontFamily = GeistFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                        ),
                    )
                    drawText(layout, topLeft = Offset(x - layout.size.width / 2f, labelY))
                }
            }

            drawLine(
                color = indicatorColor,
                start = Offset(centerX, 0f),
                end = Offset(centerX, topY + majorH + 4.dp.toPx()),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
