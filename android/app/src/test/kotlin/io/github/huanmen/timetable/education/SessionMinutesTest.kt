package io.github.huanmen.timetable.education

import io.github.huanmen.timetable.core.domain.samplePeriods
import io.github.huanmen.timetable.core.domain.model.ActivityKind
import io.github.huanmen.timetable.core.domain.model.ActivitySession
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionMinutesTest {
    private val periods = samplePeriods

    @Test fun periodSessionUsesItsPeriodTimes() =
        assertEquals(19 * 60 to 20 * 60 + 40, sessionMinutes(ActivitySession("a", ActivityKind.PERIOD, 5, 11, 12, listOf(3)), periods))

    @Test fun timedDaySessionKeepsItsMinutes() =
        assertEquals(540 to 690, sessionMinutes(ActivitySession("b", ActivityKind.DAY, date = LocalDate.of(2026, 11, 14), startMinute = 540, endMinute = 690), periods))

    @Test fun untimedDayIsAllDay() =
        assertNull(sessionMinutes(ActivitySession("c", ActivityKind.DAY, date = LocalDate.of(2026, 11, 14)), periods))
}
