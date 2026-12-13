package io.bivr.core.model

/**
 * A flashcard **resolved for one (study, interface) language pair** — the unit the
 * mini-game plays. Produced by [CardLocalizer] from a [CardBundle].
 *
 *  - [phrase] / [keywords] / [transcription] / [voicePhraseUrl] are in the **study**
 *    language (what the learner decomposes).
 *  - [meaning] and each [Keyword.meaning] are in the **interface** language (the
 *    crutch shown to help).
 *  - [explanation] is the study record's grammar note (authored in Ukrainian).
 *
 * [imageVersion] is a cache-buster: when the image at [imageUrl] is regenerated but
 * keeps the same URL, bumping this forces Coil to re-download. See [versionedImageUrl].
 */
data class Card(
    val id: String,
    val imageUrl: String,
    val imageVersion: Long?,
    val topic: String?,
    val level: CefrLevel?,
    /** Main phrase in the study language — the puzzle to decompose. */
    val phrase: String,
    /** Phonetic transcription of [phrase]; null when the study language has none yet. */
    val transcription: String?,
    /** The phrase's meaning in the interface language (shown above the phrase). */
    val meaning: String,
    /** Short grammar/usage note (Ukrainian); null when absent. */
    val explanation: String?,
    /** Study-language phrase audio URL; null when not generated. */
    val voicePhraseUrl: String?,
    val voiceVersion: Long?,
    val keywords: List<Keyword>,
    /** How each space-separated word of [phrase] sounds, in order; empty when the
     *  transcription doesn't line up with the words. */
    val wordTranscriptions: List<String> = emptyList(),
) {
    /**
     * [imageUrl] with `?v=<imageVersion>` appended (or `&v=...` if the URL already
     * has a query string). Returns the bare URL when there's no version.
     */
    val versionedImageUrl: String
        get() = imageUrl.withVersion(imageVersion)

    /** Study-language phrase audio URL with its cache-busting version, or null. */
    val versionedVoiceUrl: String?
        get() = voicePhraseUrl?.withVersion(voiceVersion)
}

enum class CefrLevel { A1, A2, B1, B2, C1, C2 }

/**
 * The picture that stands for a group of cards, such as a topic tile: a drawn
 * one when there is any, else an emoji stand-in.
 */
fun List<Card>.coverImageUrl(): String? =
    (firstOrNull { !it.imageUrl.startsWith("emoji:") } ?: firstOrNull())?.versionedImageUrl

/** Appends `?v=<version>` / `&v=<version>` to a URL for cache-busting. */
fun String.withVersion(version: Long?): String = when {
    version == null -> this
    "?" in this -> "$this&v=$version"
    else -> "$this?v=$version"
}
