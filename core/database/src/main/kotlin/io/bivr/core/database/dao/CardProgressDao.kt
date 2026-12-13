package io.bivr.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.bivr.core.database.entities.CardProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CardProgressDao {

    @Query("SELECT * FROM card_progress WHERE cardId = :cardId")
    suspend fun get(cardId: String): CardProgressEntity?

    @Query("SELECT * FROM card_progress")
    suspend fun loadAll(): List<CardProgressEntity>

    @Query("SELECT cardId FROM card_progress WHERE status = :status")
    suspend fun loadIdsByStatus(status: String): List<String>

    @Query("SELECT * FROM card_progress ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CardProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: CardProgressEntity)

    /** Full wipe — settings' "apply & reset progress" path. */
    @Query("DELETE FROM card_progress")
    suspend fun clear()
}
