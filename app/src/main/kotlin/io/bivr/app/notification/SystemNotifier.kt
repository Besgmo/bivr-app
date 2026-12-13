package io.bivr.app.notification

import io.bivr.core.data.preferences.NotificationToggleStore

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.graphics.drawable.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import io.bivr.app.R
import io.bivr.app.notification.reminders.inAppLanguage
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts REAL system notifications (status bar + shade + heads-up), as opposed
 * to the in-app [NotificationOrchestrator] overlay. The two are independent:
 * this one survives the app being backgrounded.
 *
 * The channel is created on construction. [notify] is a safe no-op when:
 *  - the user has turned system notifications off ([NotificationToggleStore]),
 *  - the app is in the foreground (the in-app overlay already shows it, so a
 *    system push would be a duplicate), or
 *  - the Android 13+ `POST_NOTIFICATIONS` permission hasn't been granted.
 *
 * So callers never have to guard it.
 */
@Singleton
class SystemNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: NotificationToggleStore,
    private val foregroundState: AppForegroundState,
) {
    private val nextId = AtomicInteger(1000)

    init {
        ensureChannel()
    }

    /** Post a notification. [largeIconRes] (e.g. a badge PNG) shows as the big
     *  icon when supplied. No-op when disabled, foregrounded, or unpermitted. */
    @SuppressLint("MissingPermission") // hasPermission() returns early below
    fun notify(
        title: String,
        message: String,
        @DrawableRes largeIconRes: Int? = null,
        channelId: String = CHANNEL_ID,
        intentAction: String? = null,
        intentData: android.net.Uri? = null
    ) {
        if (!preferences.systemEnabled.value) return
        // De-dup: while the app is on screen the in-app overlay covers it.
        if (foregroundState.isForeground) return
        if (!hasPermission()) return

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            // HIGH → heads-up banner (pre-O); on O+ the channel importance
            // below drives it. Money/streak nudges are time-sensitive.
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        openAppIntent(intentAction, intentData)?.let(builder::setContentIntent)
        largeIconRes?.let { res ->
            runCatching { ContextCompat.getDrawable(context, res)?.toBitmap() }
                .getOrNull()
                ?.let(builder::setLargeIcon)
        }

        NotificationManagerCompat.from(context).notify(nextId.incrementAndGet(), builder.build())
    }

    private fun openAppIntent(
        actionString: String?,
        intentData: android.net.Uri? = null
    ): PendingIntent? {
        val launch = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }
            ?: return null

        if (actionString != null) {
            launch.action = actionString
        }
        if (intentData != null) {
            launch.data = intentData
        }

        val reqCode = (actionString?.hashCode() ?: 0) xor (intentData?.hashCode() ?: 0)
        return PendingIntent.getActivity(
            context,
            reqCode,
            launch,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService<NotificationManager>() ?: return
            val localized = context.inAppLanguage()

            val generalChannel = NotificationChannel(
                CHANNEL_ID,
                localized.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = localized.getString(R.string.notif_channel_desc) }

            val dailyGoalChannel = NotificationChannel(
                CHANNEL_DAILY_GOAL,
                localized.getString(R.string.notif_channel_daily_goal_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = localized.getString(R.string.notif_channel_daily_goal_desc) }

            val stakeChannel = NotificationChannel(
                CHANNEL_STAKE,
                localized.getString(R.string.notif_channel_stake_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = localized.getString(R.string.notif_channel_stake_desc) }

            manager.createNotificationChannels(listOf(generalChannel, dailyGoalChannel, stakeChannel))
        }
    }

    companion object {
        const val CHANNEL_ID = "general_high"
        const val CHANNEL_DAILY_GOAL = "daily_goal_high"
        const val CHANNEL_STAKE = "stake_high"

        const val ACTION_OPEN_STAKE = "io.bivr.app.OPEN_STAKE"
    }
}
