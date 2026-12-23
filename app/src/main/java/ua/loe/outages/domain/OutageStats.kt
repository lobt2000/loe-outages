package ua.loe.outages.domain

import ua.loe.outages.data.parse.DaySchedule
import ua.loe.outages.data.parse.GroupStatus
import java.time.LocalDate

/** Scheduled minutes without power for one day; null when there is no data for that day. */
data class DayStat(val date: LocalDate, val minutesOff: Int?)

data class PeriodStats(
    val days: List<DayStat>,
) {
    val knownDays: Int get() = days.count { it.minutesOff != null }
    val totalMinutesOff: Int get() = days.sumOf { it.minutesOff ?: 0 }
    val averageMinutesOff: Int get() = if (knownDays == 0) 0 else totalMinutesOff / knownDays
}

object OutageStats {

    fun minutesOff(status: GroupStatus?): Int? = when (status) {
        is GroupStatus.Outages -> status.intervals.sumOf { it.endMinutes - it.startMinutes }
        GroupStatus.PowerOn -> 0
        is GroupStatus.Unknown, null -> null
    }

    /** The [count] days ending with [lastDay] (oldest first), from any schedules covering them. */
    fun period(
        schedules: Collection<DaySchedule>,
        group: String,
        lastDay: LocalDate,
        count: Int = 7,
    ): PeriodStats {
        val byDate = schedules.associateBy { it.date }
        val days = (count - 1 downTo 0).map { back ->
            val date = lastDay.minusDays(back.toLong())
            DayStat(date, byDate[date]?.let { minutesOff(it.statusOf(group)) })
        }
        return PeriodStats(days)
    }
}
