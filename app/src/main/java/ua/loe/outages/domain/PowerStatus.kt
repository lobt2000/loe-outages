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

    fun evaluate(status: GroupStatus?, now: LocalTime = LocalTime.now()): PowerNow {
        if (status == null) return PowerNow.NotInSchedule
        return when (status) {
            is GroupStatus.PowerOn -> PowerNow.AllDayOn
            is GroupStatus.Unknown -> PowerNow.Unknown(status.rawText)
            is GroupStatus.Outages -> evaluateOutages(status.intervals, now)
        }
    }

    fun nextChangeLabel(status: GroupStatus?, now: LocalTime = LocalTime.now()): String? {
        if (status !is GroupStatus.Outages) return null
        val nowMin = now.hour * 60 + now.minute
        val current = status.intervals.firstOrNull { nowMin >= minutes(it.start) && nowMin < it.endMinutes }
        if (current != null) {
            return formatEnd(current.endMinutes)
        }
        val next = status.intervals.firstOrNull { minutes(it.start) > nowMin } ?: return null
        return formatTime(next.start)
    }

    private fun evaluateOutages(intervals: List<Interval>, now: LocalTime): PowerNow {
        val nowMin = now.hour * 60 + now.minute
        val current = intervals.firstOrNull { nowMin >= minutes(it.start) && nowMin < it.endMinutes }
        if (current != null) {
            return PowerNow.OffUntil(endAsTime(current.endMinutes))
        }
        val next = intervals.firstOrNull { minutes(it.start) > nowMin }
        return if (next != null) {
            PowerNow.OnUntil(next.start)
        } else {
            PowerNow.AllDayOn
        }
    }

    private fun minutes(t: LocalTime): Int = t.hour * 60 + t.minute

    private fun endAsTime(endMinutes: Int): LocalTime? =
        if (endMinutes >= 1440) null else LocalTime.of(endMinutes / 60, endMinutes % 60)

    private fun formatEnd(endMinutes: Int): String =
        if (endMinutes >= 1440) "24:00" else "%02d:%02d".format(endMinutes / 60, endMinutes % 60)

    private fun formatTime(t: LocalTime): String = "%02d:%02d".format(t.hour, t.minute)

    fun statusHeadline(now: PowerNow): String = when (now) {
        is PowerNow.AllDayOn -> "Сьогодні без відключень"
        is PowerNow.OnUntil -> if (now.until != null) "Є до ${formatTime(now.until)}" else "Світло є"
        is PowerNow.OffUntil -> if (now.until != null) "Немає до ${formatTime(now.until)}" else "Немає до 24:00"
        is PowerNow.Unknown -> "Не вдалося розібрати графік"
        PowerNow.NotInSchedule -> "Адреса не входить у графік"
    }
}
