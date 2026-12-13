package io.bivr.core.network.supabase

import io.bivr.core.model.CardBundle
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin wrapper around the Supabase content tables. Returns [CardBundle]s (a card
 * core + the embedded `card_translations` rows) in a single embedded-join query.
 *
 * To scale, only the **requested languages** are pulled — the embedded resource is
 * filtered (`card_translations.language=in.(…)`), so each card carries just the 2
 * active languages instead of all six. Resolving a bundle to study/interface is the
 * caller's job (see `CardLocalizer`).
 *
 * Throws on network failure — caller decides whether to fall back to cache.
 */
@Singleton
class CardsRemoteDataSource @Inject constructor(
    private val client: SupabaseClient,
) {

    /** Every card, each with only its [languages] translations. */
    suspend fun fetchAll(languages: Collection<String>): List<CardBundle> =
        client.from(TABLE).select(Columns.raw(JOIN)) {
            filter { isIn(TRANSLATIONS_LANG, languages.toList()) }
        }.decodeList<CardWithTranslationsDto>().map { it.toBundle() }

    /**
     * Lightweight catalogue probe: `(id, image_version)` for every row. Used by the
     * delta-sync to find stale rows without pulling the JSONB / translation payload.
     */
    suspend fun fetchVersions(): Map<String, Long?> =
        client.from(TABLE)
            .select(columns = Columns.list("id", "image_version"))
            .decodeList<CardVersionDto>()
            .associate { it.id to it.imageVersion }

    /**
     * Per-card max `updated_at` (epoch ms, server clock) across the given
     * [languages]' translation rows. Lets the delta-sync detect translation-only
     * edits (new transcriptions/translations) that never touch `image_version`.
     */
    suspend fun fetchTranslationStamps(languages: Collection<String>): Map<String, Long> =
        client.from(TRANSLATIONS_TABLE)
            .select(columns = Columns.list("card_id", "updated_at")) {
                filter { isIn("language", languages.toList()) }
            }
            .decodeList<CardTranslationStampDto>()
            .groupBy { it.cardId }
            .mapValues { (_, rows) -> rows.maxOf { parseServerStampMs(it.updatedAt) } }

    /** A single card (with its [languages] translations) by id. `null` if gone. */
    suspend fun fetchById(id: String, languages: Collection<String>): CardBundle? =
        client.from(TABLE).select(Columns.raw(JOIN)) {
            filter {
                eq("id", id)
                isIn(TRANSLATIONS_LANG, languages.toList())
            }
        }.decodeList<CardWithTranslationsDto>().firstOrNull()?.toBundle()

    /** A batch of cards (with their [languages] translations) by id (one round-trip). */
    suspend fun fetchByIds(ids: Collection<String>, languages: Collection<String>): List<CardBundle> {
        if (ids.isEmpty()) return emptyList()
        return client.from(TABLE).select(Columns.raw(JOIN)) {
            filter {
                isIn("id", ids.toList())
                isIn(TRANSLATIONS_LANG, languages.toList())
            }
        }.decodeList<CardWithTranslationsDto>().map { it.toBundle() }
    }

    private companion object {
        const val TABLE = "cards"
        const val TRANSLATIONS_TABLE = "card_translations"
        /** Card core + embedded translations array. */
        const val JOIN = "*, card_translations(*)"
        /** Embedded-resource column for the language filter. */
        const val TRANSLATIONS_LANG = "card_translations.language"
    }
}
