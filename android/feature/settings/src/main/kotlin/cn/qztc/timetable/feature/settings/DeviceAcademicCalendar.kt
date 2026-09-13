package cn.qztc.timetable.feature.settings

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import cn.qztc.timetable.core.domain.calendar.AcademicDay
import cn.qztc.timetable.core.domain.calendar.AcademicDayKind
import cn.qztc.timetable.core.domain.calendar.PublicHolidayEventParser
import cn.qztc.timetable.core.domain.calendar.PublicHolidayCalendar
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** 只读取系统里已有的节假日/调休事件，不向系统日历写入。 */
object DeviceAcademicCalendar {
    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun read(context: Context, semesterId: String, first: LocalDate, last: LocalDate): Result<List<AcademicDay>> = runCatching {
        if (last.isBefore(first)) return@runCatching emptyList()
        check(hasPermission(context)) { "未授予读取日历权限" }
        val names = calendarNames(context)
        val days = mutableListOf<AcademicDay>()
        val zone = ZoneId.systemDefault()
        val startMillis = minOf(dateUtcMillis(first), first.atStartOfDay(zone).toInstant().toEpochMilli())
        val endMillis = maxOf(dateUtcMillis(last.plusDays(1)), last.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also { builder ->
            ContentUris.appendId(builder, startMillis)
            ContentUris.appendId(builder, endMillis)
        }.build()
        context.contentResolver.query(
            uri,
            arrayOf(
                CalendarContract.Instances.CALENDAR_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
            ),
            null,
            null,
            "${CalendarContract.Instances.BEGIN} ASC",
        )?.use { cursor ->
            val calendarIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
            val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
            val startIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
            val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
            val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
            while (cursor.moveToNext()) {
                val title = cursor.getString(titleIdx).orEmpty()
                val calendarName = names[cursor.getLong(calendarIdx)].orEmpty()
                val kind = PublicHolidayEventParser.classify(title, calendarName) ?: continue
                val allDay = cursor.getInt(allDayIdx) == 1
                val start = cursor.getLong(startIdx)
                val end = cursor.getLong(endIdx).takeIf { it > start } ?: (start + if (allDay) 86_400_000L else 0L)
                PublicHolidayCalendar.datesCovered(start, end, allDay, first, last, zone).forEach { date ->
                    days += AcademicDay(
                        id = AcademicDay.idFor(semesterId, date),
                        semesterId = semesterId,
                        date = date,
                        kind = kind,
                        name = PublicHolidayEventParser.displayName(title, kind),
                        useCurrentWeek = kind == AcademicDayKind.MAKEUP,
                        sourceWeekday = if (kind == AcademicDayKind.MAKEUP) PublicHolidayEventParser.sourceWeekday(title) else null,
                    )
                }
            }
        } ?: error("系统日历暂时无法读取")
        PublicHolidayCalendar.merge(emptyList(), days)
    }

    private fun calendarNames(context: Context): Map<Long, String> {
        val names = mutableMapOf<Long, String>()
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(
                CalendarContract.Calendars._ID,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                CalendarContract.Calendars.NAME,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
            val displayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
            val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.NAME)
            while (cursor.moveToNext()) {
                val label = cursor.getString(displayIdx).orEmpty().ifBlank { cursor.getString(nameIdx).orEmpty() }
                names[cursor.getLong(idIdx)] = label
            }
        }
        return names
    }

    private fun dateUtcMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}
