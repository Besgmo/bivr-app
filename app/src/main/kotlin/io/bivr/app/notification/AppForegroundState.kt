package io.bivr.app.notification

import android.app.Activity
import android.app.Application
import android.os.Bundle
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tracks whether the app is currently in the foreground by counting started
 * activities. Registered once from [io.bivr.app.BivrApplication].
 *
 * Used by [SystemNotifier] to suppress a system push when the app is on screen
 * (the in-app overlay already shows it) — so notifications never double up.
 */
@Singleton
class AppForegroundState @Inject constructor() : Application.ActivityLifecycleCallbacks {

    @Volatile
    var isForeground: Boolean = false
        private set

    private var startedCount = 0

    override fun onActivityStarted(activity: Activity) {
        startedCount++
        isForeground = true
    }

    override fun onActivityStopped(activity: Activity) {
        startedCount = (startedCount - 1).coerceAtLeast(0)
        isForeground = startedCount > 0
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
