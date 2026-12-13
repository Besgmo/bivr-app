package io.bivr.core.analytics

interface AnalyticsLogger {
    fun logEvent(eventName: String, params: Map<String, Any> = emptyMap())
    fun logScreenView(screenName: String)
}
