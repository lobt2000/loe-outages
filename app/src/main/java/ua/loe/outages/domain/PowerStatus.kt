package ua.loe.outages.domain

import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.parse.Interval
import java.time.LocalTime

sealed interface PowerNow {
    data class OnUntil(val until: LocalTime?) : PowerNow
    data class OffUntil(val until: LocalTime?) : PowerNow
    data object AllDayOn : PowerNow
    data class Unknown(val raw: String) : PowerNow
    data object NotInSchedule : PowerNow
}

object PowerStatus {

    fun evaluate(status: GroupStatus?, now: LocalTime = KyivTime.now()): PowerNow = when (status) {
        null -> PowerNow.NotInSchedule
        is GroupStatus.PowerOn -> PowerNow.AllDayOn
        is GroupStatus.Unknown -> PowerNow.Unknown(status.rawText)
        is GroupStatus.Outages -> evaluateOutages(status.intervals, now.minuteOfDay)
    }

    private fun evaluateOutages(intervals: List<Interval>, nowMin: Int): PowerNow {
        intervals.firstOrNull { nowMin >= it.startMinutes && nowMin < it.endMinutes }?.let {
            return PowerNow.OffUntil(endAsTime(it.endMinutes))
        }
        val next = intervals.firstOrNull { it.startMinutes > nowMin }
        return if (next != null) PowerNow.OnUntil(next.start) else PowerNow.AllDayOn
    }

    private fun endAsTime(endMinutes: Int): LocalTime? =
        if (endMinutes >= MINUTES_PER_DAY) null else LocalTime.of(endMinutes / 60, endMinutes % 60)

    fun statusHeadline(now: PowerNow): String = when (now) {
        is PowerNow.AllDayOn -> "Сьогодні без відключень"
        is PowerNow.OnUntil -> if (now.until != null) "Є до ${formatTime(now.until)}" else "Світло є"
        is PowerNow.OffUntil -> "Немає до ${now.until?.let(::formatTime) ?: "24:00"}"
        is PowerNow.Unknown -> "Не вдалося розібрати графік"
        PowerNow.NotInSchedule -> "Адреса не входить у графік"
    }
}
