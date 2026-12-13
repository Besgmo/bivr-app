package io.bivr.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App-wide time source with a **dev-controllable day offset**.
 *
 * Everything that stamps or reads "now" goes through [now] instead of
 * `System.currentTimeMillis()`, so the dev "next day" button ([advanceOneDay])
 * can fast-forward the whole app a calendar day at a time. Because writes
 * (attempt timestamps, `lastSeenAt`) AND reads (struggle recency, day-streak)
 * share this clock, advancing a day then playing records "tomorrow's" activity
 * — which is exactly what the day-streak achievements and recency decay need to
 * be testable without waiting real days.
 *
 * The offset is persisted so a test session survives app restarts; the dev
 * "reset all" path zeroes it.
 */
@Singleton
class AppClock @Inject constructor(
    @ApplicationContext context: Context,
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _offsetDays = MutableStateFlow(prefs.getInt(KEY_OFFSET_DAYS, 0))

    /** Current virtual day offset (whole days added to real time). */
    val offsetDays: StateFlow<Int> = _offsetDays.asStateFlow()

    /** Real time shifted by the virtual day offset. */
    fun now(): Long = System.currentTimeMillis() + _offsetDays.value * MILLIS_PER_DAY

    /** Dev: jump one calendar day forward. */
    fun advanceOneDay() = setOffset(_offsetDays.value + 1)

    /** Dev: back to real time. */
    fun reset() = setOffset(0)

    private fun setOffset(value: Int) {
        _offsetDays.value = value
        prefs.edit().putInt(KEY_OFFSET_DAYS, value).apply()
    }

    companion object {
        const val MILLIS_PER_DAY = 86_400_000L

        private const val PREFS_NAME = "bivr_app_clock"
        private const val KEY_OFFSET_DAYS = "offset_days"
    }
}
