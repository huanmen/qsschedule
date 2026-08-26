package cn.qztc.timetable.core.domain.model

import cn.qztc.timetable.core.domain.serialization.LocalDateSerializer
import java.time.LocalDate
import kotlinx.serialization.Serializable

enum class Term { SPRING, SUMMER, AUTUMN }

/**
 * 一个独立保存的学期。[startDate] 是第 1 周内的任意一天，周次计算时会归一到该周周一。
 */
@Serializable
data class Semester(
    val id: String,
    val name: String,
    val schoolYear: Int,
    val term: Term,
    @Serializable(LocalDateSerializer::class) val startDate: LocalDate,
    val totalWeeks: Int = DEFAULT_TOTAL_WEEKS,
    val archived: Boolean = false,
) {
    companion object {
        const val DEFAULT_TOTAL_WEEKS = 20
    }
}
