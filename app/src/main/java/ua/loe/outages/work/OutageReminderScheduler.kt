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
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.MINUTES_PER_DAY
import ua.loe.outages.domain.formatMinuteOfDay
import ua.loe.outages.domain.startMinutes
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object OutageReminderScheduler {
    private const val UNIQUE_PREFIX = "loe_outage_reminder_"
    private const val LEAD_MINUTES = 30L

    suspend fun rescheduleAll(context: Context) {
        val store = AppDataStore(context)
        val cache = store.readOnce()
        val wm = WorkManager.getInstance(context)

        // Drop all pending reminders; the ones still valid are re-enqueued below.
        wm.cancelAllWorkByTag(TAG)
        if (!cache.notificationsEnabled) return

        val today = KyivTime.today()
        val now = KyivTime.nowDateTime()
        val days = ScheduleRepository(store = store).schedulesByDate(cache)
        val notified = cache.notifiedReminders.toSet()

        for (addr in cache.addresses) {
            val group = addr.group ?: continue
            for (dayOffset in 0L..1L) {
                val date = today.plusDays(dayOffset)
                val status = days[date]?.statusOf(group) as? GroupStatus.Outages ?: continue
                val prevDayEndsOff = (days[date.minusDays(1)]?.statusOf(group) as? GroupStatus.Outages)
                    ?.intervals?.lastOrNull()?.endMinutes == MINUTES_PER_DAY

                for (iv in status.intervals) {
                    // 00:00 start continuing yesterday's outage to 24:00 is not a new outage.
                    if (iv.startMinutes == 0 && prevDayEndsOff) continue

                    val fireAt = LocalDateTime.of(date, iv.start).minusMinutes(LEAD_MINUTES)
                    if (!fireAt.isAfter(now)) continue

                    val key = "${addr.id}|$date|${iv.startMinutes}"
                    if (key in notified) continue

                    val data = Data.Builder()
                        .putString(KEY_NOTIF, key)
                        .putString(KEY_ADDRESS_ID, addr.id)
                        .putString(KEY_LABEL, addr.label)
                        .putString(KEY_UNTIL, formatMinuteOfDay(iv.endMinutes))
                        .build()
                    val req = OneTimeWorkRequestBuilder<OutageReminderWorker>()
                        .setInitialDelay(Duration.between(now, fireAt).toMillis().coerceAtLeast(1_000), TimeUnit.MILLISECONDS)
                        .setInputData(data)
                        .addTag(TAG)
                        .build()
                    wm.enqueueUniqueWork(UNIQUE_PREFIX + key, ExistingWorkPolicy.REPLACE, req)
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
