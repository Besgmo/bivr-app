package io.bivr.core.network.supabase

import io.bivr.core.model.CardTranslation
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * One row of the embedded `card_translations` array — a card's localized record for
 * a single [language]. Maps to the domain [CardTranslation].
 *
 * Foreign-language `transcription` / `explanation` / voice columns exist but are
 * often still null (not generated yet) — all optional, so this decodes cleanly and
 * the UI hides empty affordances.
 */
@Serializable
data class CardTranslationDto(
    val language: String,
    @SerialName("phrase_translation") val phraseTranslation: String? = null,
    val transcription: String? = null,
    @SerialName("transcription_ipa") val transcriptionIpa: String? = null,
    val explanation: String? = null,
    @SerialName("keyword_translations") val keywordTranslations: JsonElement? = null,
    @SerialName("keyword_transcriptions") val keywordTranscriptions: JsonElement? = null,
    @SerialName("keyword_transcriptions_ipa") val keywordTranscriptionsIpa: JsonElement? = null,
    @SerialName("voice_phrase_url") val voicePhraseUrl: String? = null,
    @SerialName("voice_version") val voiceVersion: Long? = null,
    @SerialName("keyword_voices") val keywordVoices: JsonElement? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toDomain(): CardTranslation = CardTranslation(
        language = language.trim().lowercase(),
        phrase = phraseTranslation.orEmpty(),
        transcription = transcription,
        transcriptionIpa = transcriptionIpa,
        explanation = explanation,
        keywordTranslations = keywordTranslations.toStringMap(),
        keywordTranscriptions = keywordTranscriptions.toStringMap(),
        keywordTranscriptionsIpa = keywordTranscriptionsIpa.toStringMap(),
        voicePhraseUrl = voicePhraseUrl,
        voiceVersion = voiceVersion,
        keywordVoices = keywordVoices.toStringMap(),
    )

    companion object {
        private val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }

        /**
         * Parse a flat `{english_word: value}` jsonb map, tolerating the
         * jsonb-as-text edge case where the whole object arrives as a string.
         */
        private fun JsonElement?.toStringMap(): Map<String, String> = when (this) {
            null -> emptyMap()
            is JsonObject -> entries.mapNotNull { (k, v) ->
                val key = k.trim().lowercase().ifBlank { return@mapNotNull null }
                val value = (v as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                value?.let { key to it }
            }.toMap()
            is JsonPrimitive -> {
                val raw = contentOrNull?.trim().orEmpty()
                if (raw.startsWith("{")) {
                    runCatching { lenientJson.parseToJsonElement(raw) }.getOrNull().toStringMap()
                } else emptyMap()
            }
            else -> emptyMap()
        }
    }
}
