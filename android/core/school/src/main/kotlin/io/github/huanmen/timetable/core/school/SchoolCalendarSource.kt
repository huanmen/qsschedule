package io.github.huanmen.timetable.core.school

import android.content.Context
import io.github.huanmen.timetable.core.domain.calendar.AcademicDay
import io.github.huanmen.timetable.core.domain.calendar.AcademicDayKind
import io.github.huanmen.timetable.core.domain.calendar.SchoolCalendarEvent
import io.github.huanmen.timetable.core.domain.calendar.SchoolCalendarEventType
import io.github.huanmen.timetable.core.domain.calendar.SchoolCalendarResult
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/** 学校校历从哪里来。学年写成 `2026-2027`。 */
interface SchoolCalendarSource {
    /** 用户点刷新时读学校官网，需要网页时用 [context] 打开。 */
    suspend fun read(context: Context, schoolYear: String): SchoolCalendarResult
    /** 后台补齐校历用的现成数据，没有就留空。 */
    suspend fun preset(schoolYear: String): SchoolCalendarResult? = null
}

/** 校历的 JSON 写法，本机缓存用它；自己架服务器提供校历时也可以直接用。 */
object SchoolCalendarJson {
    fun encode(calendar: SchoolCalendarResult): String {
        fun range(start: LocalDate?, end: LocalDate?) = JSONObject().put("startDate", start?.toString()).put("endDate", end?.toString())
        return JSONObject()
            .put("schoolYear", calendar.schoolYear).put("sourceUrl", calendar.sourceUrl).put("pdfUrl", calendar.pdfUrl)
            .put("semester", JSONObject()
                .put("first", range(calendar.firstSemesterStart, calendar.firstSemesterEnd))
                .put("second", range(calendar.secondSemesterStart, calendar.secondSemesterEnd)))
            .put("days", JSONArray(calendar.days.map {
                JSONObject().put("date", it.date.toString()).put("kind", it.kind.name).put("name", it.name)
            }))
            .put("events", JSONArray(calendar.events.map {
                JSONObject().put("id", it.id).put("schoolYear", it.schoolYear).put("semesterLabel", it.semesterLabel)
                    .put("type", it.type.name).put("name", it.name).put("startDate", it.startDate.toString())
                    .put("endDate", it.endDate?.toString()).put("detail", it.detail)
            }))
            .toString()
    }

    fun decode(body: String, schoolYear: String, semesterId: String = ""): SchoolCalendarResult {
        val root = JSONObject(body)
        require(root.optString("schoolYear") == schoolYear) { "校历学年不匹配，已保留上次结果" }
        val semester = root.optJSONObject("semester")
        fun date(half: String, edge: String) = semester?.optJSONObject(half)?.date(edge)
        return SchoolCalendarResult(
            days = root.objects("days").map { item ->
                val makeup = item.optString("kind") == "MAKEUP"
                AcademicDay("school:$schoolYear:${item.getString("date")}", semesterId, LocalDate.parse(item.getString("date")),
                    if (makeup) AcademicDayKind.MAKEUP else AcademicDayKind.HOLIDAY, item.optString("name"), useCurrentWeek = makeup)
            },
            firstSemesterStart = date("first", "startDate"),
            secondSemesterStart = date("second", "startDate"),
            firstSemesterEnd = date("first", "endDate"),
            secondSemesterEnd = date("second", "endDate"),
            sourceUrl = root.optString("sourceUrl").ifBlank { null },
            pdfUrl = root.optString("pdfUrl").ifBlank { null },
            schoolYear = schoolYear,
            events = root.objects("events").mapIndexedNotNull { index, item ->
                SchoolCalendarEvent(
                    id = item.optString("id", "school-event:$schoolYear:$index"),
                    schoolYear = item.optString("schoolYear", schoolYear),
                    semesterLabel = item.optString("semesterLabel"),
                    type = SchoolCalendarEventType.entries.firstOrNull { it.name == item.optString("type") } ?: SchoolCalendarEventType.OTHER,
                    name = item.optString("name", "校历安排"),
                    startDate = item.date("startDate") ?: return@mapIndexedNotNull null,
                    endDate = item.date("endDate"),
                    detail = item.optString("detail"),
                )
            },
        )
    }

    private fun JSONObject.date(name: String): LocalDate? = optString(name).ifBlank { null }?.let(LocalDate::parse)

    private fun JSONObject.objects(name: String): List<JSONObject> =
        optJSONArray(name)?.let { array -> List(array.length(), array::getJSONObject) }.orEmpty()
}
