package io.github.huanmen.timetable.feature.timetable

import io.github.huanmen.timetable.core.domain.model.DaySegment
import io.github.huanmen.timetable.core.domain.model.Period
import io.github.huanmen.timetable.core.domain.model.bands
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.max

internal const val weekMinPeriodHeightDp = 40f
internal const val weekHardMinPeriodHeightDp = 36f
internal const val weekBreakHeightDp = 20f
internal const val weekCompactLineHeightDp = 13f
internal const val weekCompactCharWidthDp = 10.5f
internal const val weekCourseHorizontalPaddingDp = 8f
internal const val weekCourseVerticalPaddingDp = 6f
internal const val weekCourseBlockGapDp = 4f
internal const val weekGridGapDp = 2f

internal fun compactYearMonth(date: LocalDate): String =
    "${(date.year % 100).toString().padStart(2, '0')}.${date.monthValue}"

internal fun weekMonthTitle(dates: List<LocalDate>): String {
    if (dates.isEmpty()) return ""
    return compactYearMonth(dates.min())
}

internal fun scheduleDayNumber(date: LocalDate): String = date.dayOfMonth.toString()

internal fun scheduleDayLabel(date: LocalDate, weekStartDate: LocalDate?): String =
    if (weekStartDate != null && (date.year != weekStartDate.year || date.month != weekStartDate.month)) {
        "${date.monthValue}.${date.dayOfMonth}"
    } else {
        scheduleDayNumber(date)
    }

internal fun weekPeriodHeightDp(
    occurrences: List<DemoOccurrence>,
    unitWidthDp: Float,
    visibleDays: List<Int>,
    compactWeekend: Boolean,
): Float {
    val fromText = occurrences
        .filter { !it.ghost && it.weekday in visibleDays }
        .maxOfOrNull { occurrence ->
            val cellWidth = unitWidthDp * dayColumnWeight(occurrence.weekday, compactWeekend)
            neededPeriodHeightDp(occurrence, cellWidth)
        }
        ?: weekMinPeriodHeightDp
    return max(weekMinPeriodHeightDp, fromText)
}

internal fun neededPeriodHeightDp(occurrence: DemoOccurrence, cellWidthDp: Float): Float {
    val periodCount = (occurrence.layoutPeriodEnd - occurrence.layoutPeriodStart + 1).coerceAtLeast(1)
    val textWidth = (cellWidthDp - weekCourseHorizontalPaddingDp).coerceAtLeast(weekCompactCharWidthDp)
    val titleMaxLines = if (periodCount == 1) 4 else 7
    val metaMaxLines = if (periodCount == 1) 3 else 5
    val titleLines = textLineCount(occurrence.course.name, textWidth, titleMaxLines)
    val teacherLines = textLineCount(occurrence.teacher, textWidth, metaMaxLines)
    val roomLines = textLineCount(occurrence.room, textWidth, metaMaxLines)
    val contentHeight = weekCourseVerticalPaddingDp +
        titleLines * weekCompactLineHeightDp +
        weekCourseBlockGapDp +
        (teacherLines + roomLines) * weekCompactLineHeightDp
    val gapsInsideBlock = weekGridGapDp * (periodCount - 1)
    return ((contentHeight - gapsInsideBlock) / periodCount).coerceAtLeast(weekMinPeriodHeightDp)
}

internal fun textLineCount(text: String, maxWidthDp: Float, maxLines: Int): Int {
    if (text.isBlank() || maxLines <= 0) return 0
    val units = text.sumOf { character -> if (character.code > 0x7F) 1.0 else 0.55 }
    val perLine = (maxWidthDp / weekCompactCharWidthDp).coerceAtLeast(1f)
    return ceil(units / perLine).toInt().coerceIn(1, maxLines)
}

internal fun dayColumnWeight(day: Int, compactWeekend: Boolean): Float =
    if (compactWeekend && day >= 6) .55f else 1f

/** 一周网格从上到下的行。 */
internal sealed interface WeekRow {
    data class Lesson(val period: Int) : WeekRow
    data class Break(val label: String) : WeekRow
}

/** 午间没课时整段收成一条休息带；晚上另起一段。 */
internal fun weekRows(periods: List<Period>, showNoon: Boolean): List<WeekRow> = buildList {
    var above: DaySegment? = null
    for (band in periods.bands().filter { showNoon || it.segment != DaySegment.NOON }) {
        when {
            above == null -> Unit
            band.segment == DaySegment.EVENING -> add(WeekRow.Break("晚间休息"))
            above == DaySegment.MORNING && band.segment == DaySegment.AFTERNOON -> add(WeekRow.Break("午间休息"))
        }
        band.periods.forEach { add(WeekRow.Lesson(it)) }
        above = band.segment
    }
}

/** 被休息带隔开的每一段节次。 */
internal fun List<WeekRow>.lessonRuns(): List<IntRange> = fold(listOf<IntRange?>(null)) { runs, row ->
    when (row) {
        is WeekRow.Break -> runs + null
        is WeekRow.Lesson -> runs.dropLast(1) + listOf((runs.last()?.first ?: row.period)..row.period)
    }
}.filterNotNull()

/** 每一行的像素位置，格子和跨行的课程块都从这里取。 */
internal class WeekRowPositions(private val rows: List<WeekRow>, private val periodHeight: Int, breakHeight: Int, gap: Int) {
    private val heights = rows.map { if (it is WeekRow.Lesson) periodHeight else breakHeight }
    private val tops = heights.runningFold(0) { top, height -> top + height + gap }

    val total: Int = tops.last() - gap

    /** 上沿和高度；这些节次在网格里一行都没有时为空。 */
    fun of(start: Int, end: Int): Pair<Int, Int>? {
        val covered = rows.indices.filter { index -> (rows[index] as? WeekRow.Lesson)?.period in start..end }
        if (covered.isEmpty()) return null
        val top = tops[covered.first()]
        return top to tops[covered.last()] + periodHeight - top
    }
}

internal fun weekFittedPeriodHeightDp(availableHeightDp: Float, rows: List<WeekRow>): Float {
    val lessons = rows.count { it is WeekRow.Lesson }
    val breaks = (rows.size - lessons) * weekBreakHeightDp
    return ((availableHeightDp - breaks - (rows.size - 1) * weekGridGapDp) / lessons).coerceAtLeast(weekHardMinPeriodHeightDp)
}
