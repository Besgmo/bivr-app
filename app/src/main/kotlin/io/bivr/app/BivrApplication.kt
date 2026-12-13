package io.bivr.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.bivr.app.notification.AppForegroundState
import javax.inject.Inject

import androidx.work.Configuration
import androidx.hilt.work.HiltWorkerFactory
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader

@HiltAndroidApp
class BivrApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {

    @Inject
    lateinit var foregroundState: AppForegroundState

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var contentPrefetcher: io.bivr.app.cards.ContentPrefetcher

    @Inject
    lateinit var reminderScheduler: io.bivr.app.notification.reminders.ReminderScheduler

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(io.bivr.app.common.EmojiFetcher.Factory()) }
            .build()

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        // Track foreground/background so SystemNotifier can avoid duplicating the
        // in-app overlay with a system push while the app is on screen.
        registerActivityLifecycleCallbacks(foregroundState)

        // Wire reactive prefetch triggers (study-language change, settings apply) so
        // new content downloads ahead of play, not lazily when the user opens a game.
        contentPrefetcher.start()

        // Schedule the daily-goal reminder (fires in the user's active window).
        reminderScheduler.schedule()
    }
}
