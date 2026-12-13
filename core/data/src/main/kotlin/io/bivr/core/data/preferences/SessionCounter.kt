package io.bivr.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persisted count of daily main-game sessions the learner has started. Drives
 * the "every Nth session is a hard one" difficulty escalation — incremented
 * once per actual daily start (not on home estimates or mid-day rebuilds).
 */
@Singleton
class SessionCounter @Inject constructor(
    @ApplicationContext context: Context,
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Current session number (0 before the first daily session). */
    fun current(): Int = prefs.getInt(KEY_COUNT, 0)

    fun lastCompletedMs(): Long = prefs.getLong(KEY_LAST_COMPLETED, 0L)

    fun markDailyCompleted(nowMs: Long) {
        prefs.edit().putLong(KEY_LAST_COMPLETED, nowMs).apply()
    }

    /** Advance to the next session number and return it. */
    fun increment(): Int {
        val next = current() + 1
        prefs.edit().putInt(KEY_COUNT, next).apply()
        return next
    }

    /** Dev "reset all" path. */
    fun reset() = prefs.edit()
        .putInt(KEY_COUNT, 0)
        .putLong(KEY_LAST_COMPLETED, 0L)
        .apply()

    private companion object {
        const val PREFS_NAME = "bivr_session_counter"
        const val KEY_COUNT = "count"
        const val KEY_LAST_COMPLETED = "last_completed_ms"
    }
}
