package io.github.huanmen.timetable

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.runtime.mutableStateOf
import androidx.test.platform.app.InstrumentationRegistry
import io.github.huanmen.timetable.core.data.db.TimetableDatabase
import io.github.huanmen.timetable.core.data.repository.TimetableRepository
import io.github.huanmen.timetable.core.domain.model.ActivityKind
import io.github.huanmen.timetable.core.domain.model.Course
import io.github.huanmen.timetable.core.domain.model.CourseMeeting
import io.github.huanmen.timetable.core.domain.model.PeriodSchemeFactory
import io.github.huanmen.timetable.core.domain.model.ScheduleActivity
import io.github.huanmen.timetable.core.domain.model.Semester
import io.github.huanmen.timetable.core.domain.model.Term
import io.github.huanmen.timetable.core.domain.schedule.TimetableState
import io.github.huanmen.timetable.feature.timetable.DemoScheduleState
import io.github.huanmen.timetable.feature.timetable.ImportedSchedule
import io.github.huanmen.timetable.feature.timetable.TodayScreen
import io.github.huanmen.timetable.feature.timetable.WeekScreen
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ActivitySyncAcceptanceTest {
    @get:Rule val compose = createAndroidComposeRule<FeatureAcceptanceActivity>()

    @Test fun courseArrangementRoutesActivityManagementToCalendar() {
        val today = LocalDate.now()
        val semester = Semester("qa-calendar-routing", "test", today.year, Term.AUTUMN, today, 20)
        var opened: LocalDate? = null
        compose.setContent { SchoolTheme {
            io.github.huanmen.timetable.feature.settings.SemesterScheduleSettingsScreen(
                semester = semester, periodScheme = PeriodSchemeFactory.forSemester(semester.id, schoolPeriods),
                onSave = { _, _, _ -> }, onBack = {}, onOpenCalendar = { opened = it },
            )
        } }
        compose.onNodeWithText("在日历中管理").performScrollTo().performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals(today, opened) }
        compose.onNodeWithText("添加活动").assertDoesNotExist()
    }
}

class ActivityPresentationAcceptanceTest {
    @get:Rule val compose = createAndroidComposeRule<FeatureAcceptanceActivity>()

    @Test fun activityStateAppearsAndDisappearsOnTodayAndWeek() {
        val label = "QA 活动同步验收"
        val today = LocalDate.now()
        val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val semester = Semester("qa-activity-pages", "合成活动学期", today.year, Term.AUTUMN, start, 20)
        val activity = ScheduleActivity(
            id = "calendar-event:qa-activity-pages:item",
            semesterId = semester.id,
            name = label,
            kind = ActivityKind.DAY,
            startDate = today,
            endDate = today,
        )
        val periods = schoolPeriods
        val withActivity = ImportedSchedule(semester, periods, TimetableState(), activities = listOf(activity))
        val withoutActivity = withActivity.copy(activities = emptyList())
        val state = DemoScheduleState(schoolPeriods).apply { loadImported(withActivity) }
        val showWeek = mutableStateOf(false)

        compose.setContent { SchoolTheme { if (showWeek.value) WeekScreen(state, { _, _ -> }) else TodayScreen(state) } }
        compose.onNodeWithText(label).assertIsDisplayed()
        compose.runOnIdle { state.loadImported(withoutActivity) }
        compose.onNodeWithText(label).assertDoesNotExist()

        compose.runOnIdle { state.loadImported(withActivity); showWeek.value = true }
        compose.onNodeWithContentDescription("切换活动视图", substring = true).performClick()
        compose.onAllNodesWithText(label).onFirst().assertIsDisplayed()
        compose.runOnIdle { state.loadImported(withoutActivity) }
        compose.onNodeWithText(label).assertDoesNotExist()
    }
}
