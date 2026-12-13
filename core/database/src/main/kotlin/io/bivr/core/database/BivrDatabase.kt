package io.bivr.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import io.bivr.core.database.dao.AchievementDao
import io.bivr.core.database.dao.CardCacheDao
import io.bivr.core.database.dao.CardProgressDao
import io.bivr.core.database.dao.LearnerProfileDao
import io.bivr.core.database.dao.MiniGameProgressDao
import io.bivr.core.database.dao.NotificationPreferencesDao
import io.bivr.core.database.dao.WordAttemptDao
import io.bivr.core.database.dao.WordProgressDao
import io.bivr.core.database.entities.AchievementEntity
import io.bivr.core.database.entities.CardCacheEntity
import io.bivr.core.database.entities.CardProgressEntity
import io.bivr.core.database.entities.LearnerProfileEntity
import io.bivr.core.database.entities.MiniGameProgressEntity
import io.bivr.core.database.entities.NotificationPreferencesEntity
import io.bivr.core.database.entities.WordAttemptEntity
import io.bivr.core.database.entities.WordProgressEntity

@Database(
    entities = [
        LearnerProfileEntity::class,
        NotificationPreferencesEntity::class,
        CardCacheEntity::class,
        MiniGameProgressEntity::class,
        CardProgressEntity::class,
        WordAttemptEntity::class,
        WordProgressEntity::class,
        AchievementEntity::class,
    ],
    version = 31,
    exportSchema = true,
)
abstract class BivrDatabase : RoomDatabase() {
    abstract fun learnerProfileDao(): LearnerProfileDao
    abstract fun notificationPreferencesDao(): NotificationPreferencesDao
    abstract fun cardCacheDao(): CardCacheDao
    abstract fun miniGameProgressDao(): MiniGameProgressDao
    abstract fun cardProgressDao(): CardProgressDao
    abstract fun wordAttemptDao(): WordAttemptDao
    abstract fun wordProgressDao(): WordProgressDao
    abstract fun achievementDao(): AchievementDao

    companion object {
        const val NAME = "bivr.db"
    }
}
