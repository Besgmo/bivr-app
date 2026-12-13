package io.bivr.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.bivr.core.model.CardBundle
import io.bivr.core.model.CefrLevel

/**
 * Local cache of one Supabase card **bundle** — the language-neutral core plus every
 * language's translation. The cache holds ALL languages, so switching the study /
 * interface language re-resolves locally (see `CardLocalizer`) with no network call.
 *
 * The anchor list and the per-language translations are JSON-encoded (Room can't
 * store them natively); all `kotlinx.serialization` lives in [BundleSerialization].
 */
@Entity(tableName = "cards_cache")
data class CardCacheEntity(
    @PrimaryKey val id: String,
    val imageUrl: String,
    /** Cache-buster for the image URL — null until backend populates it. */
    val imageVersion: Long?,
    val topic: String?,
    val level: String?,
    /** JSON-encoded `List<KeywordAnchorRow>` (English-anchor lemmas). */
    val anchorsJson: String,
    /** JSON-encoded `List<CardTranslationRow>` — every language for this card. */
    val translationsJson: String,
    /** Max server `updated_at` (epoch ms) of the cached translations — lets the
     *  delta-sync detect translation-only edits that don't bump `imageVersion`. */
    val translationsStamp: Long,
    val cachedAt: Long,
) {
    fun toBundle(): CardBundle = CardBundle(
        id = id,
        imageUrl = imageUrl,
        imageVersion = imageVersion,
        topic = topic,
        level = level?.let { runCatching { CefrLevel.valueOf(it) }.getOrNull() },
        anchors = BundleSerialization.decodeAnchors(anchorsJson),
        translations = BundleSerialization.decodeTranslations(translationsJson),
        translationsStamp = translationsStamp,
    )

    companion object {
        fun fromBundle(bundle: CardBundle, cachedAt: Long): CardCacheEntity = CardCacheEntity(
            id = bundle.id,
            imageUrl = bundle.imageUrl,
            imageVersion = bundle.imageVersion,
            topic = bundle.topic,
            level = bundle.level?.name,
            anchorsJson = BundleSerialization.encodeAnchors(bundle.anchors),
            translationsJson = BundleSerialization.encodeTranslations(bundle.translations),
            translationsStamp = bundle.translationsStamp,
            cachedAt = cachedAt,
        )
    }
}
