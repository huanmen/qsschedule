package cn.qztc.timetable.feature.settings

import android.content.Context
import cn.qztc.timetable.core.domain.calendar.AcademicDay
import cn.qztc.timetable.core.domain.calendar.AcademicDayKind
import cn.qztc.timetable.core.domain.calendar.OfficialPublicHolidays
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

internal object OfficialHolidayApi {
    private const val ENDPOINT = "https://web.huanmen.com.cn/qztc/ditu/api/calendar/holidays"
    fun load(context: Context, years: List<Int>, semesterId: String): List<AcademicDay> = years.flatMap { year -> loadYear(context, year, semesterId) }

    private fun loadYear(context: Context, year: Int, semesterId: String): List<AcademicDay> = try {
        val cache = context.getSharedPreferences("official-holidays", Context.MODE_PRIVATE)
        val connection = URL("$ENDPOINT?year=$year").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000; connection.readTimeout = 8_000
            val body = if (connection.responseCode in 200..299) {
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.also { cache.edit().putString("year:$year", it).apply() }
            } else cache.getString("year:$year", null) ?: throw IllegalStateException("年度校历暂不可用（$year）")
            val root = JSONObject(body)
            root.getJSONArray("days").let { array -> (0 until array.length()).map { index ->
                val item=array.getJSONObject(index)
                AcademicDay("official:$year:${item.getString("date")}",semesterId,java.time.LocalDate.parse(item.getString("date")),
                    if(item.getString("kind")=="MAKEUP") AcademicDayKind.MAKEUP else AcademicDayKind.HOLIDAY,item.optString("name"),useCurrentWeek=item.getString("kind")=="MAKEUP")
            } }
        } finally { connection.disconnect() }
    } catch (error: Exception) {
        val fallback = OfficialPublicHolidays.inRange(java.time.LocalDate.of(year, 1, 1), java.time.LocalDate.of(year, 12, 31))
        if (fallback.isEmpty()) throw error
        fallback.map { it.copy(semesterId = semesterId, id = "official:$year:${it.date}") }
    }
}
