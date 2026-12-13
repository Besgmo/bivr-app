package io.bivr.core.ui.molecules

import io.bivr.core.ui.atoms.MarkdownSegment
import io.bivr.core.ui.atoms.MarkdownText
import io.bivr.core.ui.atoms.PlateDensity
import io.bivr.core.ui.atoms.parseMarkdownSegments

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import io.bivr.core.ui.atoms.BivrPlate
import io.bivr.core.ui.tokens.Spacing
import kotlinx.coroutines.launch

/**
 * Renders multi-line markup examples with TAPpable inline elements.
 *
 * Unlike [MarkdownText] (which embeds chips via `InlineTextContent` inside a single
 * `Text` and is subject to placeholder-measurement quirks), this composable uses
 * a `FlowRow` of explicit, intrinsic-sized children. That gives pixel-perfect
 * centering: every chip is a real `Surface`-shaped composable, not a synthetic
 * placeholder slot.
 *
 * Layout rules:
 *  - Lines are split on `\n`. Each line gets its own `FlowRow`.
 *  - Within a line, **bold** / `code` / __italic__ segments become individual
 *    intrinsic children; plain text segments stay as one [Text] each.
 *  - **bold** and `code` segments that have a non-null entry in [translations]
 *    are wrapped in a Material3 tooltip so the translation pops up next to them.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TranslatedExamples(
    markup: String,
    translations: Map<String, String>,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
) {
    val resolved = LocalTextStyle.current.merge(style)
    val lines = remember(markup) { markup.split("\n") }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        lines.forEach { line ->
            if (line.isBlank()) return@forEach
            val segments = remember(line) { parseMarkdownSegments(line) }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                segments.forEach { seg ->
                    when (seg) {
                        is MarkdownSegment.Plain -> PlainPiece(seg.text, resolved)
                        is MarkdownSegment.Italic -> Text(
                            text = seg.text,
                            style = resolved.copy(fontStyle = FontStyle.Italic),
                        )
                        is MarkdownSegment.Bold -> BoldPiece(
                            text = seg.text,
                            translation = translations[seg.text],
                            style = resolved,
                        )
                        is MarkdownSegment.Code -> BivrPlate(
                            text = seg.text,
                            style = resolved,
                            density = PlateDensity.Compact,
                            tooltipText = translations[seg.text],
                        )
                    }
                }
            }
        }
    }
}

/**
 * Plain text inside a FlowRow can't span beyond a single layout token, so emit
 * each whitespace-separated chunk as its own [Text]. That way wrapping happens
 * between words naturally, and chips sit cleanly next to neighbouring words.
 */
@Composable
private fun PlainPiece(text: String, style: TextStyle) {
    val pieces = remember(text) { text.split(Regex("\\s+")).filter { it.isNotBlank() } }
    pieces.forEach { piece ->
        Text(text = piece, style = style)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoldPiece(
    text: String,
    translation: String?,
    style: TextStyle,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val boldStyle = style.copy(fontWeight = FontWeight.SemiBold, color = accentColor)

    if (translation == null) {
        Text(text = text, style = boldStyle)
        return
    }

    val tooltipState = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip(
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            ) { Text(text = translation) }
        },
        state = tooltipState,
    ) {
        Text(
            text = text,
            style = boldStyle,
            modifier = Modifier.clickable { scope.launch { tooltipState.show() } },
        )
    }
}
