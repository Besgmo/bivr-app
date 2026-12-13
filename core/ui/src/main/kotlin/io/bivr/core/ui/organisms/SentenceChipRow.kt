package io.bivr.core.ui.organisms

import io.bivr.core.ui.molecules.BivrChip
import io.bivr.core.ui.molecules.WordTooltipPopup

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.bivr.core.model.Keyword
import io.bivr.core.ui.tokens.feedback.BivrSound
import io.bivr.core.ui.tokens.BivrPalette
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.random.Random

/**
 * Renders [words] as chips, highlighting any whose normalized form matches one
 * of the [keywords]. Tapping a key word, or any word with a transcription, pops
 * a [WordTooltipPopup] anchored above it.
 *
 * @param wordTranscriptions how each of [words] sounds, in order; may be empty.
 * @param hiddenKeywords chips matching any of these render as empty dashed
 *   placeholders (the "guess me" slots in game step 2) — no accent fill, no
 *   tooltip.
 * @param targetKeyword the hidden keyword currently being guessed — its slot
 *   gets an accent-coloured dash so the learner knows which blank the options
 *   below fill (matters once several chips are hidden at once).
 * @param hiddenSentenceFraction fog: enough NON-keyword chips are hidden (as
 *   plain placeholders, deterministically picked via [fogSeed]) for the total
 *   hidden count to reach this fraction of the sentence. Blocks solving the
 *   blank purely from the surrounding words. 0 = no fog.
 * @param onTooltipOpened fired when a keyword's tooltip is newly opened —
 *   the game uses it to award discovery points.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentenceChipRow(
    words: List<String>,
    keywords: List<Keyword>,
    sentenceTranslation: String,
    modifier: Modifier = Modifier,
    hiddenKeywords: Set<Keyword> = emptySet(),
    targetKeyword: Keyword? = null,
    hiddenSentenceFraction: Float = 0f,
    fogSeed: Int = 0,
    dense: Boolean = false,
    wordTranscriptions: List<String> = emptyList(),
    onTooltipOpened: ((Keyword) -> Unit)? = null,
) {
    val keywordByKey = remember(keywords) { buildKeywordLookup(keywords) }

    // Fog: indices of non-keyword chips hidden so the sentence can't be read
    // around the blanks. Seeded per card (not per step) so the same fillers
    // stay fogged across a card's guesses instead of reshuffling every step.
    val foggedIndices: Set<Int> = remember(words, keywords, hiddenSentenceFraction, fogSeed) {
        computeFoggedIndices(words, keywordByKey, hiddenSentenceFraction, fogSeed)
    }

    // Track which chip index has its tooltip open; null = none. Index, not
    // Keyword, so two identical words in a sentence each get their own anchor.
    var openedIndex by remember { mutableStateOf<Int?>(null) }

    // Layout positions of each chip in the root window. Used to figure out
    // whether a sibling chip is in the same FlowRow row as the expanded one
    // (push it horizontally) or in a different row (push it vertically).
    val chipPositions = remember { mutableStateMapOf<Int, Offset>() }
    val density = LocalDensity.current
    val context = LocalContext.current
    val pushDistancePx = with(density) { PushDistanceDp.dp.toPx() }
    val rowTolerancePx = with(density) { RowToleranceDp.dp.toPx() }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(if (dense) 6.dp else 8.dp),
    ) {
        words.forEachIndexed { index, word ->
            val stripped = word.replace(Regex("[^\\p{L}'-]"), "").lowercase()
            val matched = matchKeyword(stripped, keywordByKey)
            val isHidden = (matched != null && matched in hiddenKeywords) ||
                (matched == null && index in foggedIndices)
            val isTarget = matched != null && matched == targetKeyword && isHidden
            val sound = wordTranscriptions.getOrNull(index)?.takeIf { it.isNotBlank() }
            val tappable = !isHidden && stripped.isNotEmpty() && (matched != null || sound != null)
            val isExpanded = openedIndex == index && tappable
            val opened = openedIndex
            val isPushed = opened != null && !isExpanded

            // Push direction depends on this chip's position relative to the
            // expanded chip — same row → horizontally aside, different row →
            // vertically away. Zero offset until both positions are measured.
            val openedPos = if (opened != null) chipPositions[opened] else null
            val thisPos = chipPositions[index]

            var pushXTargetPx = 0f
            var pushYTargetPx = 0f
            if (isPushed && openedPos != null && thisPos != null) {
                val sameRow = abs(thisPos.y - openedPos.y) < rowTolerancePx
                if (sameRow) {
                    pushXTargetPx = if (thisPos.x < openedPos.x) -pushDistancePx else pushDistancePx
                } else {
                    pushYTargetPx = if (thisPos.y < openedPos.y) -pushDistancePx else pushDistancePx
                }
            }

            val pushX by animateFloatAsState(
                targetValue = pushXTargetPx,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
                label = "chip-push-x",
            )
            val pushY by animateFloatAsState(
                targetValue = pushYTargetPx,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
                label = "chip-push-y",
            )
            val pushAlpha by animateFloatAsState(
                targetValue = if (isPushed) PushedAlpha else 1f,
                animationSpec = tween(durationMillis = 180),
                label = "chip-push-alpha",
            )

            Box(
                modifier = Modifier
                    .onGloballyPositioned { coords ->
                        chipPositions[index] = coords.positionInRoot()
                    }
                    .graphicsLayer {
                        translationX = pushX
                        translationY = pushY
                        alpha = pushAlpha
                    },
            ) {
                BivrChip(
                    text = word,
                    active = matched != null && !isHidden,
                    expanded = isExpanded,
                    empty = isHidden,
                    dense = dense,
                    plain = matched == null,
                    // The slot under guess gets an accent dash so it stands out
                    // from fogged fillers and not-yet-reached keywords.
                    // We pass null for the target so it uses the vibrant EmptyDashColor,
                    // and BivrPalette.Accent (faded light purple) for the others.
                    customDashColor = if (isTarget) null else BivrPalette.Accent,
                    tappable = tappable,
                    onTap = if (tappable) {
                        {
                            // Newly summoning the hint on a key word → chime.
                            if (openedIndex != index && matched != null) {
                                onTooltipOpened?.invoke(matched)
                                BivrSound.correct(context)
                            }
                            openedIndex = index
                        }
                    } else {
                        null
                    },
                )
                if (isExpanded) {
                    WordTooltipPopup(
                        sentenceTranslation = sentenceTranslation,
                        wordTranslation = if (matched != null) {
                            matched.meaning ?: matched.word
                        } else {
                            word.trim { !it.isLetterOrDigit() }
                        },
                        transcription = sound ?: matched?.transcription,
                        onDismiss = { openedIndex = null },
                    )
                }
            }
        }
    }
}

/** Normalized lookup for matching sentence chips to [keywords] — exact form,
 *  stem and irregular-verb variants all map back to the keyword. */
internal fun buildKeywordLookup(keywords: List<Keyword>): Map<String, Keyword> = buildMap {
    keywords.forEach { kw ->
        val base = kw.word.lowercase().trim()
        if (base.isEmpty()) return@forEach
        (sequenceOf(base, stem(base)) + irregularToBase(base)).forEach { key ->
            putIfAbsent(key, kw)
        }
    }
}

/**
 * Deterministic fog pick: enough NON-keyword chip indices for the total hidden
 * count (keyword chips + fog) to reach [hiddenSentenceFraction] of the
 * sentence. Same [fogSeed] → same pick; punctuation-only chips are never
 * fogged. Extracted from the composable for unit testing.
 */
internal fun computeFoggedIndices(
    words: List<String>,
    keywordLookup: Map<String, Keyword>,
    hiddenSentenceFraction: Float,
    fogSeed: Int,
): Set<Int> {
    if (hiddenSentenceFraction <= 0f) return emptySet()
    val keywordChipCount = words.count { word ->
        matchKeyword(stripChip(word), keywordLookup) != null
    }
    val targetHidden = ceil(words.size * hiddenSentenceFraction).toInt()
    val fogCount = (targetHidden - keywordChipCount).coerceAtLeast(0)
    return words.indices
        .filter { index ->
            val stripped = stripChip(words[index])
            stripped.isNotEmpty() && matchKeyword(stripped, keywordLookup) == null
        }
        .shuffled(Random(fogSeed))
        .take(fogCount)
        .toSet()
}

private fun stripChip(word: String) = word.replace(Regex("[^\\p{L}'-]"), "").lowercase()

/** Bidirectional match: exact, stem, irregular-group, then prefix (≥4). */
private fun matchKeyword(stripped: String, lookup: Map<String, Keyword>): Keyword? {
    if (stripped.isEmpty()) return null

    val candidates = setOf(stripped, stem(stripped)) + irregularToBase(stripped)
    candidates.forEach { c -> lookup[c]?.let { return it } }

    lookup.entries.forEach { (key, kw) ->
        candidates.forEach { c ->
            if (key.length >= PrefixMinLen && c.startsWith(key)) return kw
            if (c.length >= PrefixMinLen && key.startsWith(c)) return kw
        }
    }
    return null
}

/** Naive English stemmer — strips -ing / -ed / -s / -es / -ies / -ied. */
private fun stem(word: String): String {
    if (word.length <= 3) return word
    return when {
        word.endsWith("ies") && word.length > 4 -> word.dropLast(3) + "y"
        word.endsWith("ied") && word.length > 4 -> word.dropLast(3) + "y"
        word.endsWith("ing") && word.length > 5 -> {
            val base = word.dropLast(3)
            if (base.length >= 2 && base[base.lastIndex] == base[base.lastIndex - 1]) {
                base.dropLast(1)
            } else base
        }
        word.endsWith("ed") && word.length > 4 -> {
            val base = word.dropLast(2)
            if (base.length >= 2 && base[base.lastIndex] == base[base.lastIndex - 1]) {
                base.dropLast(1)
            } else base
        }
        word.endsWith("es") && word.length > 4 -> word.dropLast(2)
        word.endsWith("s") && word.length > 3 -> word.dropLast(1)
        else -> word
    }
}

private fun irregularToBase(word: String): Set<String> =
    IRREGULAR_VERB_GROUPS.firstOrNull { word in it } ?: emptySet()

private val IRREGULAR_VERB_GROUPS: List<Set<String>> = listOf(
    setOf("be", "am", "is", "are", "was", "were", "been", "being"),
    setOf("have", "has", "had", "having"),
    setOf("do", "does", "did", "done", "doing"),
    setOf("go", "goes", "went", "gone", "going"),
    setOf("come", "comes", "came", "coming"),
    setOf("see", "sees", "saw", "seen", "seeing"),
    setOf("eat", "eats", "ate", "eaten", "eating"),
    setOf("drink", "drinks", "drank", "drunk", "drinking"),
    setOf("run", "runs", "ran", "running"),
    setOf("swim", "swims", "swam", "swum", "swimming"),
    setOf("sit", "sits", "sat", "sitting"),
    setOf("stand", "stands", "stood", "standing"),
    setOf("sleep", "sleeps", "slept", "sleeping"),
    setOf("make", "makes", "made", "making"),
    setOf("take", "takes", "took", "taken", "taking"),
    setOf("give", "gives", "gave", "given", "giving"),
    setOf("get", "gets", "got", "gotten", "getting"),
    setOf("write", "writes", "wrote", "written", "writing"),
    setOf("read", "reads", "reading"),
    setOf("speak", "speaks", "spoke", "spoken", "speaking"),
    setOf("say", "says", "said", "saying"),
    setOf("tell", "tells", "told", "telling"),
    setOf("think", "thinks", "thought", "thinking"),
    setOf("know", "knows", "knew", "known", "knowing"),
    setOf("buy", "buys", "bought", "buying"),
    setOf("bring", "brings", "brought", "bringing"),
    setOf("catch", "catches", "caught", "catching"),
    setOf("teach", "teaches", "taught", "teaching"),
    setOf("fly", "flies", "flew", "flown", "flying"),
    setOf("draw", "draws", "drew", "drawn", "drawing"),
    setOf("ride", "rides", "rode", "ridden", "riding"),
    setOf("drive", "drives", "drove", "driven", "driving"),
    setOf("fall", "falls", "fell", "fallen", "falling"),
    setOf("feel", "feels", "felt", "feeling"),
    setOf("hold", "holds", "held", "holding"),
    setOf("hear", "hears", "heard", "hearing"),
    setOf("find", "finds", "found", "finding"),
    setOf("leave", "leaves", "left", "leaving"),
    setOf("lose", "loses", "lost", "losing"),
    setOf("meet", "meets", "met", "meeting"),
    setOf("put", "puts", "putting"),
    setOf("sing", "sings", "sang", "sung", "singing"),
    setOf("wear", "wears", "wore", "worn", "wearing"),
    setOf("win", "wins", "won", "winning"),
    setOf("hide", "hides", "hid", "hidden", "hiding"),
    setOf("rise", "rises", "rose", "risen", "rising"),
    setOf("shine", "shines", "shone", "shining"),
    setOf("throw", "throws", "threw", "thrown", "throwing"),
)

private const val PrefixMinLen = 4

/** How far a non-expanded chip drifts when a sibling's tooltip is open. */
private const val PushDistanceDp = 8f

/** Opacity for chips that aren't the focus of an open tooltip. */
private const val PushedAlpha = 0.45f

/**
 * Vertical distance (dp) within which two chips are considered to be on the
 * same FlowRow row. Chip + vertical gap is ~55dp on default styling, so 20dp
 * cleanly separates rows while tolerating font-baseline rounding.
 */
private const val RowToleranceDp = 20f
