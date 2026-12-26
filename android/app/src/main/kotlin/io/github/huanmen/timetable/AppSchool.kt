package io.github.huanmen.timetable

import android.content.Context
import io.github.huanmen.timetable.core.data.db.TimetableDatabase
import io.github.huanmen.timetable.core.data.repository.TimetableRepository
import io.github.huanmen.timetable.core.school.School

val Context.school: School get() = (applicationContext as TimetableApplication).school

internal fun Context.timetableRepository(database: TimetableDatabase) = TimetableRepository(database, school.periods, school::repair)
