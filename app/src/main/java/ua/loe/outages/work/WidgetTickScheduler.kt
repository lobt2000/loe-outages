package ua.loe.outages.work

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.data.store.AppDataStore
import ua.loe.outages.widget.OutageWidget
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object WidgetTickScheduler {
    private const val UNIQUE = "loe_widget_tick"
    private val kyiv = ZoneId.of("Europe/Kyiv")

    suspend fun scheduleNext(context: Context, store: AppDataStore) {
        val cache = store.readOnce()
        val repo = ScheduleRepository(store = store)
        val today = repo.scheduleForDate(cache, LocalDate.now(kyiv)) ?: return
        val now = LocalTime.now(kyiv)
        val nowMin = now.hour * 60 + now.minute

        val nextBoundary = cache.addresses.mapNotNull { it.group }
            .mapNotNull { g -> today.groups[g] }
            .filterIsInstance<GroupStatus.Outages>()
            .flatMap { it.intervals }
            .flatMap { listOf(it.start.hour * 60 + it.start.minute, it.endMinutes.coerceAtMost(1439)) }
            .filter { it > nowMin }
            .minOrNull() ?: return

        val delayMin = (nextBoundary - nowMin).toLong().coerceAtLeast(1)
        val req = OneTimeWorkRequestBuilder<WidgetTickWorker>()
            .setInitialDelay(delayMin, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE,
            ExistingWorkPolicy.REPLACE,
            req,
        )
    }
}

class WidgetTickWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        OutageWidget().updateAll(applicationContext)
        WidgetTickScheduler.scheduleNext(applicationContext, AppDataStore(applicationContext))
        return Result.success()
    }
}
