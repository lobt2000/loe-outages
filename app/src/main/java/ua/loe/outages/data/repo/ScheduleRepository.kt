package ua.loe.outages.data.repo

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ua.loe.outages.LoeApp
import ua.loe.outages.R
import ua.loe.outages.data.api.LoeScheduleApi
import ua.loe.outages.data.api.MenuDto
import ua.loe.outages.data.api.NetworkModule
import ua.loe.outages.data.api.decodeHydraOrArray
import ua.loe.outages.data.model.AppCache
import ua.loe.outages.data.model.CachedSchedule
import ua.loe.outages.data.parse.DaySchedule
import ua.loe.outages.data.parse.ScheduleParser
import ua.loe.outages.data.store.AppDataStore
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.formatTime
import java.time.LocalDate

data class RefreshOutcome(
    val scheduleChanged: Boolean,
    val updatedAtText: String?,
)

class ScheduleRepository(
    private val api: LoeScheduleApi = NetworkModule.scheduleApi,
    private val store: AppDataStore,
) {
    suspend fun refresh(forceDiscovery: Boolean = false): Result<RefreshOutcome> =
        // Periodic and one-off workers can overlap; serialize them in-process.
        refreshLock.withLock { runCatching { doRefresh(forceDiscovery) } }
            .onFailure { e -> store.update { it.copy(lastError = e.message ?: e.toString()) } }

    private suspend fun doRefresh(forceDiscovery: Boolean): RefreshOutcome {
        val cache = store.readOnce()
        val today = KyivTime.today()
        val previousToday = scheduleForDate(cache, today)

        val now = System.currentTimeMillis()
        val needDiscovery = forceDiscovery ||
            cache.menuItemIds.isEmpty() ||
            now - cache.lastDiscoveryEpochMs > DISCOVERY_TTL_MS

        val menuIds = if (needDiscovery) discoverMenuItemIds() else cache.menuItemIds
        val discoveryAt = if (needDiscovery) now else cache.lastDiscoveryEpochMs

        val fetched = coroutineScope {
            menuIds.map { id ->
                async {
                    runCatching { api.menuItem(id, cacheBust = NetworkModule.cacheBustParam()) }
                        .getOrNull()
                        ?.let { item -> id to item.rawHtml.orEmpty() }
                }
            }.awaitAll()
        }.filterNotNull()

        if (menuIds.isNotEmpty() && fetched.isEmpty()) {
            error(LoeApp.instance.getString(R.string.error_all_fetch_failed))
        }

        val parsed = fetched.mapNotNull { (id, html) ->
            if (html.isBlank()) return@mapNotNull null
            val day = ScheduleParser.parseOrNull(html) ?: return@mapNotNull null
            if (day.date.isBefore(today)) return@mapNotNull null
            day to CachedSchedule(
                dateIso = day.date.toString(),
                updatedAtIso = day.updatedAt?.toString(),
                rawHtml = html,
                fetchedAtEpochMs = now,
                menuItemId = id,
            )
        }

        val resolved = ScheduleRefreshPolicy.resolveSchedules(
            previous = cache.schedules,
            incoming = parsed.map { it.second },
            today = today,
            previousToday = previousToday,
            incomingToday = parsed.firstOrNull { it.first.date == today }?.first,
        )

        val fresh = store.update {
            it.copy(
                menuItemIds = menuIds,
                lastDiscoveryEpochMs = discoveryAt,
                schedules = resolved,
                history = archive(it.history, it.schedules, today),
                lastError = null,
                lastSuccessEpochMs = now,
            )
        }

        val newToday = scheduleForDate(fresh, today)
        return RefreshOutcome(
            scheduleChanged = ScheduleRefreshPolicy.didTodayChange(previousToday, newToday),
            updatedAtText = newToday?.updatedAt?.toLocalTime()?.let(::formatTime),
        )
    }

    /** Moves days before [today] out of [current] into history, keeping one entry per date. */
    private fun archive(history: List<CachedSchedule>, current: List<CachedSchedule>, today: LocalDate): List<CachedSchedule> {
        val expired = current.filter { LocalDate.parse(it.dateIso).isBefore(today) }
        if (expired.isEmpty()) return history
        val oldest = today.minusDays(HISTORY_DAYS).toString()
        // Later entries win: associateBy keeps the last value per key.
        return (history + expired)
            .associateBy { it.dateIso }
            .values
            .filter { it.dateIso >= oldest }
            .sortedBy { it.dateIso }
    }

    /** Parsed past days (newest last), for statistics. */
    fun parseHistory(cache: AppCache): List<DaySchedule> =
        cache.history.mapNotNull { ScheduleParser.parseOrNull(it.rawHtml) }

    private suspend fun discoverMenuItemIds(): List<Int> {
        val menus = NetworkModule.json.decodeHydraOrArray(
            api.menus(cacheBust = NetworkModule.cacheBustParam()),
            MenuDto.serializer(),
        )
        return menus.firstOrNull()?.menuItems.orEmpty()
            .filter { it.children.isEmpty() && !it.name.equals("Arhiv", ignoreCase = true) }
            .map { it.id }
    }

    fun parseCached(cache: AppCache): List<DaySchedule> =
        cache.schedules.mapNotNull { ScheduleParser.parseOrNull(it.rawHtml) }

    /** Parsed schedules keyed by date (first entry wins, as in [scheduleForDate]). */
    fun schedulesByDate(cache: AppCache): Map<LocalDate, DaySchedule> =
        parseCached(cache).groupBy { it.date }.mapValues { it.value.first() }

    fun scheduleForDate(cache: AppCache, date: LocalDate): DaySchedule? =
        parseCached(cache).firstOrNull { it.date == date }

    private companion object {
        const val DISCOVERY_TTL_MS = 6L * 60 * 60 * 1000
        const val HISTORY_DAYS = 31L
        val refreshLock = Mutex()
    }
}
