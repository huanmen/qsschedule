package io.github.huanmen.timetable.feature.settings

import android.content.Context
import io.github.huanmen.timetable.core.domain.calendar.SchoolCalendarResult
import io.github.huanmen.timetable.core.school.SchoolCalendarJson

/** 按学年存在本机的学校校历，读取失败时继续用上一份。 */
object SchoolCalendarStore {
    fun save(context: Context, schoolYear: String, calendar: SchoolCalendarResult) = preferences(context).edit()
        .putString("year:$schoolYear", SchoolCalendarJson.encode(calendar)).apply()

    /** 从官网读到的，记下时间，免得频繁重读。 */
    fun saveRead(context: Context, schoolYear: String, calendar: SchoolCalendarResult) {
        save(context, schoolYear, calendar)
        preferences(context).edit().putLong("fetched:$schoolYear", System.currentTimeMillis()).apply()
    }

    fun readAt(context: Context, schoolYear: String): Long = preferences(context).getLong("fetched:$schoolYear", 0L)

    fun cached(context: Context, schoolYear: String, semesterId: String): SchoolCalendarResult? = runCatching {
        preferences(context).getString("year:$schoolYear", null)?.let { SchoolCalendarJson.decode(it, schoolYear, semesterId) }
    }.getOrNull()

    private fun preferences(context: Context) = context.getSharedPreferences("school-calendar", Context.MODE_PRIVATE)
}
