package io.bivr.core.model

/**
 * Pure resolution of a [CardBundle] into a single-language [Card] for the given
 * **study** (the language being learned) and **interface** (the learner's own
 * language) selections. The one place the mini-game render rules live.
 *
 * Fallback policy (matches the backend edge cases):
 *  - phrase missing for study → fall back to English, then any available record;
 *  - meaning missing for interface → fall back to English, then the study phrase;
 *  - transcription only meaningful for study="en" (per-word) or when a study record
 *    actually carries a phrase transcription; null otherwise → UI hides the line;
 *  - explanation/voice null → UI hides that affordance.
 */
object CardLocalizer {

    const val BASE_LANGUAGE = "en"

    /** Interface languages whose readers expect Cyrillic-respelling transcription;
     *  everyone else gets the IPA/Latin variant. */
    private val CYRILLIC_INTERFACES = setOf("uk", "ru", "be", "bg", "sr", "mk")

    fun resolve(bundle: CardBundle, study: String, interfaceLang: String): Card {
        val studyTr = bundle.translations.pick(study)
        val ifaceTr = bundle.translations.pick(interfaceLang)

        val phrase = studyTr?.phrase
            ?: bundle.translations.pick(BASE_LANGUAGE)?.phrase
            ?: bundle.translations.values.firstOrNull()?.phrase
            ?: ""
        val meaning = ifaceTr?.phrase ?: phrase

        val isEnglishStudy = (studyTr?.language ?: study).equals(BASE_LANGUAGE, ignoreCase = true)
        // The transcription is OF the study word, but which script to show depends
        // on the INTERFACE reader: Cyrillic respelling vs IPA/Latin. Prefer the
        // matching variant, fall back to the other so something always shows.
        val cyrillicReader = interfaceLang.lowercase() in CYRILLIC_INTERFACES

        val keywords = bundle.anchors.map { anchor ->
            val cyr = studyTr?.keywordTranscriptions?.get(anchor.word)
                ?: anchor.transcriptionEn.takeIf { isEnglishStudy }
            val ipa = studyTr?.keywordTranscriptionsIpa?.get(anchor.word)
            Keyword(
                word = studyTr?.keywordTranslations?.get(anchor.word) ?: anchor.word,
                meaning = ifaceTr?.keywordTranslations?.get(anchor.word),
                transcription = if (cyrillicReader) (cyr ?: ipa) else (ipa ?: cyr),
                pos = anchor.pos,
                voiceUrl = studyTr?.keywordVoices?.get(anchor.word),
                anchor = anchor.word,
            )
        }

        val phraseTranscription = if (cyrillicReader) {
            studyTr?.transcription ?: studyTr?.transcriptionIpa
        } else {
            studyTr?.transcriptionIpa ?: studyTr?.transcription
        }

        return Card(
            id = bundle.id,
            imageUrl = bundle.imageUrl,
            imageVersion = bundle.imageVersion,
            topic = bundle.topic,
            level = bundle.level,
            phrase = phrase,
            transcription = phraseTranscription,
            meaning = meaning,
            explanation = studyTr?.explanation,
            voicePhraseUrl = studyTr?.voicePhraseUrl,
            voiceVersion = studyTr?.voiceVersion,
            keywords = keywords,
            wordTranscriptions = perWord(phrase, phraseTranscription),
        )
    }

    /** The phrase transcription cut into one piece per word, so any word can be
     *  tapped to see how it sounds. */
    private fun perWord(phrase: String, transcription: String?): List<String> {
        val parts = transcription?.trim()?.split(Regex("\\s+"))?.map { it.trim(*Punctuation) }
        return if (parts != null && parts.size == phrase.split(" ").size) parts else emptyList()
    }

    private val Punctuation = charArrayOf('.', ',', '!', '?', ';', ':', '"', '/', '[', ']')

    /** Case-insensitive language lookup. */
    private fun Map<String, CardTranslation>.pick(language: String): CardTranslation? =
        this[language] ?: entries.firstOrNull { it.key.equals(language, ignoreCase = true) }?.value
}
