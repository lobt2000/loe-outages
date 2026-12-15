package ua.loe.outages.work

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ua.loe.outages.data.repo.AddressRepository
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.data.repo.recheckGroups
import ua.loe.outages.data.store.AppDataStore
import ua.loe.outages.notify.OutageNotifier
import ua.loe.outages.widget.OutageWidget
import java.util.concurrent.TimeUnit

class RefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = AppDataStore(applicationContext)
        val scheduleRepo = ScheduleRepository(store = store)
        val addressRepo = AddressRepository(store = store)

        val outcome = scheduleRepo.refresh()
        val cache = store.readOnce()
        val notify = cache.notificationsEnabled && OutageNotifier.canPost(applicationContext)

        if (outcome.isSuccess) {
            val refresh = outcome.getOrThrow()
            if (notify && refresh.scheduleChanged) {
                OutageNotifier.scheduleUpdated(applicationContext, refresh.updatedAtText)
            }

            val changes = runCatching {
                addressRepo.recheckGroups(store.readOnce().addresses)
            }.getOrDefault(emptyList())
            if (notify) {
                for (c in changes) {
                    OutageNotifier.groupChanged(
                        context = applicationContext,
                        label = c.address.label,
                        from = c.from,
                        to = c.to,
                        addressId = c.address.id,
                    )
                }
            }
        }

        OutageWidget().updateAll(applicationContext)
        WidgetTickScheduler.scheduleNext(applicationContext, store)
        OutageReminderScheduler.rescheduleAll(applicationContext)

        return if (outcome.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        const val UNIQUE = "loe_schedule_refresh"
        const val UNIQUE_ONCE = "loe_schedule_refresh_once"

        fun enqueuePeriodic(context: Context, intervalMinutes: Long = 30) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(
                intervalMinutes.coerceAtLeast(15),
                TimeUnit.MINUTES,
            ).setConstraints(constraints).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        fun enqueueNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<RefreshWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_ONCE,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
