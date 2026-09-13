package cn.qztc.timetable.core.domain.imports

import cn.qztc.timetable.core.domain.model.Course
import cn.qztc.timetable.core.domain.model.CourseMeeting
import cn.qztc.timetable.core.domain.schedule.TimetableState

/**
 * Merges a personal timetable with a class timetable.
 * Matching slots keep the personal row; class-only rows and extra teacher names
 * are returned for the user to accept or edit.
 */
object PersonalClassMerger {

    data class ExtraSlot(
        val course: Course,
        val meeting: CourseMeeting,
    )

    data class TeacherConflict(
        val courseName: String,
        val weekday: Int,
        val periodStart: Int,
        val periodEnd: Int,
        val personalTeacher: String?,
        val extraTeachers: List<String>,
    )

    data class Result(
        val preferred: TimetableState,
        val extras: List<ExtraSlot>,
        val teacherConflicts: List<TeacherConflict>,
    ) {
        val needsReview: Boolean get() = extras.isNotEmpty() || teacherConflicts.isNotEmpty()
    }

    fun merge(personal: TimetableState, classTable: TimetableState): Result {
        val personalByKey = personal.meetings.associateBy { key(personal, it) }
        val extras = mutableListOf<ExtraSlot>()
        val teacherConflicts = mutableListOf<TeacherConflict>()

        classTable.meetings.forEach { classMeeting ->
            val classCourse = classTable.courses.firstOrNull { it.id == classMeeting.courseId } ?: return@forEach
            val match = personalByKey[key(classTable, classMeeting)]
            if (match == null) {
                extras += ExtraSlot(classCourse, classMeeting)
                return@forEach
            }
            val extraTeachers = extraTeacherNames(match.teacher, classMeeting.teacher)
            if (extraTeachers.isNotEmpty()) {
                teacherConflicts += TeacherConflict(
                    courseName = classCourse.name,
                    weekday = classMeeting.weekday,
                    periodStart = classMeeting.periodStart,
                    periodEnd = classMeeting.periodEnd,
                    personalTeacher = match.teacher,
                    extraTeachers = extraTeachers,
                )
            }
        }

        return Result(preferred = personal, extras = extras, teacherConflicts = teacherConflicts)
    }

    fun apply(
        personal: TimetableState,
        selectedExtras: List<ExtraSlot>,
        teacherChoices: Map<String, String>,
    ): TimetableState {
        val courses = personal.courses.toMutableList()
        val meetings = personal.meetings.map { meeting ->
            val chosen = teacherChoices[meeting.id]
            if (chosen.isNullOrBlank()) meeting else meeting.copy(teacher = chosen)
        }.toMutableList()
        selectedExtras.forEach { extra ->
            val existing = courses.firstOrNull { it.name == extra.course.name }
            val course = existing ?: extra.course.also(courses::add)
            val meeting = extra.meeting.copy(
                id = CourseMeeting.stableId(course.id, extra.meeting.weekday, extra.meeting.periodStart, extra.meeting.periodEnd),
                courseId = course.id,
                teacher = teacherChoices[extra.meeting.id] ?: extra.meeting.teacher,
            )
            if (meetings.none { it.id == meeting.id }) meetings += meeting
        }
        return TimetableState(
            courses = courses,
            meetings = meetings,
            exceptions = personal.exceptions,
        )
    }

    fun teacherChoiceKey(courseName: String, weekday: Int, periodStart: Int, periodEnd: Int): String =
        "$courseName|$weekday|$periodStart-$periodEnd"

    internal fun key(state: TimetableState, meeting: CourseMeeting): String {
        val name = state.courses.firstOrNull { it.id == meeting.courseId }?.name.orEmpty().trim()
        return "$name|${meeting.weekday}|${meeting.periodStart}-${meeting.periodEnd}"
    }

    internal fun extraTeacherNames(personal: String?, classTeacher: String?): List<String> {
        val personalNames = splitTeachers(personal)
        return splitTeachers(classTeacher).filter { name -> name !in personalNames }
    }

    internal fun splitTeachers(raw: String?): List<String> =
        raw.orEmpty()
            .split(',', '，', '、', '/', ';', '；')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
}
