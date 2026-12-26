package io.github.huanmen.timetable.core.domain.study

data class CreditCourse(val code: String?, val name: String, val credits: Double?, val status: String?)

/** 一个课组的学分要求。学校没给的数字留空，页面显示“—”。 */
data class CreditGroup(val name: String, val required: Double?, val earned: Double?,
    val requiredCount: Int?, val passedCount: Int?, val qualified: Boolean?,
    val courses: List<CreditCourse> = emptyList(),
    val plan: String = "",
    val id: String = "") {
    val progressRatio: Float? get() = when {
        required != null && required > 0 && earned != null -> (earned / required).toFloat().coerceIn(0f, 1f)
        requiredCount != null && requiredCount > 0 && passedCount != null -> (passedCount.toFloat() / requiredCount).coerceIn(0f, 1f)
        qualified == true -> 1f
        else -> null
    }
}

data class StudyProgress(val groups: List<CreditGroup>, val total: CreditGroup?)
