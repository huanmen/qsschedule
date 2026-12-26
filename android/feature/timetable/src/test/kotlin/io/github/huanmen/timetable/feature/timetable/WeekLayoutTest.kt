package io.github.huanmen.timetable.feature.timetable

import io.github.huanmen.timetable.core.domain.model.Course
import io.github.huanmen.timetable.core.domain.model.DaySegment
import io.github.huanmen.timetable.core.domain.model.SourceType
import java.time.LocalDate
import io.github.huanmen.timetable.core.domain.samplePeriods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekLayoutTest {
    @Test
    fun `month title uses compact year-month`() {
        val currentWeek = listOf(
            LocalDate.of(2026, 9, 7),
            LocalDate.of(2026, 9, 13),
        )
        val historicWeek = listOf(
            LocalDate.of(2025, 9, 1),
            LocalDate.of(2025, 9, 7),
        )
        val spanning = listOf(
            LocalDate.of(2025, 12, 29),
            LocalDate.of(2026, 1, 4),
        )

        assertEquals("26.9", weekMonthTitle(currentWeek))
        assertEquals("25.9", weekMonthTitle(historicWeek))
        assertEquals("25.12", weekMonthTitle(spanning))
        assertEquals("1", scheduleDayNumber(LocalDate.of(2025, 9, 1)))
    }

    @Test
    fun `week header marks the first date of a new month`() {
        val septemberWeekStart = LocalDate.of(2026, 9, 28)
        assertEquals("30", scheduleDayLabel(LocalDate.of(2026, 9, 30), septemberWeekStart))
        assertEquals("10.1", scheduleDayLabel(LocalDate.of(2026, 10, 1), septemberWeekStart))
        assertEquals("10.2", scheduleDayLabel(LocalDate.of(2026, 10, 2), septemberWeekStart))
        assertEquals("1.1", scheduleDayLabel(LocalDate.of(2027, 1, 1), LocalDate.of(2026, 12, 28)))
    }

    @Test
    fun `period height follows the densest course instead of a fixed stretched row`() {
        val short = course("短", "A", "一")
        val dense = course("信息安全技术与管理实践", "教一楼510室", "张老师")
        val shortOnly = weekPeriodHeightDp(listOf(short), unitWidthDp = 42f, visibleDays = (1..7).toList(), compactWeekend = false)
        val wide = weekPeriodHeightDp(listOf(dense), unitWidthDp = 88f, visibleDays = (1..5).toList(), compactWeekend = false)
        val narrow = weekPeriodHeightDp(listOf(dense), unitWidthDp = 42f, visibleDays = (1..7).toList(), compactWeekend = false)
        val mixed = weekPeriodHeightDp(listOf(short, dense), unitWidthDp = 42f, visibleDays = (1..7).toList(), compactWeekend = false)

        assertTrue("short courses should not inherit the old stretched weekend row", shortOnly < 64f)
        assertTrue(narrow > wide)
        assertEquals(narrow, mixed, 0.001f)
        assertTrue(wide >= weekMinPeriodHeightDp)
    }

    private val folded = weekRows(samplePeriods, showNoon = false)
    private val opened = weekRows(samplePeriods, showNoon = true)

    @Test
    fun `fitted period height fills the remaining space so eleven rows sit above the dock`() {
        fun available(period: Float) = 11 * period + 2 * weekBreakHeightDp + 12 * weekGridGapDp
        assertEquals(42f, weekFittedPeriodHeightDp(available(42f), folded), 0.01f)
        assertEquals(52f, weekFittedPeriodHeightDp(available(52f), folded), 0.01f)
    }

    @Test
    fun `noon folds into one break and evening always starts after one`() {
        assertEquals(listOf(1..4, 7..10, 11..13), folded.lessonRuns())
        assertEquals(listOf(1..10, 11..13), opened.lessonRuns())
        assertEquals(listOf("午间休息", "晚间休息"), folded.filterIsInstance<WeekRow.Break>().map { it.label })
        assertEquals(listOf("晚间休息"), opened.filterIsInstance<WeekRow.Break>().map { it.label })
    }

    @Test
    fun `courses line up with their rows whether noon is folded or not`() {
        val closed = WeekRowPositions(folded, periodHeight = 41, breakHeight = 20, gap = 2)
        assertEquals(0 to 84, closed.of(1, 2))
        assertEquals(4 * 43 + 22 to 41, closed.of(7, 7))
        assertEquals(8 * 43 + 2 * 22 to 3 * 43 - 2, closed.of(11, 13))
        assertEquals(11 * 41 + 2 * 20 + 12 * 2, closed.total)
        assertNull(closed.of(5, 6))
        val open = WeekRowPositions(opened, periodHeight = 41, breakHeight = 20, gap = 2)
        assertEquals(10 * 43 + 22, open.of(11, 11)!!.first)
        assertEquals(13 * 41 + 20 + 13 * 2, open.total)
    }

    @Test
    fun `another school with ten periods and no noon classes gets its own rows`() {
        val ten = samplePeriods.filter { it.segment != DaySegment.NOON }.take(10).mapIndexed { index, period -> period.copy(no = index + 1) }
        val rows = weekRows(ten, showNoon = false)
        assertEquals(listOf(1..4, 5..8, 9..10), rows.lessonRuns())
        assertEquals(listOf("午间休息", "晚间休息"), rows.filterIsInstance<WeekRow.Break>().map { it.label })
    }

    private fun course(name: String, room: String, teacher: String): DemoOccurrence = DemoOccurrence(
        course = Course(
            id = name,
            semesterId = "semester",
            sourceType = SourceType.SCHOOL,
            sourceKey = name,
            name = name,
        ),
        paletteIndex = 0,
        weekday = 1,
        periodStart = 1,
        periodEnd = 1,
        room = room,
        teacher = teacher,
    )
}
