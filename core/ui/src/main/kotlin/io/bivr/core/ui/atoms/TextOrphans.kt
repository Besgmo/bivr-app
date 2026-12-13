package io.bivr.core.ui.atoms

/**
 * Typographic "no-orphans" helper.
 *
 * Ukrainian (and Russian) typography avoids leaving short function words
 * (prepositions, conjunctions, particles) dangling at the end of a line, and
 * avoids a single word sitting alone on the last line. The fix is purely at the
 * text level: glue the offending word to its neighbour with a **non-breaking
 * space** (` `). The Compose line-breaker then never breaks at that gap, so
 * the hanging word is carried to the next line together with its neighbour.
 *
 * Usage — just wrap any display string where you want clean wrapping:
 * ```
 * Text(text = stringResource(R.string.onboarding_splash_title).noOrphans())
 * Text(text = "Вчися у власному темпі".noOrphans())
 * ```
 * It only changes spaces (never letters), so it's safe to apply blindly. For
 * `stringResource` it's a no-op on already-glued text.
 */

private const val NBSP = ' '

/**
 * Short function words (English, Ukrainian, and supported European locales)
 * that shouldn't dangle alone at the end of a wrapped line.
 */
private val ShortWords: Set<String> = setOf(
    // English prepositions, articles & short conjunctions
    "a", "an", "as", "at", "by", "if", "in", "is", "it", "my", "no", "of",
    "on", "or", "so", "to", "up", "us", "we", "the", "for", "and",
    // European short prepositions/conjunctions (es, de, fr, pl)
    "el", "la", "de", "en", "al", "un", "le", "du", "au", "et", "ou", "ni",
    "im", "am", "zu", "um", "ab", "ob", "na", "po", "do", "od", "za", "we", "ze",
    // Ukrainian conjunctions, prepositions & particles
    "а", "і", "й", "та", "чи", "бо", "що", "як", "де", "то", "так",
    "в", "у", "з", "зі", "із", "зо", "о", "об", "к", "ко", "с",
    "на", "за", "по", "до", "від", "для", "без", "при", "про", "під", "над",
    "не", "ні", "ж", "же", "б", "би", "це", "ще", "аж", "ось", "от", "ну", "хай",
)

/**
 * Returns the string with non-breaking spaces inserted so that:
 *  - any short function word (see [ShortWords]) or 1–2 letter word binds to the
 *    word that follows it, and
 *  - (when [bindLastPair]) the final two words stay together, preventing a lone
 *    orphan word on the last line.
 *
 * Only regular spaces (`' '`) are touched; existing line breaks and other
 * whitespace are left as-is.
 *
 * @param bindLastPair glue the last two words together (default true). Disable
 *   for long paragraphs where you don't mind the last word wrapping alone.
 * @param maxLastWordLen only bind the last pair when the final word is at most
 *   this many characters — avoids dragging a long word up a line.
 */
fun String.noOrphans(bindLastPair: Boolean = true, maxLastWordLen: Int = 12): String {
    if (isBlank() || ' ' !in this) return this

    val tokens = split(' ')
    val sb = StringBuilder(length)
    for (i in tokens.indices) {
        sb.append(tokens[i])
        if (i == tokens.lastIndex) break

        val cleaned = tokens[i].filter { it.isLetter() }.lowercase()
        val isShort = cleaned.length <= 2 || cleaned in ShortWords

        val lastPair = bindLastPair &&
            i == tokens.lastIndex - 1 &&
            tokens.last().count { it.isLetter() } <= maxLastWordLen

        sb.append(if (isShort || lastPair) NBSP else ' ')
    }
    return sb.toString()
}
