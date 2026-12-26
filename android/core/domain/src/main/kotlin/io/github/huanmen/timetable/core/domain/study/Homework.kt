package io.github.huanmen.timetable.core.domain.study

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class HomeworkAttachment(val name: String, val url: String)
data class HomeworkItem(
    val id: String, val courseId: String, val taskId: String, val courseName: String, val title: String,
    val publisher: String, val status: String, val deadline: String, val startAt: String,
    val submittedAt: String, val grade: String, val fullMark: String, val content: String,
    val attachments: List<HomeworkAttachment>, val targets: String, val reviewMethod: String,
    val reviewStart: String, val reviewEnd: String, val multiSubmit: Boolean?, val detailUrl: String,
    val detailComplete: Boolean,
    val archiveTerm: String = "", val submissionContent: String = "", val feedback: String = "", val archiveLabel: String = "",
) {
    fun needsSubmission(now: LocalDateTime = LocalDateTime.now()): Boolean =
        status in setOf("pending", "returned") && archiveTerm.isBlank() && deadlineDate?.isBefore(now) != true
    fun refreshedBy(incoming: HomeworkItem): HomeworkItem = if (incoming.detailComplete) incoming else incoming.copy(
        content = content, attachments = attachments, targets = targets, reviewMethod = reviewMethod,
        reviewStart = reviewStart, reviewEnd = reviewEnd, multiSubmit = multiSubmit,
        fullMark = incoming.fullMark.ifBlank { fullMark },
        submittedAt = incoming.submittedAt.ifBlank { submittedAt },
        submissionContent = incoming.submissionContent.ifBlank { submissionContent }, feedback = incoming.feedback.ifBlank { feedback },
        detailComplete = detailComplete,
    )
    val deadlineDate: LocalDateTime? = runCatching {
        LocalDateTime.parse(deadline.replace(' ', 'T').take(19), DateTimeFormatter.ISO_LOCAL_DATE_TIME)
    }.getOrNull()
    private val startDate = runCatching { LocalDateTime.parse(startAt.replace(' ', 'T').take(19)) }.getOrNull()
    fun label(now: LocalDateTime = LocalDateTime.now()): String = when {
        status == "submitted" -> "已提交"
        status == "returned" -> "已退回 · 请修订"
        status == "unknown" -> "状态待确认"
        archiveTerm.isNotBlank() -> "未参与 · 归档"
        deadlineDate?.isBefore(now) == true -> "已截止 · 未提交"
        startDate?.isAfter(now) == true -> "未开始"
        else -> "待提交"
    }
}

data class HomeworkCourse(val id: String, val name: String)

/** 一次读取的结果。[complete] 为假表示作业列表没读全，不能据此判断哪些是新作业。 */
data class HomeworkBatch(
    val items: List<HomeworkItem>,
    val courses: List<HomeworkCourse>,
    val errors: List<String> = emptyList(),
    val complete: Boolean = true,
)
