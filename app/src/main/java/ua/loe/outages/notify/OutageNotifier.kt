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
    private const val ID_SCHEDULE = 1001
    // Non-overlapping ranges: each base + (hash and 0x0FFF) spans 4096 ids.
    private const val ID_GROUP_BASE = 10_000
    private const val ID_REMINDER_BASE = 20_000
    private const val ID_MASK = 0x0FFF

    fun ensureChannel(context: Context) {
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Сповіщення ГПВ",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Оновлення графіка, зміна групи та нагадування про відключення"
        }
        mgr.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun scheduleUpdated(context: Context, whenText: String?) {
        val body = if (whenText.isNullOrBlank()) {
            "Опубліковано новий графік відключень"
        } else {
            "Оновлено станом на $whenText"
        }
        show(
            context = context,
            id = ID_SCHEDULE,
            title = "Графік ГПВ оновлено",
            body = body,
        )
    }

    fun groupChanged(context: Context, label: String, from: String?, to: String?, addressId: String) {
        val fromTxt = from ?: "—"
        val toTxt = to ?: "не входить"
        show(
            context = context,
            id = ID_GROUP_BASE + (addressId.hashCode() and ID_MASK),
            title = "Зміна групи · $label",
            body = "Була $fromTxt → стала $toTxt",
            addressId = addressId,
        )
    }

    fun outageIn30Min(
        context: Context,
        label: String,
        untilText: String,
        addressId: String,
        notifKey: String,
    ) {
        show(
            context = context,
            id = ID_REMINDER_BASE + (notifKey.hashCode() and ID_MASK),
            title = "Через 30 хв відключення",
            body = "$label · до $untilText",
            addressId = addressId,
        )
    }

    private fun show(
        context: Context,
        id: Int,
        title: String,
        body: String,
        addressId: String? = null,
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
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notif)
        }
    }
}
