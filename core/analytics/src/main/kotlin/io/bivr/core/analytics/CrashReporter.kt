package io.bivr.core.analytics

/**
 * Collects problems to triage: caught exceptions and the reports a user sends
 * from the in-app "report a problem" flows via [reportUserFeedback].
 */
interface CrashReporter {

    /**
     * Send a user-initiated problem report.
     *
     * @param category short, stable machine key for the kind of problem (e.g.
     *   `"translation"`, `"minigame_bug"`) used to group reports.
     * @param message optional free-text from the user (currently unused by the
     *   radio-only flow, but kept so a text field can be added later).
     * @param context extra diagnostics attached as custom keys.
     */
    fun reportUserFeedback(
        category: String,
        message: String? = null,
        context: Map<String, String> = emptyMap(),
    )

    /** Record a non-fatal caught exception with optional diagnostic [context]. */
    fun recordException(throwable: Throwable, context: Map<String, String> = emptyMap())

    /** Associate subsequent reports/crashes with a stable user/device id. */
    fun setUserId(id: String)
}
