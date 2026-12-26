package io.github.huanmen.timetable.core.domain

import io.github.huanmen.timetable.core.domain.model.DaySegment
import io.github.huanmen.timetable.core.domain.model.Period
import java.time.LocalTime

/** 测试用的一天：上午 4 节、午间 2 节、下午 4 节、晚上 3 节。 */
val samplePeriods: List<Period> = listOf(
    Triple("第1节", "08:20", DaySegment.MORNING),
    Triple("第2节", "09:15", DaySegment.MORNING),
    Triple("第3节", "10:20", DaySegment.MORNING),
    Triple("第4节", "11:15", DaySegment.MORNING),
    Triple("午间1节", "12:20", DaySegment.NOON),
    Triple("午间2节", "13:15", DaySegment.NOON),
    Triple("第5节", "14:30", DaySegment.AFTERNOON),
    Triple("第6节", "15:25", DaySegment.AFTERNOON),
    Triple("第7节", "16:30", DaySegment.AFTERNOON),
    Triple("第8节", "17:25", DaySegment.AFTERNOON),
    Triple("第9节", "19:00", DaySegment.EVENING),
    Triple("第10节", "19:55", DaySegment.EVENING),
    Triple("第11节", "20:50", DaySegment.EVENING),
).mapIndexed { index, (label, start, segment) ->
    val from = LocalTime.parse(start)
    Period(index + 1, label, from, from.plusMinutes(45), segment)
}
