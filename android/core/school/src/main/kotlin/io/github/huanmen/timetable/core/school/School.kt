package io.github.huanmen.timetable.core.school

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import io.github.huanmen.timetable.core.domain.imports.ImportedTimetable
import io.github.huanmen.timetable.core.domain.model.Period
import io.github.huanmen.timetable.core.domain.model.Semester
import io.github.huanmen.timetable.core.domain.schedule.TimetableState
import io.github.huanmen.timetable.core.domain.study.GradeRecord
import io.github.huanmen.timetable.core.domain.study.HomeworkBatch
import io.github.huanmen.timetable.core.domain.study.StudyProgress

/**
 * 一所学校。接入新学校就是实现它，再交给 App。
 *
 * 没有的能力留空，对应入口不显示。
 */
interface School {
    /** 英文短名。本机缓存用它做前缀，发布后不要改。 */
    val id: String
    val name: String
    /** 学校默认作息。导入的课表自带作息时以课表为准。 */
    val periods: List<Period>
    val accounts: SchoolAccounts
    val timetable: TimetableImport
    /** 只有校园网里才打得开的地址，用来判断要不要连校园网。留空表示外网就能用。 */
    val campusProbe: String? get() = null

    val changes: SchoolReader<ImportedTimetable>? get() = null
    val homework: SchoolReader<HomeworkBatch>? get() = null
    val grades: SchoolReader<List<GradeRecord>>? get() = null
    val credits: SchoolReader<StudyProgress>? get() = null
    val creditAdvice: CreditAdvice? get() = null
    val background: SchoolBackground? get() = null
    val calendar: SchoolCalendarSource? get() = null
    val map: CampusMap? get() = null

    /** 旧版本把课表存错过时，在这里改正后再给界面用。 */
    fun repair(stored: TimetableState): TimetableState = stored
}

/** 用户的学校账号，只在本机保存。 */
data class SchoolAccount(val username: String, val password: String) {
    val configured: Boolean get() = username.isNotBlank() && password.isNotEmpty()
    override fun toString() = "SchoolAccount"
}

interface SchoolAccounts {
    fun load(): SchoolAccount?
    fun save(account: SchoolAccount)
    fun clear()
}

/** 一次读取的条件。[semester] 只有查停课调课时才有。 */
data class SchoolQuery(val account: SchoolAccount, val semester: Semester? = null)

/**
 * 读取一种学校数据。放进界面就开始读，离开界面就取消。
 *
 * 连接校园网、登录和验证码由实现自己处理，需要用户操作时可以直接弹出界面。
 */
fun interface SchoolReader<T> {
    @Composable fun Read(query: SchoolQuery, events: ReadEvents<T>)
}

/** 读取的进展。[completed] 和 [failed] 二选一，只来一次。 */
interface ReadEvents<T> {
    fun status(text: String)
    /** 已读到一部分，后面还有。 */
    suspend fun partial(value: T)
    suspend fun completed(value: T)
    fun failed(failure: SchoolFailure)
}

/** 学校自带的导入页，从登录到选学期都由它负责，读完交出课表。 */
fun interface TimetableImport {
    @Composable fun Page(kind: ImportKind, account: SchoolAccount?, events: ImportEvents)
}

enum class ImportKind {
    TIMETABLE,
    /** 只查停课调课。后台查询需要用户登录时，改用这个页面让用户自己完成。 */
    CHANGES,
}

interface ImportEvents {
    fun back()
    fun imported(timetable: ImportedTimetable)
    fun failed(failure: SchoolFailure)
    /** 用户在导入页里改了账号；为空表示清除。 */
    fun accountChanged(account: SchoolAccount?)
    /** 用户在导入页里截下的整页图，存进本机快照。 */
    suspend fun pageCaptured(image: Bitmap)
}

/** 学校对学分要求的解读，显示在学分页。 */
interface CreditAdvice {
    /** 学分卡片上的几行摘要；没有可说的就留空，解读入口也不显示。 */
    fun summary(progress: StudyProgress): List<String>
    @Composable fun Sheet(progress: StudyProgress, onDismiss: () -> Unit)
}
