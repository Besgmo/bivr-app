package io.bivr.app.notification.reminders

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.bivr.core.data.repository.NotificationScheduleRepository
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Schedules the once-a-day [DailyGoalReminderWorker]. The worker fires near the end
 * of the user's active window (a "finish your goal" evening nudge) — the exact time
 * is derived from the onboarding `notification_preferences`. Re-call [schedule] when
 * those preferences change; the worker itself re-checks all conditions at run time.
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationScheduleRepo: NotificationScheduleRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Enqueue (or update) the daily reminder in the background. Safe to call often. */
    fun schedule() {
        scope.launch { scheduleNow() }
    }

    private suspend fun scheduleNow() {
        val prefs = notificationScheduleRepo.load()
        val targetHour = (prefs.activeToHour - NudgeBeforeWindowEndHours)
            .coerceIn(prefs.activeFromHour, 23)

        val request = PeriodicWorkRequestBuilder<DailyGoalReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayToNextHourMs(targetHour), TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )

        val stakeRequest = PeriodicWorkRequestBuilder<StakeReminderWorker>(3, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            STAKE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            stakeRequest,
        )
    }

    /** Milliseconds from now to the next occurrence of [hour]:00 (wall clock). */
    private fun delayToNextHourMs(hour: Int): Long {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        var target = now.toLocalDate().atTime(hour, 0).atZone(zone)
        if (!target.isAfter(now)) target = target.plusDays(1)
        return Duration.between(now, target).toMillis().coerceAtLeast(0)
    }

    private companion object {
        const val WORK_NAME = "DailyGoalReminder"
        const val STAKE_WORK_NAME = "StakeReminder"
        /** Fire this many hours before the active window closes. */
        const val NudgeBeforeWindowEndHours = 2
    }
}
