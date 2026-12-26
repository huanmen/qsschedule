package io.github.huanmen.timetable

import io.github.huanmen.timetable.core.domain.study.HomeworkAttachment
import io.github.huanmen.timetable.core.domain.study.HomeworkBatch
import io.github.huanmen.timetable.core.school.SchoolAccount
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.huanmen.timetable.core.ui.theme.TimetableTheme
import io.github.huanmen.timetable.core.ui.theme.TimetableTimePicker
import io.github.huanmen.timetable.education.*
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DateTimeHomeworkAcceptanceTest {
    @get:Rule val compose = createAndroidComposeRule<FeatureAcceptanceActivity>()

    @Test fun wheelCommitsInitialTimeAndFingerScrollingChangesIt() {
        var chosen: LocalTime? = null
        var visible by mutableStateOf(true)
        compose.setContent { TimetableTheme { if (visible) TimetableTimePicker(LocalTime.of(8, 30), {}, { chosen = it; visible = false }) } }
        compose.onNodeWithText("确定").performClick()
        compose.runOnIdle { assertEquals(LocalTime.of(8, 30), chosen); visible = true }
        compose.onNodeWithTag("time-wheel-小时").performTouchInput { swipeUp(startY = centerY + 50, endY = centerY - 50, durationMillis = 800) }
        compose.waitForIdle()
        compose.onNodeWithText("确定").performClick()
        compose.runOnIdle { assertNotEquals(8, chosen!!.hour); assertEquals(30, chosen!!.minute) }
    }

    @Test fun removedPendingHomeworkImmediatelyReturnsToPendingAndSubmittedDetailHasNoActions() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val account="oct13-homework-ui-${System.nanoTime()}"
        val store=HomeworkStore(context, account)
        try {
            store.mergeAndSave(HomeworkBatch(listOf("pending", "submitted").mapIndexed { index, status ->
                homework("$index", status).copy(title = if (index == 0) "待提交回归条目" else "已提交回归条目",
                    deadline = "2030-01-01 12:00:00", content = "作业正文 https://www.w3school.com.cn/", submissionContent = "答案不应展示",
                    attachments = listOf(HomeworkAttachment("重复学习链接", "https://www.w3school.com.cn/")))
            }, emptyList()))
            compose.setContent { TimetableTheme { HomeworkScreen({ _, _ -> }, SchoolAccount(account,"unused"), {}, {}, autoRefresh=false) } }
            compose.onNodeWithText("移出", useUnmergedTree = true).performScrollTo().performClick()
            compose.onNodeWithText("移出这项作业？").assertIsDisplayed()
            compose.onNode(hasText("移出") and hasAnyAncestor(isDialog()), useUnmergedTree = true).performClick()
            compose.onNodeWithText("已移出 (1)").performClick()
            compose.onNodeWithText("移入").performScrollTo().performClick()
            compose.onNodeWithText("待提交回归条目").assertExists()
            compose.onNodeWithText("移出", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("已提交", useUnmergedTree = true).performClick()
            compose.onNodeWithText("已提交回归条目").performScrollTo().performClick()
            compose.onNodeWithText("移出").assertDoesNotExist()
            compose.onNodeWithText("提醒").assertDoesNotExist()
            compose.onNodeWithText("加入日历").assertDoesNotExist()
            compose.onNodeWithText("答案不应展示").assertDoesNotExist()
            compose.onNodeWithText("重复学习链接").assertDoesNotExist()
        } finally {
            context.getSharedPreferences("homework-results",0).edit().remove(store.key).commit()
            context.getSharedPreferences("homework-choices",0).edit().remove("${store.key}:hidden").commit()
            restoreUserReminders()
        }
    }
}
