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

    @Test
    fun `schedule state supports apply ignore and restore`() {
        val state = DemoScheduleState()
        state.apply(listOf("ch1"))
        assertEquals(listOf("ch2"), state.pending)
        assertEquals(listOf("ch1"), state.applied)

        state.ignore(listOf("ch2"))
        assertTrue(state.pending.isEmpty())
        assertEquals(listOf("ch2"), state.ignored)

        state.restorePending(listOf("ch1", "ch2"))
        assertEquals(listOf("ch1", "ch2"), state.pending)
        assertTrue(state.applied.isEmpty())
        assertTrue(state.ignored.isEmpty())
    }

    @Test
    fun `sync completion keeps pending changes and reports result`() {
        val state = DemoScheduleState()
        state.syncPhase = "对比本地快照…"
        state.finishSync(foundChanges = true)
        assertEquals("刚刚 · 发现 2 项待处理变化", state.syncResult)
        assertEquals(null, state.syncPhase)
        assertEquals(2, state.pending.size)
    }
}
