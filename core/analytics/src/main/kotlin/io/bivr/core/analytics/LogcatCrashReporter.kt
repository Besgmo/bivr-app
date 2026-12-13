package io.bivr.core.analytics

import android.util.Log
import javax.inject.Inject

/** Problems go to logcat only; nothing leaves the phone. */
class LogcatCrashReporter @Inject constructor() : CrashReporter {
    override fun reportUserFeedback(category: String, message: String?, context: Map<String, String>) {
        Log.w(Tag, "report: $category ${message.orEmpty()} $context")
    }

    override fun recordException(throwable: Throwable, context: Map<String, String>) {
        Log.w(Tag, "caught: $context", throwable)
    }

    override fun setUserId(id: String) = Unit

    private companion object {
        const val Tag = "BivrCrash"
    }
}
