package io.bivr.core.achievements.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.bivr.core.achievements.orchestrator.AchievementOrchestrator
import io.bivr.core.achievements.orchestrator.DefaultAchievementOrchestrator
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AchievementModule {

    @Binds
    @Singleton
    abstract fun bindAchievementOrchestrator(
        impl: DefaultAchievementOrchestrator,
    ): AchievementOrchestrator
}
