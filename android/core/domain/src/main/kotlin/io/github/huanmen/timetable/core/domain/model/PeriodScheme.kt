package io.github.huanmen.timetable.core.domain.model

import io.github.huanmen.timetable.core.domain.imports.ImportedPeriod
import io.github.huanmen.timetable.core.domain.serialization.LocalTimeSerializer
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable

enum class DaySegment { MORNING, NOON, AFTERNOON, EVENING }

/**
 * 一个教学时段。[no] 与教务网格的行序一致，课程只引用节次编号，不复制时间。
 */
@Serializable
data class Period(
    val no: Int,
    val label: String,
    @Serializable(LocalTimeSerializer::class) val startTime: LocalTime,
    @Serializable(LocalTimeSerializer::class) val endTime: LocalTime,
    val segment: DaySegment,
)

@Serializable
data class PeriodScheme(
    val id: String,
    val semesterId: String,
    val name: String,
    val editable: Boolean = true,
    val periods: List<Period>,
)

/**
 * 为学期生成作息方案：优先采用页面解析出的标签与时间，缺项沿用学校提供的默认作息。
 * 导入不会覆盖用户已保存的方案，由仓库在方案缺失时才写入。
 */
object PeriodSchemeFactory {

    private val hourMinute = DateTimeFormatter.ofPattern("H:mm")

    fun forSemester(
        semesterId: String,
        defaults: List<Period>,
        imported: List<ImportedPeriod> = emptyList(),
        name: String = "默认作息",
    ): PeriodScheme {
        val byNo = imported.associateBy { it.no }
        val periods = defaults.map { def ->
            val raw = byNo[def.no]
            def.copy(
                label = raw?.label?.takeIf { it.isNotBlank() } ?: def.label,
                startTime = parseTime(raw?.startText) ?: def.startTime,
                endTime = parseTime(raw?.endText) ?: def.endTime,
            )
        }
        return PeriodScheme(
            id = "$semesterId:periods",
            semesterId = semesterId,
            name = name,
            editable = true,
            periods = periods,
        )
    }

    private fun parseTime(text: String?): LocalTime? {
        val value = text?.trim().orEmpty()
        if (value.isEmpty()) return null
        return runCatching { LocalTime.parse(value) }.getOrNull()
            ?: runCatching { LocalTime.parse(value, hourMinute) }.getOrNull()
    }
}
