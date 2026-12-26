package io.github.huanmen.timetable.core.domain.imports

import io.github.huanmen.timetable.core.domain.model.Term
import io.github.huanmen.timetable.core.domain.schedule.TimetableState
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImportedSemestersTest {
    private val semesters = ImportedSemesters("demo")

    @Test
    fun `school labels produce stable semester id`() {
        assertEquals("demo-2025-autumn", semesters.id("2025", "秋"))
        assertEquals("demo-2025-spring", semesters.id("2025", "春"))
        assertNull(semesters.id("not-a-year", "秋"))
    }

    @Test
    fun `candidate becomes independently persisted semester`() {
        val candidate = ImportedTimetable(
            semesterHint = SemesterHint(2024, Term.AUTUMN, "秋", "2024 秋"),
            periods = emptyList(),
            state = TimetableState(),
            diagnostics = emptyList(),
        )

        val semester = semesters.from(candidate)

        assertEquals("demo-2024-autumn", semester.id)
        assertEquals("2024 秋", semester.name)
        assertEquals(LocalDate.of(2024, 9, 2), semester.startDate)
    }
}
