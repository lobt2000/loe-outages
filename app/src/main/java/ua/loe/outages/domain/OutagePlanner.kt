package ua.loe.outages.domain

import ua.loe.outages.data.model.SavedAddress
import ua.loe.outages.data.parse.DaySchedule
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.parse.Interval
import java.time.LocalDate
import java.time.LocalDateTime

enum class OutageEventKind {
    /** "Outage in N minutes". */
    REMINDER,

    /** Outage has started: ongoing countdown notification until [PlannedEvent.effectiveEnd]. */
    START,

    /** Scheduled outage is over: "power should be back". */
    END,
}

data class PlannedEvent(
    val kind: OutageEventKind,
    val addressId: String,
    val label: String,
    val fireAt: LocalDateTime,
    val start: LocalDateTime,
    /** End of the outage, following it across midnight when the next day continues it. */
    val effectiveEnd: LocalDateTime,
) {
    /** Identifies the outage (not the event kind). */
    val outageKey: String get() = "$addressId|${start.toLocalDate()}|${start.toLocalTime().minuteOfDay}"

    /** Key recorded once this event was shown, so it is not shown again. */
    val notifiedKey: String get() = if (kind == OutageEventKind.REMINDER) outageKey else "${kind.name}|$outageKey"

    /** Stable, practically unique alarm request code for this event. */
    val requestCode: Int get() = "${kind.name}|$outageKey".hashCode()
}

/** Pure rules deciding which notifications to schedule for the saved addresses. */
object OutagePlanner {

    fun plan(
        addresses: List<SavedAddress>,
        days: Map<LocalDate, DaySchedule>,
        now: LocalDateTime,
        leadMinutes: Int,
        includeStartEnd: Boolean,
        /** [PlannedEvent.notifiedKey]s already shown. */
        alreadyNotified: Set<String>,
    ): List<PlannedEvent> {
        val today = now.toLocalDate()
        val out = mutableListOf<PlannedEvent>()
        for (addr in addresses) {
            val group = addr.group ?: continue
            fun intervalsOn(date: LocalDate) =
                (days[date]?.statusOf(group) as? GroupStatus.Outages)?.intervals.orEmpty()

            for (date in listOf(today, today.plusDays(1))) {
                val intervals = intervalsOn(date)
                if (intervals.isEmpty()) continue
                val prevEndsAtMidnight = intervalsOn(date.minusDays(1)).lastOrNull()?.endMinutes == MINUTES_PER_DAY
                val nextFirst = intervalsOn(date.plusDays(1)).firstOrNull()

                for (iv in intervals) {
                    val start = date.atTime(iv.start)
                    val end = endOf(date, iv)
                    val fromYesterday = iv.startMinutes == 0 && prevEndsAtMidnight
                    val intoTomorrow = iv.endMinutes == MINUTES_PER_DAY && nextFirst?.startMinutes == 0
                    val effectiveEnd = if (intoTomorrow) endOf(date.plusDays(1), nextFirst!!) else end

                    fun event(kind: OutageEventKind, at: LocalDateTime) =
                        PlannedEvent(kind, addr.id, addr.label, at, start, effectiveEnd)

                    // A 00:00 start that continues yesterday's outage is not a new outage.
                    if (!fromYesterday) {
                        val remindAt = start.minusMinutes(leadMinutes.toLong())
                        val reminder = event(OutageEventKind.REMINDER, remindAt)
                        if (remindAt.isAfter(now) && reminder.notifiedKey !in alreadyNotified) out += reminder
                    }
                    if (!includeStartEnd) continue

                    if (start.isAfter(now)) {
                        if (!fromYesterday) out += event(OutageEventKind.START, start)
                    } else if (end.isAfter(now)) {
                        // Already in progress (e.g. after a schedule change): show it now, once.
                        val ongoing = event(OutageEventKind.START, now)
                        if (ongoing.notifiedKey !in alreadyNotified) out += ongoing
                    }
                    if (end.isAfter(now) && !intoTomorrow) out += event(OutageEventKind.END, end)
                }
            }
        }
        return out
    }

    private fun endOf(date: LocalDate, iv: Interval): LocalDateTime =
        if (iv.endMinutes >= MINUTES_PER_DAY) {
            date.plusDays(1).atStartOfDay()
        } else {
            date.atTime(iv.endMinutes / 60, iv.endMinutes % 60)
        }
}
