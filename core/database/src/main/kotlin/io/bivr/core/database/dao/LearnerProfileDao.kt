package io.bivr.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.bivr.core.database.entities.LearnerProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LearnerProfileDao {

    @Query("SELECT * FROM learner_profile WHERE id = ${LearnerProfileEntity.SINGLETON_ID} LIMIT 1")
    fun observe(): Flow<LearnerProfileEntity?>

    @Query("SELECT * FROM learner_profile WHERE id = ${LearnerProfileEntity.SINGLETON_ID} LIMIT 1")
    suspend fun load(): LearnerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seedIfAbsent(entity: LearnerProfileEntity): Long

    @Update
    suspend fun update(entity: LearnerProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LearnerProfileEntity)
}
