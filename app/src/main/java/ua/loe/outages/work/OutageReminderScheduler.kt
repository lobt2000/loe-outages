package ua.loe.outages.work

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.data.store.AppDataStore
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.OutageEventKind
import ua.loe.outages.domain.OutagePlanner
import ua.loe.outages.domain.PlannedEvent
import ua.loe.outages.domain.formatMinuteOfDay
import ua.loe.outages.domain.minuteOfDay
import ua.loe.outages.notify.OutageNotifier
import ua.loe.outages.widget.Widgets
import java.time.LocalDateTime

/** Schedules outage reminders / start / end notifications as alarms (exact when the system allows). */
object OutageReminderScheduler {
    private const val ACTION = "ua.loe.outages.OUTAGE_ALARM"
    /** Tag of the WorkManager reminders used before alarms; cancelled for upgraded installs. */
    private const val LEGACY_WORK_TAG = "loe_outage_reminder"
    private const val MAX_NOTIFIED_KEYS = 200

    private const val KEY_KIND = "kind"
    private const val KEY_NOTIF = "notif_key"
    private const val KEY_ADDRESS_ID = "address_id"
    private const val KEY_LABEL = "label"
    private const val KEY_INTERVAL = "interval"
    private const val KEY_UNTIL = "until"
    private const val KEY_END_MS = "end_ms"
    private const val KEY_LEAD = "lead"

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
    }

    suspend fun rescheduleAll(context: Context) {
        val app = context.applicationContext
        val store = AppDataStore(app)
        val cache = store.readOnce()
        val am = app.getSystemService(AlarmManager::class.java) ?: return

        WorkManager.getInstance(app).cancelAllWorkByTag(LEGACY_WORK_TAG)
        cache.scheduledAlarmCodes.forEach { code ->
            existingIntent(app, code)?.let { am.cancel(it); it.cancel() }
        }

        val events = if (cache.notificationsEnabled) {
            OutagePlanner.plan(
                addresses = cache.addresses,
                days = ScheduleRepository(store = store).schedulesByDate(cache),
                now = KyivTime.nowDateTime(),
                leadMinutes = cache.reminderLeadMinutes,
                includeStartEnd = cache.outageAlertsEnabled,
                alreadyNotified = cache.notifiedReminders.toSet(),
            )
        } else {
            emptyList()
        }

        val exact = canScheduleExact(app)
        for (e in events) {
            val triggerAt = e.fireAt.atZone(KyivTime.ZONE).toInstant().toEpochMilli()
                .coerceAtLeast(System.currentTimeMillis() + 1_000)
            val pi = PendingIntent.getBroadcast(
                app,
                e.requestCode,
                eventIntent(app, e, cache.reminderLeadMinutes),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            try {
                if (exact) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } catch (e: SecurityException) {
                // Exact-alarm permission revoked between the check and the call.
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
        store.update { it.copy(scheduledAlarmCodes = events.map { e -> e.requestCode }) }
    }

    private fun baseIntent(context: Context) =
        Intent(context, OutageAlarmReceiver::class.java).setAction(ACTION)

    private fun existingIntent(context: Context, code: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            code,
            baseIntent(context),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun eventIntent(context: Context, e: PlannedEvent, lead: Int): Intent =
        baseIntent(context)
            .putExtra(KEY_KIND, e.kind.name)
            .putExtra(KEY_NOTIF, e.notifiedKey)
            .putExtra(KEY_ADDRESS_ID, e.addressId)
            .putExtra(KEY_LABEL, e.label)
            .putExtra(KEY_INTERVAL, "${hhmm(e.start)}–${hhmm(e.effectiveEnd, e.start)}")
            .putExtra(KEY_UNTIL, hhmm(e.effectiveEnd, e.start))
            .putExtra(KEY_END_MS, e.effectiveEnd.atZone(KyivTime.ZONE).toInstant().toEpochMilli())
            .putExtra(KEY_LEAD, lead)

    /** "24:00" when [t] is the midnight right after [dayOf]'s date, else "HH:mm". */
    private fun hhmm(t: LocalDateTime, dayOf: LocalDateTime = t): String =
        if (t.toLocalTime().minuteOfDay == 0 && t.toLocalDate() == dayOf.toLocalDate().plusDays(1)) {
            "24:00"
        } else {
            formatMinuteOfDay(t.toLocalTime().minuteOfDay)
        }

    internal suspend fun handle(context: Context, intent: Intent) {
        val store = AppDataStore(context)
        val cache = store.readOnce()
        if (!cache.notificationsEnabled) return
        val key = intent.getStringExtra(KEY_NOTIF) ?: return
        if (key in cache.notifiedReminders) return
        val kind = runCatching { OutageEventKind.valueOf(intent.getStringExtra(KEY_KIND).orEmpty()) }
            .getOrNull() ?: return
        val addressId = intent.getStringExtra(KEY_ADDRESS_ID).orEmpty()
        // Prefer the current label: the address may have been renamed since scheduling.
        val label = cache.addresses.find { it.id == addressId }?.label
            ?: intent.getStringExtra(KEY_LABEL).orEmpty()

        when (kind) {
            OutageEventKind.REMINDER -> OutageNotifier.outageReminder(
                context = context,
                label = label,
                leadMinutes = intent.getIntExtra(KEY_LEAD, cache.reminderLeadMinutes),
                intervalText = intent.getStringExtra(KEY_INTERVAL).orEmpty(),
                addressId = addressId,
                notifKey = key,
            )
            OutageEventKind.START -> OutageNotifier.outageOngoing(
                context = context,
                label = label,
                untilText = intent.getStringExtra(KEY_UNTIL).orEmpty(),
                endEpochMs = intent.getLongExtra(KEY_END_MS, 0L),
                addressId = addressId,
            )
            OutageEventKind.END -> OutageNotifier.powerBack(context, label, addressId)
        }
        store.update { it.copy(notifiedReminders = (it.notifiedReminders + key).takeLast(MAX_NOTIFIED_KEYS)) }
        // Status changes at outage boundaries: redraw the widget now.
        if (kind != OutageEventKind.REMINDER) Widgets.updateAll(context)
    }
}

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

class OutageAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        receiverScope.launch {
            try {
                OutageReminderScheduler.handle(context.applicationContext, intent)
            } finally {
                pending.finish()
            }
        }
    }
}

/** Alarms are dropped on reboot, time change and app update; rebuild them. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        receiverScope.launch {
            try {
                LocalChanges.apply(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
