package io.github.huanmen.timetable.checks

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class CheckTimesTest {
    private val day = LocalDate.of(2026, 12, 31)
    private val tomorrow = day.plusDays(1)
    private val period = SchoolCheckSettings(firstDay = day, lastDay = tomorrow)

    @Test fun `每天定点包含首尾两天但不重复刚到的点且不依赖开关`() {
        val daily = period.copy(daily = true, at = LocalTime.of(8, 30))
        assertEquals(day.atTime(8, 30), daily.next(day.minusYears(1).atStartOfDay()))
        assertEquals(tomorrow.atTime(8, 30), daily.next(day.atTime(8, 30)))
        assertNull(daily.next(tomorrow.atTime(8, 30)))
        assertTrue(daily.inWindow(day.atTime(8, 30), day.atTime(23, 59)))
        assertFalse(daily.inWindow(day.atTime(8, 30), tomorrow.atStartOfDay()))
    }

    @Test fun `每个时段从起点重新计数且结束时刻也能运行`() {
        assertEquals(day.atTime(7, 0), period.next(day.atStartOfDay()))
        assertEquals(day.atTime(11, 0), period.next(day.atTime(7, 0)))
        assertEquals(day.atTime(23, 0), period.next(day.atTime(22, 59)))
        assertTrue(period.inWindow(day.atTime(23, 0), day.atTime(23, 0, 12)))
        assertEquals(tomorrow.atTime(7, 0), period.next(day.atTime(23, 0)))
        assertNull(period.next(tomorrow.atTime(23, 0)))
    }

    @Test fun `跨夜不借用首日前一晚却能跑完末日次晨`() {
        val night = period.copy(from = LocalTime.of(22, 30), until = LocalTime.of(6, 30))
        assertEquals(day.atTime(22, 30), night.next(day.atStartOfDay()))
        assertEquals(tomorrow.atTime(2, 30), night.next(day.atTime(22, 30)))
        val tail = tomorrow.plusDays(1)
        assertEquals(tail.atTime(6, 30), night.next(tail.atTime(3, 0)))
        assertNull(night.next(tail.atTime(6, 30)))
        assertTrue(night.inWindow(tomorrow.atTime(22, 30), tail.atTime(2, 0)))
        assertFalse(night.inWindow(day.atTime(22, 30), tomorrow.atTime(23, 0)))
        assertFalse(night.inWindow(tail.atTime(2, 30), tail.atTime(6, 31)))
    }

    @Test fun `全天相邻的首尾点只排一次且末日跑到次日同一时刻`() {
        val all = period.copy(until = period.from)
        assertEquals(tomorrow.atTime(3, 0), all.next(day.atTime(23, 0)))
        assertEquals(tomorrow.atTime(11, 0), all.next(tomorrow.atTime(7, 0)))
        val end = tomorrow.plusDays(1).atTime(7, 0)
        assertEquals(end, all.next(end.minusMinutes(1)))
        assertNull(all.next(end))
        assertFalse(all.inWindow(end, end.plusHours(2)))
    }

    @Test fun `时段放不下第二个点就等下一天且过期后不再排`() {
        val short = period.copy(until = LocalTime.of(8, 45))
        assertEquals(tomorrow.atTime(7, 0), short.next(day.atTime(7, 0)))
        assertNull(short.next(tomorrow.plusYears(1).atStartOfDay()))
    }
}
