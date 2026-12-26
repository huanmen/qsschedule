package io.github.huanmen.timetable.checks

import io.github.huanmen.timetable.core.domain.study.HomeworkItem
import io.github.huanmen.timetable.core.school.School
import io.github.huanmen.timetable.core.school.SchoolAccount
import io.github.huanmen.timetable.core.school.SchoolAction
import io.github.huanmen.timetable.core.school.SchoolBackground
import io.github.huanmen.timetable.core.school.SchoolFailure
import android.content.Context
import io.github.huanmen.timetable.core.campus.*
import io.github.huanmen.timetable.core.domain.model.ExceptionType
import io.github.huanmen.timetable.education.*
import java.time.LocalDateTime
import kotlinx.coroutines.*

internal suspend fun <T> withBackgroundLease(access: CampusAccess, block: suspend (CampusLease) -> T): T =
    access.acquire(AccessMode.BACKGROUND).use { lease ->
        coroutineScope {
            val monitor = launch(start = CoroutineStart.UNDISPATCHED) {
                throw CampusUnavailableException(lease.interrupted.await())
            }
            try {
                ensureActive()
                block(lease)
            } finally {
                monitor.cancel()
            }
        }
    }

internal interface CheckTasks {
    suspend fun changes(): List<String>
    suspend fun homework(): List<String>
    suspend fun close()
}

internal class AndroidCheckTasks(
    private val context: Context,
    private val school: School,
    background: SchoolBackground,
    lease: CampusLease,
) : CheckTasks {
    private val reads = background.open(lease)

    private fun account(): SchoolAccount = school.accounts.load() ?: throw SchoolFailure(SchoolAction.ACCOUNT)

    override suspend fun changes() = checkSchedule(context, school, reads, account(), save = true).map {
        val type = if (it.type == ExceptionType.CANCEL) "停课" else "调课"
        "${it.courseName.orEmpty()} · $type"
    }

    override suspend fun homework(): List<String> {
        val account = account()
        val batch = reads.homework(account)
        // 缺少归档或单项详情时，仍可核对完整作业列表，合并时保留原来的详情。
        if (!batch.complete) throw SchoolFailure("作业未读取完整，已保留上次记录")
        val store = HomeworkStore(context, account.username)
        val previous = store.load()?.items
        currentCoroutineContext().ensureActive()
        school.requireSameAccount(account)
        store.mergeAndSave(batch)
        return newHomework(previous, batch.items, LocalDateTime.now()).map { "${it.courseName} · ${it.title}" }
    }

    override suspend fun close() = withContext(NonCancellable) { reads.close() }
}

internal fun newHomework(previous: List<HomeworkItem>?, incoming: List<HomeworkItem>, now: LocalDateTime): List<HomeworkItem> {
    if (previous == null) return emptyList()
    val known = previous.mapTo(mutableSetOf()) { it.id }
    return incoming.filter { it.id !in known && it.needsSubmission(now) &&
        (it.deadline.isBlank() || it.deadlineDate?.isAfter(now) == true) }
}

internal class CheckReport {
    // null 表示没查成；空列表表示已经查完且没有新增，重试时也要跳过。
    var changes: List<String>? = null
    var homework: List<String>? = null
    val problems = linkedSetOf<String>()
    val actions = linkedMapOf<String, String>()
    var connected = false
    val schoolSucceeded get() = changes != null || homework != null
    private var retryable = true
    var retryAtMillis: Long? = null
        private set

    fun shouldRetry(attempt: Int) =
        attempt < 3 && problems.isNotEmpty() && actions.isEmpty() && retryAtMillis == null && retryable

    fun result(now: Long) = SchoolCheckResult(now, changes.orEmpty().size, homework.orEmpty().size,
        problems.takeIf { it.isNotEmpty() }?.joinToString("；"))

    fun campusFailure(problem: CampusProblem) {
        val text = problem.text()
        problems += if (problem == CampusProblem.PluginMissing) "请连接校园 WiFi 或安装校园网插件" else text.title
        when (problem) {
            CampusProblem.CredentialsMissing, CampusProblem.WrongPassword, CampusProblem.CaptchaRequired,
            CampusProblem.TakenOver -> actions["campus:$problem"] = text.title + "。" + text.detail
            is CampusProblem.TooFrequent -> retryAtMillis = problem.retryAtMillis
            CampusProblem.Offline, is CampusProblem.GatewayProblem -> Unit
            CampusProblem.PluginMissing, CampusProblem.SmsNotProvided, CampusProblem.Disconnected -> retryable = false
        }
    }

    suspend fun query(label: String, timeout: Long, load: suspend () -> List<String>): List<String>? {
        try {
            val rows = withTimeoutOrNull(timeout) { load() }
            if (rows != null) return rows
            problems += "${label}查询超时"
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: CampusUnavailableException) {
            throw failure
        } catch (failure: SchoolFailure) {
            problems += failure.message.orEmpty()
            if (!failure.retryable) retryable = false
            failure.action?.let { actions["school:$it"] = it.instruction }
        } catch (_: Exception) {
            problems += "${label}读取失败"
        }
        return null
    }
}

internal suspend fun runSchoolChecks(
    settings: SchoolCheckSettings,
    access: CampusAccess,
    tasks: (CampusLease) -> CheckTasks,
): CheckReport {
    val report = CheckReport()
    if (!settings.enabled) return report
    try {
        val finished = withTimeoutOrNull(540_000) {
            withBackgroundLease(access) { lease ->
                report.connected = true
                val queries = tasks(lease)
                try {
                    if (settings.schedule) report.changes = report.query("停调课", 100_000, queries::changes)
                    currentCoroutineContext().ensureActive()
                    if (settings.homework) report.homework = report.query("作业", 480_000, queries::homework)
                    Unit
                } finally {
                    queries.close()
                }
            }
        }
        if (finished == null) report.problems += "检查超时"
    } catch (failure: CampusUnavailableException) {
        report.campusFailure(failure.problem)
    }
    return report
}

internal fun CheckReport.notifyActions(previous: Set<String>, notify: (String) -> Boolean): Set<String> {
    val schoolAction = actions.keys.any { it.startsWith("school:") }
    val sent = previous.filterTo(mutableSetOf()) {
        if (it.startsWith("campus:")) !connected || it in actions else !schoolSucceeded || schoolAction
    }
    actions.forEach { (reason, instruction) ->
        if (reason !in sent && notify(instruction)) sent += reason
    }
    return sent
}
