package cn.qztc.timetable.core.domain.schedule

import cn.qztc.timetable.core.domain.calendar.SemesterCalendar
import cn.qztc.timetable.core.domain.model.ClassOccurrence
import cn.qztc.timetable.core.domain.model.ExceptionType
import cn.qztc.timetable.core.domain.model.OccurrenceState
import cn.qztc.timetable.core.domain.model.ScheduleException
import cn.qztc.timetable.core.domain.model.Semester
import cn.qztc.timetable.core.domain.model.SlotRef
import java.time.LocalDate

data class OccurrenceConflict(
    val date: LocalDate,
    val first: ClassOccurrence,
    val second: ClassOccurrence,
)

/**
 * 把长期安排与调停补异常展开成具体日期的课次，并检测时间冲突。
 */
object OccurrenceExpander {

    fun expand(semester: Semester, state: TimetableState): List<ClassOccurrence> {
        val occurrences = mutableListOf<ClassOccurrence>()

        for (meeting in state.meetings) {
            for (week in meeting.weekRule.weeks) {
                if (week > semester.totalWeeks) continue
                occurrences += ClassOccurrence(
                    courseId = meeting.courseId,
                    meetingId = meeting.id,
                    date = SemesterCalendar.dateOf(semester, week, meeting.weekday),
                    week = week,
                    weekday = meeting.weekday,
                    periodStart = meeting.periodStart,
                    periodEnd = meeting.periodEnd,
                    teacher = meeting.teacher,
                    room = meeting.room,
                    state = OccurrenceState.NORMAL,
                )
            }
        }

        // 先加补课和调入课次，再处理取消与代课，保证“补课后又停课”也能标记。
        for (exception in state.exceptions) {
            when (exception.type) {
                ExceptionType.MAKEUP -> exception.replacement?.let { slot ->
                    occurrences += additionOccurrence(semester, exception, slot, OccurrenceState.MAKEUP, slot.teacher)
                }
                ExceptionType.MOVE -> exception.replacement?.let { slot ->
                    val originalTeacher = exception.original?.let { orig ->
                        occurrences.firstOrNull { matches(it, exception.courseId, orig) }?.teacher
                    }
                    occurrences += additionOccurrence(semester, exception, slot, OccurrenceState.MOVED_IN, slot.teacher ?: originalTeacher)
                }
                else -> Unit
            }
        }

        for (exception in state.exceptions) {
            when (exception.type) {
                ExceptionType.MOVE, ExceptionType.CANCEL -> exception.original?.let { slot ->
                    replaceMatching(occurrences, exception.courseId, slot) { occ ->
                        occ.copy(state = OccurrenceState.CANCELLED, exceptionId = exception.id)
                    }
                }
                ExceptionType.SUBSTITUTE -> exception.original?.let { slot ->
                    replaceMatching(occurrences, exception.courseId, slot) { occ ->
                        occ.copy(
                            state = OccurrenceState.SUBSTITUTED,
                            teacher = exception.substituteTeacher ?: occ.teacher,
                            exceptionId = exception.id,
                        )
                    }
                }
                else -> Unit
            }
        }

        return occurrences.sortedWith(compareBy({ it.date }, { it.periodStart }, { it.courseId }))
    }

    fun findConflicts(occurrences: List<ClassOccurrence>): List<OccurrenceConflict> {
        val conflicts = mutableListOf<OccurrenceConflict>()
        val byDate = occurrences.filter { it.isActive }.groupBy { it.date }
        for ((date, sameDay) in byDate) {
            for (i in sameDay.indices) {
                for (j in i + 1 until sameDay.size) {
                    val a = sameDay[i]
                    val b = sameDay[j]
                    if (a.overlaps(b)) conflicts += OccurrenceConflict(date, a, b)
                }
            }
        }
        return conflicts
    }

    private fun additionOccurrence(
        semester: Semester,
        exception: ScheduleException,
        slot: SlotRef,
        state: OccurrenceState,
        teacher: String?,
    ) = ClassOccurrence(
        courseId = exception.courseId,
        meetingId = null,
        date = SemesterCalendar.dateOf(semester, slot.week, slot.weekday),
        week = slot.week,
        weekday = slot.weekday,
        periodStart = slot.periodStart,
        periodEnd = slot.periodEnd,
        teacher = teacher,
        room = slot.room,
        state = state,
        exceptionId = exception.id,
    )

    private fun matches(occ: ClassOccurrence, courseId: String, slot: SlotRef): Boolean =
        occ.courseId == courseId &&
            occ.week == slot.week &&
            occ.weekday == slot.weekday &&
            occ.periodStart <= slot.periodEnd &&
            slot.periodStart <= occ.periodEnd

    private fun replaceMatching(
        occurrences: MutableList<ClassOccurrence>,
        courseId: String,
        slot: SlotRef,
        transform: (ClassOccurrence) -> ClassOccurrence,
    ) {
        for (index in occurrences.indices) {
            val occ = occurrences[index]
            if (occ.state != OccurrenceState.CANCELLED && matches(occ, courseId, slot)) {
                occurrences[index] = transform(occ)
            }
        }
    }
}
