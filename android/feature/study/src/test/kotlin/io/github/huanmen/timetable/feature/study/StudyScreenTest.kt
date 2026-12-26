package io.github.huanmen.timetable.feature.study

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.huanmen.timetable.core.domain.model.Period
import io.github.huanmen.timetable.core.domain.study.CreditCourse
import io.github.huanmen.timetable.core.domain.study.CreditGroup
import io.github.huanmen.timetable.core.domain.study.StudyProgress
import io.github.huanmen.timetable.core.school.School
import io.github.huanmen.timetable.core.school.SchoolAccount
import io.github.huanmen.timetable.core.school.SchoolAccounts
import io.github.huanmen.timetable.core.school.SchoolAction
import io.github.huanmen.timetable.core.school.SchoolFailure
import io.github.huanmen.timetable.core.school.SchoolReader
import io.github.huanmen.timetable.core.school.TimetableImport
import io.github.huanmen.timetable.core.ui.glass.GlassQuality
import io.github.huanmen.timetable.core.ui.glass.GlassSettings
import io.github.huanmen.timetable.core.ui.theme.TimetableTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import io.github.huanmen.timetable.core.domain.study.GradeRecord

private object NoAccounts : SchoolAccounts {
    override fun load(): SchoolAccount? = null
    override fun save(account: SchoolAccount) = Unit
    override fun clear() = Unit
}

private class FakeSchool(
    override val grades: SchoolReader<List<GradeRecord>>? = null,
    override val credits: SchoolReader<StudyProgress>? = null,
) : School {
    override val id = "demo"
    override val name = "示例学校"
    override val periods = emptyList<Period>()
    override val accounts = NoAccounts
    override val timetable = TimetableImport { _, _, _ -> }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h1200dp")
class StudyScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val account = SchoolAccount("demo", "demo")
    private var configured = 0

    private fun show(school: School) = rule.setContent {
        TimetableTheme(glassSettings = GlassSettings(GlassQuality.SOLID_SURFACE)) {
            StudyScreen(school, account, onBack = {}, onConfigureAccount = { configured++ })
        }
    }

    @Test fun onlySupportedTabsAreShown() {
        show(FakeSchool(credits = SchoolReader { _, _ -> }))
        rule.onNodeWithText("学分进度").assertIsDisplayed()
        rule.onNodeWithText("我的成绩").assertDoesNotExist()
    }

    @Test fun failureThatNeedsTheUserOffersTheAccountPage() {
        show(FakeSchool(grades = SchoolReader { _, events ->
            LaunchedEffect(Unit) { events.failed(SchoolFailure(SchoolAction.PASSWORD)) }
        }))
        rule.onNodeWithContentDescription("刷新全部成绩").performClick()
        rule.onNodeWithText("设置教务账号 / 完成验证").performClick()
        assertEquals(1, configured)
    }

    @Test fun partialRefreshKeepsEarlierDetails() {
        fun group(name: String, id: String, courses: List<CreditCourse> = emptyList()) =
            CreditGroup(name, 2.0, 1.0, null, null, false, courses, "计划", id)
        val course = CreditCourse("1", "示例课程", 1.0, "通过")
        val previous = StudyProgress(listOf(group("选修", "a", listOf(course))), group("总计", ""))
        val merged = StudyProgress(listOf(group("选修", "a"), group("必修", "b")), null).keepingDetailsOf(previous)
        assertEquals(listOf(course), merged.groups[0].courses)
        assertEquals(emptyList<CreditCourse>(), merged.groups[1].courses)
        assertEquals("总计", merged.total?.name)
        assertNull(StudyProgress(emptyList(), null).keepingDetailsOf(null).total)
    }
}
