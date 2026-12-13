package io.bivr.core.database.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.bivr.core.database.BivrDatabase
import io.bivr.core.database.dao.AchievementDao
import io.bivr.core.database.dao.CardCacheDao
import io.bivr.core.database.dao.CardProgressDao
import io.bivr.core.database.dao.LearnerProfileDao
import io.bivr.core.database.dao.MiniGameProgressDao
import io.bivr.core.database.dao.NotificationPreferencesDao
import io.bivr.core.database.dao.WordAttemptDao
import io.bivr.core.database.dao.WordProgressDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BivrDatabase =
        Room.databaseBuilder(context, BivrDatabase::class.java, BivrDatabase.NAME)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideLearnerProfileDao(db: BivrDatabase): LearnerProfileDao = db.learnerProfileDao()

    @Provides
    fun provideNotificationPreferencesDao(db: BivrDatabase): NotificationPreferencesDao =
        db.notificationPreferencesDao()

    @Provides
    fun provideCardCacheDao(db: BivrDatabase): CardCacheDao = db.cardCacheDao()

    @Provides
    fun provideMiniGameProgressDao(db: BivrDatabase): MiniGameProgressDao =
        db.miniGameProgressDao()

    @Provides
    fun provideCardProgressDao(db: BivrDatabase): CardProgressDao = db.cardProgressDao()

    @Provides
    fun provideWordAttemptDao(db: BivrDatabase): WordAttemptDao = db.wordAttemptDao()

    @Provides
    fun provideWordProgressDao(db: BivrDatabase): WordProgressDao = db.wordProgressDao()

    @Provides
    fun provideAchievementDao(db: BivrDatabase): AchievementDao = db.achievementDao()
}
