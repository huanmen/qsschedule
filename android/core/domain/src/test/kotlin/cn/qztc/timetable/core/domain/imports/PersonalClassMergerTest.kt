package cn.qztc.timetable.core.domain.imports

import cn.qztc.timetable.core.domain.model.Course
import cn.qztc.timetable.core.domain.model.CourseMeeting
import cn.qztc.timetable.core.domain.model.SourceType
import cn.qztc.timetable.core.domain.model.WeekRule
import cn.qztc.timetable.core.domain.schedule.TimetableState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalClassMergerTest {

    @Test
    fun `keeps personal slot and reports class-only extras`() {
        val personal = state(
            course("p-ds", "数据结构"),
            meeting("p-ds", weekday = 1, start = 1, end = 2, teacher = "王老师", room = "A101"),
        )
        val classTable = state(
            course("c-ds", "数据结构"),
            meeting("c-ds", weekday = 1, start = 1, end = 2, teacher = "王老师,李老师", room = "A101"),
            course("c-lab", "实验课"),
            meeting("c-lab", weekday = 3, start = 3, end = 4, teacher = "周老师", room = "B201"),
        )

        val result = PersonalClassMerger.merge(personal, classTable)

        assertEquals(1, result.preferred.meetings.size)
        assertEquals("王老师", result.preferred.meetings.single().teacher)
        assertEquals(listOf("实验课"), result.extras.map { it.course.name })
        assertEquals(listOf("李老师"), result.teacherConflicts.single().extraTeachers)
        assertTrue(result.needsReview)
    }

    @Test
    fun `identical tables do not need review`() {
        val personal = state(
            course("p-ds", "数据结构"),
            meeting("p-ds", weekday = 1, start = 1, end = 2, teacher = "王老师", room = "A101"),
        )
        val result = PersonalClassMerger.merge(personal, personal)
        assertTrue(!result.needsReview)
    }

    @Test
    fun `applies selected extras onto the personal course when names match`() {
        val personal = state(
            course("p-ds", "数据结构"),
            meeting("p-ds", weekday = 1, start = 1, end = 2, teacher = "王老师", room = "A101"),
        )
        val extraCourse = course("c-lab", "实验课")
        val extraMeeting = meeting("c-lab", weekday = 3, start = 3, end = 4, teacher = "周老师", room = "B201")
        val merged = PersonalClassMerger.apply(
            personal,
            listOf(PersonalClassMerger.ExtraSlot(extraCourse, extraMeeting)),
            emptyMap(),
        )

        assertEquals(setOf("数据结构", "实验课"), merged.courses.map { it.name }.toSet())
        assertEquals(2, merged.meetings.size)
    }

    @Test
    fun `keeps the personal teacher unless the user chooses another name`() {
        val personal = state(
            course("p-ds", "数据结构"),
            meeting("p-ds", weekday = 1, start = 1, end = 2, teacher = "王老师", room = "A101"),
        )
        val meetingId = personal.meetings.single().id
        val merged = PersonalClassMerger.apply(
            personal,
            emptyList(),
            mapOf(meetingId to "王老师、李老师"),
        )

        assertEquals("王老师、李老师", merged.meetings.single().teacher)
    }

    private fun course(id: String, name: String) = Course(
        id = id,
        semesterId = "sem",
        sourceType = SourceType.QNU_EDU,
        sourceKey = name,
        name = name,
    )

    private fun meeting(courseId: String, weekday: Int, start: Int, end: Int, teacher: String, room: String) =
        CourseMeeting(
            id = CourseMeeting.stableId(courseId, weekday, start, end),
            courseId = courseId,
            weekday = weekday,
            periodStart = start,
            periodEnd = end,
            weekRule = WeekRule.of(listOf(1, 2, 3), "1-3周"),
            teacher = teacher,
            room = room,
            sourceType = SourceType.QNU_EDU,
        )

    private fun state(vararg items: Any) = TimetableState(
        courses = items.filterIsInstance<Course>(),
        meetings = items.filterIsInstance<CourseMeeting>(),
    )
}
