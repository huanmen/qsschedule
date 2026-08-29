package cn.qztc.timetable.feature.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.motion.pressable
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography
import kotlinx.coroutines.launch

private data class ChangeConfirmation(val ids: List<String>, val apply: Boolean)

@Composable
fun ChangeCenterScreen(
    state: DemoScheduleState,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    var confirmation by remember { mutableStateOf<ChangeConfirmation?>(null) }
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxSize().background(colors.appBg)) {
        Row(Modifier.fillMaxWidth().padding(QztcSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回", tint = colors.ink) }
            Column(Modifier.weight(1f)) {
                Text("变化中心", style = QztcTypography.pageTitle, color = colors.ink)
                Text("逐项确认课表变化", style = QztcTypography.meta, color = colors.mut)
            }
            Icon(Icons.Outlined.History, "处理记录", tint = colors.mut, modifier = Modifier.padding(end = 16.dp))
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(QztcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
        ) {
            item {
                GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(QztcSpacing.lg), horizontalArrangement = Arrangement.SpaceBetween) {
                        Summary("待处理", state.pending.size.toString(), colors.warn)
                        Summary("调课", state.pending.count { id -> DemoTimetableRepository.changes.first { it.id == id }.type == "调课" }.toString(), colors.accent)
                        Summary("停课", state.pending.count { id -> DemoTimetableRepository.changes.first { it.id == id }.type == "停课" }.toString(), colors.mut)
                    }
                }
            }
            if (state.pending.isEmpty()) {
                item {
                    Text("没有待确认的变化", style = QztcTypography.courseTitle, color = colors.mut, modifier = Modifier.padding(vertical = 32.dp))
                }
            } else {
                items(state.pending.toList(), key = { it }) { id ->
                    val change = DemoTimetableRepository.changes.first { it.id == id }
                    GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(change.type, style = QztcTypography.meta, color = colors.warn)
                                Text("  ${change.courseId}", style = QztcTypography.courseTitle, color = colors.ink, modifier = Modifier.weight(1f))
                            }
                            Text(change.before, style = QztcTypography.body, color = colors.mut, textDecoration = TextDecoration.LineThrough)
                            Text(change.after, style = QztcTypography.body, color = colors.warn)
                            Text(change.note, style = QztcTypography.meta, color = colors.mut)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                                OutlinedButton(onClick = { confirmation = ChangeConfirmation(listOf(id), false) }, modifier = Modifier.weight(1f)) { Text("忽略") }
                                Button(onClick = { confirmation = ChangeConfirmation(listOf(id), true) }, modifier = Modifier.weight(1f)) { Text("应用") }
                            }
                        }
                    }
                }
            }
            if (state.pending.size > 1) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                        OutlinedButton(onClick = { confirmation = ChangeConfirmation(state.pending.toList(), false) }, modifier = Modifier.weight(1f)) { Text("全部忽略") }
                        Button(onClick = { confirmation = ChangeConfirmation(state.pending.toList(), true) }, modifier = Modifier.weight(1f)) { Text("全部应用") }
                    }
                }
            }
            if (state.applied.isNotEmpty() || state.ignored.isNotEmpty()) {
                item { Text("处理记录", style = QztcTypography.section, color = colors.mut, modifier = Modifier.padding(top = 16.dp)) }
                items((state.applied + state.ignored).distinct(), key = { "history-$it" }) { id ->
                    val change = DemoTimetableRepository.changes.first { it.id == id }
                    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable {
                        state.restorePending(listOf(id))
                    }.pressable().padding(horizontal = QztcSpacing.lg), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, "撤销处理", tint = colors.mut)
                        Text("${change.type} · ${if (id in state.applied) "已应用" else "已忽略"}", style = QztcTypography.body, color = colors.ink, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        }
    }
    confirmation?.let { request ->
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(if (request.apply) "应用这些变化？" else "忽略这些变化？") },
            text = { Text(if (request.apply) "应用后今日页和周课表会立即按变化后的安排显示。" else "忽略后保留当前课表，可在处理记录中撤销。") },
            confirmButton = {
                Button(onClick = {
                    if (request.apply) {
                        state.apply(request.ids)
                        scope.launch {
                            if (snackbarHostState.showSnackbar("已应用 ${request.ids.size} 项变化", "撤销") == SnackbarResult.ActionPerformed) {
                                state.restorePending(request.ids)
                            }
                        }
                    } else state.ignore(request.ids)
                    confirmation = null
                }) { Text("确认") }
            },
            dismissButton = { OutlinedButton(onClick = { confirmation = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun Summary(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = QztcTypography.pageTitle, color = color)
        Text(label, style = QztcTypography.meta, color = LocalQztcColors.current.mut)
    }
}
