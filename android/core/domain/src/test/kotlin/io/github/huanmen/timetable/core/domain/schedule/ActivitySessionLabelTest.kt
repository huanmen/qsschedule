package io.github.huanmen.timetable.core.domain.schedule

import io.github.huanmen.timetable.core.domain.model.ActivityKind
import io.github.huanmen.timetable.core.domain.model.ActivitySession
import io.github.huanmen.timetable.core.domain.model.rangeLabel
import io.github.huanmen.timetable.core.domain.samplePeriods
import org.junit.Assert.assertEquals
import org.junit.Test

class ActivitySessionLabelTest {
    private val periods = samplePeriods

    @Test fun eveningPeriodsUseTheirTimetableNames() =
        assertEquals("周五 第9-10节 · 2-16周", ActivityWeekLayout.sessionTime(ActivitySession("a", ActivityKind.PERIOD, 5, 11, 12, (2..16).toList()), periods))

    @Test fun noonAndMixedRanges() {
        assertEquals("午间1-2节", periods.rangeLabel(5, 6))
        assertEquals("第4节-午间1节", periods.rangeLabel(4, 5))
        assertEquals("第1节", periods.rangeLabel(1, 1))
    }

    @Test fun weeksAreCompacted() = assertEquals("1,3,5-8周", ActivityWeekLayout.compactWeeks(listOf(8, 1, 3, 5, 6, 7)))
}
