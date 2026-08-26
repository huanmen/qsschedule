package cn.qztc.timetable.core.domain.schedule

import cn.qztc.timetable.core.domain.model.Course
import cn.qztc.timetable.core.domain.model.CourseMeeting
import cn.qztc.timetable.core.domain.model.ExceptionType
import cn.qztc.timetable.core.domain.model.OccurrenceState
import cn.qztc.timetable.core.domain.model.ScheduleException
import cn.qztc.timetable.core.domain.model.Semester
import cn.qztc.timetable.core.domain.model.SlotRef
import cn.qztc.timetable.core.domain.model.SourceType
import cn.qztc.timetable.core.domain.model.Term
import cn.qztc.timetable.core.domain.model.WeekRule
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OccurrenceExpanderTest {

    private val semester = Semester(
        id = "s1",
        name = "2024 秋",
        schoolYear = 2024,
        term = Term.AUTUMN,
        startDate = LocalDate.of(2024, 9, 2),
        totalWeeks = 20,
    )

    private fun course(id: String) = Course(
        id = id, semesterId = "s1", sourceType = SourceType.QNU_EDU, sourceKey = id, name = "课程$id",
    )

    private fun meeting(
        courseId: String,
        weekday: Int = 1,
        start: Int = 1,
        end: Int = 2,
        weeks: List<Int> = listOf(1, 2, 3),
        teacher: String? = "老师A",
        room: String? = "教室A",
    ) = CourseMeeting(
        id = CourseMeeting.stableId(courseId, weekday, start, end),
        courseId = courseId,
        weekday = weekday,
        periodStart = start,
        periodEnd = end,
        weekRule = WeekRule.of(weeks),
        teacher = teacher,
        room = room,
        sourceType = SourceType.QNU_EDU,
    )

    @Test
    fun `normal expansion produces one occurrence per week`() {
        val state = TimetableState(listOf(course("c1")), listOf(meeting("c1")), emptyList())
        val occurrences = OccurrenceExpander.expand(semester, state)
        assertEquals(3, occurrences.size)
        assertEquals(LocalDate.of(2024, 9, 2), occurrences[0].date)
        assertEquals(LocalDate.of(2024, 9, 16), occurrences[2].date)
        assertTrue(occurrences.all { it.state == OccurrenceState.NORMAL })
    }

    @Test
    fun `weeks beyond semester total are dropped`() {
        val state = TimetableState(
            listOf(course("c1")),
            listOf(meeting("c1", weeks = listOf(1, 25))),
            emptyList(),
        )
        assertEquals(1, OccurrenceExpander.expand(semester, state).size)
    }

    @Test
    fun `cancel marks matching occurrence cancelled`() {
        val cancel = ScheduleException(
            id = "e1", courseId = "c1", type = ExceptionType.CANCEL,
            original = SlotRef(week = 2, weekday = 1, periodStart = 1, periodEnd = 2),
            sourceType = SourceType.QNU_EDU,
        )
        val state = TimetableState(listOf(course("c1")), listOf(meeting("c1")), listOf(cancel))
        val occurrences = OccurrenceExpander.expand(semester, state)
        assertEquals(3, occurrences.size)
        val cancelled = occurrences.single { it.week == 2 }
        assertEquals(OccurrenceState.CANCELLED, cancelled.state)
        assertEquals("e1", cancelled.exceptionId)
    }

    @Test
    fun `move cancels original and adds moved-in occurrence`() {
        val move = ScheduleException(
            id = "e1", courseId = "c1", type = ExceptionType.MOVE,
            original = SlotRef(week = 2, weekday = 1, periodStart = 1, periodEnd = 2),
            replacement = SlotRef(week = 2, weekday = 4, periodStart = 7, periodEnd = 8, room = "教室B"),
            sourceType = SourceType.QNU_EDU,
        )
        val state = TimetableState(listOf(course("c1")), listOf(meeting("c1")), listOf(move))
        val occurrences = OccurrenceExpander.expand(semester, state)
        assertEquals(4, occurrences.size)
        assertEquals(
            OccurrenceState.CANCELLED,
            occurrences.single { it.week == 2 && it.weekday == 1 }.state,
        )
        val movedIn = occurrences.single { it.state == OccurrenceState.MOVED_IN }
        assertEquals(LocalDate.of(2024, 9, 12), movedIn.date)
        assertEquals("教室B", movedIn.room)
        assertEquals("老师A", movedIn.teacher)
    }

    @Test
    fun `makeup adds occurrence`() {
        val makeup = ScheduleException(
            id = "e1", courseId = "c1", type = ExceptionType.MAKEUP,
            replacement = SlotRef(week = 9, weekday = 5, periodStart = 11, periodEnd = 12, room = "教室C"),
            sourceType = SourceType.QNU_EDU,
        )
        val state = TimetableState(listOf(course("c1")), listOf(meeting("c1")), listOf(makeup))
        val occurrences = OccurrenceExpander.expand(semester, state)
        val added = occurrences.single { it.state == OccurrenceState.MAKEUP }
        assertEquals(9, added.week)
        assertEquals("教室C", added.room)
    }

    @Test
    fun `makeup then cancelled is marked cancelled`() {
        val slot = SlotRef(week = 15, weekday = 6, periodStart = 1, periodEnd = 1)
        val exceptions = listOf(
            ScheduleException(
                id = "e1", courseId = "c1", type = ExceptionType.MAKEUP,
                replacement = slot, sourceType = SourceType.QNU_EDU,
            ),
            ScheduleException(
                id = "e2", courseId = "c1", type = ExceptionType.CANCEL,
                original = slot, sourceType = SourceType.QNU_EDU,
            ),
        )
        val state = TimetableState(listOf(course("c1")), emptyList(), exceptions)
        val occurrences = OccurrenceExpander.expand(semester, state)
        assertEquals(1, occurrences.size)
        assertEquals(OccurrenceState.CANCELLED, occurrences.single().state)
    }

    @Test
    fun `substitute replaces teacher`() {
        val substitute = ScheduleException(
            id = "e1", courseId = "c1", type = ExceptionType.SUBSTITUTE,
            original = SlotRef(week = 1, weekday = 1, periodStart = 1, periodEnd = 2),
            substituteTeacher = "代课老师",
            sourceType = SourceType.QNU_EDU,
        )
        val state = TimetableState(listOf(course("c1")), listOf(meeting("c1")), listOf(substitute))
        val substituted = OccurrenceExpander.expand(semester, state)
            .single { it.state == OccurrenceState.SUBSTITUTED }
        assertEquals(1, substituted.week)
        assertEquals("代课老师", substituted.teacher)
    }

    @Test
    fun `overlapping active occurrences are conflicts`() {
        val state = TimetableState(
            listOf(course("c1"), course("c2")),
            listOf(
                meeting("c1", weekday = 1, start = 1, end = 2, weeks = listOf(1)),
                meeting("c2", weekday = 1, start = 2, end = 3, weeks = listOf(1)),
            ),
            emptyList(),
        )
        val occurrences = OccurrenceExpander.expand(semester, state)
        val conflicts = OccurrenceExpander.findConflicts(occurrences)
        assertEquals(1, conflicts.size)
        assertEquals(LocalDate.of(2024, 9, 2), conflicts.single().date)
    }

    @Test
    fun `cancelled occurrence does not conflict`() {
        val cancel = ScheduleException(
            id = "e1", courseId = "c1", type = ExceptionType.CANCEL,
            original = SlotRef(week = 1, weekday = 1, periodStart = 1, periodEnd = 2),
            sourceType = SourceType.QNU_EDU,
        )
        val state = TimetableState(
            listOf(course("c1"), course("c2")),
            listOf(
                meeting("c1", weekday = 1, start = 1, end = 2, weeks = listOf(1)),
                meeting("c2", weekday = 1, start = 2, end = 3, weeks = listOf(1)),
            ),
            listOf(cancel),
        )
        val occurrences = OccurrenceExpander.expand(semester, state)
        assertTrue(OccurrenceExpander.findConflicts(occurrences).isEmpty())
    }
}
