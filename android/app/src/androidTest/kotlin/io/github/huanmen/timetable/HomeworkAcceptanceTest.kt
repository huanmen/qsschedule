package io.github.huanmen.timetable

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.huanmen.timetable.core.domain.study.HomeworkCourse
import io.github.huanmen.timetable.education.HomeworkStore
import io.github.huanmen.timetable.education.HomeworkChoices
import io.github.huanmen.timetable.education.HomeworkReminderOptions
import org.junit.Assert.*
import org.junit.Test
import org.junit.After
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeworkAcceptanceTest {
    @After fun restoreReminders() = restoreUserReminders()

    @Test fun consecutivePartialRefreshesMergeLatestSnapshotAndPreserveDetails() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "homework-acceptance-${System.nanoTime()}"
        try {
            val store = HomeworkStore(context, name)
            store.mergeAndSave(batch(homework("1"))); store.mergeAndSave(batch(homework("2")))
            val items = store.mergeAndSave(batch(homework("1", "submitted", detail = false))).items
            assertEquals(2, items.size)
            val changed = items.first { it.taskId == "1" }
            assertEquals("submitted", changed.status); assertEquals("完整正文", changed.content); assertTrue(changed.detailComplete)
            assertNull(changed.multiSubmit)
            assertNull(HomeworkStore(context, name + "-other").load())
        } finally {
            // Remove only this synthetic account's cache, leaving user results untouched.
            val key = java.security.MessageDigest.getInstance("SHA-256").digest(name.toByteArray()).joinToString("") { "%02x".format(it) }
            context.getSharedPreferences("homework-results", 0).edit().remove(key).commit()
        }
    }

    @Test fun deletionAndReminderChoicesSurviveRefreshAndCourseListKeepsEmptyCourses() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = HomeworkStore(context, "homework-choices-test")
        val choices = HomeworkChoices(context, store.key)
        val alarms = context.getSharedPreferences("homework-alarms", 0)
        val oldAccount = alarms.getString("account", null)
        try {
            store.mergeAndSave(batch(homework("1"),
                courses = listOf(HomeworkCourse("10", "测试课程"), HomeworkCourse("11", "没有作业的课程"))))
            choices.hide("10:1", true)
            val options = HomeworkReminderOptions(once = java.time.LocalDateTime.of(2030, 1, 1, 10, 15), daily = java.time.LocalTime.of(8, 30), beforeMinutes = 90)
            choices.save("10:1", options)
            val merged = store.mergeAndSave(batch(homework("1", detail = false)))
            assertEquals(2, merged.courses.size)
            assertTrue(HomeworkChoices(context, store.key).hidden().contains("10:1"))
            assertEquals(options, HomeworkChoices(context, store.key).options("10:1"))
            assertFalse(HomeworkChoices(context, store.key + "other").hidden().contains("10:1"))
            choices.hide("10:1", false)
            assertTrue(choices.hidden().isEmpty())
        } finally {
            context.getSharedPreferences("homework-results", 0).edit().remove(store.key).commit()
            context.getSharedPreferences("homework-choices", 0).edit().remove("${store.key}:hidden").remove("${store.key}:reminder:10:1").commit()
            if (oldAccount != null) io.github.huanmen.timetable.education.HomeworkReminderScheduler.activate(context, oldAccount)
        }
    }

    @Test fun threeAlarmModesAreScheduledAndSubmissionCancelsAllOfThem() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = HomeworkStore(context, "homework-alarms-test")
        val choices = HomeworkChoices(context, store.key)
        val now = java.time.LocalDateTime.now().withSecond(0).withNano(0)
        try {
            context.getSharedPreferences("homework-alarms", 0).edit().remove("sent:${store.key}:10:1").commit()
            val item = homework("1").copy(deadline = now.plusDays(4).toString())
            store.mergeAndSave(batch(item))
            choices.save("10:1", HomeworkReminderOptions(once = now.plusHours(2), daily = now.plusHours(1).toLocalTime(), beforeMinutes = 90))
            io.github.huanmen.timetable.education.HomeworkReminderScheduler.reschedule(context)
            val alarms = context.getSharedPreferences("homework-alarms", 0)
            assertEquals(3, alarms.getStringSet("scheduled", emptySet())!!.size)
            store.mergeAndSave(batch(item.copy(status = "submitted")))
            assertTrue(alarms.getStringSet("scheduled", emptySet())!!.isEmpty())
        } finally {
            context.getSharedPreferences("homework-results", 0).edit().remove(store.key).commit()
            context.getSharedPreferences("homework-choices", 0).edit().remove("${store.key}:reminder:10:1").commit()
        }
    }

    @Test fun reminderDeliveryPostsNotificationAndIgnoresDeletedAssignment() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        org.junit.Assume.assumeTrue(io.github.huanmen.timetable.notifications.TimetableNotifications.canPost(context))
        val store = HomeworkStore(context, "homework-delivery-test")
        val choices = HomeworkChoices(context, store.key)
        val now = java.time.LocalDateTime.now().withSecond(0).withNano(0)
        var postedId: Int? = null
        try {
            val item = homework("1").copy(deadline = now.plusDays(4).toString())
            store.mergeAndSave(batch(item))
            val key = context.getSharedPreferences("homework-alarms", 0).getStringSet("scheduled", emptySet())!!.single()
            io.github.huanmen.timetable.education.HomeworkReminderScheduler.fire(context, key)
            postedId = io.github.huanmen.timetable.education.HomeworkReminderScheduler.notificationId(store.key, "10:1")
            val manager = context.getSystemService(android.app.NotificationManager::class.java)
            assertTrue(manager.activeNotifications.any { it.id == postedId && it.notification.extras.getString("android.title") == "待提交：测试作业" })
            manager.cancel(postedId)
            choices.hide("10:1", true)
            io.github.huanmen.timetable.education.HomeworkReminderScheduler.reschedule(context)
            assertTrue(context.getSharedPreferences("homework-alarms", 0).getStringSet("scheduled", emptySet())!!.isEmpty())
            io.github.huanmen.timetable.education.HomeworkReminderScheduler.fire(context, key)
            repeat(10) { if (manager.activeNotifications.any { it.id == postedId }) android.os.SystemClock.sleep(100) }
            assertFalse(manager.activeNotifications.any { it.id == postedId })
        } finally {
            postedId?.let { context.getSystemService(android.app.NotificationManager::class.java).cancel(it) }
            context.getSharedPreferences("homework-results", 0).edit().remove(store.key).commit()
            context.getSharedPreferences("homework-choices", 0).edit().remove("${store.key}:hidden").commit()
            context.getSharedPreferences("homework-alarms", 0).edit().remove("sent:${store.key}:10:1").commit()
        }
    }
}
