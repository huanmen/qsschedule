package io.github.huanmen.timetable.school

import io.github.huanmen.timetable.core.domain.imports.ImportedSemesters
import io.github.huanmen.timetable.core.domain.imports.ImportedTimetable
import io.github.huanmen.timetable.core.domain.imports.SemesterHint
import io.github.huanmen.timetable.core.domain.imports.label
import io.github.huanmen.timetable.core.domain.model.*
import io.github.huanmen.timetable.core.domain.schedule.TimetableState
import io.github.huanmen.timetable.core.domain.study.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** 编出来的课表、成绩、学分和作业。日期都跟着今天走，什么时候打开都有内容。 */
internal object DemoData {
    const val TOTAL_WEEKS = 20

    private class Lesson(
        val code: String, val name: String, val teacher: String, val credits: String,
        /** 星期、开始节、结束节、教室。 */
        vararg val times: Slot,
    )
    private class Slot(val weekday: Int, val start: Int, val end: Int, val room: String)

    private val lessons = listOf(
        Lesson("MATH101", "高等数学", "林老师", "4.0", Slot(1, 1, 2, "教一 201"), Slot(3, 1, 2, "教一 201")),
        Lesson("ENG102", "大学英语", "陈老师", "3.0", Slot(1, 5, 6, "教二 305"), Slot(4, 3, 4, "教二 305")),
        Lesson("CS110", "程序设计基础", "黄老师", "3.5", Slot(2, 3, 4, "实验楼 402"), Slot(5, 1, 2, "实验楼 402")),
        Lesson("PHY105", "大学物理", "吴老师", "3.0", Slot(2, 7, 8, "教一 108")),
        Lesson("PE100", "体育", "郑老师", "1.0", Slot(3, 7, 8, "东区操场")),
        Lesson("ART210", "影视鉴赏", "许老师", "2.0", Slot(4, 9, 10, "教三 101")),
    )

    fun autumnStart(year: Int): LocalDate =
        LocalDate.of(year, 9, 1).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))

    fun springStart(year: Int): LocalDate =
        LocalDate.of(year, 2, 1).with(TemporalAdjusters.lastInMonth(DayOfWeek.MONDAY))

    fun timetable(withChanges: Boolean, today: LocalDate = LocalDate.now()): ImportedTimetable {
        val spring = !today.isBefore(springStart(today.year)) && today.isBefore(autumnStart(today.year))
        val term = if (spring) Term.SPRING else Term.AUTUMN
        // 一月还在上一年的秋季学期里。
        val year = if (term == Term.AUTUMN && today.isBefore(springStart(today.year))) today.year - 1 else today.year
        val semesterId = ImportedSemesters(DemoSchool.id).id(year, term)
        val weeks = WeekRule.of((1..TOTAL_WEEKS).toList(), "1-${TOTAL_WEEKS}周")
        fun id(lesson: Lesson) = "$semesterId:${lesson.code}"

        val courses = lessons.map {
            Course(id(it), semesterId, SourceType.SCHOOL, sourceKey = id(it), code = it.code, name = it.name,
                nature = if (it.code == "ART210") "选修" else "必修", credits = it.credits)
        }
        val meetings = lessons.flatMap { lesson ->
            lesson.times.map { slot ->
                CourseMeeting(CourseMeeting.stableId(id(lesson), slot.weekday, slot.start, slot.end), id(lesson),
                    slot.weekday, slot.start, slot.end, weeks, lesson.teacher, slot.room, SourceType.SCHOOL)
            }
        }
        val start = if (spring) springStart(year) else autumnStart(year)
        val nextWeek = (ChronoUnit.WEEKS.between(start, today).toInt() + 2).coerceIn(1, TOTAL_WEEKS)
        return ImportedTimetable(
            semesterHint = SemesterHint(year, term, term.label(), "$year ${term.label()}"),
            periods = emptyList(),
            state = TimetableState(courses, meetings, if (withChanges) changes(::id, nextWeek) else emptyList()),
            diagnostics = emptyList(),
        )
    }

    private fun changes(id: (Lesson) -> String, week: Int): List<ScheduleException> {
        val math = lessons.first { it.code == "MATH101" }
        val physics = lessons.first { it.code == "PHY105" }
        val cancelled = SlotRef(week, 1, 1, 2, "教一 201", math.teacher)
        val from = SlotRef(week, 2, 7, 8, "教一 108", physics.teacher)
        return listOf(
            ScheduleException(ScheduleException.stableId(ExceptionType.CANCEL, id(math), cancelled), id(math),
                ExceptionType.CANCEL, original = cancelled, sourceType = SourceType.SCHOOL, courseName = math.name),
            ScheduleException(ScheduleException.stableId(ExceptionType.MOVE, id(physics), from), id(physics),
                ExceptionType.MOVE, original = from, replacement = SlotRef(week, 5, 5, 6, "教一 110", physics.teacher),
                sourceType = SourceType.SCHOOL, courseName = physics.name),
        )
    }

    val grades: List<GradeRecord> get() {
        val year = LocalDate.now().year - 1
        fun grade(term: String, code: String, name: String, score: String, gpa: String, credits: String) = GradeRecord(
            courseCode = code, courseName = name, score = score, gpa = gpa, credits = credits,
            assessment = "考试", selection = "必修", status = "正常", year = "$year", term = term,
            officialFields = mapOf("平时成绩" to "90", "期末成绩" to score),
        )
        return listOf(
            grade("秋", "MATH100", "线性代数", "88", "3.8", "3.0"),
            grade("秋", "ENG101", "大学英语（一）", "82", "3.2", "3.0"),
            grade("秋", "CS100", "计算机导论", "94", "4.4", "2.0"),
            grade("春", "HIS101", "近现代史纲要", "86", "3.6", "2.5"),
        )
    }

    val credits = run {
        fun course(code: String, name: String, credits: Double, status: String) = CreditCourse(code, name, credits, status)
        StudyProgress(
            groups = listOf(
                CreditGroup("公共基础课", 40.0, 28.0, 14, 10, false, listOf(
                    course("MATH100", "线性代数", 3.0, "已通过"), course("ENG101", "大学英语（一）", 3.0, "已通过"),
                    course("MATH101", "高等数学", 4.0, "在修"),
                ), id = "base"),
                CreditGroup("专业必修课", 60.0, 24.0, 20, 8, false, listOf(
                    course("CS100", "计算机导论", 2.0, "已通过"), course("CS110", "程序设计基础", 3.5, "在修"),
                ), id = "major"),
                CreditGroup("通识选修课", 8.0, 4.0, 4, 2, false, listOf(
                    course("ART210", "影视鉴赏", 2.0, "在修"),
                ), id = "general"),
            ),
            total = CreditGroup("毕业总学分", 150.0, 56.0, null, null, false),
        )
    }

    val homeworkCourses = listOf(HomeworkCourse("CS110", "程序设计基础"), HomeworkCourse("ENG102", "大学英语"))

    val homework: List<HomeworkItem> get() {
        val today = LocalDate.now()
        fun item(id: String, course: HomeworkCourse, title: String, status: String, deadline: LocalDate, content: String) = HomeworkItem(
            id = "demo:$id", courseId = course.id, taskId = id, courseName = course.name, title = title,
            publisher = "示例老师", status = status, deadline = "$deadline 23:59:00", startAt = "${deadline.minusDays(10)} 08:00:00",
            submittedAt = if (status == "submitted") "${deadline.minusDays(1)} 20:10:00" else "",
            grade = "", fullMark = "100", content = content, attachments = emptyList(), targets = "全班", reviewMethod = "教师批阅",
            reviewStart = "", reviewEnd = "", multiSubmit = true, detailUrl = "", detailComplete = true,
        )
        return listOf(
            item("1", homeworkCourses[0], "实验三：循环与数组", "pending", today.plusDays(3), "完成课本第三章习题 1 至 5。"),
            item("2", homeworkCourses[1], "Unit 4 作文", "pending", today.plusDays(6), "写一篇 150 词左右的短文。"),
            item("3", homeworkCourses[0], "实验二：条件语句", "submitted", today.minusDays(4), "提交源代码和运行截图。"),
        )
    }
}
