package ua.loe.outages.work

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.data.store.AppDataStore
import ua.loe.outages.notify.OutageNotifier
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object OutageReminderScheduler {
    private const val UNIQUE_PREFIX = "loe_outage_reminder_"
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private const val LEAD_MINUTES = 30

    suspend fun rescheduleAll(context: Context) {
        val store = AppDataStore(context)
        val cache = store.readOnce()
        val wm = WorkManager.getInstance(context)

        // Cancel previous reminder works by tagging
        wm.cancelAllWorkByTag(TAG)

        if (!cache.notificationsEnabled) return

        val repo = ScheduleRepository(store = store)
        val today = LocalDate.now(kyiv)
        val now = LocalDateTime.now(kyiv)
        val notified = cache.notifiedReminders.toSet()

        for (addr in cache.addresses) {
            val group = addr.group ?: continue
            for (dayOffset in 0..1) {
                val date = today.plusDays(dayOffset.toLong())
                val schedule = repo.scheduleForDate(cache, date) ?: continue
                val status = schedule.groups[group] as? GroupStatus.Outages ?: continue
                for (iv in status.intervals) {
                    val startMin = iv.start.hour * 60 + iv.start.minute
                    val startDt = LocalDateTime.of(date, iv.start)
                    val fireAt = startDt.minusMinutes(LEAD_MINUTES.toLong())
                    if (!fireAt.isAfter(now)) continue

                    val key = "${addr.id}|$date|$startMin"
                    if (key in notified) continue

                    val delayMs = java.time.Duration.between(now, fireAt).toMillis().coerceAtLeast(1_000)
                    val endText = if (iv.endMinutes >= 1440) {
                        "24:00"
                    } else {
                        "%02d:%02d".format(iv.endMinutes / 60, iv.endMinutes % 60)
                    }
                    val data = Data.Builder()
                        .putString(KEY_NOTIF, key)
                        .putString(KEY_ADDRESS_ID, addr.id)
                        .putString(KEY_LABEL, addr.label)
                        .putString(KEY_UNTIL, endText)
                        .build()
                    val req = OneTimeWorkRequestBuilder<OutageReminderWorker>()
                        .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                        .setInputData(data)
                        .addTag(TAG)
                        .addTag(UNIQUE_PREFIX + key)
                        .build()
                    wm.enqueueUniqueWork(
                        UNIQUE_PREFIX + key,
                        ExistingWorkPolicy.REPLACE,
                        req,
                    )
                }
            }
        }
    }

    const val TAG = "loe_outage_reminder"
    const val KEY_NOTIF = "notif_key"
    const val KEY_ADDRESS_ID = "address_id"
    const val KEY_LABEL = "label"
    const val KEY_UNTIL = "until"
}

class OutageReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val store = AppDataStore(applicationContext)
        val cache = store.readOnce()
        if (!cache.notificationsEnabled) return Result.success()

        val key = inputData.getString(OutageReminderScheduler.KEY_NOTIF) ?: return Result.success()
        if (key in cache.notifiedReminders) return Result.success()

        val label = inputData.getString(OutageReminderScheduler.KEY_LABEL) ?: "Адреса"
        val until = inputData.getString(OutageReminderScheduler.KEY_UNTIL) ?: "—"
        val addressId = inputData.getString(OutageReminderScheduler.KEY_ADDRESS_ID).orEmpty()

        OutageNotifier.outageIn30Min(
            context = applicationContext,
            label = label,
            untilText = until,
            addressId = addressId,
            notifKey = key,
        )

        store.update {
            val pruned = (it.notifiedReminders + key).takeLast(80)
            it.copy(notifiedReminders = pruned)
        }
        return Result.success()
    }
}
