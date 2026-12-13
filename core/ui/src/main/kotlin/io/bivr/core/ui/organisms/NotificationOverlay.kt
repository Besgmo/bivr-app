package io.bivr.core.ui.organisms

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import io.bivr.core.ui.tokens.SmoothCornerShape
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Animates a notification sliding down from the top.
 */
@Composable
fun NotificationOverlay(
    notification: AppNotification?,
    isDarkScreen: Boolean,
    onDismiss: (String) -> Unit
) {
    // If notification is null, we animate out. We need to remember the last non-null notification
    // to show it during the exit animation.
    var activeNotif by remember { mutableStateOf<AppNotification?>(null) }
    var isVisible by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(notification) {
        if (notification != null) {
            BivrHaptics.notification(context)
            activeNotif = notification
            isVisible = true
        } else {
            isVisible = false
        }
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val offsetY = remember { Animatable(-1000f) }

    LaunchedEffect(isVisible) {
        val enterSpring = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
        val exitSpring = spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)
        if (isVisible) {
            offsetY.animateTo(0f, enterSpring)
        } else {
            offsetY.animateTo(-1000f, exitSpring)
            activeNotif = null
        }
    }

    val currentNotif = activeNotif ?: return

    val bgColor = if (isDarkScreen) Color.White else BivrPalette.DarkSurface
    val contentColor = if (isDarkScreen) Color.Black else Color.White
    val ringColor = if (isDarkScreen) Color.Black else Color.White
    val ringTrackColor = if (isDarkScreen) Color.Black.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.1f)

    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, offsetY.value.roundToInt()) }
            .padding(horizontal = 16.dp)
            .padding(top = topInset + 8.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dy ->
                        val newOffset = (offsetY.value + dy).coerceAtMost(0f)
                        scope.launch { offsetY.snapTo(newOffset) }
                    },
                    onDragEnd = {
                        if (offsetY.value < -100f) {
                            onDismiss(currentNotif.id)
                        } else {
                            val enterSpring = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
                            scope.launch { offsetY.animateTo(0f, enterSpring) }
                        }
                    }
                )
            }
            .clip(SmoothCornerShape(32.dp))
            .background(bgColor)
            .padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (currentNotif.iconRes != null) {
                Image(
                    painter = painterResource(currentNotif.iconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.width(16.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentNotif.title,
                    color = contentColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = currentNotif.message,
                    color = contentColor.copy(alpha = 0.7f),
                    fontSize = 14.sp
                )
            }

            Spacer(Modifier.width(16.dp))
            
            NotificationCloseButton(
                onClick = { onDismiss(currentNotif.id) },
                color = contentColor,
                ringColor = ringColor,
                trackColor = ringTrackColor,
                durationMs = currentNotif.durationMs
            )
        }
    }
}

@Composable
private fun NotificationCloseButton(
    onClick: () -> Unit,
    color: Color,
    ringColor: Color,
    trackColor: Color,
    durationMs: Int
) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(durationMs) {
        progress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
        )
    }

    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.Transparent)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Close",
            tint = color,
            modifier = Modifier.size(16.dp)
        )

        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 2.dp.toPx()
            val inset = stroke / 2f
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = -360f * progress.value,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}
