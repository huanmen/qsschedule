package io.github.huanmen.timetable.school

import android.content.Context
import androidx.compose.runtime.LaunchedEffect
import io.github.huanmen.timetable.core.domain.calendar.AcademicDay
import io.github.huanmen.timetable.core.domain.calendar.AcademicDayKind
import io.github.huanmen.timetable.core.domain.calendar.SchoolCalendarEvent
import io.github.huanmen.timetable.core.domain.calendar.SchoolCalendarEventType
import io.github.huanmen.timetable.core.domain.calendar.SchoolCalendarResult
import io.github.huanmen.timetable.core.domain.model.DaySegment
import io.github.huanmen.timetable.core.domain.model.Period
import io.github.huanmen.timetable.core.domain.model.Semester
import io.github.huanmen.timetable.core.domain.schedule.TimetableState
import io.github.huanmen.timetable.core.domain.study.GradeRecord
import io.github.huanmen.timetable.core.domain.study.HomeworkBatch
import io.github.huanmen.timetable.core.domain.study.StudyProgress
import io.github.huanmen.timetable.core.school.*
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay

/**
 * 示例学校：不联网，全部是编出来的数据，用来看清每个页面长什么样。
 *
 * 接入真实学校时照着它写一份：先实现 [periods]、[accounts] 和 [timetable]，App 就能用；
 * 其余能力做一个加一个，没写的入口不会显示。
 */
internal object DemoSchool : School {
    override val id = "demo"
    override val name = "示例学校"

    override val periods = listOf(
        period(1, "08:00", "08:45", DaySegment.MORNING),
        period(2, "08:55", "09:40", DaySegment.MORNING),
        period(3, "10:00", "10:45", DaySegment.MORNING),
        period(4, "10:55", "11:40", DaySegment.MORNING),
        period(5, "14:00", "14:45", DaySegment.AFTERNOON),
        period(6, "14:55", "15:40", DaySegment.AFTERNOON),
        period(7, "16:00", "16:45", DaySegment.AFTERNOON),
        period(8, "16:55", "17:40", DaySegment.AFTERNOON),
        period(9, "19:00", "19:45", DaySegment.EVENING),
        period(10, "19:55", "20:40", DaySegment.EVENING),
    )

    /** 示例账号只放在内存里。真实学校要用 Android Keystore 加密后再存。 */
    override val accounts = object : SchoolAccounts {
        private var saved: SchoolAccount? = SchoolAccount("demo", "demo")
        override fun load() = saved
        override fun save(account: SchoolAccount) { saved = account }
        override fun clear() { saved = null }
    }

    override val timetable = TimetableImport { kind, _, events -> DemoImportPage(kind, events) }

    override val changes = reader { DemoData.timetable(withChanges = true) }
    override val homework = reader { HomeworkBatch(DemoData.homework, DemoData.homeworkCourses) }
    override val grades = reader { DemoData.grades }
    override val credits = reader { DemoData.credits }

    override val background = SchoolBackground {
        object : SchoolReads {
            override suspend fun changes(account: SchoolAccount, semester: Semester): TimetableState =
                DemoData.timetable(withChanges = true).state
            override suspend fun homework(account: SchoolAccount) = HomeworkBatch(DemoData.homework, DemoData.homeworkCourses)
            override suspend fun grades(account: SchoolAccount): List<GradeRecord> = DemoData.grades
            override suspend fun credits(account: SchoolAccount): StudyProgress = DemoData.credits
            override suspend fun close() = Unit
        }
    }

    override val calendar = object : SchoolCalendarSource {
        override suspend fun read(context: Context, schoolYear: String) = calendarOf(schoolYear)
        override suspend fun preset(schoolYear: String) = calendarOf(schoolYear)
    }

    /** 真实学校在这里连校园网、登录、读网页，读不到就用 [ReadEvents.failed] 说明原因。 */
    private fun <T> reader(value: () -> T) = SchoolReader<T> { query, events ->
        LaunchedEffect(query) {
            events.status("正在读取示例数据")
            delay(600)
            events.completed(value())
        }
    }

    private fun period(no: Int, start: String, end: String, segment: DaySegment) =
        Period(no, "第${no}节", LocalTime.parse(start), LocalTime.parse(end), segment)

    private fun calendarOf(schoolYear: String): SchoolCalendarResult {
        val year = schoolYear.substringBefore('-').toInt()
        val autumn = DemoData.autumnStart(year)
        val spring = DemoData.springStart(year + 1)
        fun event(id: String, term: String, type: SchoolCalendarEventType, name: String, from: LocalDate, to: LocalDate? = null) =
            SchoolCalendarEvent("demo:$year:$id", schoolYear, term, type, name, from, to)
        val nationalDay = LocalDate.of(year, 10, 1)
        return SchoolCalendarResult(
            days = (0L..6L).map { offset ->
                val date = nationalDay.plusDays(offset)
                AcademicDay("school:$schoolYear:$date", "", date, AcademicDayKind.HOLIDAY, "国庆节")
            },
            firstSemesterStart = autumn,
            firstSemesterEnd = autumn.plusWeeks(DemoData.TOTAL_WEEKS.toLong()).minusDays(1),
            secondSemesterStart = spring,
            secondSemesterEnd = spring.plusWeeks(DemoData.TOTAL_WEEKS.toLong()).minusDays(1),
            schoolYear = schoolYear,
            events = listOf(
                event("sports", "第一学期", SchoolCalendarEventType.SPORTS_MEETING, "运动会", autumn.plusWeeks(9).plusDays(3), autumn.plusWeeks(9).plusDays(4)),
                event("exam", "第一学期", SchoolCalendarEventType.EXAM, "期末考试", autumn.plusWeeks(18), autumn.plusWeeks(20).minusDays(3)),
            ),
        )
    }
}
