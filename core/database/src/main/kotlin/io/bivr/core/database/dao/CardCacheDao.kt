package io.bivr.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.bivr.core.database.entities.CardCacheEntity

@Dao
interface CardCacheDao {

    @Query("SELECT * FROM cards_cache ORDER BY cachedAt DESC")
    suspend fun loadAll(): List<CardCacheEntity>

    @Query("SELECT id, imageVersion FROM cards_cache")
    suspend fun loadVersions(): List<CardVersionRow>

    @Query("SELECT id, translationsStamp FROM cards_cache")
    suspend fun loadTranslationStamps(): List<CardTranslationStampRow>

    @Query("SELECT COUNT(*) FROM cards_cache")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<CardCacheEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: CardCacheEntity)

    @Query("DELETE FROM cards_cache WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: Collection<String>)

    @Query("DELETE FROM cards_cache")
    suspend fun clear()
}

/** Skinny projection for delta-sync — only the columns we diff against. */
data class CardVersionRow(
    val id: String,
    val imageVersion: Long?,
)

/** Skinny projection: per-card translation freshness stamp. */
data class CardTranslationStampRow(
    val id: String,
    val translationsStamp: Long,
)
