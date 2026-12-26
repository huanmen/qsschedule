package io.github.huanmen.timetable.checks

import androidx.datastore.preferences.core.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

private val schedule = booleanPreferencesKey("sync_enabled")
private val homework = booleanPreferencesKey("sync_homework_enabled")
private val interval = intPreferencesKey("sync_interval_hours")
private val daily = booleanPreferencesKey("sync_daily")
private val at = stringPreferencesKey("sync_at")
private val from = stringPreferencesKey("sync_from")
private val until = stringPreferencesKey("sync_until")
private val firstDay = stringPreferencesKey("sync_first_day")
private val lastDay = stringPreferencesKey("sync_last_day")

internal fun Preferences.checkSettings(): SchoolCheckSettings {
    val defaults = SchoolCheckSettings()
    val hours = this[interval] ?: defaults.intervalHours
    val oldDaily = this[daily] == null && hours == 24
    return SchoolCheckSettings(
        schedule = this[schedule] ?: false,
        homework = this[homework] ?: false,
        intervalHours = if (oldDaily) defaults.intervalHours else hours.coerceIn(1, 24),
        daily = this[daily] ?: oldDaily,
        at = this[at]?.let(LocalTime::parse) ?: defaults.at,
        from = this[from]?.let(LocalTime::parse) ?: defaults.from,
        until = this[until]?.let(LocalTime::parse) ?: defaults.until,
        firstDay = this[firstDay]?.let(LocalDate::parse),
        lastDay = this[lastDay]?.let(LocalDate::parse),
    )
}

internal fun MutablePreferences.saveSettings(settings: SchoolCheckSettings) {
    this[schedule] = settings.schedule
    this[homework] = settings.homework
    this[interval] = settings.intervalHours
    this[daily] = settings.daily
    this[at] = settings.at.toString()
    this[from] = settings.from.toString()
    this[until] = settings.until.toString()
    putOrRemove(firstDay, settings.firstDay?.toString())
    putOrRemove(lastDay, settings.lastDay?.toString())
}

private fun <T> MutablePreferences.putOrRemove(key: Preferences.Key<T>, value: T?) {
    if (value == null) remove(key) else this[key] = value
}

private val checkedAt = longPreferencesKey("school_checked_at")
private val changeCount = intPreferencesKey("school_changes")
private val homeworkCount = intPreferencesKey("school_new_homework")
private val failure = stringPreferencesKey("school_check_failure")
internal val notified = stringSetPreferencesKey("school_check_notified")

internal fun Preferences.checkResult() = this[checkedAt]?.let {
    SchoolCheckResult(it, this[changeCount] ?: 0, this[homeworkCount] ?: 0, this[failure])
}

internal fun MutablePreferences.saveResult(result: SchoolCheckResult, sent: Set<String>) {
    this[checkedAt] = result.atMillis
    this[changeCount] = result.scheduleChanges
    this[homeworkCount] = result.newHomework
    this[notified] = sent
    putOrRemove(failure, result.failure)
}

// 与 last 分开保存，立即检查可能在两次退避之间覆盖 last。
internal data class CheckPlan(
    val time: LocalDateTime,
    val id: UUID = UUID.randomUUID(),
    val attempts: Int = 0,
    val changes: Int? = null,
    val homework: Int? = null,
    val waitUntil: Long? = null,
) {
    fun pending(settings: SchoolCheckSettings) = settings.copy(
        schedule = settings.schedule && changes == null,
        homework = settings.homework && homework == null,
    )
}

private val workId = stringPreferencesKey("check_work_id")
private val planned = stringPreferencesKey("check_planned")
private val attempts = intPreferencesKey("check_attempts")
private val doneChanges = intPreferencesKey("check_done_changes")
private val doneHomework = intPreferencesKey("check_done_homework")
private val waitUntil = longPreferencesKey("check_wait_until")
internal val dueAt = longPreferencesKey("check_due_at")
internal val clockOrigin = longPreferencesKey("check_clock_origin")

internal fun Preferences.plan(): CheckPlan? = this[workId]?.let {
    CheckPlan(LocalDateTime.parse(this[planned]), UUID.fromString(it), this[attempts] ?: 0,
        this[doneChanges], this[doneHomework], this[waitUntil])
}

internal fun MutablePreferences.savePlan(plan: CheckPlan?) {
    putOrRemove(workId, plan?.id?.toString())
    putOrRemove(planned, plan?.time?.toString())
    putOrRemove(attempts, plan?.attempts)
    putOrRemove(doneChanges, plan?.changes)
    putOrRemove(doneHomework, plan?.homework)
    putOrRemove(waitUntil, plan?.waitUntil)
    if (plan == null) {
        remove(dueAt)
        remove(clockOrigin)
    }
}
