package io.github.huanmen.timetable.checks

import android.content.Context
import io.github.huanmen.timetable.core.data.db.TimetableDatabase
import io.github.huanmen.timetable.core.data.repository.TimetableRepository
import io.github.huanmen.timetable.core.domain.model.ScheduleException
import io.github.huanmen.timetable.core.domain.model.Semester
import io.github.huanmen.timetable.core.domain.schedule.UpcomingScheduleChanges
import io.github.huanmen.timetable.core.school.School
import io.github.huanmen.timetable.core.school.SchoolAccount
import io.github.huanmen.timetable.core.school.SchoolFailure
import io.github.huanmen.timetable.core.school.SchoolReads
import io.github.huanmen.timetable.sync.ScheduleChangeInbox
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** 查当前学期还没应用、也还没过去的停调课。[save] 时写进收件箱，只返回这次新收到的。 */
internal suspend fun checkSchedule(
    context: Context,
    school: School,
    reads: SchoolReads,
    account: SchoolAccount,
    save: Boolean,
): List<ScheduleException> = withContext(Dispatchers.IO) {
    val database = TimetableDatabase.build(context)
    try {
        val repository = TimetableRepository(database, school.periods, school::repair)
        val term = Semester.forReminders(repository.semesters(), LocalDate.now())
            ?: throw SchoolFailure("请先导入当前学期课表", retryable = false)
        val notices = reads.changes(account, term)
        ensureActive()
        school.requireSameAccount(account)
        val current = repository.state(term.id)
        val periods = repository.periodScheme(term.id)?.periods.orEmpty()
        val now = LocalDateTime.now()
        // 和前台共用历史收件箱，但已经过去的停调课不发提醒。
        val incoming = UpcomingScheduleChanges.merge(term, current, notices, periods, now, includeExpired = true)
            .exceptions.filterNot { it in current.exceptions }
        val upcoming = incoming.filter { UpcomingScheduleChanges.isUpcoming(term, it, periods, now) }
        if (!save) return@withContext upcoming
        val inbox = ScheduleChangeInbox(context, term.id)
        val previous = inbox.read().associateBy { it.id }
        ensureActive()
        inbox.receive(incoming)
        val received = inbox.read().associateBy { it.id }
        upcoming.filter { received[it.id] != previous[it.id] }
    } finally {
        database.close()
    }
}

/** 查询途中用户换了账号，读到的就不是当前账号的数据，不能存。 */
internal fun School.requireSameAccount(account: SchoolAccount) {
    if (accounts.load()?.username != account.username) throw SchoolFailure("教务账号已变更", retryable = false)
}
