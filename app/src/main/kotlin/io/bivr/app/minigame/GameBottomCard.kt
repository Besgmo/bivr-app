package io.bivr.app.minigame

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography
import io.bivr.core.ui.tokens.SmoothCornerShape

/**
 * White iOS-squircle card hosting the sentence chips, the (optional) guess
 * options below a divider, and the hint / next-step controls.
 *
 * Intro phase: pass `options = null` → just the sentence row + CTA.
 * Guess phase: pass the option words; the keyword being guessed arrives via
 * [hiddenKeyword] and renders as a dashed empty chip in the sentence row.
 *
 * The next-step control is a [nextButton] slot (see [GameNextButton]) so its
 * disabled / countdown / active states are owned by the caller.
 *
 * The caller caps the card's height so the picture above never gets small; the
 * words then scroll, and the controls stay where they are.
 */
@Composable
fun GameBottomCard(
    hint: String,
    nextButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    timerSeconds: Int? = null,
    dense: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SmoothCornerShape(32.dp))
            .background(Color.White)
            .padding(if (dense) 12.dp else 16.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            content = content,
        )

        Spacer(Modifier.height(if (dense) 6.dp else 12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // In timer mode the countdown replaces the hint, opposite Next.
            if (timerSeconds != null) {
                Text(
                    text = "$timerSeconds",
                    style = BivrTypography.title,
                    color = if (timerSeconds <= 5) TimerUrgent else BivrPalette.Ink,
                )
            } else {
                Text(
                    text = hint,
                    style = BivrTypography.label,
                    color = BivrPalette.Ink.copy(alpha = 0.45f),
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
            }
            nextButton()
        }
    }
}

/** Countdown colour once the step is nearly out of time. */
private val TimerUrgent = Color(0xFFF5871F)
