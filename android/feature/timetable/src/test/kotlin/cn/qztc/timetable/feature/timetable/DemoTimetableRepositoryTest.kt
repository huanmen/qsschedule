package cn.qztc.timetable.feature.timetable

import cn.qztc.timetable.core.domain.model.Course
import cn.qztc.timetable.core.domain.model.CourseMeeting
import cn.qztc.timetable.core.domain.model.QnuPeriodDefaults
import cn.qztc.timetable.core.domain.model.Semester
import cn.qztc.timetable.core.domain.model.SourceType
import cn.qztc.timetable.core.domain.model.Term
import cn.qztc.timetable.core.domain.model.WeekRule
import cn.qztc.timetable.core.domain.schedule.TimetableState
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoTimetableRepositoryTest {
    @Test
    fun `week two friday has four course blocks before applying changes`() {
        assertEquals(4, DemoTimetableRepository.occurrences(2).count { it.weekday == 5 })
    }

    @Test
    fun `week three includes a weekend sample to validate full seven column layout`() {
        val weekend = DemoTimetableRepository.occurrences(3).filter { it.weekday >= 6 }
        assertEquals(1, weekend.size)
        assertEquals("weekend-demo", weekend.single().course.id)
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

    @Test
    fun `imported qnu periods keep real times while mapping afternoon to prototype slots`() {
        val course = Course(
            id = "real-course",
            semesterId = "real-semester",
            sourceType = SourceType.QNU_EDU,
            sourceKey = "real-course",
            name = "真实课程",
        )
        val meeting = CourseMeeting(
            id = "real-meeting",
            courseId = course.id,
            weekday = 1,
            periodStart = 7,
            periodEnd = 8,
            weekRule = WeekRule.of(listOf(1)),
            teacher = "老师",
            room = "教室",
            sourceType = SourceType.QNU_EDU,
        )
        val state = DemoScheduleState()
        state.loadImported(
            ImportedSchedule(
                semester = Semester("real-semester", "真实学期", 2026, Term.AUTUMN, LocalDate.of(2026, 8, 17)),
                periods = QnuPeriodDefaults.periods(),
                state = TimetableState(listOf(course), listOf(meeting)),
            ),
        )

        assertEquals(state.todayWeekday, state.selectedDay)
        val occurrence = state.occurrences(1).single()
        assertEquals(7, occurrence.periodStart)
        assertEquals(8, occurrence.periodEnd)
        assertEquals(5, occurrence.layoutPeriodStart)
        assertEquals(6, occurrence.layoutPeriodEnd)
        assertEquals(WeekGridSegment.AFTERNOON, occurrence.weekGridSegment())
        assertEquals(7, state.periodFor(5).no)
        assertEquals("12:20", state.actualPeriodFor(5).startTime.toString())
        assertEquals("18:10", state.periodFor(7).endTime.toString())
        assertEquals("19:00", state.periodFor(8).startTime.toString())
        assertEquals("第8节", state.displayPeriodLabel(11))
        assertEquals("第7节", displayPeriodRangeLabel(9, 10))
        assertEquals("午间第1-2节", displayPeriodRangeLabel(5, 6))
    }

    @Test
    fun `automatic imported colors remain distinct beyond built in palette`() {
        val tokens = (0 until 32).map(::automaticCourseColorToken)
        assertEquals(tokens.size, tokens.toSet().size)
    }
}
