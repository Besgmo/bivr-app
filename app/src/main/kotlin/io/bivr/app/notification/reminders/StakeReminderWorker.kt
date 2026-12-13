package io.bivr.app.notification.reminders

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.bivr.app.R
import io.bivr.core.data.preferences.NotificationToggleStore
import io.bivr.app.notification.SystemNotifier
import io.bivr.app.stake.StakeChain
import io.bivr.app.stake.gnot
import io.bivr.app.stake.missCost
import io.bivr.core.chain.SprintInfo
import io.bivr.core.chain.SprintStatus
import io.bivr.core.chain.StakePlan
import io.bivr.core.chain.Wallet
import java.time.LocalTime

/**
 * Watches the month sprint on chain while the app is closed: says when a window
 * was missed, and warns while one is about to be. The demo plan lasts ten
 * minutes, far less than a background job's period, so it is left out.
 */
@HiltWorker
class StakeReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val chain: StakeChain,
    private val wallet: Wallet,
    private val preferences: NotificationToggleStore,
    private val systemNotifier: SystemNotifier,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        runCatching { check() }
        return Result.success()
    }

    private suspend fun check() {
        val address = wallet.address.value ?: return
        val sprint = chain.sprint(address) ?: return
        if (sprint.plan != StakePlan.Month) return
        val penaltyPool = chain.pools().firstOrNull { it.plan == sprint.plan }
        val cost = gnot(missCost(sprint, penaltyPool))

        reportMisses(sprint)
        warnBeforeMiss(sprint, cost)
    }

    private fun reportMisses(sprint: SprintInfo) {
        val seen = preferences.seenMisses(sprint.startedAt)
        if (sprint.misses <= seen) return
        preferences.setSeenMisses(sprint.startedAt, sprint.misses)
        if (!preferences.stakeMissEnabled.value) return

        val text = applicationContext.inAppLanguage()
        notify(
            text.getString(R.string.stake_missed_notif_title),
            text.getString(R.string.stake_missed_notif_body, gnot(sprint.stake - sprint.left)),
        )
    }

    private fun warnBeforeMiss(sprint: SprintInfo, cost: String) {
        if (!preferences.stakeDeadlineEnabled.value) return
        if (sprint.status != SprintStatus.Active || sprint.missAt == 0L) return
        val left = sprint.missAt - System.currentTimeMillis() / 1000
        if (left <= 0 || left > WarnWithinSec) return
        if (preferences.warnedDeadline() == sprint.missAt) return
        // Nobody wants to be woken up; the next run is a few hours away.
        if (LocalTime.now().hour !in DayHours) return

        val text = applicationContext.inAppLanguage()
        val hours = (left / 3_600 + 1).toInt()
        notify(
            text.getString(R.string.stake_deadline_notif_title),
            text.getString(R.string.stake_deadline_notif_body, hours, cost),
        )
        preferences.setWarnedDeadline(sprint.missAt)
    }

    private fun notify(title: String, message: String) {
        systemNotifier.notify(
            title = title,
            message = message,
            channelId = SystemNotifier.CHANNEL_STAKE,
            intentAction = SystemNotifier.ACTION_OPEN_STAKE,
        )
    }

    private companion object {
        const val WarnWithinSec = 12 * 3_600L
        val DayHours = 8..21
    }
}
