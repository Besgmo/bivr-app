package io.bivr.core.analytics

import android.util.Log
import javax.inject.Inject

/** Events go to logcat only: the app sends no usage data anywhere. */
class LogcatAnalyticsLogger @Inject constructor() : AnalyticsLogger {
    override fun logEvent(eventName: String, params: Map<String, Any>) {
        if (Log.isLoggable(Tag, Log.DEBUG)) Log.d(Tag, "$eventName $params")
    }

    override fun logScreenView(screenName: String) {
        logEvent("screen_view", mapOf("screen" to screenName))
    }

    private companion object {
        const val Tag = "BivrEvents"
    }
}
