package io.github.huanmen.timetable

import io.github.huanmen.timetable.core.domain.imports.ImportedSemesters
import io.github.huanmen.timetable.core.domain.model.ExceptionType
import io.github.huanmen.timetable.core.domain.schedule.OccurrenceExpander
import io.github.huanmen.timetable.core.domain.schedule.TimetableState
import io.github.huanmen.timetable.plugin.weekLoad
import io.github.huanmen.timetable.school.DemoData
import io.github.huanmen.timetable.school.DemoSchool
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoSchoolTest {
    @Test fun timetableBelongsToTheSemesterTheAppWillCreateForIt() {
        listOf("2026-03-10", "2026-09-20", "2026-12-26", "2027-01-08").map(LocalDate::parse).forEach { today ->
            val imported = DemoData.timetable(withChanges = true, today = today)
            val semester = ImportedSemesters(DemoSchool.id).from(imported)
            assertEquals(today.toString(), semester.id, imported.state.courses.map { it.semesterId }.distinct().single())
            assertTrue(today.toString(), semester.containsDate(today))
        }
    }

    @Test fun changesHitLessonsThatExist() {
        val imported = DemoData.timetable(withChanges = true, today = LocalDate.of(2026, 10, 14))
        val semester = ImportedSemesters(DemoSchool.id).from(imported)
        assertEquals(setOf(ExceptionType.CANCEL, ExceptionType.MOVE), imported.state.exceptions.map { it.type }.toSet())
        fun lessons(state: TimetableState) = OccurrenceExpander.effective(semester, state).count { it.isActive }
        assertEquals(lessons(imported.state.copy(exceptions = emptyList())) - 1, lessons(imported.state))
    }

    /** 学期末几周也要能演示停调课，过期的变化不会提醒。 */
    @Test fun changesAreStillAheadLateInTheTerm() {
        val today = LocalDate.of(2026, 12, 28)
        val imported = DemoData.timetable(withChanges = true, today = today)
        val semester = ImportedSemesters(DemoSchool.id).from(imported)
        imported.state.exceptions.forEach { change ->
            assertTrue(semester.startDate.plusWeeks(change.original!!.week - 1L).isAfter(today))
        }
    }

    @Test fun weekLoadCountsPeriodsPerWeekday() {
        assertEquals(listOf(4, 4, 4, 4, 2, 0, 0), weekLoad(DemoData.timetable(withChanges = false).state.meetings))
    }
}
