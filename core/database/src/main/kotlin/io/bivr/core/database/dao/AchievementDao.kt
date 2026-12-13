package io.bivr.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.bivr.core.database.entities.AchievementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AchievementDao {

    /** Reactive stream of unlocked achievements — drives the page badge state. */
    @Query("SELECT * FROM achievements")
    fun observe(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun loadAll(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(rows: List<AchievementEntity>)

    /** Full wipe — settings' "apply & reset progress" path. */
    @Query("DELETE FROM achievements")
    suspend fun clear()
}
