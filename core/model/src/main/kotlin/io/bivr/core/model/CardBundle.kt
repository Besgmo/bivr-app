package io.bivr.core.model

/**
 * Raw, language-neutral content for one flashcard: the concept core plus every
 * language's localized record. This is what the network fetches and the cache
 * stores. The game never plays this directly — [CardLocalizer] resolves it into a
 * single-language [Card] for the current study + interface languages.
 *
 *  - [anchors] are the English-anchor lemmas (the pivot every language's keyword
 *    map is keyed by), in word order.
 *  - [translations] is keyed by language code ("en", "uk", "es", "de", "fr", "pl").
 */
data class CardBundle(
    val id: String,
    val imageUrl: String,
    val imageVersion: Long?,
    val topic: String?,
    val level: CefrLevel?,
    val anchors: List<KeywordAnchor>,
    val translations: Map<String, CardTranslation>,
    /** Max `updated_at` (epoch ms, server clock) across this card's translations —
     *  the freshness signal the delta-sync uses to catch translation-only edits
     *  (which don't bump `image_version`). 0 when unknown. */
    val translationsStamp: Long = 0L,
)

/**
 * English-anchor lemma carried on the `cards` row. The pivot that ties a word
 * together across languages: every [CardTranslation.keywordTranslations] /
 * [CardTranslation.keywordVoices] map is keyed by [word] (the English lemma).
 */
data class KeywordAnchor(
    val word: String,
    val pos: String? = null,
    /** Cyrillic-phonetic of the English lemma — only meaningful for study="en". */
    val transcriptionEn: String? = null,
    val voiceUrlEn: String? = null,
)

/** One language's localized view of a card (a `card_translations` row). */
data class CardTranslation(
    val language: String,
    /** The full phrase in [language]. */
    val phrase: String,
    /** Cyrillic-phonetic of the whole phrase in [language]; null for native/uk.
     *  Shown to Cyrillic-script interfaces. */
    val transcription: String? = null,
    /** IPA / Latin-phonetic of the whole phrase; shown to Latin-script interfaces. */
    val transcriptionIpa: String? = null,
    /** Short Ukrainian-language grammar/nuance note about the phrase. */
    val explanation: String? = null,
    /** English-lemma → word in [language]. */
    val keywordTranslations: Map<String, String> = emptyMap(),
    /** English-lemma → per-word Cyrillic-phonetic transcription in [language]. */
    val keywordTranscriptions: Map<String, String> = emptyMap(),
    /** English-lemma → per-word IPA/Latin-phonetic transcription in [language]. */
    val keywordTranscriptionsIpa: Map<String, String> = emptyMap(),
    val voicePhraseUrl: String? = null,
    val voiceVersion: Long? = null,
    /** English-lemma → per-word MP3 URL in [language]. */
    val keywordVoices: Map<String, String> = emptyMap(),
)
