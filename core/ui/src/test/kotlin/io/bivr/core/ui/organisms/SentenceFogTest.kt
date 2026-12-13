package io.bivr.core.ui.organisms

import io.bivr.core.model.Keyword
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The guess-phase fog: hides enough filler words for keywords+fog to cover
 * the configured fraction of the sentence, deterministically, never touching
 * keyword chips or punctuation-only chips.
 */
class SentenceFogTest {

    // "I usually drink strong coffee before my morning meeting ." → 10 chips,
    // keywords: drink, coffee.
    private val words = listOf(
        "I", "usually", "drink", "strong", "coffee",
        "before", "my", "morning", "meeting", ".",
    )
    private val keywords = listOf(Keyword(word = "drink"), Keyword(word = "coffee"))
    private val lookup = buildKeywordLookup(keywords)

    @Test
    fun `zero fraction means no fog`() {
        assertEquals(
            emptySet<Int>(),
            computeFoggedIndices(words, lookup, hiddenSentenceFraction = 0f, fogSeed = 1),
        )
    }

    @Test
    fun `keywords plus fog cover the requested fraction`() {
        val fog = computeFoggedIndices(words, lookup, hiddenSentenceFraction = 0.5f, fogSeed = 42)
        // ceil(10 × 0.5) = 5 hidden total; 2 are keyword chips → 3 fogged fillers.
        assertEquals(3, fog.size)
    }

    @Test
    fun `fog never covers keyword chips or punctuation`() {
        val fog = computeFoggedIndices(words, lookup, hiddenSentenceFraction = 0.9f, fogSeed = 7)
        assertTrue(2 !in fog) // "drink"
        assertTrue(4 !in fog) // "coffee"
        assertTrue(9 !in fog) // "." has no letters
    }

    @Test
    fun `same seed gives the same fog`() {
        val a = computeFoggedIndices(words, lookup, 0.5f, fogSeed = 123)
        val b = computeFoggedIndices(words, lookup, 0.5f, fogSeed = 123)
        assertEquals(a, b)
    }

    @Test
    fun `enough keywords alone need no fog`() {
        // 4 chips, 2 keywords, fraction 0.5 → target 2 hidden — keywords cover it.
        val short = listOf("drink", "coffee", "now", "!")
        val fog = computeFoggedIndices(short, lookup, 0.5f, fogSeed = 1)
        assertEquals(emptySet<Int>(), fog)
    }

    @Test
    fun `stemmed and irregular forms still count as keyword chips`() {
        // "drank" matches keyword "drink" through the irregular-verb group.
        val sentence = listOf("She", "drank", "coffee", "yesterday")
        val fog = computeFoggedIndices(sentence, lookup, 0.5f, fogSeed = 5)
        // ceil(4 × 0.5) = 2 hidden; both covered by keyword chips → no fog.
        assertEquals(emptySet<Int>(), fog)
    }
}
