package io.bivr.core.network.supabase

import android.util.Log
import io.bivr.core.model.CardBundle
import io.bivr.core.model.CefrLevel
import io.bivr.core.model.KeywordAnchor
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * A `cards` row with its embedded `card_translations(*)` array (PostgREST
 * `select=*,card_translations(*)`). Maps to a language-neutral [CardBundle];
 * [CardLocalizer][io.bivr.core.model.CardLocalizer] resolves it per language.
 *
 * The `cards.keywords` jsonb holds the **English-anchor** lemmas (word + pos +
 * Cyrillic transcription + per-word voice). The localized words/voices live in each
 * `card_translations` row, keyed by the English lemma.
 */
@Serializable
data class CardWithTranslationsDto(
    val id: String,
    @SerialName("image_url") val imageUrl: String,
    @SerialName("image_version") val imageVersion: Long? = null,
    @SerialName("phrase_en") val phraseEn: String,
    val topic: String? = null,
    val level: String? = null,
    val keywords: JsonElement? = null,
    @SerialName("card_translations") val translations: List<CardTranslationDto> = emptyList(),
) {
    fun toBundle(): CardBundle {
        val anchors = keywords.toAnchorList()
        if (anchors.isEmpty() && keywords != null) {
            Log.w("CardDto", "No keyword anchors parsed for card id=$id, raw=$keywords")
        }
        return CardBundle(
            id = id,
            imageUrl = imageUrl,
            imageVersion = imageVersion,
            topic = topic,
            level = level?.let { runCatching { CefrLevel.valueOf(it) }.getOrNull() },
            anchors = anchors,
            translations = translations.map { it.toDomain() }
                .filter { it.language.isNotBlank() }
                .associateBy { it.language },
            translationsStamp = translations.maxOfOrNull { parseServerStampMs(it.updatedAt) } ?: 0L,
        )
    }

    companion object {
        private val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }

        /**
         * `cards.keywords` arrives as an array of objects
         * `[{word, pos, transcription, voice_url}]`, an array of bare strings, or a
         * string holding one of those (jsonb-as-text edge case).
         */
        private fun JsonElement?.toAnchorList(): List<KeywordAnchor> = when (this) {
            null -> emptyList()
            is JsonArray -> mapNotNull { elementToAnchor(it) }
            is JsonObject -> listOfNotNull(elementToAnchor(this))
            is JsonPrimitive -> {
                val raw = contentOrNull?.trim().orEmpty()
                if (raw.startsWith("[") || raw.startsWith("{")) {
                    runCatching { lenientJson.parseToJsonElement(raw) }.getOrNull().toAnchorList()
                } else if (raw.isNotEmpty()) {
                    listOf(KeywordAnchor(word = raw))
                } else emptyList()
            }
            else -> emptyList()
        }

        private fun elementToAnchor(element: JsonElement): KeywordAnchor? = when (element) {
            is JsonPrimitive -> element.contentOrNull?.takeIf { it.isNotBlank() }?.let { KeywordAnchor(it) }
            is JsonObject -> {
                val word = element.pickString("word", "value", "text", "lemma")
                if (word.isNullOrBlank()) null
                else KeywordAnchor(
                    word = word,
                    pos = element.pickString("pos", "part_of_speech"),
                    transcriptionEn = element.pickString("transcription", "ipa", "phonetic"),
                    voiceUrlEn = element.pickString("voice_url", "voiceUrl"),
                )
            }
            else -> null
        }

        private fun JsonObject.pickString(vararg keys: String): String? {
            for (k in keys) {
                val v = this[k] as? JsonPrimitive ?: continue
                v.contentOrNull?.takeIf { it.isNotBlank() }?.let { return it }
            }
            return null
        }
    }
}
