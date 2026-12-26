package io.github.huanmen.timetable.core.domain.study

import java.time.LocalDate

/** 一条成绩。数字按学校原文保存；学校独有的列放进 [officialFields]，详情页按列名显示。 */
data class GradeRecord(
    val courseCode: String?,
    val courseName: String,
    val score: String?,
    val gpa: String?,
    val credits: String?,
    val assessment: String?,
    val selection: String?,
    val status: String?,
    val year: String? = null,
    val term: String? = null,
    val examType: String? = null,
    val courseSequence: String? = null,
    val officialFields: Map<String, String> = emptyMap(),
)

data class GradeSemester(val year: String, val term: String, val records: List<GradeRecord>) {
    val id: String get() = "$year/$term"
    val label: String get() = "$year 年 · ${term.removeSuffix("学期").removeSuffix("季")}季学期"
    val shortLabel: String get() = "${year.takeLast(2)}.${term.removeSuffix("学期").removeSuffix("季")}"
    val order: Int? get() = GradeSemesters.order(year, term)
}

/** 按实际返回的成绩分学期，不依赖学校的学年下拉框。 */
object GradeSemesters {
    fun group(records: List<GradeRecord>): List<GradeSemester> = records
        .groupBy { it.year.orEmpty() to it.term.orEmpty() }
        .map { (key, rows) -> GradeSemester(key.first, key.second, rows) }
        .sortedByDescending { it.order ?: Int.MIN_VALUE }

    fun order(year: String, term: String): Int? {
        val y = year.trim().toIntOrNull()?.takeIf { it in 1900..2200 } ?: return null
        val t = when (term.trim().removeSuffix("学期").removeSuffix("季")) {
            "春" -> 0; "夏" -> 1; "秋" -> 2; else -> return null
        }
        return y * 3 + t
    }

    fun defaultExpanded(groups: List<GradeSemester>, today: LocalDate = LocalDate.now()): String? {
        val currentYear = if (today.monthValue == 1) today.year - 1 else today.year
        val currentTerm = when (today.monthValue) { in 2..5 -> 0; in 6..7 -> 1; else -> 2 }
        val current = currentYear * 3 + currentTerm
        return groups.filter { (it.order ?: Int.MAX_VALUE) < current }.maxByOrNull { it.order!! }?.id
            ?: groups.maxByOrNull { it.order ?: Int.MIN_VALUE }?.id
    }
}
