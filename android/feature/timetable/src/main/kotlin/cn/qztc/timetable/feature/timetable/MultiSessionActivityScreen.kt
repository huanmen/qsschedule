package cn.qztc.timetable.feature.timetable

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.domain.model.ActivityKind
import cn.qztc.timetable.core.domain.model.ActivitySession
import cn.qztc.timetable.core.domain.model.ScheduleLocation
import cn.qztc.timetable.core.domain.schedule.ActivityWeekLayout
import cn.qztc.timetable.core.ui.theme.QztcPageTopBar
import cn.qztc.timetable.core.ui.theme.QztcTopIconButton
import java.util.UUID

@Composable
internal fun ActivityEditPage(
    title: String, editorKey: String, initial: ActivityEditDraft, presetColors: List<Int>, totalWeeks: Int,
    showDelete: Boolean, onBack: () -> Unit, onSave: (ActivityEditDraft) -> Unit, onDelete: (Boolean) -> Unit = {},
) {
    var name by remember(editorKey) { mutableStateOf(initial.name) }
    var note by remember(editorKey) { mutableStateOf(initial.note) }
    var sessions by remember(editorKey) { mutableStateOf(initial.sessions.ifEmpty { initial.toScheduleActivity("").effectiveSessions() }) }
    var editing by remember { mutableStateOf<ActivitySession?>(null) }
    var deleteOpen by remember { mutableStateOf(false) }
    var restore by remember { mutableStateOf(true) }
    val context = LocalContext.current
    BackHandler { if (editing != null) editing = null else onBack() }

    fun save() {
        if (name.isNotBlank() && sessions.isNotEmpty()) onSave(initial.copy(name = name.trim(), note = note.trim(), sessions = sessions, kind = sessions.first().kind))
    }
    val session = editing
    if (session != null) {
        var draft by remember(session.id) { mutableStateOf(session) }
        var timing by remember(session.id) { mutableStateOf(false) }
        if (timing) {
            val row = initial.copy(name = name.ifBlank { "活动" }, note = note, sessions = emptyList(), kind = ActivityKind.PERIOD,
                weekday = draft.weekday ?: initial.weekday, periodStart = draft.periodStart ?: initial.periodStart,
                periodEnd = draft.periodEnd ?: initial.periodEnd, weeks = draft.weeks.ifEmpty { initial.weeks })
            ActivitySessionTimingPage("设置场次", session.id, row, presetColors, totalWeeks, false, { timing = false }, { changed ->
                draft = draft.copy(kind = ActivityKind.PERIOD, weekday = changed.weekday, periodStart = changed.periodStart,
                    periodEnd = changed.periodEnd, weeks = changed.weeks, date = null, startMinute = null, endMinute = null)
                timing = false
            })
            return
        }
        Column(Modifier.fillMaxSize()) {
            QztcPageTopBar("活动场次", onBack = { editing = null }, actions = {
                QztcTopIconButton(Icons.Outlined.Check, "保存场次", onClick = {
                    sessions = if (sessions.any { it.id == draft.id }) sessions.map { if (it.id == draft.id) draft else it } else sessions + draft
                    editing = null
                })
            })
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = draft.kind == ActivityKind.PERIOD, onClick = {
                        draft = ActivitySession(draft.id, ActivityKind.PERIOD, initial.weekday, initial.periodStart, initial.periodEnd,
                            initial.weeks.ifEmpty { listOf(1) }, location = draft.location)
                    }, label = { Text("按课程时间") })
                    FilterChip(selected = draft.kind == ActivityKind.DAY, onClick = {
                        draft = ActivitySession(draft.id, ActivityKind.DAY, date = initial.startDate, location = draft.location)
                    }, label = { Text("按日期") })
                }
                if (draft.kind == ActivityKind.PERIOD) {
                    OutlinedButton(onClick = { timing = true }, modifier = Modifier.fillMaxWidth()) { Text(ActivityWeekLayout.sessionTime(draft)) }
                } else {
                    OutlinedButton(onClick = {
                        val d = requireNotNull(draft.date)
                        DatePickerDialog(context, { _, y, m, day -> draft = draft.copy(date = java.time.LocalDate.of(y,m+1,day)) }, d.year,d.monthValue-1,d.dayOfMonth).show()
                    }, modifier = Modifier.fillMaxWidth()) { Text(draft.date.toString()) }
                    Row {
                        Checkbox(checked = draft.startMinute == null, onCheckedChange = { draft = draft.copy(startMinute = if (it) null else 540, endMinute = if (it) null else 600) })
                        Text("全天", modifier = Modifier.padding(top = 12.dp))
                    }
                    if (draft.startMinute != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fun choose(start: Boolean) {
                            val minute = requireNotNull(if(start) draft.startMinute else draft.endMinute)
                            TimePickerDialog(context, { _, h, m ->
                                val value = h*60+m
                                draft = if(start) draft.copy(startMinute = value, endMinute = maxOf(requireNotNull(draft.endMinute), value+1))
                                else draft.copy(startMinute = minOf(requireNotNull(draft.startMinute), (value-1).coerceAtLeast(0)), endMinute = value.coerceAtLeast(1))
                            }, minute/60%24,minute%60,true).show()
                        }
                        OutlinedButton(onClick = { choose(true) }, modifier = Modifier.weight(1f)) { Text("%02d:%02d".format(draft.startMinute!!/60,draft.startMinute!!%60)) }
                        OutlinedButton(onClick = { choose(false) }, modifier = Modifier.weight(1f)) { Text("%02d:%02d".format(draft.endMinute!!/60,draft.endMinute!!%60)) }
                    }
                }
                ScheduleLocationField(draft.location) { draft = draft.copy(location = it) }
            }
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { QztcPageTopBar(title, onBack = onBack, actions = { QztcTopIconButton(Icons.Outlined.Check, "保存活动", onClick = ::save, enabled = name.isNotBlank() && sessions.isNotEmpty()) }) }
        item { Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EditCourseField("活动名称", name, { name = it })
            EditCourseField("活动备注", note, { note = it })
        } }
        itemsIndexed(sessions, key = { _, row -> row.id }) { index, row ->
            Row(Modifier.fillMaxWidth().clickable { editing = row }.padding(start = 16.dp)) {
                Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                    Text("${index+1}. ${ActivityWeekLayout.sessionTime(row)}")
                    if (row.location.name.isNotBlank()) Text(row.location.name, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = { sessions = sessions.filterNot { it.id == row.id } }) { Icon(Icons.Outlined.Delete, "删除第${index+1}场") }
            }
        }
        item { OutlinedButton(onClick = {
            editing = (sessions.lastOrNull() ?: ActivitySession("new", ActivityKind.PERIOD, initial.weekday, initial.periodStart, initial.periodEnd, initial.weeks.ifEmpty { listOf(1) }))
                .copy(id = UUID.randomUUID().toString())
        }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { Icon(Icons.Outlined.Add, null); Text("添加场次") } }
        if (showDelete) item { TextButton(onClick = { deleteOpen = true }, modifier = Modifier.padding(horizontal = 16.dp)) { Icon(Icons.Outlined.Delete, null); Text("删除活动") } }
    }
    if(deleteOpen) AlertDialog(onDismissRequest = { deleteOpen = false }, title = { Text("删除活动？") },
        text = { Row { Checkbox(restore, { restore = it }); Text("恢复被替换的课程", modifier = Modifier.padding(top = 12.dp)) } },
        confirmButton = { TextButton(onClick = { deleteOpen = false; onDelete(restore) }) { Text("删除") } },
        dismissButton = { TextButton(onClick = { deleteOpen = false }) { Text("取消") } })
}
