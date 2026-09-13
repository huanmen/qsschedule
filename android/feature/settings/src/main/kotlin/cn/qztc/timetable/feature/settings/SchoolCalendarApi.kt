package cn.qztc.timetable.feature.settings

import android.content.Context
import cn.qztc.timetable.core.domain.calendar.AcademicDay
import cn.qztc.timetable.core.domain.calendar.AcademicDayKind
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import org.json.JSONObject

internal data class SchoolCalendarResult(
    val days: List<AcademicDay>,
    val firstSemesterStart: LocalDate?,
    val secondSemesterStart: LocalDate?,
)

internal object SchoolCalendarApi {
    private const val ENDPOINT = "https://web.huanmen.com.cn/qztc/ditu/api/calendar/school"

    fun load(context: Context, schoolYear: String, semesterId: String): SchoolCalendarResult {
        val prefs = context.getSharedPreferences("school-calendar", Context.MODE_PRIVATE)
        val key = "year:$schoolYear"
        val body = runCatching {
            val connection = URL("$ENDPOINT?schoolYear=$schoolYear").openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 8_000; connection.readTimeout = 8_000
                if (connection.responseCode !in 200..299) error("学校校历尚未同步")
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.also { prefs.edit().putString(key, it).apply() }
            } finally { connection.disconnect() }
        }.getOrElse { prefs.getString(key, null) ?: throw it }
        val root = JSONObject(body)
        val semester = root.optJSONObject("semester")
        fun start(name: String) = semester?.optJSONObject(name)?.optString("startDate")?.takeIf { it.isNotBlank() }?.let(LocalDate::parse)
        val dayArray = root.optJSONArray("days") ?: org.json.JSONArray()
        val days = (0 until dayArray.length()).map { index ->
            val item = dayArray.getJSONObject(index)
            AcademicDay("school:$schoolYear:${item.getString("date")}", semesterId, LocalDate.parse(item.getString("date")),
                if (item.optString("kind") == "MAKEUP") AcademicDayKind.MAKEUP else AcademicDayKind.HOLIDAY, item.optString("name"),
                useCurrentWeek = item.optString("kind") == "MAKEUP")
        }
        return SchoolCalendarResult(days, start("first"), start("second"))
    }
}
