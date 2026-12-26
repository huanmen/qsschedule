package io.github.huanmen.timetable.checks

import io.github.huanmen.timetable.core.school.SchoolAction
import io.github.huanmen.timetable.core.school.SchoolFailure
import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import io.github.huanmen.timetable.MainActivity
import io.github.huanmen.timetable.core.campus.CampusProblem
import org.robolectric.Shadows.shadowOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.test.core.app.ApplicationProvider
import androidx.work.*
import androidx.work.testing.WorkManagerTestInitHelper
import java.io.File
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class AndroidSchoolChecksTest {
    private lateinit var app: Application
    private val job = SupervisorJob()
    private lateinit var store: DataStore<Preferences>
    private lateinit var work: WorkManager
    private lateinit var checks: AndroidSchoolChecks
    private var now = ZonedDateTime.parse("2026-12-27T06:00:00+08:00")

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        work = WorkManager.getInstance(app)
        store = PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) {
            File(app.cacheDir, "checks.preferences_pb")
        }
        checks = restart()
    }

    @After fun tearDown() = runBlocking { job.cancelAndJoin() }

    private fun active(name: String) = work.getWorkInfosForUniqueWork(name).get().filterNot { it.state.isFinished }

    private fun restart() = AndroidSchoolChecks(store, work, SchoolCheckAlarm(app)) { now }
    private fun queued() = work.getWorkInfosByTag("school-checks-planned").get().filterNot { it.state.isFinished }
    private suspend fun current() = checkNotNull(store.data.first().plan())
    private suspend fun scheduled(fake: SchoolCheckRunTest.Fake) = scheduled(fake, current())

    /** 跑一次定时任务，返回这次之后是否还要为同一计划重试。 */
    private suspend fun scheduled(fake: SchoolCheckRunTest.Fake, plan: CheckPlan): Boolean {
        checks.execute(app, plan.id, plan.time, fake) { fake }
        val next = store.data.first().plan() ?: return false
        return next.time == plan.time && next.attempts > plan.attempts
    }

    private fun alarms() = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
        .filter { shadowOf(it.operation).savedIntent.action == SchoolCheckAlarm.ACTION }

    private suspend fun immediate(fake: SchoolCheckRunTest.Fake) =
        checks.execute(app, UUID.randomUUID(), null, fake) { fake }

    @Test fun `默认四小时且只开作业也会安排任务直至两项都关`() = runBlocking {
        assertEquals(SchoolCheckSettings(false, false, 4), checks.settings.first())
        assertNull(checks.last.first())
        assertFalse(checks.running.first())
        checks.update(SchoolCheckSettings(homework = true))
        val id = queued().single().id
        val day = now.toLocalDate()
        val changed = SchoolCheckSettings(schedule = true, homework = true, intervalHours = 8,
            from = LocalTime.of(10, 30), until = LocalTime.of(2, 30), at = LocalTime.NOON,
            firstDay = day.plusDays(1), lastDay = day.plusDays(7))
        checks.update(changed)
        val request = queued().single()
        assertNotEquals(id, request.id)
        assertEquals(day.plusDays(1).atTime(10, 30), current().time)
        assertEquals(NetworkType.CONNECTED, request.constraints.requiredNetworkType)
        assertEquals(TimeUnit.MINUTES.toMillis(28L * 60 + 30), request.initialDelayMillis)
        assertEquals(changed, AndroidSchoolChecks(store, work, SchoolCheckAlarm(app)).settings.first())
        checks.update(SchoolCheckSettings())
        assertTrue(queued().isEmpty())
        assertNull(store.data.first().plan())
        assertEquals(SchoolCheckSettings(), checks.settings.first())
    }

    @Test fun `后台结果保存后两条通知分别指向停调课和作业页`() = runBlocking {
        checks.update(SchoolCheckSettings(true, true))
        val fake = SchoolCheckRunTest.Fake()
        immediate(fake)
        val result = AndroidSchoolChecks(store, work, SchoolCheckAlarm(app)).last.first()!!
        assertEquals(1, result.scheduleChanges)
        assertEquals(1, result.newHomework)
        assertNull(result.failure)
        val notifications = app.getSystemService(NotificationManager::class.java).activeNotifications
        fun detail(extra: String): String {
            val notification = notifications.single {
                shadowOf(it.notification.contentIntent).savedIntent.getBooleanExtra(extra, false)
            }.notification
            return notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString()
        }
        assertEquals("语文 · 停课", detail(MainActivity.EXTRA_OPEN_CHANGES))
        assertEquals("数学 · 练习一", detail(MainActivity.EXTRA_OPEN_HOMEWORK))
    }

    @Test fun `密码错误提示被划掉后下次检查仍不再发且恢复后清空失败原因`() = runBlocking {
        checks.update(SchoolCheckSettings(schedule = true))
        val fake = SchoolCheckRunTest.Fake().apply {
            schedule = { throw SchoolFailure(SchoolAction.PASSWORD) }
        }
        val notifications = app.getSystemService(NotificationManager::class.java)
        immediate(fake)
        assertEquals(1, notifications.activeNotifications.size)
        assertEquals(SchoolAction.PASSWORD.instruction, checks.last.first()!!.failure)
        notifications.cancelAll()
        immediate(fake)
        assertTrue(notifications.activeNotifications.isEmpty())
        fake.schedule = { emptyList() }
        immediate(fake)
        assertNull(checks.last.first()!!.failure)
    }

    @Test fun `升级保留原停调课开关和间隔并只重建一次任务`() = runBlocking {
        store.edit {
            it[booleanPreferencesKey("sync_enabled")] = true
            it[intPreferencesKey("sync_interval_hours")] = 2
        }
        val names = listOf("school-checks-periodic")
        fun enqueue(name: String) {
            val delayed = OneTimeWorkRequestBuilder<SchoolCheckWorker>().setInitialDelay(1, TimeUnit.DAYS).build()
            work.enqueueUniqueWork(name, ExistingWorkPolicy.KEEP, delayed).result.get()
        }
        names.forEach(::enqueue)
        checks.migrate()
        assertEquals(SchoolCheckSettings(true, false, 2), checks.settings.first())
        names.forEach { assertTrue(active(it).isEmpty()) }
        assertEquals(1, queued().size)
        enqueue(names.first())
        restart().migrate()
        assertEquals(1, active(names.first()).size)
    }

    @Test fun `上版已迁移的二十四小时任务改为每天八点并取消旧周期任务`() = runBlocking {
        store.edit {
            it[booleanPreferencesKey("school_checks_migrated")] = true
            it[booleanPreferencesKey("sync_enabled")] = true
            it[intPreferencesKey("sync_interval_hours")] = 24
        }
        val old = PeriodicWorkRequestBuilder<SchoolCheckWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(1, TimeUnit.DAYS).build()
        work.enqueueUniquePeriodicWork("school-checks-periodic", ExistingPeriodicWorkPolicy.KEEP, old).result.get()
        checks.migrate()
        assertTrue(active("school-checks-periodic").isEmpty())
        assertEquals(SchoolCheckSettings(schedule = true, daily = true), checks.settings.first())
        assertEquals(4, store.data.first()[intPreferencesKey("sync_interval_hours")])
        assertEquals(now.toLocalDate().atTime(8, 0), current().time)
    }

    @Test fun `反复启动保留已排任务且任务丢失会补上原计划`() = runBlocking {
        checks.update(SchoolCheckSettings(schedule = true))
        val first = current()
        restart().migrate()
        assertEquals(first.id, queued().single().id)
        work.cancelWorkById(first.id).result.get()
        restart().migrate()
        assertNotEquals(first.id, queued().single().id)
        assertEquals(first.time, current().time)
    }

    @Test fun `已到点等网络时反复启动不会把任务推到下个时间点`() = runBlocking {
        checks.update(SchoolCheckSettings(schedule = true))
        val first = current()
        now = now.plusMinutes(75)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(75))
        repeat(2) { restart().migrate() }
        assertEquals(first, current())
        assertEquals(first.id, queued().single().id)
    }

    @Test fun `换时区后按当地时间重排原计划`() = runBlocking {
        checks.update(SchoolCheckSettings(schedule = true, daily = true))
        val first = current()
        now = now.withZoneSameInstant(java.time.ZoneOffset.ofHours(7))
        restart().migrate()
        assertNotEquals(first.id, queued().single().id)
        assertEquals(first.time, current().time)
        assertEquals(TimeUnit.HOURS.toMillis(3), queued().single().initialDelayMillis)
    }

    @Test fun `等到有网时只在原时段内补跑且跨日不补昨天的每日任务`() = runBlocking {
        val fake = SchoolCheckRunTest.Fake()
        checks.update(SchoolCheckSettings(schedule = true))
        now = now.plusDays(1).withHour(9)
        assertFalse(scheduled(fake))
        assertTrue(fake.events.isEmpty())
        assertEquals(now.toLocalDate().atTime(11, 0), current().time)
        checks.update(SchoolCheckSettings(schedule = true, daily = true, at = LocalTime.NOON))
        now = now.plusDays(1)
        assertFalse(scheduled(fake))
        assertTrue(fake.events.isEmpty())
        now = now.withHour(22)
        assertFalse(scheduled(fake))
        assertTrue("停调课" in fake.events)
    }

    @Test fun `末日的跨夜时段能补跑但重试超过结束时间就不再接入或续排`() = runBlocking {
        checks.update(SchoolCheckSettings(schedule = true, from = LocalTime.of(22, 0),
            until = LocalTime.of(2, 0), lastDay = now.toLocalDate()))
        val fake = SchoolCheckRunTest.Fake().apply { problem = CampusProblem.Offline }
        now = now.plusDays(1).withHour(1).withMinute(59)
        assertTrue(scheduled(fake))
        now = now.plusMinutes(2)
        assertFalse(scheduled(fake))
        assertEquals(listOf("连接"), fake.events)
        assertNull(store.data.first().plan())
        restart().migrate()
        assertNull(store.data.first().plan())
    }

    @Test fun `连续断网只执行三次然后排下一个正常时间点`() = runBlocking {
        checks.update(SchoolCheckSettings(schedule = true))
        val fake = SchoolCheckRunTest.Fake().apply { problem = CampusProblem.Offline }
        now = now.withHour(7)
        val first = current()
        assertTrue(scheduled(fake))
        now = now.plusMinutes(2)
        assertTrue(scheduled(fake))
        now = now.plusMinutes(4)
        assertFalse(scheduled(fake))
        assertEquals(3, fake.events.size)
        assertNotEquals(first.id, current().id)
        assertEquals(first.time.plusHours(4), current().time)
        assertFalse(scheduled(fake, first))
        assertEquals(3, fake.events.size)
    }

    @Test fun `重启后重试只查失败的作业且保留已通知的停调课数量`() = runBlocking {
        checks.update(SchoolCheckSettings(true, true))
        now = now.withHour(7)
        val fake = SchoolCheckRunTest.Fake().apply { assignments = { throw SchoolFailure("读取失败") } }
        assertTrue(scheduled(fake))
        val notices = app.getSystemService(NotificationManager::class.java)
        assertEquals(1, notices.activeNotifications.size)
        notices.cancelAll()
        val plan = current()
        immediate(SchoolCheckRunTest.Fake().apply { problem = CampusProblem.Offline })
        assertEquals(plan, current())
        checks = restart()
        checks.migrate()
        fake.assignments = { listOf("数学 · 练习一") }
        now = now.plusMinutes(2)
        assertFalse(scheduled(fake))
        assertEquals(1, fake.events.count { it == "停调课" })
        assertEquals(2, fake.events.count { it == "作业" })
        assertEquals(1, notices.activeNotifications.size)
        assertEquals(SchoolCheckResult(now.toInstant().toEpochMilli(), 1, 1), checks.last.first())
    }

    @Test fun `退避碰到插件限频改为等到允许登录且不消耗第三次机会`() = runBlocking {
        checks.update(SchoolCheckSettings(schedule = true))
        now = now.withHour(7)
        val fake = SchoolCheckRunTest.Fake().apply { problem = CampusProblem.Offline }
        assertTrue(scheduled(fake))
        now = now.plusMinutes(2)
        assertTrue(scheduled(fake))
        now = now.plusMinutes(4)
        val last = checks.last.first()
        val resume = now.plusMinutes(8)
        fake.problem = CampusProblem.TooFrequent(resume.toInstant().toEpochMilli())
        assertFalse(scheduled(fake))
        assertEquals(last, checks.last.first())
        val waiting = current()
        assertEquals(2, waiting.attempts)
        assertEquals(TimeUnit.MINUTES.toMillis(8), work.getWorkInfoById(waiting.id).get()!!.initialDelayMillis)
        now = resume
        fake.problem = null
        assertFalse(scheduled(fake))
        assertEquals(1, checks.last.first()!!.scheduleChanges)
    }

    @Test fun `立即检查不看日期也不重试或改变定时计划`() = runBlocking {
        checks.update(SchoolCheckSettings(homework = true, firstDay = now.toLocalDate().plusDays(3)))
        val plan = current()
        val fake = SchoolCheckRunTest.Fake().apply { problem = CampusProblem.Offline }
        immediate(fake)
        assertEquals(listOf("连接"), fake.events)
        assertEquals(plan, current())
        assertEquals(plan.id, queued().single().id)
    }

    @Test fun `定时任务撞上立即检查仍然排下一次且只读一次`() = runBlocking {
        checks.update(SchoolCheckSettings(schedule = true))
        now = now.withHour(7)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val fake = SchoolCheckRunTest.Fake().apply { schedule = { started.complete(Unit); release.await(); emptyList() } }
        val manual = async { immediate(fake) }
        started.await()
        try {
            assertFalse(scheduled(fake))
            assertEquals(now.toLocalDate().atTime(11, 0), current().time)
        } finally {
            release.complete(Unit)
        }
        manual.await()
        assertEquals(1, fake.events.count { it == "连接" })
    }

    @Test fun `始终只有一个准点闹钟且改设置或关闭后旧闹钟作废`() = runBlocking {
        checks.update(SchoolCheckSettings(schedule = true, daily = true))
        val first = current()
        repeat(2) { restart().migrate() }
        assertEquals(now.withHour(8).toInstant().toEpochMilli(), alarms().single().triggerAtMs)

        checks.update(SchoolCheckSettings(schedule = true, daily = true, at = LocalTime.of(9, 30)))
        assertEquals(now.withHour(9).withMinute(30).toInstant().toEpochMilli(), alarms().single().triggerAtMs)
        val second = queued().single()
        checks.wake(first.id.toString())
        assertEquals(second.id, queued().single().id)
        assertEquals(second.initialDelayMillis, queued().single().initialDelayMillis)

        checks.update(SchoolCheckSettings())
        assertTrue(alarms().isEmpty())
    }

    @Test fun `闹钟到点后同一条任务立即可跑且重复唤醒不会多跑`() = runBlocking {
        checks.update(SchoolCheckSettings(schedule = true, daily = true))
        val plan = current()
        now = now.withHour(8)
        ShadowSystemClock.advanceBy(Duration.ofHours(2))
        repeat(2) { checks.wake(plan.id.toString()) }
        assertEquals(plan.id, queued().single().id)
        assertEquals(0, queued().single().initialDelayMillis)
        assertTrue(alarms().isEmpty())
    }

    @Test fun `原样再存一次设置不会丢掉等着重试的检查`() = runBlocking {
        val settings = SchoolCheckSettings(schedule = true, daily = true)
        checks.update(settings)
        now = now.withHour(8)
        assertTrue(scheduled(SchoolCheckRunTest.Fake().apply { problem = CampusProblem.Offline }))
        val waiting = current()
        checks.update(settings)
        assertEquals(waiting, current())
        assertTrue(queued().any { it.id == waiting.id })
        assertEquals(1, alarms().size)
    }

    @Test fun `重试也按两分钟后的闹钟唤醒`() = runBlocking {
        checks.update(SchoolCheckSettings(schedule = true, daily = true))
        now = now.withHour(8)
        assertTrue(scheduled(SchoolCheckRunTest.Fake().apply { problem = CampusProblem.Offline }))
        assertEquals(now.plusMinutes(2).toInstant().toEpochMilli(), alarms().single().triggerAtMs)
    }
}
