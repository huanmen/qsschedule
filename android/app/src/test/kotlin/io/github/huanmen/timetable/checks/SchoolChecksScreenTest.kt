package io.github.huanmen.timetable.checks

import android.app.Application
import android.graphics.Bitmap
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.lifecycle.Lifecycle
import io.github.huanmen.timetable.core.ui.glass.GlassQuality
import io.github.huanmen.timetable.core.ui.glass.GlassSettings
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetableTheme
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h620dp-xhdpi")
class SchoolChecksScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private class FakeChecks(settings: SchoolCheckSettings, last: SchoolCheckResult? = null) : SchoolChecks {
        override val settings = MutableStateFlow(settings)
        override val last = MutableStateFlow(last)
        override val running = MutableStateFlow(false)
        var runs = 0
        override suspend fun update(settings: SchoolCheckSettings) { this.settings.value = settings }
        override fun runNow() { runs++ }
    }

    private fun show(checks: SchoolChecks) = rule.setContent {
        TimetableTheme(darkTheme = false, glassSettings = GlassSettings(quality = GlassQuality.BLUR_TINT)) {
            Box(Modifier.fillMaxSize().background(LocalTimetableColors.current.appBg)) { SchoolChecksScreen(checks, campusOnly = true) {} }
        }
    }

    private fun picture(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        File("build/gallery").apply { mkdirs() }.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun nothingRunsUntilTheUserTurnsSomethingOn() {
        val checks = FakeChecks(SchoolCheckSettings())
        show(checks)
        rule.onNodeWithText("立即检查").assertDoesNotExist()
        picture("checks-off")
        rule.onNodeWithContentDescription("新作业").performClick()
        rule.onNodeWithText("立即检查").performScrollTo().assertIsDisplayed()
        assertEquals(SchoolCheckSettings(homework = true), checks.settings.value)
    }

    @Test fun intervalAndImmediateCheckReachTheHost() {
        val checks = FakeChecks(SchoolCheckSettings(schedule = true, homework = true), SchoolCheckResult(0, failure = "账号或密码不对"))
        show(checks)
        picture("checks-on")
        rule.onNodeWithText("8 小时").performClick()
        assertEquals(8, checks.settings.value.intervalHours)
        rule.onNodeWithText("立即检查").performScrollTo().performClick()
        assertEquals(1, checks.runs)
    }

    @Test fun dailyTimeAndDatesAreEditable() {
        val first = LocalDate.now().plusDays(3)
        val checks = FakeChecks(SchoolCheckSettings(schedule = true, firstDay = first))
        show(checks)
        rule.onNodeWithText("每天").performClick()
        rule.onNodeWithText("08:00").assertIsDisplayed()
        rule.onNodeWithText("时段").assertDoesNotExist()
        picture("checks-daily")

        rule.onNodeWithContentDescription("检查时间 08:00").performClick()
        rule.onNodeWithText("确定").performClick()
        rule.onNodeWithTag("time-wheel").assertDoesNotExist()

        // 结束日期默认停在今天，早于开始日期，开始日期跟着提前。
        rule.onNodeWithContentDescription("结束日期 长期").performClick()
        rule.onNodeWithText("确定").performClick()
        rule.waitForIdle()
        val today = LocalDate.now()
        assertEquals(SchoolCheckSettings(schedule = true, daily = true, firstDay = today, lastDay = today), checks.settings.value)
    }

    @Test fun nextRunIsShownUntilTheDatesEnd() {
        val today = LocalDate.of(2026, 12, 26)
        assertEquals("下次 22:00", nextText(today.atTime(22, 0), today))
        assertEquals("下次 12月27日 07:00", nextText(today.plusDays(1).atTime(7, 0), today))
        assertEquals("日期已结束", nextText(null, today))
    }

    @Test fun restrictedBackgroundAsksTheSystemAndDisappearsOnceAllowed() {
        val checks = FakeChecks(SchoolCheckSettings(schedule = true))
        show(checks)
        rule.onNodeWithText("后台运行受限").performScrollTo().performClick()
        val asked = shadowOf(rule.activity).nextStartedActivity
        assertEquals(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, asked.action)
        assertEquals("package:" + rule.activity.packageName, asked.dataString)
        shadowOf(rule.activity.getSystemService(PowerManager::class.java)).setIgnoringBatteryOptimizations(rule.activity.packageName, true)
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.onNodeWithText("后台运行受限").assertDoesNotExist()
    }

    @Test fun pullingTheWheelPastItsEndKeepsThePickerOpen() {
        show(FakeChecks(SchoolCheckSettings(schedule = true, daily = true)))
        rule.onNodeWithContentDescription("检查时间 08:00").performClick()
        repeat(2) { rule.onNodeWithTag("time-wheel-分钟").performTouchInput { swipeDown(durationMillis = 100) } }
        rule.onNodeWithText("确定").assertIsDisplayed()
    }

    @Config(qualifiers = "w360dp-h760dp-xhdpi")
    @Test fun intervalStaysOnOneLineOnNarrowPhones() {
        show(FakeChecks(SchoolCheckSettings(schedule = true)))
        picture("checks-narrow")
        fun top(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        assertEquals(top("2 小时").center.y, top("8 小时").center.y, 1f)
        assertEquals(top("2 小时").height, top("8 小时").height, 1f)
        assertTrue(top("间隔").right < top("2 小时").left)
    }

    @Test fun resultSaysWhatWasFound() {
        val day = LocalDate.of(2026, 12, 26)
        val at = day.atTime(14, 5).toInstant(ZoneOffset.UTC).toEpochMilli()
        fun text(result: SchoolCheckResult, today: LocalDate = day) = result.text(today, ZoneOffset.UTC)
        assertEquals("14:05 无变化", text(SchoolCheckResult(at)))
        assertEquals("14:05 发现 2 项停调课、1 项新作业", text(SchoolCheckResult(at, 2, 1)))
        assertEquals("14:05 发现 2 项停调课；作业查询超时", text(SchoolCheckResult(at, 2, 0, "作业查询超时")))
        assertEquals("12月26日 14:05 失败：连不上学校", text(SchoolCheckResult(at, failure = "连不上学校"), day.plusDays(1)))
    }
}
