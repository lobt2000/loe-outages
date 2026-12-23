package ua.loe.outages.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ua.loe.outages.MainActivity
import ua.loe.outages.R

object OutageNotifier {
    const val CHANNEL_ID = "loe_alerts"
    private const val CHANNEL_ONGOING = "loe_ongoing"
    private const val ID_SCHEDULE = 1001
    // Non-overlapping ranges: each base + (hash and ID_MASK) spans 4096 ids.
    private const val ID_GROUP_BASE = 10_000
    private const val ID_REMINDER_BASE = 20_000
    private const val ID_ONGOING_BASE = 30_000
    private const val ID_BACK_BASE = 40_000
    private const val ID_MASK = 0x0FFF

    fun ensureChannel(context: Context) {
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        mgr.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_alerts),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.notif_channel_alerts_desc) },
        )
        mgr.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ONGOING,
                context.getString(R.string.notif_channel_ongoing),
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = context.getString(R.string.notif_channel_ongoing_desc) },
        )
    }

    fun canPost(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun scheduleUpdated(context: Context, whenText: String?) {
        val body = if (whenText.isNullOrBlank()) {
            context.getString(R.string.notif_schedule_new)
        } else {
            context.getString(R.string.notif_schedule_as_of, whenText)
        }
        show(context, ID_SCHEDULE, context.getString(R.string.notif_schedule_updated_title), body)
    }

    fun groupChanged(context: Context, label: String, from: String?, to: String?, addressId: String) {
        show(
            context = context,
            id = ID_GROUP_BASE + (addressId.hashCode() and ID_MASK),
            title = context.getString(R.string.notif_group_changed_title, label),
            body = context.getString(
                R.string.notif_group_changed_body,
                from ?: "—",
                to ?: context.getString(R.string.group_not_in_schedule_short),
            ),
            addressId = addressId,
        )
    }

    fun outageReminder(
        context: Context,
        label: String,
        leadMinutes: Int,
        intervalText: String,
        addressId: String,
        notifKey: String,
    ) {
        show(
            context = context,
            id = ID_REMINDER_BASE + (notifKey.hashCode() and ID_MASK),
            title = context.getString(R.string.notif_reminder_title, leadMinutes),
            body = context.getString(R.string.notif_label_dot_text, label, intervalText),
            addressId = addressId,
        )
    }

    /** Ongoing notification with a countdown to [endEpochMs]; removes itself when the outage ends. */
    fun outageOngoing(context: Context, label: String, untilText: String, endEpochMs: Long, addressId: String) {
        val remaining = endEpochMs - System.currentTimeMillis()
        if (remaining <= 0) return
        show(context, ongoingId(addressId), context.getString(R.string.notif_ongoing_title, label),
            context.getString(R.string.notif_ongoing_body, untilText), addressId, CHANNEL_ONGOING) {
            setOngoing(true)
            setOnlyAlertOnce(true)
            setAutoCancel(false)
            setWhen(endEpochMs)
            setShowWhen(true)
            setUsesChronometer(true)
            setChronometerCountDown(true)
            setTimeoutAfter(remaining)
            setCategory(NotificationCompat.CATEGORY_STATUS)
        }
    }

    fun powerBack(context: Context, label: String, addressId: String) {
        NotificationManagerCompat.from(context).cancel(ongoingId(addressId))
        show(
            context = context,
            id = ID_BACK_BASE + (addressId.hashCode() and ID_MASK),
            title = context.getString(R.string.notif_back_title),
            body = context.getString(R.string.notif_back_body, label),
            addressId = addressId,
        )
    }

    private fun ongoingId(addressId: String) = ID_ONGOING_BASE + (addressId.hashCode() and ID_MASK)

    private fun show(
        context: Context,
        id: Int,
        title: String,
        body: String,
        addressId: String? = null,
        channel: String = CHANNEL_ID,
        customize: NotificationCompat.Builder.() -> Unit = {},
    ) {
        if (!canPost(context)) return
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (addressId != null) putExtra(MainActivity.EXTRA_ADDRESS_ID, addressId)
        }
        val pi = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .apply(customize)
            .build()
        // SecurityException if POST_NOTIFICATIONS was revoked between the check and the call.
        runCatching { NotificationManagerCompat.from(context).notify(id, notif) }
    }
}
