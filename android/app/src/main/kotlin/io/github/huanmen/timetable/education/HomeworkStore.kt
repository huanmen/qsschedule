package io.github.huanmen.timetable.education

import android.content.Context
import io.github.huanmen.timetable.core.domain.study.HomeworkAttachment
import io.github.huanmen.timetable.core.domain.study.HomeworkBatch
import io.github.huanmen.timetable.core.domain.study.HomeworkCourse
import io.github.huanmen.timetable.core.domain.study.HomeworkItem
import java.net.URI
import java.net.URISyntaxException
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal data class HomeworkRecords(val items: List<HomeworkItem>, val courses: List<HomeworkCourse>, val savedAt: Long) {
    val courseNames: List<String>
        get() = (courses.map { it.name } + items.map { it.courseName }).filter(String::isNotBlank).distinct()

    /** 缺详情的新记录只更新状态，已读过的详情留着。 */
    fun mergedWith(batch: HomeworkBatch, now: Long): HomeworkRecords {
        val merged = items.associateByTo(linkedMapOf()) { it.id }
        batch.items.forEach { fresh ->
            val old = merged[fresh.id]
            merged[fresh.id] = if (old?.detailComplete == true) old.refreshedBy(fresh) else fresh
        }
        val names = (courses + batch.courses).associateByTo(linkedMapOf()) { it.id }
        return HomeworkRecords(merged.values.toList(), names.values.toList(), now)
    }

    companion object {
        val EMPTY = HomeworkRecords(emptyList(), emptyList(), 0L)
    }
}

/** 本机记录按账号分开时用它做键，不留下账号原文。 */
internal fun accountKey(username: String): String = MessageDigest.getInstance("SHA-256").digest(username.trim().toByteArray())
    .joinToString("") { "%02x".format(it) }

/** 只存业务结果，按账号分开；登录信息不进这里。 */
internal class HomeworkStore(context: Context, username: String) {
    private val appContext = context.applicationContext
    private val preferences = preferences(context)
    val key = accountKey(username)

    /** 从没读过时为空。 */
    fun load(): HomeworkRecords? = load(preferences.getString(key, null))

    fun mergeAndSave(batch: HomeworkBatch): HomeworkRecords {
        val records = (load() ?: HomeworkRecords.EMPTY).mergedWith(batch, System.currentTimeMillis())
        preferences.edit().putString(key, HomeworkCodec.encode(records)).apply()
        val items = records.items.associateBy { homeworkCalendarId(key, it.id) }
        val agenda = AcademicAgendaStore(appContext)
        agenda.save(agenda.read().map { entry -> items[entry.id]?.let { item ->
            entry.copy(date = item.deadlineDate?.toLocalDate() ?: entry.date, time = item.deadlineDate?.toLocalTime() ?: entry.time,
                stage = "作业截止 · ${item.label()}")
        } ?: entry })
        HomeworkReminderScheduler.activate(appContext, key)
        return records
    }

    companion object {
        private fun preferences(context: Context) = context.getSharedPreferences("homework-results", Context.MODE_PRIVATE)

        /** 提醒只记得 [HomeworkStore.key]，不知道账号。 */
        fun itemsOf(context: Context, key: String): List<HomeworkItem> =
            load(preferences(context).getString(key, null))?.items.orEmpty()

        private fun load(text: String?): HomeworkRecords? = text?.let {
            try {
                HomeworkCodec.decode(it)
            } catch (_: JSONException) {
                null
            }
        }
    }
}

/** 字段名沿用旧版本，升级后原来的记录还能读。 */
internal object HomeworkCodec {
    fun encode(records: HomeworkRecords): String = JSONObject()
        .put("rows", JSONArray(records.items.map(::row)))
        .put("courses", JSONArray(records.courses.map { JSONObject().put("id", it.id).put("name", it.name) }))
        .put("savedAt", records.savedAt)
        .toString()

    fun decode(text: String): HomeworkRecords {
        val root = JSONObject(text)
        return HomeworkRecords(
            root.objects("rows").map(::item),
            root.objects("courses").map { HomeworkCourse(it.optString("id"), it.optString("name")) },
            root.optLong("savedAt"),
        )
    }

    private fun row(item: HomeworkItem) = JSONObject()
        .put("id", item.id).put("courseId", item.courseId).put("taskId", item.taskId)
        .put("courseName", item.courseName).put("title", item.title).put("publisher", item.publisher)
        .put("status", item.status).put("deadline", item.deadline).put("startAt", item.startAt)
        .put("submittedAt", item.submittedAt).put("grade", item.grade).put("fullMark", item.fullMark)
        .put("content", item.content)
        .put("attachments", JSONArray(item.attachments.map { JSONObject().put("name", it.name).put("url", it.url) }))
        .put("targets", item.targets).put("reviewMethod", item.reviewMethod)
        .put("reviewStart", item.reviewStart).put("reviewEnd", item.reviewEnd)
        .put("multiSubmit", item.multiSubmit ?: JSONObject.NULL).put("detailUrl", item.detailUrl)
        .put("detailComplete", item.detailComplete).put("archiveTerm", item.archiveTerm)
        .put("submissionContent", item.submissionContent).put("feedback", item.feedback)
        .put("archiveLabel", item.archiveLabel)

    private fun item(row: JSONObject): HomeworkItem {
        // 旧记录里没有的字段可能存成 JSON null。
        fun field(name: String) = if (row.isNull(name)) "" else row.optString(name)
        return HomeworkItem(
            id = row.getString("id"), courseId = field("courseId"), taskId = field("taskId"),
            courseName = field("courseName"), title = field("title"), publisher = field("publisher"),
            status = field("status"), deadline = field("deadline"), startAt = field("startAt"),
            submittedAt = field("submittedAt"), grade = field("grade"), fullMark = field("fullMark"),
            content = field("content"),
            attachments = row.objects("attachments").map { HomeworkAttachment(it.optString("name"), it.optString("url")) },
            targets = field("targets"), reviewMethod = field("reviewMethod"),
            reviewStart = field("reviewStart"), reviewEnd = field("reviewEnd"),
            multiSubmit = if (row.isNull("multiSubmit")) null else row.optBoolean("multiSubmit"),
            detailUrl = field("detailUrl"), detailComplete = row.optBoolean("detailComplete"),
            archiveTerm = field("archiveTerm"), submissionContent = field("submissionContent"),
            feedback = field("feedback"), archiveLabel = field("archiveLabel"),
        )
    }

    private fun JSONObject.objects(name: String): List<JSONObject> =
        optJSONArray(name)?.let { array -> List(array.length()) { array.getJSONObject(it) } }.orEmpty()
}

/** 作业里的链接只用浏览器打开普通 https 网页。 */
internal fun opensInBrowser(url: String): Boolean = try {
    val uri = URI(url)
    uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.port in listOf(-1, 443)
} catch (_: URISyntaxException) {
    false
}
