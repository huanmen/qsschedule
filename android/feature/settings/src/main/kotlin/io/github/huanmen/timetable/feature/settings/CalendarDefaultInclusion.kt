package io.github.huanmen.timetable.feature.settings

import io.github.huanmen.timetable.core.domain.calendar.SchoolCalendarEvent
import io.github.huanmen.timetable.core.domain.calendar.SchoolCalendarEventType
import java.time.LocalDate

internal object CalendarDefaultInclusion {
    fun includes(event: SchoolCalendarEvent, enrollmentYear: Int?, today: LocalDate = LocalDate.now()): Boolean = when (event.type) {
        SchoolCalendarEventType.BREAK, SchoolCalendarEventType.SPORTS_MEETING -> true
        else -> false
    }
}
