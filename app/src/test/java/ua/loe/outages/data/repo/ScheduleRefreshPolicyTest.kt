package ua.loe.outages.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.loe.outages.data.model.CachedSchedule
import ua.loe.outages.data.parse.DaySchedule
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.parse.Interval
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ScheduleRefreshPolicyTest {

    private val day = LocalDate.of(2026, 12, 15)

    private fun daySchedule(
        updatedAt: LocalDateTime?,
        powerOn: Boolean = true,
    ): DaySchedule {
        val groups = if (powerOn) {
            mapOf("5.1" to GroupStatus.PowerOn)
        } else {
            mapOf(
                "5.1" to GroupStatus.Outages(
                    listOf(Interval(LocalTime.of(14, 0), 17 * 60 + 30)),
                ),
            )
        }
        return DaySchedule(date = day, updatedAt = updatedAt, groups = groups)
    }

    @Test
    fun newerUpdatedAt_shouldReplace() {
        val previous = daySchedule(LocalDateTime.of(2026, 12, 15, 11, 0))
        val incoming = daySchedule(LocalDateTime.of(2026, 12, 15, 14, 30))
        assertTrue(ScheduleRefreshPolicy.shouldReplaceToday(previous, incoming))
    }

    @Test
    fun olderUpdatedAt_shouldNotReplace() {
        val previous = daySchedule(LocalDateTime.of(2026, 12, 15, 14, 30))
        val incoming = daySchedule(LocalDateTime.of(2026, 12, 15, 11, 0))
        assertFalse(ScheduleRefreshPolicy.shouldReplaceToday(previous, incoming))
    }

    @Test
    fun equalFingerprint_shouldNotReplace() {
        val previous = daySchedule(LocalDateTime.of(2026, 12, 15, 11, 0))
        val incoming = daySchedule(LocalDateTime.of(2026, 12, 15, 11, 0))
        assertFalse(ScheduleRefreshPolicy.shouldReplaceToday(previous, incoming))
        assertFalse(ScheduleRefreshPolicy.didTodayChange(previous, incoming))
    }

    @Test
    fun firstLoad_shouldReplace() {
        val incoming = daySchedule(LocalDateTime.of(2026, 12, 15, 11, 0))
        assertTrue(ScheduleRefreshPolicy.shouldReplaceToday(null, incoming))
        assertFalse(ScheduleRefreshPolicy.didTodayChange(null, incoming))
    }

    @Test
    fun resolveSchedules_keepsPreviousToday_whenIncomingOlder() {
        val prevHtml = "prev"
        val incHtml = "inc"
        val previous = listOf(
            CachedSchedule(
                dateIso = day.toString(),
                updatedAtIso = "2026-12-15T14:30",
                rawHtml = prevHtml,
                fetchedAtEpochMs = 1,
                menuItemId = 1,
            ),
        )
        val incoming = listOf(
            CachedSchedule(
                dateIso = day.toString(),
                updatedAtIso = "2026-12-15T11:00",
                rawHtml = incHtml,
                fetchedAtEpochMs = 2,
                menuItemId = 1,
            ),
        )
        val prevDay = daySchedule(LocalDateTime.of(2026, 12, 15, 14, 30))
        val incDay = daySchedule(LocalDateTime.of(2026, 12, 15, 11, 0))
        val resolved = ScheduleRefreshPolicy.resolveSchedules(
            previous = previous,
            incoming = incoming,
            today = day,
            previousToday = prevDay,
            incomingToday = incDay,
        )
        assertEquals(1, resolved.size)
        assertEquals(prevHtml, resolved[0].rawHtml)
    }

    @Test
    fun resolveSchedules_usesIncoming_whenNewer() {
        val previous = listOf(
            CachedSchedule(
                dateIso = day.toString(),
                rawHtml = "prev",
                fetchedAtEpochMs = 1,
                menuItemId = 1,
            ),
        )
        val incoming = listOf(
            CachedSchedule(
                dateIso = day.toString(),
                rawHtml = "inc",
                fetchedAtEpochMs = 2,
                menuItemId = 1,
            ),
        )
        val prevDay = daySchedule(LocalDateTime.of(2026, 12, 15, 11, 0))
        val incDay = daySchedule(LocalDateTime.of(2026, 12, 15, 14, 30))
        val resolved = ScheduleRefreshPolicy.resolveSchedules(
            previous = previous,
            incoming = incoming,
            today = day,
            previousToday = prevDay,
            incomingToday = incDay,
        )
        assertEquals("inc", resolved.single().rawHtml)
    }
}
