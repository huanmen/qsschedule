package io.github.huanmen.timetable.reminder

import io.github.huanmen.timetable.core.domain.model.PUBLIC_EVENTS_PLUGIN
import io.github.huanmen.timetable.plugin.PluginRegistry
import io.github.huanmen.timetable.plugin.PublicEventsProvider
import android.content.Context
import androidx.work.*
import io.github.huanmen.timetable.school
import io.github.huanmen.timetable.timetableRepository
import io.github.huanmen.timetable.AppPreferencesStore
import io.github.huanmen.timetable.timetableDataStore
import io.github.huanmen.timetable.core.data.db.TimetableDatabase
import io.github.huanmen.timetable.core.domain.model.*
import io.github.huanmen.timetable.education.AcademicAgendaStore
import io.github.huanmen.timetable.feature.timetable.ImportedSchedule
import io.github.huanmen.timetable.notifications.TimetableNotifications
import kotlinx.coroutines.flow.first
import java.time.*
import java.util.concurrent.TimeUnit

object DailyAgendaScheduler {
    private const val TAG = "daily-agenda"
    private fun prefs(context: Context) = context.getSharedPreferences(TAG, Context.MODE_PRIVATE)

    @Synchronized
    fun reschedule(context: Context, settings: DailyAgendaSettings) {
        val sources = PluginRegistry.plugins.filter {
            it.installedVersion(context) > 0 && it.descriptor.reminderKinds.isNotEmpty()
        }
        val fingerprint = settings.normalized().toString() + "|" + ZoneId.systemDefault().id + sources.map { it.descriptor.id }
        val changed = prefs(context).getString("settings", null) != fingerprint
        if (changed) WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
        sources.forEach { enqueueNext(context, settings.pluginAgenda(it.descriptor.id), LocalDateTime.now(), replace = changed, pluginId = it.descriptor.id) }
        prefs(context).edit().putString("settings", fingerprint).apply()
    }

    internal fun enqueueNext(context: Context, settings: DailyAgendaSettings, now: LocalDateTime, replace: Boolean = false, pluginId: String = PUBLIC_EVENTS_PLUGIN) {
        val at = nextDailyAgendaRun(settings, now) ?: return
        val zone = ZoneId.systemDefault()
        val delay = Duration.between(now.atZone(zone).toInstant(), at.atZone(zone).toInstant()).toMillis().coerceAtLeast(0)
        WorkManager.getInstance(context).enqueueUniqueWork("$TAG:$pluginId:${at.toLocalDate()}", if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<DailyAgendaWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf("date" to at.toLocalDate().toString(), "pluginId" to pluginId)).addTag(TAG).addTag("$TAG:$pluginId").build())
    }

    internal suspend fun items(context: Context, date: LocalDate, settings: DailyAgendaSettings): List<DailyAgendaItem> {
        val database = TimetableDatabase.build(context)
        try {
            val repository = context.timetableRepository(database)
            val schedules = repository.semesters().map { semester -> ImportedSchedule(semester,
                repository.periodScheme(semester.id)?.periods ?: context.school.periods,
                if (settings.includeCourses) repository.state(semester.id) else io.github.huanmen.timetable.core.domain.schedule.TimetableState.EMPTY,
                repository.activities(semester.id), if (settings.includeCourses) repository.academicDays(semester.id) else emptyList()) }
            val options = if (PluginRegistry.installed<PublicEventsProvider>(context).isNotEmpty()) settings
                else settings.copy(includeCompetitions = false, includeExams = false)
            return buildDailyAgenda(date, options, schedules, AcademicAgendaStore(context).read(), repository.activities("calendar"))
        } finally { database.close() }
    }

    suspend fun preview(context: Context, settings: DailyAgendaSettings): Boolean {
        val options = settings.pluginAgenda(PUBLIC_EVENTS_PLUGIN)
        val items = pluginItems(context, LocalDate.now(), PUBLIC_EVENTS_PLUGIN, settings)
        return TimetableNotifications.notifyDailyAgenda(context, "其他事项预览 · ${items.size} 项",
            dailyAgendaDetail(items, items.size.coerceAtLeast(1)), options.displayMode)
    }

    internal suspend fun pluginItems(context: Context, date: LocalDate, id: String, settings: DailyAgendaSettings): List<DailyAgendaItem> {
        val options = settings.forPlugin(id)
        val list = items(context, date, settings.pluginAgenda(id)).filter {
            it.kind in options.kinds && (id == PUBLIC_EVENTS_PLUGIN && it.kind in setOf("competition", "exam") || it.id.startsWith("plugin:$id:"))
        }.toMutableList()
        if (id == PUBLIC_EVENTS_PLUGIN && "updates" in options.kinds) {
            PluginRegistry.publicEvents?.updates(context)?.forEach {
                list += DailyAgendaItem("update:$it", it, null, "关注赛事的时间、地点或资料已更新", "updates")
            }
        }
        return list
    }

    internal fun removePlugin(context: Context, id: String) {
        val cancellation = synchronized(this) {
            WorkManager.getInstance(context).cancelAllWorkByTag("$TAG:$id")
        }
        cancellation.result.get()
        prefs(context).edit().remove("lastSent:$id").apply()
    }

    internal fun lastSent(context: Context, id: String) = prefs(context).getString("lastSent:$id", null)
    internal fun markSent(context: Context, date: LocalDate, id: String) { prefs(context).edit().putString("lastSent:$id", date.toString()).apply() }
}

class DailyAgendaWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val id = inputData.getString("pluginId") ?: return Result.success()
        val plugin = PluginRegistry.plugins.firstOrNull { it.descriptor.id == id }
            ?.takeIf { it.installedVersion(applicationContext) > 0 } ?: return Result.success()
        val allSettings = AppPreferencesStore(applicationContext.timetableDataStore).preferences.first().dailyAgenda
        val settings = allSettings.pluginAgenda(id)
        if (!settings.enabled) return Result.success()
        val today = LocalDate.now()
        val expected = inputData.getString("date")
        try {
            // A job delayed across midnight must not send yesterday's agenda.
            if (expected == today.toString() && today.dayOfWeek.value in settings.weekdays &&
                DailyAgendaScheduler.lastSent(applicationContext, id) != expected) {
                val items = DailyAgendaScheduler.pluginItems(applicationContext, today, id, allSettings)
                // 查日程期间可能已经卸载。发通知、写入发送记录和卸载清理共用同一把锁。
                if (items.isNotEmpty()) synchronized(DailyAgendaScheduler) {
                    if (plugin.installedVersion(applicationContext) == 0) return Result.success()
                    if (TimetableNotifications.notifyPlugin(applicationContext, id, plugin.descriptor.name, "${plugin.descriptor.name} · ${items.size} 项",
                            dailyAgendaDetail(items, items.size), settings.displayMode)) {
                        DailyAgendaScheduler.markSent(applicationContext, today, id)
                        if (id == PUBLIC_EVENTS_PLUGIN) PluginRegistry.publicEvents?.consumeUpdates(applicationContext,
                            items.filter { it.kind == "updates" }.map { it.title }.toSet())
                    }
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return Result.retry()
        }
        val next = AppPreferencesStore(applicationContext.timetableDataStore).preferences.first().dailyAgenda.pluginAgenda(id)
        synchronized(DailyAgendaScheduler) {
            if (plugin.installedVersion(applicationContext) > 0) {
                DailyAgendaScheduler.enqueueNext(applicationContext, next, today.atTime(LocalTime.MAX), pluginId = id)
            }
        }
        return Result.success()
    }
}
