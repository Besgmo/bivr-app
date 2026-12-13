package io.bivr.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.bivr.core.database.entities.MiniGameProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MiniGameProgressDao {

    @Query("SELECT * FROM minigame_progress WHERE id = :id")
    suspend fun get(id: Int = MiniGameProgressEntity.SINGLETON_ID): MiniGameProgressEntity?

    @Query("SELECT * FROM minigame_progress WHERE id = :id")
    fun observe(id: Int = MiniGameProgressEntity.SINGLETON_ID): Flow<MiniGameProgressEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: MiniGameProgressEntity)

    /** Full wipe — settings' "apply & reset progress" path. */
    @Query("DELETE FROM minigame_progress")
    suspend fun clear()
}
