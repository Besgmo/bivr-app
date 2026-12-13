package io.bivr.core.ui.atoms

import io.bivr.core.ui.molecules.TranslatedExamples

/**
 * Inline markdown segment. Shared between [MarkdownText] (Text + inline content
 * rendering) and [TranslatedExamples] (FlowRow of explicit composables).
 *
 * Marker vocabulary:
 *   **text**  → [Bold]
 *   __text__  → [Italic]
 *   `text`    → [Code]
 *   anything else → [Plain]
 */
internal sealed interface MarkdownSegment {
    val text: String

    data class Plain(override val text: String) : MarkdownSegment
    data class Bold(override val text: String) : MarkdownSegment
    data class Italic(override val text: String) : MarkdownSegment
    data class Code(override val text: String) : MarkdownSegment
}

/** Left-to-right scanner. Unterminated markers are emitted as plain text. */
internal fun parseMarkdownSegments(source: String): List<MarkdownSegment> {
    val out = mutableListOf<MarkdownSegment>()
    val plain = StringBuilder()
    var i = 0
    while (i < source.length) {
        val matched: Pair<MarkdownSegment, Int>? = when {
            source.startsWith("**", i) -> tryExtractDouble(source, i, "**")?.let {
                MarkdownSegment.Bold(it.first) to it.second
            }
            source.startsWith("__", i) -> tryExtractDouble(source, i, "__")?.let {
                MarkdownSegment.Italic(it.first) to it.second
            }
            source[i] == '`' -> tryExtractSingle(source, i, '`')?.let {
                MarkdownSegment.Code(it.first) to it.second
            }
            else -> null
        }
        if (matched != null) {
            if (plain.isNotEmpty()) {
                out += MarkdownSegment.Plain(plain.toString())
                plain.clear()
            }
            out += matched.first
            i = matched.second
        } else {
            plain.append(source[i])
            i++
        }
    }
    if (plain.isNotEmpty()) out += MarkdownSegment.Plain(plain.toString())
    return out
}

private fun tryExtractDouble(source: String, start: Int, marker: String): Pair<String, Int>? {
    val markerLen = marker.length
    val end = source.indexOf(marker, start + markerLen)
    if (end == -1) return null
    return source.substring(start + markerLen, end) to (end + markerLen)
}

private fun tryExtractSingle(source: String, start: Int, marker: Char): Pair<String, Int>? {
    val end = source.indexOf(marker, start + 1)
    if (end == -1) return null
    return source.substring(start + 1, end) to (end + 1)
}
