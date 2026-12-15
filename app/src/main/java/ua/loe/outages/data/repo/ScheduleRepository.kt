package ua.loe.outages.data.repo

import ua.loe.outages.data.api.LoeScheduleApi
import ua.loe.outages.data.api.MenuDto
import ua.loe.outages.data.api.NetworkModule
import ua.loe.outages.data.api.decodeHydraOrArray
import ua.loe.outages.data.model.AppCache
import ua.loe.outages.data.model.CachedSchedule
import ua.loe.outages.data.parse.DaySchedule
import ua.loe.outages.data.parse.ScheduleParser
import ua.loe.outages.data.store.AppDataStore
import java.time.LocalDate
import java.time.ZoneId

data class RefreshOutcome(
    val scheduleChanged: Boolean,
    val updatedAtText: String?,
)

class ScheduleRepository(
    private val api: LoeScheduleApi = NetworkModule.scheduleApi,
    private val store: AppDataStore,
) {
    private val kyiv = ZoneId.of("Europe/Kyiv")

    suspend fun refresh(forceDiscovery: Boolean = false): Result<RefreshOutcome> = runCatching {
        val cache = store.readOnce()
        val today = LocalDate.now(kyiv)
        val previousToday = scheduleForDate(cache, today)

        val now = System.currentTimeMillis()
        val needDiscovery = forceDiscovery ||
            cache.menuItemIds.isEmpty() ||
            now - cache.lastDiscoveryEpochMs > 6L * 60 * 60 * 1000

        var menuIds = cache.menuItemIds
        var discoveryAt = cache.lastDiscoveryEpochMs
        if (needDiscovery) {
            val menus = NetworkModule.json.decodeHydraOrArray(
                api.menus(cacheBust = NetworkModule.cacheBustParam()),
                MenuDto.serializer(),
            )
            val items = menus.firstOrNull()?.menuItems.orEmpty()
            menuIds = items
                .filter { it.children.isEmpty() && !it.name.equals("Arhiv", ignoreCase = true) }
                .map { it.id }
            discoveryAt = now
        }

        val schedules = mutableListOf<CachedSchedule>()
        for (id in menuIds) {
            val item = runCatching {
                api.menuItem(id, cacheBust = NetworkModule.cacheBustParam())
            }.getOrNull() ?: continue
            val html = item.rawHtml.orEmpty()
            if (html.isBlank()) continue
            val parsed = runCatching { ScheduleParser.parse(html) }.getOrNull() ?: continue
            if (parsed.date.isBefore(today)) continue
            schedules += CachedSchedule(
                dateIso = parsed.date.toString(),
                updatedAtIso = parsed.updatedAt?.toString(),
                rawHtml = html,
                fetchedAtEpochMs = now,
                menuItemId = id,
            )
        }

        val incomingToday = schedules.firstNotNullOfOrNull { c ->
            runCatching { ScheduleParser.parse(c.rawHtml) }.getOrNull()
                ?.takeIf { it.date == today }
        }
        val resolved = ScheduleRefreshPolicy.resolveSchedules(
            previous = cache.schedules,
            incoming = schedules,
            today = today,
            previousToday = previousToday,
            incomingToday = incomingToday,
        )

        store.update {
            it.copy(
                menuItemIds = menuIds,
                lastDiscoveryEpochMs = discoveryAt,
                schedules = resolved,
                lastError = null,
            )
        }

        val fresh = store.readOnce()
        val newToday = scheduleForDate(fresh, today)
        val changed = ScheduleRefreshPolicy.didTodayChange(previousToday, newToday)

        val updatedText = newToday?.updatedAt?.let {
            "%02d:%02d".format(it.hour, it.minute)
        }

        RefreshOutcome(scheduleChanged = changed, updatedAtText = updatedText)
    }.onFailure { e ->
        store.update { it.copy(lastError = e.message ?: e.toString()) }
    }

    fun parseCached(cache: AppCache): List<DaySchedule> =
        cache.schedules.mapNotNull { c ->
            runCatching { ScheduleParser.parse(c.rawHtml) }.getOrNull()
        }

    fun scheduleForDate(cache: AppCache, date: LocalDate): DaySchedule? =
        parseCached(cache).firstOrNull { it.date == date }
}
