package io.github.huanmen.timetable.feature.timetable

import io.github.huanmen.timetable.core.ui.theme.timetableVeil
import io.github.huanmen.timetable.core.ui.theme.TimetableAlertDialog
import io.github.huanmen.timetable.core.ui.theme.TimetableButton
import io.github.huanmen.timetable.core.ui.theme.TimetableButtonTone
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.huanmen.timetable.core.data.repository.ChangeSetRecord
import io.github.huanmen.timetable.core.data.repository.ChangeSetStatus
import io.github.huanmen.timetable.core.domain.diff.MeetingChange
import io.github.huanmen.timetable.core.domain.diff.CourseChange
import io.github.huanmen.timetable.core.domain.model.CourseMeeting
import io.github.huanmen.timetable.core.ui.glass.GlassRole
import io.github.huanmen.timetable.core.ui.glass.GlassSurface
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetablePageTopBar
import io.github.huanmen.timetable.core.ui.theme.TimetableSpacing
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class ChangeConfirmation(val id: String, val action: ChangeAction)
private enum class ChangeAction { APPLY, IGNORE, REVERT }

@Composable
fun ChangeCenterScreen(
    changeSets: List<ChangeSetRecord>,
    onBack: () -> Unit,
    onApply: (String) -> Unit,
    onIgnore: (String) -> Unit,
    onRevert: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTimetableColors.current
    val pending = changeSets.filter { it.status == ChangeSetStatus.PENDING }.take(1)
    // 首次导入的快照是空课表；它属于导入记录，不应提供一个会清空全部课程的“恢复”按钮。
    val history = changeSets.filter { it.status != ChangeSetStatus.PENDING && !it.snapshot.isEmpty }.take(1)
    var confirmation by remember { mutableStateOf<ChangeConfirmation?>(null) }
    Column(modifier.fillMaxSize().background(timetableVeil())) {
        TimetablePageTopBar(
            title = "变化中心",
            subtitle = "确认后才会更改课表",
            onBack = onBack,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(TimetableSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TimetableSpacing.md),
        ) {
            item {
                GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(TimetableSpacing.lg), horizontalArrangement = Arrangement.SpaceBetween) {
                        Summary("待处理", pending.size.toString(), colors.warn)
                        Summary("改动", pending.sumOf { it.changedCount }.toString(), colors.accent)
                        Summary("增减", pending.sumOf { it.addedCount + it.removedCount }.toString(), colors.mut)
                    }
                }
            }
            if (pending.isEmpty()) {
                item { Text("没有待确认的变化", style = TimetableTypography.courseTitle, color = colors.mut, modifier = Modifier.padding(vertical = 28.dp)) }
            } else {
                items(pending, key = { it.id }) { record ->
                    ChangeSetCard(
                        record = record,
                        onApply = { confirmation = ChangeConfirmation(record.id, ChangeAction.APPLY) },
                        onIgnore = { confirmation = ChangeConfirmation(record.id, ChangeAction.IGNORE) },
                    )
                }
            }
            if (history.isNotEmpty()) {
                item { Text("处理记录", style = TimetableTypography.section, color = colors.mut, modifier = Modifier.padding(top = 8.dp)) }
                items(history, key = { "history-${it.id}" }) { record ->
                    HistoryCard(
                        record = record,
                        onRevert = { confirmation = ChangeConfirmation(record.id, ChangeAction.REVERT) },
                        onApplyAgain = { confirmation = ChangeConfirmation(record.id, ChangeAction.APPLY) },
                    )
                }
            }
        }
    }
    confirmation?.let { request ->
        val copy = when (request.action) {
            ChangeAction.APPLY -> "今日和周课表会随之更新。"
            ChangeAction.IGNORE -> "保留当前课表，之后仍可在处理记录中应用。"
            ChangeAction.REVERT -> "回到应用前的课表。"
        }
        TimetableAlertDialog(
            onDismissRequest = { confirmation = null },
            title = {
                Text(
                    when (request.action) {
                        ChangeAction.APPLY -> "应用这次变化？"
                        ChangeAction.IGNORE -> "忽略这次变化？"
                        ChangeAction.REVERT -> "恢复变更前课表？"
                    },
                )
            },
            text = { Text(copy) },
            confirmButton = {
                TimetableButton(onClick = {
                    when (request.action) {
                        ChangeAction.APPLY -> onApply(request.id)
                        ChangeAction.IGNORE -> onIgnore(request.id)
                        ChangeAction.REVERT -> onRevert(request.id)
                    }
                    confirmation = null
                }, tone = TimetableButtonTone.Primary) { Text("确认") }
            },
            dismissButton = { TimetableButton(onClick = { confirmation = null }, tone = TimetableButtonTone.Quiet) { Text("取消") } },
        )
    }
}

@Composable
private fun ChangeSetCard(record: ChangeSetRecord, onApply: () -> Unit, onIgnore: () -> Unit) {
    val colors = LocalTimetableColors.current
    GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TimetableSpacing.lg), verticalArrangement = Arrangement.spacedBy(TimetableSpacing.sm)) {
            Text("教务系统 · ${formatTime(record.createdAt)}", style = TimetableTypography.meta, color = colors.mut)
            DiffRows(record)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TimetableSpacing.sm)) {
                TimetableButton(onClick = onIgnore, modifier = Modifier.weight(1f), tone = TimetableButtonTone.Quiet) { Text("忽略") }
                Button(onClick = onApply, modifier = Modifier.weight(1f)) { Text("应用") }
            }
        }
    }
}

@Composable
private fun HistoryCard(record: ChangeSetRecord, onRevert: () -> Unit, onApplyAgain: () -> Unit) {
    val colors = LocalTimetableColors.current
    GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TimetableSpacing.lg), verticalArrangement = Arrangement.spacedBy(TimetableSpacing.sm)) {
            Text("${record.statusLabel()} · ${formatTime(record.resolvedAt ?: record.createdAt)}", style = TimetableTypography.courseTitle, color = colors.ink)
            Text("${record.addedCount} 项新增 · ${record.changedCount} 项修改 · ${record.removedCount} 项移除", style = TimetableTypography.meta, color = colors.mut)
            when (record.status) {
                ChangeSetStatus.APPLIED -> TimetableButton(onClick = onRevert, modifier = Modifier.fillMaxWidth(), tone = TimetableButtonTone.Quiet) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, null)
                    Text("恢复到变更前", modifier = Modifier.padding(start = 8.dp))
                }
                ChangeSetStatus.IGNORED -> Button(onClick = onApplyAgain, modifier = Modifier.fillMaxWidth()) { Text("重新应用") }
                else -> Unit
            }
        }
    }
}

@Composable
private fun DiffRows(record: ChangeSetRecord) {
    val colors = LocalTimetableColors.current
    val addedCourses = record.diff.addedCourses.associateBy { it.id }
    record.diff.changedCourses.forEach { CourseMetadataChangeRow(it) }
    record.diff.changedMeetings.forEach { change -> ChangedMeetingRow(change) }
    record.diff.addedMeetings.forEach { meeting ->
        Text("新增 · ${addedCourses[meeting.courseId]?.name ?: meeting.courseId}", style = TimetableTypography.courseTitle, color = colors.ink)
        Text(meeting.describe(), style = TimetableTypography.body, color = colors.warn)
    }
    record.diff.removedMeetings.forEach { meeting ->
        Text("取消原排课", style = TimetableTypography.courseTitle, color = colors.ink)
        Text(meeting.describe(), style = TimetableTypography.body, color = colors.mut, textDecoration = TextDecoration.LineThrough)
    }
    if (record.diff.addedExceptions.isNotEmpty() || record.diff.removedExceptions.isNotEmpty()) {
        Text("调停补课明细已变更", style = TimetableTypography.body, color = colors.warn)
    }
    if (record.diff.changedCourses.isEmpty() && record.diff.changedMeetings.isEmpty() && record.diff.addedMeetings.isEmpty() && record.diff.removedMeetings.isEmpty() && record.diff.addedExceptions.isEmpty() && record.diff.removedExceptions.isEmpty()) {
        Text("课程有变化，请查看导入后的课表", style = TimetableTypography.body, color = colors.mut)
    }
}

@Composable
private fun CourseMetadataChangeRow(change: CourseChange) {
    val colors = LocalTimetableColors.current
    Text("课程详情更新 · ${change.new.name}", style = TimetableTypography.courseTitle, color = colors.ink)
    val changes = buildList {
        if (change.old.nature != change.new.nature) add("课程性质：${change.old.nature.orEmpty()}→${change.new.nature.orEmpty()}")
        if (change.old.credits != change.new.credits) add("学分：${change.old.credits.orEmpty()}→${change.new.credits.orEmpty()}")
        if (change.old.selectionAttribute != change.new.selectionAttribute) add("选课属性：${change.old.selectionAttribute.orEmpty()}→${change.new.selectionAttribute.orEmpty()}")
        if (change.old.assessmentMethod != change.new.assessmentMethod) add("考核方式：${change.old.assessmentMethod.orEmpty()}→${change.new.assessmentMethod.orEmpty()}")
    }
    Text(changes.joinToString("\n"), style = TimetableTypography.body, color = colors.warn)
}

@Composable
private fun ChangedMeetingRow(change: MeetingChange) {
    val colors = LocalTimetableColors.current
    Text("课程安排更新", style = TimetableTypography.courseTitle, color = colors.ink)
    Text(change.old.describe(), style = TimetableTypography.body, color = colors.mut, textDecoration = TextDecoration.LineThrough)
    val fields = change.fields.joinToString("、") { "${it.field.label}：${it.oldValue.orEmpty()}→${it.newValue.orEmpty()}" }
    Text("${change.new.describe()}${if (fields.isBlank()) "" else "\n$fields"}", style = TimetableTypography.body, color = colors.warn)
}

private val io.github.huanmen.timetable.core.domain.model.MeetingField.label: String
    get() = when (this) {
        io.github.huanmen.timetable.core.domain.model.MeetingField.TEACHER -> "教师"
        io.github.huanmen.timetable.core.domain.model.MeetingField.ROOM -> "教室"
        io.github.huanmen.timetable.core.domain.model.MeetingField.WEEKS -> "周次"
    }

@Composable
private fun CourseMeeting.describe(): String {
    val day = listOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日").getOrElse(weekday) { "星期$weekday" }
    return "$day ${displayPeriodRangeLabel(periodStart, periodEnd)} · ${room ?: "教室待定"}${teacher?.let { " · $it" }.orEmpty()}"
}

private fun ChangeSetRecord.statusLabel(): String = when (status) {
    ChangeSetStatus.APPLIED -> "已应用"
    ChangeSetStatus.IGNORED -> "已忽略"
    ChangeSetStatus.REVERTED -> "已恢复"
    ChangeSetStatus.SUPERSEDED -> "已被新变化替代"
    ChangeSetStatus.PENDING -> "待处理"
}

@Composable
private fun Summary(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = TimetableTypography.pageTitle, color = color)
        Text(label, style = TimetableTypography.meta, color = LocalTimetableColors.current.mut)
    }
}

private fun formatTime(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis)
    .atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
