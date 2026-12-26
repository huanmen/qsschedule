package io.github.huanmen.timetable

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.platform.app.InstrumentationRegistry
import io.github.huanmen.timetable.core.domain.study.HomeworkBatch
import io.github.huanmen.timetable.core.domain.study.HomeworkCourse
import io.github.huanmen.timetable.core.domain.study.HomeworkItem
import io.github.huanmen.timetable.education.HomeworkReminderScheduler
import io.github.huanmen.timetable.education.HomeworkStore
import io.github.huanmen.timetable.core.ui.theme.TimetableTheme
import io.github.huanmen.timetable.feature.timetable.LocalCampusMap
import io.github.huanmen.timetable.feature.timetable.LocalPeriods

internal val testContext: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
internal val schoolPeriods get() = testContext.school.periods

/** 单独打开某个页面时，补上主界面平时提供的学校作息和地图。 */
@Composable
internal fun SchoolTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) = TimetableTheme(darkTheme = darkTheme) {
    CompositionLocalProvider(LocalPeriods provides schoolPeriods, LocalCampusMap provides testContext.school.map, content = content)
}

internal fun homework(task: String, status: String = "pending", detail: Boolean = true) = HomeworkItem(
    id = "10:$task", courseId = "10", taskId = task, courseName = "测试课程", title = "测试作业",
    publisher = "", status = status, deadline = "", startAt = "", submittedAt = "", grade = "", fullMark = "",
    content = if (detail) "完整正文" else "", attachments = emptyList(), targets = "", reviewMethod = "",
    reviewStart = "", reviewEnd = "", multiSubmit = null, detailUrl = "https://example.invalid/homework", detailComplete = detail,
)

internal fun batch(vararg items: HomeworkItem, courses: List<HomeworkCourse> = emptyList()) = HomeworkBatch(items.toList(), courses)

/** 合成账号的测试跑完后，把提醒切回用户自己的账号。 */
internal fun restoreUserReminders() =
    HomeworkReminderScheduler.activate(testContext, HomeworkStore(testContext, testContext.school.accounts.load()?.username.orEmpty()).key)
