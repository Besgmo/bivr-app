package io.bivr.core.model

/**
 * A keyword **resolved for the current study + interface languages** (lives inside a
 * resolved [Card]). The chip the learner taps.
 *
 * [word] is in the study language; [meaning] is its sense in the interface language.
 * [anchor] is the English-anchor lemma it came from (kept for matching/debug).
 */
data class Keyword(
    /** The word as it appears in the study-language phrase (the chip label). */
    val word: String,
    /** The word's meaning in the interface language; null when absent. */
    val meaning: String? = null,
    /** Phonetic transcription; only populated when study language is English. */
    val transcription: String? = null,
    val pos: String? = null,
    /** Study-language per-word audio URL; null when not generated. */
    val voiceUrl: String? = null,
    /** English-anchor lemma this keyword resolved from. */
    val anchor: String = word,
)
