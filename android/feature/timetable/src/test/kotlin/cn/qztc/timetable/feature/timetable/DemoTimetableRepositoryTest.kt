package cn.qztc.timetable.feature.timetable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoTimetableRepositoryTest {
    @Test
    fun `week two friday has four course blocks before applying changes`() {
        assertEquals(4, DemoTimetableRepository.occurrences(2).count { it.weekday == 5 })
    }

    @Test
    fun `move change relocates project management to thursday`() {
        val course = DemoTimetableRepository.occurrences(2, setOf("ch1")).single { it.course.id == "pm" }
        assertEquals(4, course.weekday)
        assertEquals("朝阳305", course.room)
        assertTrue(course.moved)
    }

    @Test
    fun `cancel change only cancels current week occurrence`() {
        val current = DemoTimetableRepository.occurrences(2, setOf("ch2")).single { it.course.id == "career" }
        val later = DemoTimetableRepository.occurrences(3, setOf("ch2")).single { it.course.id == "career" }
        assertTrue(current.cancelled)
        assertTrue(!later.cancelled)
    }
}
