package ua.loe.outages.data.parse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ScheduleParserTest {

    private val sampleHtml = """
        <div><p><b>Графік погодинних відключень на 11.12.2026</b></p>
        <p><b>Інформація станом на 11:13 11.12.2026</b></p>
        <p>Група 1.1. Електроенергія є.</p>
        <p>Група 1.2. Електроенергії немає з 11:00 до 11:30.</p>
        <p>Група 2.1. Електроенергії немає з 14:00 до 17:30.</p>
        <p>Група 4.1. Електроенергії немає з 06:30 до 07:30, з 17:30 до 20:00.</p>
        <p>Група 6.2. Електроенергії немає з 09:00 до 11:00, з 17:30 до 20:00.</p>
        </div>
    """.trimIndent()

    @Test
    fun parsesFullSample() {
        val s = ScheduleParser.parse(sampleHtml)
        assertEquals(LocalDate.of(2026, 12, 11), s.date)
        assertEquals(LocalDateTime.of(2026, 12, 11, 11, 13), s.updatedAt)
        assertEquals(GroupStatus.PowerOn, s.groups["1.1"])
        val g12 = s.groups["1.2"] as GroupStatus.Outages
        assertEquals(listOf(Interval(LocalTime.of(11, 0), 11 * 60 + 30)), g12.intervals)
        val g21 = s.groups["2.1"] as GroupStatus.Outages
        assertEquals(listOf(Interval(LocalTime.of(14, 0), 17 * 60 + 30)), g21.intervals)
        val g41 = s.groups["4.1"] as GroupStatus.Outages
        assertEquals(2, g41.intervals.size)
        assertEquals(LocalTime.of(6, 30), g41.intervals[0].start)
        assertEquals(7 * 60 + 30, g41.intervals[0].endMinutes)
    }

    @Test
    fun powerOn() {
        val html = """
            <p><b>Графік на 11.12.2026</b></p>
            <p>Група 5.1. Електроенергія є.</p>
        """.trimIndent()
        val s = ScheduleParser.parse(html)
        assertEquals(GroupStatus.PowerOn, s.groups["5.1"])
    }

    @Test
    fun singleInterval() {
        val html = """
            <p>на 11.12.2026</p>
            <p>Група 3.2. Електроенергії немає з 09:00 до 11:00.</p>
        """.trimIndent()
        val out = ScheduleParser.parse(html).groups["3.2"] as GroupStatus.Outages
        assertEquals(1, out.intervals.size)
    }

    @Test
    fun twoIntervals() {
        val html = """
            <p>на 11.12.2026</p>
            <p>Група 4.1. Електроенергії немає з 06:30 до 07:30, з 17:30 до 20:00.</p>
        """.trimIndent()
        val out = ScheduleParser.parse(html).groups["4.1"] as GroupStatus.Outages
        assertEquals(2, out.intervals.size)
    }

    @Test
    fun untilMidnight() {
        val html = """
            <p>на 11.12.2026</p>
            <p>Група 1.1. Електроенергії немає з 22:00 до 24:00.</p>
        """.trimIndent()
        val out = ScheduleParser.parse(html).groups["1.1"] as GroupStatus.Outages
        assertEquals(1440, out.intervals.single().endMinutes)
    }

    @Test
    fun crossesMidnightKeepsTodayPortion() {
        val html = """
            <p>на 11.12.2026</p>
            <p>Група 1.1. Електроенергії немає з 23:00 до 01:00.</p>
        """.trimIndent()
        val out = ScheduleParser.parse(html).groups["1.1"] as GroupStatus.Outages
        assertEquals(1440, out.intervals.single().endMinutes)
        assertEquals(LocalTime.of(23, 0), out.intervals.single().start)
    }

    @Test
    fun unknownText() {
        val html = """
            <p>на 11.12.2026</p>
            <p>Група 2.2. Технічні роботи без деталей.</p>
        """.trimIndent()
        val u = ScheduleParser.parse(html).groups["2.2"] as GroupStatus.Unknown
        assertTrue(u.rawText.contains("Технічні"))
    }

    @Test(expected = ScheduleParser.ParseException::class)
    fun missingDateFails() {
        ScheduleParser.parse("<p>Група 1.1. Електроенергія є.</p>")
    }

    @Test(expected = ScheduleParser.ParseException::class)
    fun emptyFails() {
        ScheduleParser.parse("   ")
    }
}
