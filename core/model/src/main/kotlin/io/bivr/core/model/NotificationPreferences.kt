package io.bivr.core.model

/**
 * Lifestyle preferences for notification scheduling. Persisted as a singleton
 * row in `notification_preferences` — outlives any individual sprint.
 *
 * Phase A (current): collected on the onboarding screen and stored. Not yet
 * read by any scheduler.
 *
 * Phase B (later): a WorkManager-driven scheduler reads these to decide when
 * and how often to fire reminder notifications inside [activeFromHour]…
 * [activeToHour]. [intensity] maps to a notification-count-per-day band.
 */
data class NotificationPreferences(
    /** Inclusive lower bound of the daily active window, hour-of-day 0..24. */
    val activeFromHour: Int,
    /** Exclusive upper bound of the daily active window, hour-of-day 0..24. */
    val activeToHour: Int,
    val intensity: NotificationIntensity,
) {
    companion object {
        const val MIN_HOUR = 0
        const val MAX_HOUR = 24
        const val DEFAULT_FROM = 9
        const val DEFAULT_TO = 21

        val Default: NotificationPreferences = NotificationPreferences(
            activeFromHour = DEFAULT_FROM,
            activeToHour = DEFAULT_TO,
            intensity = NotificationIntensity.Regular,
        )
    }
}

/**
 * Three coarse cadence presets. Phase B will translate these into a concrete
 * "reminders per active hour" or "reminders per day" rate.
 */
enum class NotificationIntensity {
    Casual,
    Regular,
    Intense,
}
