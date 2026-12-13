package io.bivr.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.bivr.core.database.entities.NotificationPreferencesEntity

@Dao
interface NotificationPreferencesDao {

    @Query("SELECT * FROM notification_preferences WHERE id = 1 LIMIT 1")
    suspend fun load(): NotificationPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seedIfAbsent(entity: NotificationPreferencesEntity)

    @Update
    suspend fun update(entity: NotificationPreferencesEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NotificationPreferencesEntity)
}
