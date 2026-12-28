package io.github.huanmen.timetable.checks

import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow

/**
 * 定时到学校网站查停调课和新作业，有变化就通知。
 *
 * 属于 App 本体：没开 App 的校园网时，在校园 WiFi 下照样能查。
 */
interface SchoolChecks {
    val settings: Flow<SchoolCheckSettings>

    /** 最近一次检查的结果，还没查过则为 null。 */
    val last: Flow<SchoolCheckResult?>
    val running: Flow<Boolean>

    suspend fun update(settings: SchoolCheckSettings)

    /** 按当前设置马上查一次，不影响定时。 */
    fun runNow()
}

data class SchoolCheckSettings(
    val schedule: Boolean = false,
    val homework: Boolean = false,
    val intervalHours: Int = 4,
    /** true 为每天在 [at] 查一次，false 为在 [from] 到 [until] 之间每隔 [intervalHours] 小时查一次。 */
    val daily: Boolean = false,
    val at: LocalTime = LocalTime.of(8, 0),
    val from: LocalTime = LocalTime.of(7, 0),
    /** 不晚于 [from] 时表示次日，两者相同就是全天。 */
    val until: LocalTime = LocalTime.of(23, 0),
    /** 起止日期都含当天，null 为不限。 */
    val firstDay: LocalDate? = null,
    val lastDay: LocalDate? = null,
) {
    val enabled get() = schedule || homework
}

data class SchoolCheckResult(
    val atMillis: Long,
    /** 新发现的停调课数。 */
    val scheduleChanges: Int = 0,
    val newHomework: Int = 0,
    /** 没查成的原因，直接显示给用户，不含账号等隐私；null 表示查成了。 */
    val failure: String? = null,
)
