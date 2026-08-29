package cn.qztc.timetable.feature.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography
import kotlinx.coroutines.delay

@Composable
fun SyncCenterScreen(state: DemoScheduleState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalQztcColors.current
    var running by remember { mutableStateOf(false) }
    LaunchedEffect(running) {
        if (running) {
            listOf("连接教务系统…", "解析最新课表…", "对比本地快照…").forEach { phase ->
                state.syncPhase = phase
                delay(650)
            }
            state.finishSync(state.pending.isNotEmpty())
            running = false
        }
    }
    Column(modifier.fillMaxSize().background(colors.appBg)) {
        Row(Modifier.fillMaxWidth().padding(QztcSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回", tint = colors.ink) }
            Column(Modifier.weight(1f)) {
                Text("同步中心", style = QztcTypography.pageTitle, color = colors.ink)
                Text("最近一次检查与自动同步", style = QztcTypography.meta, color = colors.mut)
            }
            Icon(Icons.Outlined.Refresh, "同步", tint = colors.mut, modifier = Modifier.padding(end = 16.dp))
        }
        Column(Modifier.fillMaxSize().padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(QztcSpacing.md)) {
            GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CheckCircle, null, tint = colors.accent)
                        Text(" ${state.syncResult}", style = QztcTypography.courseTitle, color = colors.ink)
                    }
                    Text("上次记录：${state.lastSync}", style = QztcTypography.body, color = colors.mut)
                    Button(onClick = { running = true }, enabled = !running, modifier = Modifier.fillMaxWidth()) {
                        Text(if (running) (state.syncPhase ?: "检查中…") else "立即同步")
                    }
                }
            }
            Text("同步记录", style = QztcTypography.section, color = colors.mut)
            Text("自动同步会复用已保存的教务会话；失败时保留当前课表。", style = QztcTypography.body, color = colors.mut)
        }
    }
}
