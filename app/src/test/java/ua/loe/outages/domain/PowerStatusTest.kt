package ua.loe.outages.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import ua.loe.outages.data.parse.DaySchedule
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.parse.Interval
import ua.loe.outages.data.parse.ScheduleParser
import java.time.LocalDate
import java.time.LocalTime

class PowerStatusTest {
    private val outages = GroupStatus.Outages(
        listOf(
            Interval(LocalTime.of(10, 0), 12 * 60),
            Interval(LocalTime.of(20, 30), MINUTES_PER_DAY),
        ),
    )

    @Test
    fun formatsMinutesAndEndOfDay() {
        assertEquals("09:05", formatMinuteOfDay(9 * 60 + 5))
        assertEquals("24:00", formatMinuteOfDay(MINUTES_PER_DAY))
        assertEquals("20:30–24:00", formatInterval(outages.intervals[1]))
    }

    @Test
    fun evaluatesAroundIntervals() {
        assertEquals(PowerNow.OnUntil(LocalTime.of(10, 0)), PowerStatus.evaluate(outages, LocalTime.of(9, 0)))
        assertEquals(PowerNow.OffUntil(LocalTime.of(12, 0)), PowerStatus.evaluate(outages, LocalTime.of(10, 0)))
        assertEquals(PowerNow.OnUntil(LocalTime.of(20, 30)), PowerStatus.evaluate(outages, LocalTime.of(12, 0)))
        assertEquals(PowerNow.OffUntil(null), PowerStatus.evaluate(outages, LocalTime.of(23, 59)))
        assertEquals("Немає до 24:00", PowerStatus.statusHeadline(PowerNow.OffUntil(null)))
    }

    @Test
    fun nullStatusIsNotInSchedule() {
        assertEquals(PowerNow.NotInSchedule, PowerStatus.evaluate(null, LocalTime.NOON))
    }

    @Test
    fun statusOfIgnoresNullGroup() {
        val day = DaySchedule(LocalDate.of(2026, 12, 23), null, mapOf("1.1" to GroupStatus.PowerOn))
        assertNull(day.statusOf(null))
        assertEquals(GroupStatus.PowerOn, day.statusOf("1.1"))
    }

    @Test
    fun parseOrNullMemoizesAndSwallowsErrors() {
        val html = "<p>Графік погодинних відключень на 23.12.2026</p><p>Група 1.1. Електроенергія є.</p>"
        assertSame(ScheduleParser.parseOrNull(html), ScheduleParser.parseOrNull(html))
        assertNull(ScheduleParser.parseOrNull("   "))
    }
}
