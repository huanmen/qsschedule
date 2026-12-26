package io.github.huanmen.timetable.core.domain.calendar

import io.github.huanmen.timetable.core.domain.model.Term
import java.time.LocalDate

/** 学校公布的一学年校历。 */
data class SchoolCalendarResult(
    val days: List<AcademicDay>,
    val firstSemesterStart: LocalDate?,
    val secondSemesterStart: LocalDate?,
    val firstSemesterEnd: LocalDate? = null,
    val secondSemesterEnd: LocalDate? = null,
    val sourceUrl: String? = null,
    val pdfUrl: String? = null,
    val schoolYear: String? = null,
    val events: List<SchoolCalendarEvent> = emptyList(),
) {
    fun detectedSemesters(): List<DetectedSchoolSemester> {
        val year = schoolYear ?: return emptyList()
        return listOfNotNull(
            firstSemesterStart?.let { start ->
                DetectedSchoolSemester(
                    schoolYear = year,
                    term = Term.AUTUMN,
                    label = "第一学期",
                    startDate = start,
                    endDate = firstSemesterEnd,
                )
            },
            secondSemesterStart?.let { start ->
                DetectedSchoolSemester(
                    schoolYear = year,
                    term = Term.SPRING,
                    label = "第二学期",
                    startDate = start,
                    endDate = secondSemesterEnd,
                )
            },
        )
    }

    /** [date] 所在的学期。寒暑假算作刚结束的那个学期。 */
    fun semesterFor(date: LocalDate): DetectedSchoolSemester? {
        val semesters = detectedSemesters()
        return semesters.firstOrNull { it.contains(date) }
            ?: semesters.filter { !it.startDate.isAfter(date) }.maxByOrNull { it.startDate }
            ?: semesters.minByOrNull { kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(date, it.startDate)) }
    }
}

enum class SchoolCalendarEventType {
    REPORTING,
    TEACHING_START,
    BREAK,
    SPORTS_MEETING,
    EXAM,
    OTHER,
}

data class SchoolCalendarEvent(
    val id: String,
    val schoolYear: String,
    val semesterLabel: String,
    val type: SchoolCalendarEventType,
    val name: String,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val detail: String = "",
) {
    fun displayLabel(): String {
        val dateText = if (endDate == null || endDate == startDate) {
            formatDate(startDate)
        } else {
            "${formatDate(startDate)} 至 ${formatDate(endDate)}"
        }
        return "$dateText · $name"
    }

    private fun formatDate(date: LocalDate): String =
        "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
}

data class DetectedSchoolSemester(
    val schoolYear: String,
    val term: Term,
    val label: String,
    val startDate: LocalDate,
    val endDate: LocalDate?,
) {
    fun contains(date: LocalDate): Boolean =
        !date.isBefore(startDate) && (endDate == null || !date.isAfter(endDate))

    fun displayLabel(): String = buildString {
        append(schoolYear).append(' ').append(label)
        append("（").append(formatDate(startDate))
        endDate?.let { append(" 至 ").append(formatDate(it)) }
        append('）')
    }

    private fun formatDate(date: LocalDate): String =
        "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
}
