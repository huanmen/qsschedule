package io.github.huanmen.timetable.core.school

import io.github.huanmen.timetable.core.campus.CampusLease
import io.github.huanmen.timetable.core.domain.model.Semester
import io.github.huanmen.timetable.core.domain.schedule.TimetableState
import io.github.huanmen.timetable.core.domain.study.GradeRecord
import io.github.huanmen.timetable.core.domain.study.HomeworkBatch
import io.github.huanmen.timetable.core.domain.study.StudyProgress

/** 不弹界面的读取，给定时检查和插件用。校园网由调用方连好后交进来。 */
fun interface SchoolBackground {
    fun open(lease: CampusLease): SchoolReads
}

/**
 * 同一次登录里的一组读取，用完必须 [close]。
 *
 * 读不到就抛 [SchoolFailure]；需要用户动手时带上 [SchoolAction]，同一次里不再重复登录。
 */
interface SchoolReads {
    suspend fun changes(account: SchoolAccount, semester: Semester): TimetableState
    suspend fun homework(account: SchoolAccount): HomeworkBatch
    suspend fun grades(account: SchoolAccount): List<GradeRecord>
    suspend fun credits(account: SchoolAccount): StudyProgress
    suspend fun close()
}
