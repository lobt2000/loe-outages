package ua.loe.outages.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.loe.outages.data.model.SavedAddress
import ua.loe.outages.data.parse.DaySchedule
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.parse.Interval
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class OutagePlannerTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val tomorrow = today.plusDays(1)
    private val home = SavedAddress(
        id = "a1", label = "Дім", cityId = 1, cityName = "Львів",
        streetId = 2, streetName = "Шевченка", buildingName = "1", group = "1.1",
    )

    private fun day(date: LocalDate, vararg iv: Pair<Int, Int>) = DaySchedule(
        date = date,
        updatedAt = null,
        groups = mapOf(
            "1.1" to GroupStatus.Outages(iv.map { (s, e) -> Interval(LocalTime.of(s / 60, s % 60), e) }),
        ),
    )

    private fun plan(
        days: List<DaySchedule>,
        now: LocalDateTime,
        lead: Int = 30,
        startEnd: Boolean = true,
        notified: Set<String> = emptySet(),
    ) = OutagePlanner.plan(listOf(home), days.associateBy { it.date }, now, lead, startEnd, notified)

    @Test
    fun remindsBeforeAndNotifiesStartAndEnd() {
        val events = plan(listOf(day(today, 600 to 720)), today.atTime(8, 0))
        assertEquals(
            listOf(
                OutageEventKind.REMINDER to today.atTime(9, 30),
                OutageEventKind.START to today.atTime(10, 0),
                OutageEventKind.END to today.atTime(12, 0),
            ),
            events.map { it.kind to it.fireAt },
        )
    }

    @Test
    fun leadTimeIsConfigurable() {
        val reminder = plan(listOf(day(today, 600 to 720)), today.atTime(8, 0), lead = 60)
            .first { it.kind == OutageEventKind.REMINDER }
        assertEquals(today.atTime(9, 0), reminder.fireAt)
    }

    @Test
    fun startEndCanBeDisabled() {
        val kinds = plan(listOf(day(today, 600 to 720)), today.atTime(8, 0), startEnd = false).map { it.kind }
        assertEquals(listOf(OutageEventKind.REMINDER), kinds)
    }

    @Test
    fun alreadyNotifiedReminderIsSkipped() {
        val first = plan(listOf(day(today, 600 to 720)), today.atTime(8, 0))
            .first { it.kind == OutageEventKind.REMINDER }
        val again = plan(listOf(day(today, 600 to 720)), today.atTime(8, 0), notified = setOf(first.notifiedKey))
        assertTrue(again.none { it.kind == OutageEventKind.REMINDER })
    }

    @Test
    fun outageInProgressShowsOngoingNow() {
        val now = today.atTime(11, 0)
        val events = plan(listOf(day(today, 600 to 720)), now)
        assertEquals(
            listOf(OutageEventKind.START to now, OutageEventKind.END to today.atTime(12, 0)),
            events.map { it.kind to it.fireAt },
        )
    }

    @Test
    fun overnightOutageIsOneOutage() {
        // 22:00–24:00 today continues 00:00–02:00 tomorrow.
        val events = plan(listOf(day(today, 1320 to 1440), day(tomorrow, 0 to 120)), today.atTime(20, 0))
        assertEquals(
            listOf(
                OutageEventKind.REMINDER to today.atTime(21, 30),
                OutageEventKind.START to today.atTime(22, 0),
                // No END at midnight, no reminder/START for the 00:00 continuation.
                OutageEventKind.END to tomorrow.atTime(2, 0),
            ),
            events.map { it.kind to it.fireAt },
        )
        val start = events.first { it.kind == OutageEventKind.START }
        assertEquals(tomorrow.atTime(2, 0), start.effectiveEnd)
    }

    @Test
    fun addressWithoutGroupGetsNothing() {
        val events = OutagePlanner.plan(
            listOf(home.copy(group = null)),
            mapOf(today to day(today, 600 to 720)),
            today.atTime(8, 0), 30, true, emptySet(),
        )
        assertTrue(events.isEmpty())
    }

    @Test
    fun weekStatsCountKnownDaysOnly() {
        val stats = OutageStats.period(
            listOf(day(today, 600 to 720, 1200 to 1260), day(today.minusDays(1), 0 to 240)),
            group = "1.1",
            lastDay = today,
        )
        assertEquals(7, stats.days.size)
        assertEquals(180, stats.days.last().minutesOff)
        assertEquals(2, stats.knownDays)
        assertEquals(420, stats.totalMinutesOff)
        assertEquals(210, stats.averageMinutesOff)
    }
}
