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
 * Persisted user preferences for notifications. Currently just the master
 * toggle for REAL system pushes (the in-app overlay is always on). Exposed as a
 * [StateFlow] so the settings switch reflects and drives it reactively.
 */
@Singleton
class NotificationToggleStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _systemEnabled = MutableStateFlow(prefs.getBoolean(KEY_SYSTEM_ENABLED, true))
    private val _dailyGoalEnabled = MutableStateFlow(prefs.getBoolean(KEY_DAILY_GOAL_ENABLED, true))
    private val _stakeDeadlineEnabled = MutableStateFlow(prefs.getBoolean(KEY_STAKE_DEADLINE_ENABLED, true))
    private val _stakeMissEnabled = MutableStateFlow(prefs.getBoolean(KEY_STAKE_MISS_ENABLED, true))

    /** Whether the app may post real system notifications. Default on. */
    val systemEnabled: StateFlow<Boolean> = _systemEnabled.asStateFlow()
    val dailyGoalEnabled: StateFlow<Boolean> = _dailyGoalEnabled.asStateFlow()
    val stakeDeadlineEnabled: StateFlow<Boolean> = _stakeDeadlineEnabled.asStateFlow()
    val stakeMissEnabled: StateFlow<Boolean> = _stakeMissEnabled.asStateFlow()

    fun setSystemEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SYSTEM_ENABLED, enabled).apply()
        _systemEnabled.value = enabled
    }

    fun setDailyGoalEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DAILY_GOAL_ENABLED, enabled).apply()
        _dailyGoalEnabled.value = enabled
    }

    fun setStakeDeadlineEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STAKE_DEADLINE_ENABLED, enabled).apply()
        _stakeDeadlineEnabled.value = enabled
    }

    fun setStakeMissEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STAKE_MISS_ENABLED, enabled).apply()
        _stakeMissEnabled.value = enabled
    }

    /** Epoch-day of the last daily-goal reminder we posted (−1 = never). Caps
     *  reminders at one per day. */
    fun lastGoalReminderDay(): Long = prefs.getLong(KEY_LAST_GOAL_DAY, -1L)

    fun setLastGoalReminderDay(epochDay: Long) {
        prefs.edit().putLong(KEY_LAST_GOAL_DAY, epochDay).apply()
    }

    /** Miss time (unix seconds) already warned about, so each window warns once. */
    fun warnedDeadline(): Long = prefs.getLong(KEY_WARNED_DEADLINE, 0L)

    fun setWarnedDeadline(missAt: Long) {
        prefs.edit().putLong(KEY_WARNED_DEADLINE, missAt).apply()
    }

    /** Misses of the sprint started at [sprintStartedAt] already reported. */
    fun seenMisses(sprintStartedAt: Long): Int =
        if (prefs.getLong(KEY_MISSES_SPRINT, 0L) == sprintStartedAt) prefs.getInt(KEY_MISSES_SEEN, 0) else 0

    fun setSeenMisses(sprintStartedAt: Long, misses: Int) {
        prefs.edit().putLong(KEY_MISSES_SPRINT, sprintStartedAt).putInt(KEY_MISSES_SEEN, misses).apply()
    }

    private companion object {
        const val PREFS_NAME = "bivr_notifications"
        const val KEY_SYSTEM_ENABLED = "system_enabled"
        const val KEY_DAILY_GOAL_ENABLED = "daily_goal_enabled"
        const val KEY_STAKE_DEADLINE_ENABLED = "stake_deadline_enabled"
        const val KEY_STAKE_MISS_ENABLED = "stake_miss_enabled"
        const val KEY_LAST_GOAL_DAY = "last_goal_reminder_day"
        const val KEY_WARNED_DEADLINE = "stake_warned_deadline"
        const val KEY_MISSES_SPRINT = "stake_misses_sprint"
        const val KEY_MISSES_SEEN = "stake_misses_seen"
    }
}
