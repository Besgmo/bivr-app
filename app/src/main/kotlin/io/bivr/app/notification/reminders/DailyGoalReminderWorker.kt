package io.bivr.app.notification.reminders

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.bivr.app.R
import io.bivr.core.data.preferences.AppClock
import io.bivr.core.data.preferences.GamePreferences
import io.bivr.core.data.preferences.NotificationToggleStore
import io.bivr.app.notification.SystemNotifier
import io.bivr.core.data.repository.MiniGameProgressRepository
import io.bivr.app.stake.StakeChain
import io.bivr.app.stake.gnot
import io.bivr.app.stake.missCost
import io.bivr.app.stake.windowOpen
import io.bivr.core.chain.Wallet
import io.bivr.core.data.repository.NotificationScheduleRepository
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.withTimeoutOrNull

/**
 * End-of-day nudge. Runs once a day near the close of the user's active window
 * (even with the app killed — WorkManager). Two priorities:
 *
 *  1. **Stake (coins on the line)** — if a sprint is running and its check-in
 *     window is open, say what missing it costs. Fires whatever the goal is.
 *  2. **Plain goal nudge** — otherwise, only for **ambitious** goals
 *     (see [MinGoalForReminder]); a modest 5–15 goal is easy, so we don't nag.
 *
 * At most one reminder per day either way. Posting is further guarded by
 * [SystemNotifier] (master toggle, foreground, permission).
 */
@HiltWorker
class DailyGoalReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val notificationPreferences: NotificationToggleStore,
    private val gamePreferences: GamePreferences,
    private val progressRepository: MiniGameProgressRepository,
    private val notificationScheduleRepo: NotificationScheduleRepository,
    private val clock: AppClock,
    private val systemNotifier: SystemNotifier,
    private val chain: StakeChain,
    private val wallet: Wallet,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        runCatching { maybeNotify() }
        return Result.success()
    }

    private suspend fun maybeNotify() {
        val now = clock.now()
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone)

        // At most one reminder per day (stake or goal, never both).
        val epochDay = today.toLocalDate().toEpochDay()
        if (notificationPreferences.lastGoalReminderDay() == epochDay) return

        // Respect the user's active window (from onboarding).
        val window = notificationScheduleRepo.load()
        val hour = today.hour
        if (hour < window.activeFromHour || hour >= window.activeToHour) return

        val goal = gamePreferences.dailyWordGoal.value
        val startOfDay = today.toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val learnedToday = progressRepository.learnedCountSince(startOfDay)
        val goalMet = learnedToday >= goal

        // 1) The stake nudge comes first: an open window with a price on it.
        val warning = runCatching { stakeMissWarning() }.getOrNull()
        if (warning != null) {
            systemNotifier.notify(
                title = warning.first,
                message = warning.second,
                channelId = SystemNotifier.CHANNEL_STAKE,
                intentAction = SystemNotifier.ACTION_OPEN_STAKE,
            )
            notificationPreferences.setLastGoalReminderDay(epochDay)
            return
        }

        // 2) Plain goal nudge — only for ambitious goals, and only if unmet.
        if (goalMet || goal < MinGoalForReminder) return
        val remaining = goal - learnedToday

        // Around mid-month, swap the plain "N to go" copy for monthly motivation
        // ("X words this month — finish today for +N"). Otherwise the daily nudge.
        val ctx = applicationContext.inAppLanguage()
        val midMonth = today.dayOfMonth in MidMonthFrom..MidMonthTo
        val title: String
        val message: String
        if (midMonth) {
            val monthStart = today.toLocalDate().withDayOfMonth(1)
                .atStartOfDay(zone).toInstant().toEpochMilli()
            val learnedThisMonth = progressRepository.learnedCountSince(monthStart)
            title = ctx.getString(R.string.reminder_monthly_title)
            message = ctx.getString(R.string.reminder_monthly_body, learnedThisMonth, remaining)
        } else {
            title = ctx.getString(R.string.reminder_goal_title)
            message = ctx.getString(R.string.reminder_goal_body, remaining)
        }

        systemNotifier.notify(title = title, message = message)
        notificationPreferences.setLastGoalReminderDay(epochDay)
    }

    /**
     * Non-null while a sprint's check-in window is open, so skipping today would
     * cost coins. A slow or unreachable node means no nudge.
     */
    private suspend fun stakeMissWarning(): Pair<String, String>? {
        val address = wallet.address.value ?: return null
        val (sprint, pool) = withTimeoutOrNull(8_000L) {
            val sprint = chain.sprint(address) ?: return@withTimeoutOrNull null
            sprint to chain.pools().firstOrNull { it.plan == sprint.plan }
        } ?: return null
        if (!sprint.windowOpen(System.currentTimeMillis() / 1000)) return null
        val cost = missCost(sprint, pool)
        if (cost <= 0) return null

        val text = applicationContext.inAppLanguage()
        return text.getString(R.string.reminder_stake_title) to
            text.getString(R.string.reminder_stake_body, gnot(cost))
    }

    companion object {
        /** Below this daily goal we don't send goal reminders (5–15 is easy). */
        const val MinGoalForReminder = 16

        /** Day-of-month range that gets the monthly-motivation copy instead. */
        const val MidMonthFrom = 11
        const val MidMonthTo = 20
    }
}
