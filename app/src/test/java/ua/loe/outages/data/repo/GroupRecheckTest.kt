package ua.loe.outages.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GroupRecheckTest {
    private val groups = listOf(GroupCount("2.1", 10), GroupCount("1.2", 3))

    @Test
    fun keepsCurrentGroupWhileBuildingStillHasIt() {
        assertEquals("1.2", resolveGroup("1.2", groups))
    }

    @Test
    fun switchesToMostCommonGroupWhenCurrentDisappears() {
        assertEquals("2.1", resolveGroup("3.3", groups))
        assertEquals("2.1", resolveGroup(null, groups))
    }

    @Test
    fun noGroupWhenBuildingLeftTheSchedule() {
        assertNull(resolveGroup("1.2", emptyList()))
    }

    @Test
    fun realGroupsDropNotInScheduleMarker() {
        val b = BuildingOption("5", listOf(GroupCount("Не входить", 7), GroupCount("1.1", 2)))
        assertEquals(listOf(GroupCount("1.1", 2)), b.realGroups)
    }
}
