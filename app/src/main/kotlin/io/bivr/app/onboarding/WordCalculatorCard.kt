package io.bivr.app.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.core.ui.tokens.GeistFontFamily
import io.bivr.core.ui.tokens.SmoothCornerShape

private val CardTop = Color(0xFFEBBBF9)
private val CardBottom = Color(0xFFA467E9)
private val NumberColor = Color(0xFF3D1980)

/**
 * Onboarding "words per month" calculator card — a purple squircle that shows
 * the projected monthly word count, a chip label, and a short fact that changes
 * with the chosen daily amount. iPhone-style 48dp corners, 32dp inner padding.
 */
@Composable
fun WordCalculatorCard(
    monthlyWords: Int,
    perMonthLabel: String,
    factText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(286.dp)
            .clip(SmoothCornerShape(48.dp))
            .background(Brush.verticalGradient(listOf(CardTop, CardBottom)))
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The number tallies to its new value (a beat behind the slider) and
        // gives a little spring "pop" on every change — premium counter feel.
        val animatedWords by animateIntAsState(
            targetValue = monthlyWords,
            animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            label = "words_count",
        )
        val pop = remember { Animatable(1f) }
        LaunchedEffect(monthlyWords) {
            pop.snapTo(1.07f)
            pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 320f))
        }
        Text(
            text = "$animatedWords",
            color = NumberColor,
            fontFamily = GeistFontFamily,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
            fontSize = 76.sp,
            lineHeight = 80.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
        )

        Spacer(Modifier.height(12.dp))

        // White (60%) chip with the unit label.
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(100.dp))
                .background(Color.White.copy(alpha = 0.6f))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = perMonthLabel,
                color = NumberColor,
                fontFamily = GeistFontFamily,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                fontSize = 16.sp,
            )
        }

        Spacer(Modifier.height(24.dp))

        // Fact swaps with a springy slide-up + fade — iOS-style.
        AnimatedContent(
            targetState = factText,
            transitionSpec = {
                (slideInVertically(spring(dampingRatio = 0.55f, stiffness = 280f)) { h -> h / 2 } +
                    fadeIn(tween(260))) togetherWith
                    (slideOutVertically(tween(180)) { h -> -h / 3 } + fadeOut(tween(180))) using
                    SizeTransform(clip = false)
            },
            label = "fact",
            modifier = Modifier.fillMaxWidth(),
        ) { txt ->
            Text(
                text = txt,
                color = Color.Black,
                fontFamily = GeistFontFamily,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
