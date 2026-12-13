package io.bivr.core.ui.atoms

import io.bivr.core.ui.molecules.TranslatedExamples

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import io.bivr.core.ui.tokens.Spacing

/**
 * Inline-markdown renderer for flowing prose: tutor chat replies, grammar notes, etc.
 *
 *   **bold**          → SemiBold + primary accent color
 *   __italic__        → italic
 *   `inline code`     → [BivrPlate] chip embedded as `InlineTextContent`
 *
 * For richer interactive lists (e.g. brief examples that need translation tooltips
 * on bold AND code segments), use [TranslatedExamples] instead — it lays everything
 * out as `FlowRow` of explicit composables and avoids inline-content placeholder quirks.
 */
@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
) {
    val resolvedStyle = LocalTextStyle.current.merge(style)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val boldColor = MaterialTheme.colorScheme.primary
    val chipContainer = MaterialTheme.colorScheme.tertiaryContainer
    val chipContent = MaterialTheme.colorScheme.onTertiaryContainer

    val segments = remember(text) { parseMarkdownSegments(text) }

    val codeSegments = remember(segments) {
        segments.withIndex().filter { it.value is MarkdownSegment.Code }
    }

    val horizontalPadDp = Spacing.sm
    val verticalPadDp = Spacing.xs

    val inlineContent = remember(codeSegments, resolvedStyle, density, chipContainer, chipContent) {
        codeSegments.associate { (index, seg) ->
            val codeText = (seg as MarkdownSegment.Code).text
            val measured = measurer.measure(AnnotatedString(codeText), resolvedStyle)
            val widthPx = measured.size.width + with(density) { (horizontalPadDp * 2).toPx() }
            val heightPx = measured.size.height + with(density) { (verticalPadDp * 2).toPx() }
            val widthSp = with(density) { widthPx.toSp() }
            val heightSp = with(density) { heightPx.toSp() }

            "chip_$index" to InlineTextContent(
                placeholder = Placeholder(
                    width = widthSp,
                    height = heightSp,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                ),
                children = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        BivrPlate(
                            text = codeText,
                            style = resolvedStyle,
                            density = PlateDensity.Compact,
                            container = chipContainer,
                            content = chipContent,
                        )
                    }
                },
            )
        }
    }

    val annotated = remember(segments, boldColor) {
        buildAnnotatedString {
            segments.forEachIndexed { index, segment ->
                when (segment) {
                    is MarkdownSegment.Plain -> append(segment.text)
                    is MarkdownSegment.Bold -> withStyle(
                        SpanStyle(fontWeight = FontWeight.SemiBold, color = boldColor),
                    ) { append(segment.text) }
                    is MarkdownSegment.Italic -> withStyle(
                        SpanStyle(fontStyle = FontStyle.Italic),
                    ) { append(segment.text) }
                    is MarkdownSegment.Code -> appendInlineContent("chip_$index", segment.text)
                }
            }
        }
    }

    Text(
        text = annotated,
        modifier = modifier,
        style = style,
        inlineContent = inlineContent,
    )
}
