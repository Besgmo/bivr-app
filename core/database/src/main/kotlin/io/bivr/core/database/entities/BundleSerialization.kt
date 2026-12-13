package io.bivr.core.database.entities

import io.bivr.core.model.CardTranslation
import io.bivr.core.model.KeywordAnchor
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * JSON (de)serialization for the parts of a [io.bivr.core.model.CardBundle] that
 * Room can't store natively (the anchor list + the per-language translation list).
 * Kept out of [CardCacheEntity] so Room's KSP processor doesn't trip on the
 * compiler-plugin-generated `serializer()` functions.
 */
@Serializable
internal data class KeywordAnchorRow(
    val word: String,
    val pos: String? = null,
    val transcriptionEn: String? = null,
    val voiceUrlEn: String? = null,
)

@Serializable
internal data class CardTranslationRow(
    val language: String,
    val phrase: String,
    val transcription: String? = null,
    val transcriptionIpa: String? = null,
    val explanation: String? = null,
    val keywordTranslations: Map<String, String> = emptyMap(),
    val keywordTranscriptions: Map<String, String> = emptyMap(),
    val keywordTranscriptionsIpa: Map<String, String> = emptyMap(),
    val voicePhraseUrl: String? = null,
    val voiceVersion: Long? = null,
    val keywordVoices: Map<String, String> = emptyMap(),
)

internal object BundleSerialization {
    private val json = Json { ignoreUnknownKeys = true }
    private val anchorListSerializer = ListSerializer(KeywordAnchorRow.serializer())
    private val translationListSerializer = ListSerializer(CardTranslationRow.serializer())

    fun encodeAnchors(anchors: List<KeywordAnchor>): String {
        val rows = anchors.map { KeywordAnchorRow(it.word, it.pos, it.transcriptionEn, it.voiceUrlEn) }
        return json.encodeToString(anchorListSerializer, rows)
    }

    fun decodeAnchors(raw: String): List<KeywordAnchor> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(anchorListSerializer, raw)
                .map { KeywordAnchor(it.word, it.pos, it.transcriptionEn, it.voiceUrlEn) }
        }.getOrElse { emptyList() }
    }

    fun encodeTranslations(translations: Map<String, CardTranslation>): String {
        val rows = translations.values.map {
            CardTranslationRow(
                it.language, it.phrase, it.transcription, it.transcriptionIpa, it.explanation,
                it.keywordTranslations, it.keywordTranscriptions, it.keywordTranscriptionsIpa,
                it.voicePhraseUrl, it.voiceVersion, it.keywordVoices,
            )
        }
        return json.encodeToString(translationListSerializer, rows)
    }

    fun decodeTranslations(raw: String): Map<String, CardTranslation> {
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            json.decodeFromString(translationListSerializer, raw).associate { row ->
                row.language to CardTranslation(
                    row.language, row.phrase, row.transcription, row.transcriptionIpa, row.explanation,
                    row.keywordTranslations, row.keywordTranscriptions, row.keywordTranscriptionsIpa,
                    row.voicePhraseUrl, row.voiceVersion, row.keywordVoices,
                )
            }
        }.getOrElse { emptyMap() }
    }
}
