package cn.qztc.timetable.feature.timetable

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import cn.qztc.timetable.core.domain.calendar.SemesterCalendar
import cn.qztc.timetable.core.domain.model.Course
import cn.qztc.timetable.core.domain.model.CourseMeeting
import cn.qztc.timetable.core.domain.model.OccurrenceState
import cn.qztc.timetable.core.domain.model.Period
import cn.qztc.timetable.core.domain.model.QnuPeriodDefaults
import cn.qztc.timetable.core.domain.model.Semester
import cn.qztc.timetable.core.domain.model.SourceType
import cn.qztc.timetable.core.domain.model.WeekRule
import cn.qztc.timetable.core.domain.schedule.OccurrenceExpander
import cn.qztc.timetable.core.domain.schedule.TimetableState
import cn.qztc.timetable.core.ui.theme.CoursePalette
import cn.qztc.timetable.core.ui.theme.CourseColor
import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.LocalTime

data class DemoCourse(val course: Course, val meetings: List<CourseMeeting>, val paletteIndex: Int)

internal data class DisplayPeriodSlot(
    val label: String,
    val actualStart: Int,
    val actualEnd: Int = actualStart,
)

internal val timetableDisplayPeriodSlots = listOf(
    DisplayPeriodSlot("第1节", 1),
    DisplayPeriodSlot("第2节", 2),
    DisplayPeriodSlot("第3节", 3),
    DisplayPeriodSlot("第4节", 4),
    DisplayPeriodSlot("午间第1节", 5),
    DisplayPeriodSlot("午间第2节", 6),
    DisplayPeriodSlot("第5节", 7),
    DisplayPeriodSlot("第6节", 8),
    DisplayPeriodSlot("第7节", 9, 10),
    DisplayPeriodSlot("第8节", 11),
    DisplayPeriodSlot("第9节", 12),
    DisplayPeriodSlot("第10节", 13),
)

internal fun displaySlotIndexForActual(actualPeriod: Int): Int =
    timetableDisplayPeriodSlots.indexOfFirst { actualPeriod in it.actualStart..it.actualEnd }
        .coerceAtLeast(0)

internal fun displayPeriodRangeLabel(actualStart: Int, actualEnd: Int = actualStart): String {
    val first = timetableDisplayPeriodSlots[displaySlotIndexForActual(actualStart)]
    val last = timetableDisplayPeriodSlots[displaySlotIndexForActual(actualEnd)]
    if (first == last) return first.label
    if (first.label.startsWith("午间") && last.label.startsWith("午间")) return "午间第1-2节"
    val firstNo = first.label.removePrefix("第").removeSuffix("节")
    val lastNo = last.label.removePrefix("第").removeSuffix("节")
    return "第${firstNo}-${lastNo}节"
}

data class DemoOccurrence(
    val course: Course,
    val paletteIndex: Int,
    val weekday: Int,
    val periodStart: Int,
    val periodEnd: Int,
    val room: String,
    val teacher: String,
    val cancelled: Boolean = false,
    val moved: Boolean = false,
    val ghost: Boolean = false,
    /** 页面投影后的格子编号；课程详情仍使用真实教务节次。 */
    val layoutPeriodStart: Int = periodStart,
    val layoutPeriodEnd: Int = periodEnd,
    val meetingId: String? = null,
    val weeks: List<Int> = emptyList(),
) {
    val id: String = "${course.id}-$weekday-$periodStart"
}

/** 预设色仍以索引保存；超出预设范围的值按 ARGB 自定义色处理。 */
internal fun DemoOccurrence.visualColor(dark: Boolean): CourseColor {
    val stored = course.color ?: paletteIndex
    if (stored in CoursePalette.indices) return CoursePalette[stored]
    val custom = Color(stored)
    val luminance = custom.red * .2126f + custom.green * .7152f + custom.blue * .0722f
    val text = if (luminance > .58f) Color(0xFF17352F) else Color.White
    return CourseColor(
        bar = custom,
        lightBg = custom.copy(alpha = .24f),
        lightTx = text,
        darkBg = custom.copy(alpha = .48f),
        darkTx = text,
    )
}

/**
 * The grid hides the two lunch periods behind a separate band. `layoutPeriodStart`
 * is therefore a display row, while this segment always comes from the original
 * teaching period so the first afternoon row cannot be mistaken for lunch.
 */
internal enum class WeekGridSegment {
    MORNING,
    NOON,
    AFTERNOON,
}

internal fun DemoOccurrence.weekGridSegment(): WeekGridSegment = when (periodStart) {
    in 1..4 -> WeekGridSegment.MORNING
    in 5..6 -> WeekGridSegment.NOON
    else -> WeekGridSegment.AFTERNOON
}

data class DemoChange(
    val id: String,
    val type: String,
    val courseId: String,
    val before: String,
    val after: String,
    val note: String,
)

data class ImportedSchedule(
    val semester: Semester,
    val periods: List<Period>,
    val state: TimetableState,
)

enum class TodayScenario(val label: String, val time: LocalTime, val weekday: Int) {
    MORNING("上课前 07:40", LocalTime.of(7, 40), 5),
    IN_CLASS("上课中 09:30", LocalTime.of(9, 30), 5),
    BREAK("课间 10:05", LocalTime.of(10, 5), 5),
    EVENING("傍晚 18:20", LocalTime.of(18, 20), 5),
    DONE("全部结束 21:30", LocalTime.of(21, 30), 5),
    SUNDAY("无课日（周日）", LocalTime.of(10, 5), 7),
}

@Stable
class DemoScheduleState {
    val pending = mutableStateListOf("ch1", "ch2")
    val applied = mutableStateListOf<String>()
    val ignored = mutableStateListOf<String>()
    var scenario by mutableStateOf(TodayScenario.BREAK)
    var selectedDay by mutableStateOf(TodayScenario.BREAK.weekday)
    var syncPhase by mutableStateOf<String?>(null)
    var lastSync by mutableStateOf("今天 09:41 · 发现 2 项变化")
    var syncResult by mutableStateOf("上次同步发现 2 项变化")
    var importedSchedule by mutableStateOf<ImportedSchedule?>(null)

    val currentWeek: Int
        get() = importedSchedule?.let { schedule ->
            SemesterCalendar.weekOf(schedule.semester, LocalDate.now()) ?: 1
        } ?: DEMO_CURRENT_WEEK

    val currentSemesterWeek: Int?
        get() = importedSchedule?.let { schedule ->
            SemesterCalendar.weekOf(schedule.semester, LocalDate.now())
        } ?: DEMO_CURRENT_WEEK

    val todayWeekday: Int
        get() = importedSchedule?.let { LocalDate.now().dayOfWeek.value } ?: scenario.weekday

    /** 午间独立显示；界面第 8 节固定从 19:00 开始。 */
    fun periodFor(displayNo: Int): Period = importedSchedule?.let { schedule ->
        displayPeriod(schedule.periods, displayNo)
    } ?: DemoTimetableRepository.periodFor(displayNo)

    fun actualPeriodFor(no: Int): Period =
        importedSchedule?.periods?.firstOrNull { it.no == no }
            ?: DemoTimetableRepository.periods.firstOrNull { it.no == no }
            ?: DemoTimetableRepository.periodFor(no)

    fun dateFor(week: Int, weekday: Int): LocalDate =
        importedSchedule?.let { SemesterCalendar.dateOf(it.semester, week, weekday) }
            ?: DemoTimetableRepository.dateFor(week, weekday)

    fun occurrences(
        week: Int,
        appliedChanges: Set<String> = emptySet(),
        includeMovedGhost: Boolean = false,
    ): List<DemoOccurrence> = importedSchedule?.let { schedule ->
        val courses = schedule.state.courses.associateBy { it.id }
        val importedPalette = courses.values
            .sortedBy { it.id }
            .mapIndexed { index, course -> course.id to automaticCourseColorToken(index) }
            .toMap()
        OccurrenceExpander.expand(schedule.semester, schedule.state)
            .filter { it.week == week }
            .mapNotNull { occurrence ->
                val course = courses[occurrence.courseId] ?: return@mapNotNull null
                val layoutStart = occurrence.periodStart.toLayoutPeriod()
                val layoutEnd = occurrence.periodEnd.toLayoutPeriod()
                DemoOccurrence(
                    course = course,
                    paletteIndex = importedPalette[course.id] ?: 0,
                    weekday = occurrence.weekday,
                    periodStart = occurrence.periodStart,
                    periodEnd = occurrence.periodEnd,
                    room = occurrence.room.orEmpty(),
                    teacher = occurrence.teacher.orEmpty(),
                    cancelled = occurrence.state == OccurrenceState.CANCELLED,
                    moved = occurrence.state == OccurrenceState.MOVED_IN,
                    layoutPeriodStart = layoutStart,
                    layoutPeriodEnd = layoutEnd,
                    meetingId = occurrence.meetingId,
                    weeks = schedule.state.meetings.firstOrNull { it.id == occurrence.meetingId }?.weekRule?.weeks.orEmpty(),
                )
            }
            .sortedWith(compareBy(DemoOccurrence::weekday, DemoOccurrence::periodStart))
    } ?: DemoTimetableRepository.occurrences(week, appliedChanges, includeMovedGhost)

    fun loadImported(schedule: ImportedSchedule) {
        importedSchedule = schedule
        selectedDay = todayWeekday
        pending.clear()
        applied.clear()
        ignored.clear()
        syncResult = "已加载本机课表"
        lastSync = "已导入 · ${schedule.state.courses.size} 门课程"
    }

    private fun Int.toLayoutPeriod(): Int = when (this) {
        in 1..4 -> this
        in 5..6 -> this
        7 -> 5
        8 -> 6
        in 9..10 -> 7
        11 -> 8
        12 -> 9
        else -> 10
    }

    fun displayPeriodLabel(actualStart: Int, actualEnd: Int = actualStart): String =
        displayPeriodRangeLabel(actualStart, actualEnd)

    fun apply(ids: Collection<String>) {
        ids.forEach { id ->
            pending.remove(id)
            ignored.remove(id)
            if (id !in applied) applied += id
        }
    }

    fun ignore(ids: Collection<String>) {
        ids.forEach { id ->
            pending.remove(id)
            applied.remove(id)
            if (id !in ignored) ignored += id
        }
    }

    fun restorePending(ids: Collection<String>) {
        ids.forEach { id ->
            applied.remove(id)
            ignored.remove(id)
            if (id !in pending) pending += id
        }
    }

    fun finishSync(foundChanges: Boolean = true) {
        syncPhase = null
        syncResult = if (foundChanges) "刚刚 · 发现 ${pending.size} 项待处理变化" else "刚刚 · 课表没有变化"
        lastSync = syncResult
    }
}

object DemoTimetableRepository {
    const val semesterId = "2026-2027-1"
    val semesterStart: LocalDate = LocalDate.of(2026, 8, 17)
    val periods = QnuPeriodDefaults.periods()

    /**
     * The prototype displays ten teaching periods and keeps the noon break as a
     * separate foldable band. The domain schedule retains the two noon periods,
     * so the demo UI needs an explicit projection instead of indexing them directly.
     */
    val displayPeriods = (1..10).map { displayPeriod(periods, it) }

    fun periodFor(displayNo: Int) = displayPeriods[displayNo - 1]

    private fun weeks(from: Int, to: Int, step: Int = 1) = (from..to step step).toList()

    private data class Slot(
        val day: Int,
        val start: Int,
        val end: Int,
        val weeks: List<Int>,
        val weekText: String,
    )

    private fun course(
        id: String,
        name: String,
        teacher: String,
        room: String,
        palette: Int,
        vararg slots: Slot,
    ): DemoCourse {
        val domainCourse = Course(
            id = id,
            semesterId = semesterId,
            sourceType = SourceType.QNU_EDU,
            sourceKey = id,
            name = name,
            color = palette,
        )
        return DemoCourse(
            course = domainCourse,
            paletteIndex = palette,
            meetings = slots.mapIndexed { index, slot ->
                CourseMeeting(
                    id = "$id-$index",
                    courseId = id,
                    weekday = slot.day,
                    periodStart = slot.start,
                    periodEnd = slot.end,
                    weekRule = WeekRule.of(slot.weeks, slot.weekText),
                    teacher = teacher,
                    room = room,
                    sourceType = SourceType.QNU_EDU,
                )
            },
        )
    }

    val courses: List<DemoCourse> = listOf(
        course("hm", "鸿蒙应用开发", "廖作斌", "朝阳409", 0,
            Slot(3, 3, 4, weeks(1, 16), "1-16周"), Slot(5, 1, 2, weeks(1, 8), "1-8周")),
        course("os", "操作系统", "王敏", "慈山201", 1,
            Slot(1, 1, 2, weeks(1, 16), "1-16周"), Slot(5, 3, 4, weeks(1, 16), "1-16周")),
        course("pm", "软件项目管理", "林志强", "朝阳302", 2,
            Slot(5, 5, 6, weeks(1, 12), "1-12周")),
        course("career", "大学生就业指导", "陈静", "学术报告厅", 3,
            Slot(5, 9, 10, weeks(1, 8), "1-8周")),
        course("ds", "数据结构", "黄立", "慈山305", 4,
            Slot(1, 3, 4, weeks(1, 16), "1-16周"), Slot(4, 1, 2, weeks(1, 16), "1-16周")),
        course("en", "大学英语（三）", "李婷", "朝阳201", 5,
            Slot(2, 1, 2, weeks(1, 16), "1-16周"), Slot(4, 3, 4, weeks(1, 16), "1-16周")),
        course("pol", "形势与政策", "张伟", "慈山102", 6,
            Slot(3, 5, 6, weeks(2, 10, 2), "2-10周（双）")),
        course("pe", "体育（羽毛球）", "吴强", "风雨操场", 7,
            Slot(2, 5, 6, weeks(1, 16), "1-16周")),
        course("hmlab", "鸿蒙应用开发实验", "廖作斌", "慈山机房3", 0,
            Slot(3, 7, 8, weeks(2, 14), "2-14周")),
        // 只在第 3 周周六出现，用于验收“有周末课时恢复七列”的布局。
        course("weekend-demo", "周末实践课（示例）", "陈老师", "实验楼A201", 4,
            Slot(6, 3, 4, weeks(3, 3), "第3周")),
    )

    val changes = listOf(
        DemoChange("ch1", "调课", "pm", "周五 5-6节 · 朝阳302 · 第2-12周", "周四 5-6节 · 朝阳305 · 第2-12周", "来源：教务系统 · 8月28日 09:41 同步"),
        DemoChange("ch2", "停课", "career", "第2周 周五 9-10节 · 学术报告厅", "本周停课（其余周次不变）", "来源：教务系统 · 8月28日 09:41 同步"),
    )

    fun dateFor(week: Int, weekday: Int): LocalDate =
        semesterStart.plusDays(((week - 1) * 7L) + weekday - 1L)

    fun occurrences(
        week: Int,
        appliedChanges: Set<String> = emptySet(),
        includeMovedGhost: Boolean = false,
    ): List<DemoOccurrence> {
        val output = mutableListOf<DemoOccurrence>()
        courses.forEach { item ->
            item.meetings.filter { week in it.weekRule }.forEach { meeting ->
                var weekday = meeting.weekday
                var room = meeting.room.orEmpty()
                var moved = false
                var cancelled = false
                if (item.course.id == "pm" && "ch1" in appliedChanges && week >= 2) {
                    weekday = 4
                    room = "朝阳305"
                    moved = true
                }
                if (item.course.id == "career" && "ch2" in appliedChanges && week == 2) cancelled = true
                output += DemoOccurrence(
                    course = item.course,
                    paletteIndex = item.paletteIndex,
                    weekday = weekday,
                    periodStart = meeting.periodStart,
                    periodEnd = meeting.periodEnd,
                    room = room,
                    teacher = meeting.teacher.orEmpty(),
                    cancelled = cancelled,
                    moved = moved,
                )
                if (includeMovedGhost && moved) {
                    output += DemoOccurrence(
                        course = item.course,
                        paletteIndex = item.paletteIndex,
                        weekday = 5,
                        periodStart = meeting.periodStart,
                        periodEnd = meeting.periodEnd,
                        room = meeting.room.orEmpty(),
                        teacher = meeting.teacher.orEmpty(),
                        ghost = true,
                    )
                }
            }
        }
        return output.sortedWith(compareBy(DemoOccurrence::weekday, DemoOccurrence::periodStart))
    }
}

private const val DEMO_CURRENT_WEEK = 2

private fun displayPeriod(periods: List<Period>, displayNo: Int): Period {
    require(displayNo in 1..10)
    val actualNo = when (displayNo) {
        in 1..4 -> displayNo
        5 -> 7
        6 -> 8
        7 -> 9
        8 -> 11
        9 -> 12
        else -> 13
    }
    val defaults = QnuPeriodDefaults.periods()
    val period = periods.firstOrNull { it.no == actualNo }
        ?: defaults.first { it.no == actualNo }
    if (displayNo != 7) return period

    val extendedEnd = periods.firstOrNull { it.no == 10 }?.endTime
        ?: defaults.first { it.no == 10 }.endTime
    return period.copy(label = "第7节", endTime = extendedEnd)
}
