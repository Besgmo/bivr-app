package io.bivr.core.network.supabase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Lightweight projection used by the delta-sync. We only need to know which
 * remote rows have a different version than what's cached locally, so we
 * select just (id, image_version) instead of pulling every JSONB column.
 */
@Serializable
internal data class CardVersionDto(
    val id: String,
    @SerialName("image_version") val imageVersion: Long? = null,
)

/** Projection for the translation-freshness probe: one row per (card, language). */
@Serializable
internal data class CardTranslationStampDto(
    @SerialName("card_id") val cardId: String,
    @SerialName("updated_at") val updatedAt: String? = null,
)
