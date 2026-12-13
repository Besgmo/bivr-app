package io.bivr.core.ui.atoms

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import kotlinx.coroutines.launch

@Composable
fun BivrIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scaleAnim = remember { Animatable(1f) }

    Box(
        modifier = modifier
            .size(ButtonSize)
            .graphicsLayer {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
            }
            .clip(CircleShape)
            .background(Color.White, CircleShape)
            .border(width = 1.dp, color = BivrPalette.Outline, shape = CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        BivrHaptics.tick(context)
                        scope.launch {
                            scaleAnim.animateTo(
                                targetValue = PressScale,
                                animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing),
                            )
                        }
                        val released = tryAwaitRelease()
                        scope.launch {
                            scaleAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(dampingRatio = 0.5f, stiffness = 400f),
                            )
                        }
                        if (released) onClick()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = BivrPalette.Ink,
            modifier = Modifier.size(IconSize),
        )
    }
}

private val ButtonSize = 40.dp
private val IconSize = 20.dp
private const val PressScale = 1.15f
