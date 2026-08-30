package cn.qztc.timetable.reminder

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.CoroutineWorker
import androidx.work.workDataOf
import cn.qztc.timetable.feature.timetable.ImportedSchedule
import cn.qztc.timetable.core.domain.model.OccurrenceState
import cn.qztc.timetable.core.domain.schedule.OccurrenceExpander
import cn.qztc.timetable.notifications.QztcNotifications
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Uses short-lived one-time jobs rather than exact alarms. Android may delay a reminder under
 * battery restrictions, so the app deliberately does not promise minute-perfect delivery.
 */
object CourseReminderScheduler {
    private const val TAG = "course-reminder"
    private const val KEY_TITLE = "title"
    private const val KEY_DETAIL = "detail"
    private const val KEY_NOTIFICATION_ID = "notificationId"

    fun reschedule(
        context: Context,
        schedule: ImportedSchedule?,
        enabled: Boolean,
        minutesBefore: Int,
        courseOverrides: Map<String, Int> = emptyMap(),
        now: LocalDateTime = LocalDateTime.now(),
    ) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelAllWorkByTag(TAG)
        if (!enabled || schedule == null) return

        val courses = schedule.state.courses.associateBy { it.id }
        val periods = schedule.periods.associateBy { it.no }
        val horizon = now.toLocalDate().plusDays(7)
        OccurrenceExpander.expand(schedule.semester, schedule.state)
            .asSequence()
            .filter { it.state != OccurrenceState.CANCELLED && !it.date.isAfter(horizon) }
            .forEach { occurrence ->
                val period = periods[occurrence.periodStart] ?: return@forEach
                val effectiveMinutes = courseOverrides[occurrence.courseId] ?: minutesBefore
                if (effectiveMinutes <= 0) return@forEach
                val reminderAt = LocalDateTime.of(occurrence.date, period.startTime).minusMinutes(effectiveMinutes.toLong())
                if (!reminderAt.isAfter(now)) return@forEach
                val course = courses[occurrence.courseId] ?: return@forEach
                val detail = buildString {
                    append("${occurrence.date.monthValue}月${occurrence.date.dayOfMonth}日 ${period.startTime}")
                    occurrence.room?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                    occurrence.teacher?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                }
                val delay = Duration.between(now, reminderAt).toMillis().coerceAtLeast(0)
                val stableId = "${occurrence.courseId}:${occurrence.date}:${occurrence.periodStart}"
                val request = OneTimeWorkRequestBuilder<CourseReminderWorker>()
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                    .setInputData(
                        workDataOf(
                            KEY_TITLE to course.name,
                            KEY_DETAIL to detail,
                            KEY_NOTIFICATION_ID to stableId.hashCode(),
                        ),
                    )
                    .addTag(TAG)
                    .build()
                workManager.enqueueUniqueWork("$TAG:$stableId", ExistingWorkPolicy.REPLACE, request)
            }
    }

    internal fun reminderDelayMillis(reminderAt: LocalDateTime, now: LocalDateTime): Long =
        Duration.between(now, reminderAt).toMillis().coerceAtLeast(0)

    internal fun deviceZoneId(): ZoneId = ZoneId.systemDefault()
}

class CourseReminderWorker(
    appContext: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result {
        val title = inputData.getString("title")?.takeIf { it.isNotBlank() } ?: return Result.success()
        val detail = inputData.getString("detail").orEmpty()
        QztcNotifications.notifyCourseReminder(
            applicationContext,
            title,
            detail,
            inputData.getInt("notificationId", title.hashCode()),
        )
        return Result.success()
    }
}
