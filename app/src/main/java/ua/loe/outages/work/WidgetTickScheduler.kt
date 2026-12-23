package ua.loe.outages.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.data.store.AppDataStore
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.MINUTES_PER_DAY
import ua.loe.outages.domain.minuteOfDay
import ua.loe.outages.domain.startMinutes
import ua.loe.outages.widget.Widgets
import java.util.concurrent.TimeUnit

/** Redraws the widget exactly when a status boundary (outage start/end, or midnight) is crossed. */
object WidgetTickScheduler {
    private const val UNIQUE = "loe_widget_tick"
    private const val TOMORROW_PREVIEW_MIN = 20 * 60

    suspend fun scheduleNext(context: Context, store: AppDataStore) {
        val cache = store.readOnce()
        val nowMin = KyivTime.now().minuteOfDay
        val today = ScheduleRepository(store = store).scheduleForDate(cache, KyivTime.today())

        val boundaries = cache.addresses
            .mapNotNull { today?.statusOf(it.group) as? GroupStatus.Outages }
            .flatMap { it.intervals }
            .flatMap { listOf(it.startMinutes, it.endMinutes) }

        // Fixed boundaries: 20:00 (widget starts showing tomorrow) and midnight (the day rolls over).
        val next = (boundaries + TOMORROW_PREVIEW_MIN + MINUTES_PER_DAY).filter { it > nowMin }.min()
        val delayMin = (next - nowMin).toLong().coerceAtLeast(1)

        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<WidgetTickWorker>()
                .setInitialDelay(delayMin, TimeUnit.MINUTES)
                .build(),
        )
    }
}

class WidgetTickWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        Widgets.updateAll(applicationContext)
        WidgetTickScheduler.scheduleNext(applicationContext, AppDataStore(applicationContext))
        return Result.success()
    }
}
