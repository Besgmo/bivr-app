package io.bivr.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.bivr.core.database.entities.WordProgressEntity

@Dao
interface WordProgressDao {

    @Query("SELECT * FROM word_progress WHERE word = :word")
    suspend fun get(word: String): WordProgressEntity?

    @Query("SELECT * FROM word_progress")
    suspend fun loadAll(): List<WordProgressEntity>

    /** Words at a given status — e.g. every [WordProgressEntity.STATUS_LEARNED]. */
    @Query("SELECT word FROM word_progress WHERE status = :status")
    suspend fun wordsByStatus(status: String): List<String>

    @Query("SELECT COUNT(*) FROM word_progress WHERE status = :status")
    suspend fun countByStatus(status: String): Int

    /** How many words were first learned at/after [since] (UNIX ms) — daily goal. */
    @Query("SELECT COUNT(*) FROM word_progress WHERE firstLearnedAt >= :since")
    suspend fun learnedCountSince(since: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: WordProgressEntity)

    /** Full wipe — settings' "apply & reset progress" path. */
    @Query("DELETE FROM word_progress")
    suspend fun clear()
}
