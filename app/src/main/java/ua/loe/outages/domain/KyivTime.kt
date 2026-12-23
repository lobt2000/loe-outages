package ua.loe.outages.domain

import ua.loe.outages.data.parse.Interval
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** LOE schedules are published in Kyiv time; always evaluate them in that zone, not the device's. */
object KyivTime {
    val ZONE: ZoneId = ZoneId.of("Europe/Kyiv")

    fun today(): LocalDate = LocalDate.now(ZONE)
    fun now(): LocalTime = LocalTime.now(ZONE)
    fun nowDateTime(): LocalDateTime = LocalDateTime.now(ZONE)
}

const val MINUTES_PER_DAY = 1440

val LocalTime.minuteOfDay: Int get() = hour * 60 + minute

val Interval.startMinutes: Int get() = start.minuteOfDay

/** "HH:mm" for 0..1439, "24:00" for end-of-day. */
fun formatMinuteOfDay(minutes: Int): String =
    if (minutes >= MINUTES_PER_DAY) "24:00" else "%02d:%02d".format(minutes / 60, minutes % 60)

fun formatTime(t: LocalTime): String = formatMinuteOfDay(t.minuteOfDay)

fun formatInterval(iv: Interval): String =
    "${formatMinuteOfDay(iv.startMinutes)}–${formatMinuteOfDay(iv.endMinutes)}"
