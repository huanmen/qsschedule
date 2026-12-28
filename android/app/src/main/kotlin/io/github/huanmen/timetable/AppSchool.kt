package io.github.huanmen.timetable

import android.content.Context
import io.github.huanmen.timetable.campus.BuiltInCampus
import io.github.huanmen.timetable.core.data.db.TimetableDatabase
import io.github.huanmen.timetable.core.data.repository.TimetableRepository
import io.github.huanmen.timetable.core.school.School

val Context.school: School get() = (applicationContext as TimetableApplication).school

/** 学校系统在外网就能打开时为空。 */
internal val Context.campus: BuiltInCampus? get() = (applicationContext as TimetableApplication).campus

internal fun Context.timetableRepository(database: TimetableDatabase) = TimetableRepository(database, school.periods, school::repair)
