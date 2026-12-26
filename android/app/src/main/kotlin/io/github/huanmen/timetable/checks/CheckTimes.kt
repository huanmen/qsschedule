package io.github.huanmen.timetable.checks

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** [after] 之后（不含）最近的一次检查时间；日期区间已过完则为 null。不看 enabled。 */
internal fun SchoolCheckSettings.next(after: LocalDateTime): LocalDateTime? {
    val today = after.toLocalDate()
    val earliest = if (!daily && until <= from) today.minusDays(1) else today
    var day = maxOf(earliest, firstDay ?: earliest)
    while (lastDay == null || day <= lastDay) {
        if (daily) {
            val point = day.atTime(at)
            if (point > after) return point
        } else {
            val end = endOfWindow(day)
            var point = day.atTime(from)
            while (point <= end) {
                if (point > after) return point
                point = point.plusHours(intervalHours.toLong())
            }
        }
        day = day.plusDays(1)
    }
    return null
}

private fun SchoolCheckSettings.endOfWindow(day: LocalDate) =
    (if (until <= from) day.plusDays(1) else day).atTime(until)

internal fun SchoolCheckSettings.inWindow(planned: LocalDateTime, now: LocalDateTime): Boolean {
    if (now < planned) return false
    val day = planned.toLocalDate()
    if (daily) return now.toLocalDate() == day
    // 全天的首尾可能是同一个点。除最后一天的尾点外，按新一天的起点算。
    val startDay = if (planned.toLocalTime() < from || (lastDay != null && day > lastDay)) day.minusDays(1) else day
    // 界面精确到分钟，不能因为系统晚几秒唤醒而丢掉结束时刻本身。
    return now.truncatedTo(ChronoUnit.MINUTES) <= endOfWindow(startDay)
}
