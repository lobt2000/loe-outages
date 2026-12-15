package ua.loe.outages.data.repo

import ua.loe.outages.data.model.CachedSchedule
import ua.loe.outages.data.parse.DaySchedule
import java.time.LocalDate

/**
 * Pure rules for whether a refresh may replace today's cached schedule
 * (prevents overlapping workers from rolling the cache backward).
 */
object ScheduleRefreshPolicy {

    fun fingerprint(day: DaySchedule): String {
        val groups = day.groups.entries.sortedBy { it.key }.joinToString("|") { (g, s) ->
            "$g:$s"
        }
        return "${day.date}|${day.updatedAt}|$groups"
    }

    /**
     * Whether [incoming] today's schedule should replace [previous].
     * Never replaces when incoming `updatedAt` is strictly older.
     */
    fun shouldReplaceToday(previous: DaySchedule?, incoming: DaySchedule?): Boolean {
        if (incoming == null) return false
        if (previous == null) return true
        val prevAt = previous.updatedAt
        val incAt = incoming.updatedAt
        if (prevAt != null && incAt != null) {
            if (incAt.isBefore(prevAt)) return false
            if (incAt.isAfter(prevAt)) return true
            return fingerprint(previous) != fingerprint(incoming)
        }
        return fingerprint(previous) != fingerprint(incoming)
    }

    fun didTodayChange(previous: DaySchedule?, committed: DaySchedule?): Boolean {
        if (previous == null || committed == null) return false
        return fingerprint(previous) != fingerprint(committed)
    }

    /**
     * If today's incoming payload is not allowed to replace cache, keep previous
     * today's rows and take non-today rows from [incoming].
     */
    fun resolveSchedules(
        previous: List<CachedSchedule>,
        incoming: List<CachedSchedule>,
        today: LocalDate,
        previousToday: DaySchedule?,
        incomingToday: DaySchedule?,
    ): List<CachedSchedule> {
        if (incoming.isEmpty()) return previous
        if (shouldReplaceToday(previousToday, incomingToday)) return incoming
        val keptToday = previous.filter { it.dateIso == today.toString() }
        val nonTodayIncoming = incoming.filter { it.dateIso != today.toString() }
        return keptToday + nonTodayIncoming
    }
}
