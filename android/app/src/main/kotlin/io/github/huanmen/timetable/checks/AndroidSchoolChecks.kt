package io.github.huanmen.timetable.checks

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.work.*
import io.github.huanmen.timetable.campus.CampusNetwork
import io.github.huanmen.timetable.core.campus.CampusAccess
import io.github.huanmen.timetable.core.campus.CampusLease
import io.github.huanmen.timetable.notifications.TimetableNotifications
import io.github.huanmen.timetable.school
import io.github.huanmen.timetable.timetableDataStore
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val IMMEDIATE = "school-checks-now"
private const val TAG = "school-checks"
private const val PLANNED = "school-checks-planned"
private const val BACKOFF_MINUTES = 2L
private val oneTime = booleanPreferencesKey("school_checks_one_time")

class AndroidSchoolChecks internal constructor(
    private val store: DataStore<Preferences>,
    private val work: WorkManager,
    private val alarm: SchoolCheckAlarm,
    private val clock: () -> ZonedDateTime = { ZonedDateTime.now() },
) : SchoolChecks {
    constructor(context: Context) : this(
        context.applicationContext.timetableDataStore, WorkManager.getInstance(context.applicationContext),
        SchoolCheckAlarm(context.applicationContext),
    )

    override val settings = store.data.map { it.checkSettings() }.distinctUntilChanged()
    override val last = store.data.map { it.checkResult() }.distinctUntilChanged()
    override val running = work.getWorkInfosByTagFlow(TAG).map { jobs ->
        jobs.any { it.state == WorkInfo.State.RUNNING }
    }.distinctUntilChanged()

    internal suspend fun migrate(resetAlarm: Boolean = false) = withContext(Dispatchers.IO) {
        scheduling.withLock {
            val data = store.data.first()
            if (data[oneTime] != true) {
                work.cancelUniqueWork("school-checks-periodic").result.get()
                store.edit {
                    it.saveSettings(data.checkSettings())
                    it[oneTime] = true
                }
            }
            restore(data, resetAlarm)
        }
    }

    internal suspend fun wake(id: String) = withContext(Dispatchers.IO) {
        scheduling.withLock {
            val data = store.data.first()
            if (data.plan()?.id.toString() == id) restore(data, resetAlarm = true)
        }
    }

    private suspend fun restore(data: Preferences, resetAlarm: Boolean) {
        val settings = data.checkSettings()
        if (!settings.enabled) return
        val plan = data.plan()
        val now = clock()
        val local = now.toLocalDateTime()
        if (plan == null) {
            settings.next(local)?.let { arrange(CheckPlan(it), now) }
            return
        }
        val info = work.getWorkInfoById(plan.id).get()
        if (info?.state == WorkInfo.State.RUNNING) return
        val next = when {
            local < plan.time && plan.attempts == 0 && plan.waitUntil == null -> settings.following(now)
            local < plan.time || settings.inWindow(plan.time, local) -> plan.copy(id = UUID.randomUUID())
            else -> settings.following(now)
        }
        // 闹钟、冷启动和兜底都指向同一条工作。updateWork 保留 ID，即使恰好开跑也不会打断或另开一次。
        if (info?.state == WorkInfo.State.ENQUEUED && next?.time == plan.time) {
            val due = plan.due(now)
            if (due <= now.toInstant().toEpochMilli()) {
                alarm.cancel()
                if (info.initialDelayMillis > 0) work.updateWork(request(plan, 0)).get()
                return
            }
            val sameClock = abs(now.origin() - data[clockOrigin]!!) < 60_000
            if (sameClock && data[dueAt] == due) {
                alarm.schedule(plan.id, due, resetAlarm)
                return
            }
        }
        arrange(next, now)
        if (info?.state == WorkInfo.State.ENQUEUED) work.cancelWorkById(plan.id).result.get()
    }

    override suspend fun update(settings: SchoolCheckSettings) = withContext(Dispatchers.IO) {
        scheduling.withLock {
            val data = store.data.first()
            // 设置没变时只重设闹钟，不能取消正在跑或等着重试的那次检查。
            if (data.checkSettings() == settings) return@withLock restore(data, resetAlarm = true)
            val previous = data.plan()
            val now = clock()
            arrange(settings.following(now), now) { it.saveSettings(settings) }
            if (previous != null) work.cancelWorkById(previous.id).result.get()
            Unit
        }
    }

    private fun SchoolCheckSettings.following(now: ZonedDateTime) =
        if (enabled) next(now.toLocalDateTime())?.let { CheckPlan(it) } else null

    private fun ZonedDateTime.origin() = toInstant().toEpochMilli() - SystemClock.elapsedRealtime()

    private fun CheckPlan.due(now: ZonedDateTime) =
        maxOf(time.atZone(now.zone).toInstant().toEpochMilli(), waitUntil ?: Long.MIN_VALUE)

    // 新任务有独立 ID，不用 REPLACE 取消仍在收尾的自己。先持久化，进程在入队前退出也能补排。
    private suspend fun arrange(plan: CheckPlan?, now: ZonedDateTime, save: (MutablePreferences) -> Unit = {}) {
        alarm.cancel()
        store.edit {
            save(it)
            it.savePlan(plan)
            if (plan != null) {
                it[dueAt] = plan.due(now)
                it[clockOrigin] = now.origin()
            }
        }
        if (plan == null) return
        val due = plan.due(now)
        val delay = (due - now.toInstant().toEpochMilli()).coerceAtLeast(0)
        if (delay > 0) alarm.schedule(plan.id, due, reset = false)
        work.enqueue(request(plan, delay)).result.get()
    }

    private fun request(plan: CheckPlan, delay: Long): OneTimeWorkRequest {
        val builder = OneTimeWorkRequestBuilder<SchoolCheckWorker>()
            .setId(plan.id)
            .setInputData(workDataOf(PLANNED to plan.time.toString()))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag(TAG).addTag(PLANNED)
        if (delay > 0) builder.setInitialDelay(delay, TimeUnit.MILLISECONDS)
        else if (Build.VERSION.SDK_INT >= 31) builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        return builder.build()
    }

    override fun runNow() {
        work.enqueueUniqueWork(IMMEDIATE, ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<SchoolCheckWorker>().addTag(TAG).addTag(IMMEDIATE).build())
    }

    internal suspend fun execute(
        context: Context,
        id: UUID,
        planned: LocalDateTime?,
        access: CampusAccess,
        foreground: suspend () -> Unit = {},
        tasks: (CampusLease) -> CheckTasks,
    ) = withContext(Dispatchers.IO) {
        // 等启动补排或设置更新提交完，再核对唤醒自己的任务是否仍是当前计划。
        val data = scheduling.withLock {
            val saved = store.data.first()
            if (planned != null) {
                if (saved.plan()?.id != id) return@withContext
                alarm.cancel()
            }
            saved
        }
        val settings = data.checkSettings()
        if (!settings.enabled) return@withContext
        val plan = if (planned == null) null else data.plan()
        val now = clock()
        if (plan != null && now.toInstant().toEpochMilli() < plan.due(now)) {
            scheduling.withLock {
                if (store.data.first().plan()?.id == id) arrange(plan.copy(id = UUID.randomUUID()), now)
            }
            return@withContext
        }
        if (planned != null && !settings.inWindow(planned, now.toLocalDateTime())) {
            advance(id, now)
            return@withContext
        }
        // 两种入口同时到达时合并为一次读取，落后的定时任务仍须接上下一次。
        if (!checking.tryLock()) {
            if (plan != null) advance(id, now)
            return@withContext
        }
        try {
            foreground()
            val report = runSchoolChecks(plan?.pending(settings) ?: settings, access, tasks)
            scheduling.withLock {
                if (plan != null && store.data.first().plan()?.id != id) return@withLock
                finish(context, settings, plan, report, clock())
            }
        } finally {
            checking.unlock()
        }
    }

    private suspend fun advance(id: UUID, now: ZonedDateTime) = scheduling.withLock {
        val data = store.data.first()
        if (data.plan()?.id == id) arrange(data.checkSettings().following(now), now)
    }

    private suspend fun finish(
        context: Context,
        settings: SchoolCheckSettings,
        plan: CheckPlan?,
        report: CheckReport,
        now: ZonedDateTime,
    ) {
        val time = now.toInstant().toEpochMilli()
        val limit = report.retryAtMillis
        if (plan != null && limit != null && report.actions.isEmpty()) {
            // 插件在登录之前挡下了这次请求，没有实际尝试，不消耗次数也不覆盖上次结果。
            arrange(plan.copy(id = UUID.randomUUID(), waitUntil = limit), now)
            return
        }
        val changes = plan?.changes ?: report.changes?.size
        val homework = plan?.homework ?: report.homework?.size
        val result = report.result(time).copy(scheduleChanges = changes ?: 0, newHomework = homework ?: 0)
        report.changes?.takeIf { it.isNotEmpty() }?.let { TimetableNotifications.notifyChanges(context, it) }
        report.homework?.takeIf { it.isNotEmpty() }?.let {
            TimetableNotifications.notifyHomeworkReminder(context, "有 ${it.size} 项新作业", it.take(8).joinToString("\n"), 73003)
        }
        val sent = report.notifyActions(store.data.first()[notified].orEmpty()) {
            TimetableNotifications.notifyCheckAction(context, it)
        }
        if (plan == null) {
            store.edit { it.saveResult(result, sent) }
            return
        }
        val attempt = plan.attempts + 1
        val progress = plan.copy(attempts = attempt, changes = changes, homework = homework)
        if (report.shouldRetry(attempt) && progress.pending(settings).enabled) {
            // WorkManager 不会将 Result.retry() 的下一轮作为加急作业。保留业务进度，每轮单独唤醒。
            val earliest = time + TimeUnit.MINUTES.toMillis(BACKOFF_MINUTES * attempt)
            arrange(progress.copy(id = UUID.randomUUID(), waitUntil = earliest), now) {
                it.saveResult(result, sent)
            }
            return
        }
        arrange(settings.following(now), now) { it.saveResult(result, sent) }
    }

    private companion object {
        val scheduling = Mutex()
        val checking = Mutex()
    }
}

class SchoolCheckWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun getForegroundInfo() = ForegroundInfo(
        73010, TimetableNotifications.checking(applicationContext), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
    )

    private suspend fun foreground() {
        try {
            // 有的系统（如 HyperOS）会在后台进程启动 20 秒后把它冻结，前台服务不会。
            setForeground(getForegroundInfo())
        } catch (_: IllegalStateException) {
            // 没有允许后台运行时，Android 12 起不让后台任务转前台，照常检查。
        }
    }

    override suspend fun doWork(): Result {
        val planned = inputData.getString(PLANNED)?.let(LocalDateTime::parse)
        if (planned == null && IMMEDIATE !in tags) return Result.success()
        val context = applicationContext
        val school = context.school
        // 学校不支持后台读取时没有开启入口，也就不会排到这里。
        val background = checkNotNull(school.background)
        AndroidSchoolChecks(context).execute(context, id, planned, CampusNetwork(context), ::foreground) {
            AndroidCheckTasks(context, school, background, it)
        }
        return Result.success()
    }
}
