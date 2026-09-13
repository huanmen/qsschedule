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
import cn.qztc.timetable.core.domain.calendar.AcademicCalendar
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
    private const val PREFS_NAME = "course-reminder-scheduler"
    private const val KEY_FINGERPRINT = "fingerprint"

    private data class ReminderSpec(
        val stableId: String,
        val reminderAt: LocalDateTime,
        val title: String,
        val detail: String,
        val notificationId: Int,
    )

    @Synchronized
    fun reschedule(
        context: Context,
        schedule: ImportedSchedule?,
        enabled: Boolean,
        minutesBefore: Int,
        courseOverrides: Map<String, Int> = emptyMap(),
        now: LocalDateTime = LocalDateTime.now(),
    ) {
        val workManager = WorkManager.getInstance(context)
        val fingerprint = fingerprint(schedule, enabled, minutesBefore, courseOverrides, now)
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (preferences.getString(KEY_FINGERPRINT, null) == fingerprint) return

        workManager.cancelAllWorkByTag(TAG)
        if (!enabled || schedule == null) {
            preferences.edit().putString(KEY_FINGERPRINT, fingerprint).apply()
            return
        }

        val specs = reminderSpecs(schedule, minutesBefore, courseOverrides, now)

        specs.forEach { spec ->
            val delay = Duration.between(now, spec.reminderAt).toMillis().coerceAtLeast(0)
            val request = OneTimeWorkRequestBuilder<CourseReminderWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(
                    workDataOf(
                        KEY_TITLE to spec.title,
                        KEY_DETAIL to spec.detail,
                        KEY_NOTIFICATION_ID to spec.notificationId,
                    ),
                )
                .addTag(TAG)
                .build()
            workManager.enqueueUniqueWork("$TAG:${spec.stableId}", ExistingWorkPolicy.REPLACE, request)
        }
        preferences.edit().putString(KEY_FINGERPRINT, fingerprint).apply()
    }

    private fun reminderSpecs(
        schedule: ImportedSchedule,
        minutesBefore: Int,
        courseOverrides: Map<String, Int>,
        now: LocalDateTime,
    ): List<ReminderSpec> {
        val courses = schedule.state.courses.associateBy { it.id }
        val periods = schedule.periods.associateBy { it.no }
        val horizon = now.toLocalDate().plusDays(7)
        return OccurrenceExpander.effective(schedule.semester, schedule.state, AcademicCalendar(schedule.academicDays))
            .asSequence()
            .filter { it.state != OccurrenceState.CANCELLED && !it.date.isAfter(horizon) }
            .mapNotNull { occurrence ->
                val period = periods[occurrence.periodStart] ?: return@mapNotNull null
                val effectiveMinutes = courseOverrides[occurrence.courseId] ?: minutesBefore
                if (effectiveMinutes <= 0) return@mapNotNull null
                val reminderAt = LocalDateTime.of(occurrence.date, period.startTime)
                    .minusMinutes(effectiveMinutes.toLong())
                if (!reminderAt.isAfter(now)) return@mapNotNull null
                val course = courses[occurrence.courseId] ?: return@mapNotNull null
                val detail = buildString {
                    append("${occurrence.date.monthValue}月${occurrence.date.dayOfMonth}日 ${period.startTime}")
                    occurrence.room?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                    occurrence.teacher?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                }
                val stableId = "${occurrence.courseId}:${occurrence.date}:${occurrence.periodStart}"
                ReminderSpec(
                    stableId = stableId,
                    reminderAt = reminderAt,
                    title = course.name,
                    detail = detail,
                    notificationId = stableId.hashCode(),
                )
            }
            .toList()
    }

    private fun fingerprint(
        schedule: ImportedSchedule?,
        enabled: Boolean,
        minutesBefore: Int,
        courseOverrides: Map<String, Int>,
        now: LocalDateTime,
    ): String {
        if (!enabled) return "disabled"
        if (schedule == null) return "no-schedule"

        val horizon = now.toLocalDate().plusDays(7)
        val specs = reminderSpecs(schedule, minutesBefore, courseOverrides, now)
            .asSequence()
            .map { spec -> "${spec.stableId}|${spec.reminderAt}|${spec.title}|${spec.detail}" }
            .sorted()
            .joinToString("\n")
        return "${ZoneId.systemDefault().id}|$horizon|$specs"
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
