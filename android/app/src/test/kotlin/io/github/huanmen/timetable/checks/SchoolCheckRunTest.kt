package io.github.huanmen.timetable.checks

import io.github.huanmen.timetable.core.domain.study.HomeworkItem
import io.github.huanmen.timetable.core.school.SchoolAction
import io.github.huanmen.timetable.core.school.SchoolFailure
import android.webkit.HttpAuthHandler
import io.github.huanmen.timetable.core.campus.*
import java.time.LocalDateTime
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.*
import org.junit.Test

class SchoolCheckRunTest {
    internal class Fake : CampusAccess, CheckTasks {
        val events = mutableListOf<String>()
        val interruption = CompletableDeferred<CampusProblem>()
        var problem: CampusProblem? = null
        var schedule: suspend () -> List<String> = { listOf("语文 · 停课") }
        var assignments: suspend () -> List<String> = { listOf("数学 · 练习一") }
        override suspend fun acquire(mode: AccessMode): CampusLease {
            assertEquals(AccessMode.BACKGROUND, mode)
            events += "连接"
            problem?.let { throw CampusUnavailableException(it) }
            return object : CampusLease {
                override val interrupted = interruption
                override val http = OkHttpClient()
                override suspend fun prepareWeb() = Unit
                override fun answerProxyAuth(handler: HttpAuthHandler, host: String, realm: String) = false
                override fun close() { events += "释放" }
            }
        }
        override suspend fun changes(): List<String> {
            events += "停调课"
            return schedule()
        }
        override suspend fun homework(): List<String> {
            events += "作业"
            return assignments()
        }
        override suspend fun close() { events += "清理网页" }
        suspend fun check(changes: Boolean = true, homework: Boolean = true) =
            runSchoolChecks(SchoolCheckSettings(changes, homework), this) { this }
    }

    @Test fun `两项关闭时不连接且只开启一项时不读另一项`() = runTest {
        val fake = Fake()
        fake.check(false, false)
        assertTrue(fake.events.isEmpty())
        fake.check(true, false)
        assertEquals(listOf("连接", "停调课", "清理网页", "释放"), fake.events)
        fake.events.clear()
        fake.check(false, true)
        assertEquals(listOf("连接", "作业", "清理网页", "释放"), fake.events)
    }

    @Test fun `两项共用一次后台连接并在网页清理后释放`() = runTest {
        val fake = Fake()
        assertEquals(SchoolCheckResult(5, 1, 1), fake.check().result(5))
        assertEquals(listOf("连接", "停调课", "作业", "清理网页", "释放"), fake.events)
    }

    @Test fun `一项解析失败时另一项仍有结果且不显示原始异常`() = runTest {
        val first = Fake().apply { schedule = { error("https://example.invalid/?session=secret") } }
        assertEquals(SchoolCheckResult(1, 0, 1, "停调课读取失败"), first.check().result(1))
        val second = Fake().apply { assignments = { error("账号 123456789") } }
        assertEquals(SchoolCheckResult(1, 1, 0, "作业读取失败"), second.check().result(1))
        for (fake in listOf(first, second)) assertEquals("释放", fake.events.last())
    }

    @Test fun `取消时关闭网页并归还租约且不再检查第二项`() = runTest {
        val entered = CompletableDeferred<Unit>()
        val fake = Fake().apply { schedule = { entered.complete(Unit); awaitCancellation() } }
        val job = launch { fake.check() }
        entered.await()
        job.cancelAndJoin()
        assertEquals(listOf("连接", "停调课", "清理网页", "释放"), fake.events)
    }

    @Test fun `被挤下线立即结束两项查询且恢复连接前只通知一次`() = runTest {
        val fake = Fake().apply {
            schedule = { interruption.complete(CampusProblem.TakenOver); awaitCancellation() }
        }
        val report = fake.check()
        assertFalse(report.shouldRetry(1))
        assertEquals(listOf("连接", "停调课", "清理网页", "释放"), fake.events)
        var count = 0
        val sent = report.notifyActions(emptySet()) { count++; true }
        report.notifyActions(sent) { count++; true }
        assertEquals(1, count)
        assertTrue(Fake().check().notifyActions(sent) { true }.isEmpty())
    }

    @Test fun `两项一直未完成也在九分钟内释放连接`() = runTest {
        val fake = Fake().apply {
            schedule = { awaitCancellation() }
            assignments = { awaitCancellation() }
        }
        assertTrue(fake.check().problems.contains("检查超时"))
        assertEquals(540_000L, testScheduler.currentTime)
        assertEquals("释放", fake.events.last())
    }

    @Test fun `断网和限频及网关故障只记录简短原因`() {
        for (problem in listOf(CampusProblem.Offline, CampusProblem.TooFrequent(100), CampusProblem.PluginMissing,
            CampusProblem.GatewayProblem("secret"))) {
            val report = CheckReport().apply { campusFailure(problem) }
            assertFalse(report.result(1).failure!!.contains("secret"))
            report.notifyActions(emptySet()) { error("不应通知") }
        }
    }

    @Test fun `断网和读取失败最多尝试三次且空结果也代表该项已经查完`() = runTest {
        val offline = Fake().apply { problem = CampusProblem.Offline }.check()
        val partial = Fake().apply {
            schedule = { emptyList() }
            assignments = { throw SchoolFailure("作业读取失败") }
        }.check()
        assertEquals(emptyList<String>(), partial.changes)
        assertNull(partial.homework)
        for (report in listOf(offline, partial)) {
            assertTrue(report.shouldRetry(1))
            assertTrue(report.shouldRetry(2))
            assertFalse(report.shouldRetry(3))
        }
    }

    @Test fun `需要处理的账号验证码和插件问题不会自动重试`() = runTest {
        for (cause in listOf(CampusProblem.CredentialsMissing, CampusProblem.WrongPassword,
            CampusProblem.CaptchaRequired, CampusProblem.SmsNotProvided, CampusProblem.TakenOver,
            CampusProblem.PluginMissing, CampusProblem.Disconnected)) {
            assertFalse(Fake().apply { problem = cause }.check().shouldRetry(1))
        }
        val missing = Fake().apply { schedule = { throw SchoolFailure("请先导入课表", retryable = false) } }
        assertFalse(missing.check().shouldRetry(1))
    }

    @Test fun `第一次只建立基准随后只提醒新增且尚未过期的待交作业`() {
        val now = LocalDateTime.parse("2026-12-26T19:00")
        val old = HomeworkItem("a", "c", "t", "语文", "作业", "", "pending", "2026-12-27 19:00",
            "", "", "", "", "", emptyList(), "", "", "", "", null, "", true)
        val fresh = old.copy(id = "b")
        assertTrue(newHomework(null, listOf(old), now).isEmpty())
        val rows = listOf(old, fresh, old.copy(id = "c", deadline = "2026-12-26 18:59"),
            old.copy(id = "d", deadline = "2026-12-26 19:00"), old.copy(id = "e", status = "submitted"),
            old.copy(id = "f", archiveTerm = "上学期"))
        assertEquals(listOf(fresh), newHomework(listOf(old), rows, now))
        assertTrue(newHomework(rows, rows, now).isEmpty())
    }

    @Test fun `密码错误验证码和需要用户确认均不重试且同一原因在恢复前只提醒一次`() = runTest {
        for (action in listOf(SchoolAction.PASSWORD, SchoolAction.CAPTCHA, SchoolAction.CONFIRM, SchoolAction.ACCOUNT)) {
            var attempts = 0
            val fake = Fake().apply {
                schedule = { attempts++; throw SchoolFailure(action) }
            }
            var sent = emptySet<String>()
            var notifications = 0
            repeat(2) {
                val report = fake.check()
                assertFalse(report.shouldRetry(1))
                sent = report.notifyActions(sent) { notifications++; true }
                assertEquals(it + 1, attempts)
            }
            assertEquals(1, notifications)
            sent = Fake().check().notifyActions(sent) { true }
            fake.check().notifyActions(sent) { notifications++; true }
            assertEquals(2, notifications)
        }
    }
}
