package io.github.huanmen.timetable.core.domain.model

import io.github.huanmen.timetable.core.domain.imports.ImportedPeriod
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class PeriodSchemeFactoryTest {
    private val defaults = listOf(
        Period(1, "第1节", LocalTime.of(8, 20), LocalTime.of(9, 5), DaySegment.MORNING),
        Period(2, "第2节", LocalTime.of(9, 15), LocalTime.of(10, 0), DaySegment.MORNING),
        Period(3, "午间1节", LocalTime.of(12, 20), LocalTime.of(13, 5), DaySegment.NOON),
    )

    @Test
    fun `defaults used when import has no periods`() {
        val scheme = PeriodSchemeFactory.forSemester("s1", defaults)
        assertEquals("s1:periods", scheme.id)
        assertEquals(defaults, scheme.periods)
    }

    @Test
    fun `imported labels and times override defaults`() {
        val scheme = PeriodSchemeFactory.forSemester(
            semesterId = "s1",
            defaults = defaults,
            imported = listOf(
                ImportedPeriod(1, "第一节", "08:30", "09:10"),
                ImportedPeriod(3, "午间课", "12:00", "12:45"),
            ),
        )
        assertEquals("第一节", scheme.periods[0].label)
        assertEquals(LocalTime.of(8, 30), scheme.periods[0].startTime)
        assertEquals(LocalTime.of(9, 10), scheme.periods[0].endTime)
        assertEquals("午间课", scheme.periods[2].label)
        assertEquals(LocalTime.of(12, 0), scheme.periods[2].startTime)
        assertEquals("第2节", scheme.periods[1].label)
    }
}
