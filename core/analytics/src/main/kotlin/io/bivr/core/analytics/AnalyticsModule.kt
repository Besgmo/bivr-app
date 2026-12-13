package io.bivr.core.analytics

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface AnalyticsModule {

    @Binds
    fun bindAnalyticsLogger(
        logger: LogcatAnalyticsLogger
    ): AnalyticsLogger

    @Binds
    fun bindCrashReporter(
        reporter: LogcatCrashReporter
    ): CrashReporter
}
