package io.bivr.core.ui.organisms

import io.bivr.core.ui.molecules.BivrChip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Answer-options block for game step 2: every option renders as an accent
 * chip. Wrong guesses (listed in [disabledWords]) drop to the muted style and
 * stop responding. The chip whose word equals [shakeWord] replays its wobble
 * each time [shakeNonce] increments.
 *
 * [highlightWord] + [highlightColor] paint one option a custom fill — used to
 * reveal the correct answer in a warning colour when the step's timer ran out.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OptionChipRow(
    options: List<String>,
    disabledWords: Set<String>,
    onTap: (String) -> Unit,
    modifier: Modifier = Modifier,
    shakeWord: String? = null,
    shakeNonce: Int = 0,
    highlightWord: String? = null,
    highlightColor: Color? = null,
    dense: Boolean = false,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(if (dense) 6.dp else 8.dp),
    ) {
        options.forEach { word ->
            val isHighlight = highlightColor != null &&
                highlightWord != null && word.equals(highlightWord, ignoreCase = true)
            val enabled = word !in disabledWords
            BivrChip(
                text = word,
                active = enabled || isHighlight,
                dense = dense,
                customAccent = if (isHighlight) highlightColor else null,
                shakeNonce = if (word == shakeWord) shakeNonce else 0,
                onTap = if (enabled) {
                    { onTap(word) }
                } else {
                    null
                },
            )
        }
    }
}
