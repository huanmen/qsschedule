package cn.qztc.timetable.feature.settings

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import cn.qztc.timetable.core.domain.calendar.AcademicDayKind
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DeviceAcademicCalendarTest {
    private val first = LocalDate.of(2026, 10, 1)
    private fun millis(date: LocalDate) = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test fun `provider events import all holiday dates and explicit makeup without private noise`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.READ_CALENDAR)
        val provider = object : ContentProvider() {
            override fun onCreate() = true
            override fun getType(uri: Uri) = "vnd.android.cursor.dir/event"
            override fun insert(uri: Uri, values: ContentValues?) = error("Read only")
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = error("Read only")
            override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = error("Read only")
            override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
                if (uri == CalendarContract.Calendars.CONTENT_URI) {
                    return MatrixCursor(projection).apply { addRow(arrayOf(1L, "中国节假日", "holidays")) }
                }
                assertTrue(uri.path!!.contains("instances"))
                return MatrixCursor(projection).apply {
                    addRow(arrayOf(1L, "国庆节放假调休", millis(first), millis(first.plusDays(7)), 1))
                    addRow(arrayOf(1L, "测试会议", millis(first.plusDays(7)), millis(first.plusDays(8)), 1))
                    addRow(arrayOf(1L, "国庆调休补周四的课", millis(first.plusDays(9)), millis(first.plusDays(10)), 1))
                    addRow(arrayOf(1L, "国庆节", millis(first.plusDays(9)), millis(first.plusDays(10)), 1))
                }
            }
        }
        ShadowContentResolver.registerProviderInternal(CalendarContract.AUTHORITY, provider)
        val days = DeviceAcademicCalendar.read(context, "synthetic", first, first.plusDays(20)).getOrThrow()
        assertEquals(8, days.size)
        assertEquals(7, days.count { it.kind == AcademicDayKind.HOLIDAY })
        assertEquals(4, days.single { it.kind == AcademicDayKind.MAKEUP }.sourceWeekday)
        assertTrue(days.all { it.semesterId == "synthetic" })
    }

    @Test fun `denied permission fails instead of silently importing nothing`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).denyPermissions(Manifest.permission.READ_CALENDAR)
        assertTrue(DeviceAcademicCalendar.read(context, "synthetic", first, first.plusDays(1)).isFailure)
    }
}
