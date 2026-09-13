package cn.qztc.timetable.core.domain.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PublicHolidayEventParserTest {
    @Test
    fun `classifies national holidays and makeup days from titles`() {
        assertEquals(AcademicDayKind.HOLIDAY, PublicHolidayEventParser.classify("国庆节"))
        assertEquals(AcademicDayKind.HOLIDAY, PublicHolidayEventParser.classify("中秋放假"))
        assertEquals(AcademicDayKind.MAKEUP, PublicHolidayEventParser.classify("国庆调休"))
        assertEquals(AcademicDayKind.MAKEUP, PublicHolidayEventParser.classify("补班"))
    }

    @Test
    fun `accepts unnamed all-day events on a holiday calendar`() {
        assertEquals(
            AcademicDayKind.HOLIDAY,
            PublicHolidayEventParser.classify("休", "中国节假日"),
        )
        assertEquals(
            AcademicDayKind.HOLIDAY,
            PublicHolidayEventParser.classify("Holiday", "Holidays in China"),
        )
    }

    @Test
    fun `ignores personal calendar noise`() {
        assertNull(PublicHolidayEventParser.classify("妈妈生日"))
        assertNull(PublicHolidayEventParser.classify("项目会议", "节假日"))
        assertNull(PublicHolidayEventParser.classify("加班", "节假日"))
    }
}
