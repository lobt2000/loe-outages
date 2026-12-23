package ua.loe.outages.work

import android.content.Context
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
import java.util.concurrent.TimeUnit

class RefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = AppDataStore(applicationContext)
        val outcome = ScheduleRepository(store = store).refresh()
        val cache = store.readOnce()
        val notify = cache.notificationsEnabled && OutageNotifier.canPost(applicationContext)

        outcome.onSuccess { refresh ->
            if (notify && refresh.scheduleChanged) {
                OutageNotifier.scheduleUpdated(applicationContext, refresh.updatedAtText)
            }
            val changes = runCatching {
                AddressRepository(store = store).recheckGroups(cache.addresses)
            }.getOrDefault(emptyList())
            if (notify) {
                changes.forEach { c ->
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

        LocalChanges.apply(applicationContext)
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        const val UNIQUE = "loe_schedule_refresh"
        const val UNIQUE_ONCE = "loe_schedule_refresh_once"
        const val DEFAULT_INTERVAL_MINUTES = 30L

        private val networkConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        /**
         * @param policy KEEP on app start (don't clobber the user's interval),
         * UPDATE when the user changes the interval in settings.
         */
        fun enqueuePeriodic(
            context: Context,
            intervalMinutes: Long = DEFAULT_INTERVAL_MINUTES,
            policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.UPDATE,
        ) {
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(
                intervalMinutes.coerceAtLeast(15),
                TimeUnit.MINUTES,
            ).setConstraints(networkConstraints).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE, policy, request)
        }

        fun enqueueNow(context: Context) {
            // No network constraint: offline, the user should see an error rather than a silent wait.
            val request = OneTimeWorkRequestBuilder<RefreshWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_ONCE,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
