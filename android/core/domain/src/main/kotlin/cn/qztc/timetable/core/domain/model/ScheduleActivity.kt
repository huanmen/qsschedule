package cn.qztc.timetable.core.domain.model

import cn.qztc.timetable.core.domain.serialization.LocalDateSerializer
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** 活动占据课表格子的方式：按上课节次，或按自然日（可跨天）。 */
enum class ActivityKind { PERIOD, DAY }

/**
 * 用户在学期课表上自行安排的活动。不参与教务同步，导入不会覆盖或删除。
 */
@Serializable
data class ScheduleActivity(
    val id: String,
    val semesterId: String,
    val name: String,
    val note: String = "",
    val timeText: String = "",
    val kind: ActivityKind,
    val color: Int? = null,
    val weekday: Int? = null,
    val periodStart: Int? = null,
    val periodEnd: Int? = null,
    val weeks: List<Int> = emptyList(),
    @Serializable(LocalDateSerializer::class) val startDate: LocalDate? = null,
    @Serializable(LocalDateSerializer::class) val endDate: LocalDate? = null,
) {
    fun appliesOn(week: Int, weekday: Int, date: LocalDate): Boolean = when (kind) {
        ActivityKind.PERIOD ->
            this.weekday == weekday && week in weeks
        ActivityKind.DAY -> {
            val start = startDate ?: return false
            val end = endDate ?: return false
            !date.isBefore(start) && !date.isAfter(end)
        }
    }
}
