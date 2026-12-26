package io.github.huanmen.timetable.core.domain.model

/** 一天里连在一起的一段节次，例如上午第 1 到 4 节。 */
data class PeriodBand(val segment: DaySegment, val periods: IntRange)

fun List<Period>.bands(): List<PeriodBand> = fold(emptyList()) { bands, period ->
    val last = bands.lastOrNull()
    if (last?.segment == period.segment) bands.dropLast(1) + last.copy(periods = last.periods.first..period.no)
    else bands + PeriodBand(period.segment, period.no..period.no)
}

/** 作息表里的叫法：同一种节次合并成“第9-10节”，跨午间写成“第4节-午间1节”。 */
fun List<Period>.rangeLabel(start: Int, end: Int = start): String {
    fun label(no: Int) = firstOrNull { it.no == no }?.label ?: "第${no}节"
    val first = label(start)
    val last = label(end)
    if (start == end) return first
    val prefix = first.takeWhile { !it.isDigit() }
    return if (prefix == last.takeWhile { !it.isDigit() } && first.endsWith("节") && last.endsWith("节"))
        first.removeSuffix("节") + "-" + last.removePrefix(prefix)
    else "$first-$last"
}
