package ua.loe.outages.data.parse

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class DaySchedule(
    val date: LocalDate,
    val updatedAt: LocalDateTime?,
    val groups: Map<String, GroupStatus>,
)

sealed interface GroupStatus {
    data object PowerOn : GroupStatus
    data class Outages(val intervals: List<Interval>) : GroupStatus
    data class Unknown(val rawText: String) : GroupStatus
}

/** endMinutes is minutes from midnight, 0..1440 (24:00 → 1440). */
data class Interval(val start: LocalTime, val endMinutes: Int) {
    val end: LocalTime
        get() = if (endMinutes >= 1440) LocalTime.MIDNIGHT else LocalTime.ofSecondOfDay((endMinutes % 1440) * 60L)
}
