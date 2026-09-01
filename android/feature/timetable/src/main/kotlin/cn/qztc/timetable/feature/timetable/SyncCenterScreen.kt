package cn.qztc.timetable.feature.timetable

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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.data.db.SyncRunEntity
import cn.qztc.timetable.core.data.repository.SyncRunStatus
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Displays actual local sync records. Opening the import page performs an immediate foreground check. */
@Composable
fun SyncCenterScreen(
    syncEnabled: Boolean,
    pendingCount: Int,
    syncRuns: List<SyncRunEntity>,
    onBack: () -> Unit,
    onOpenForegroundCheck: () -> Unit,
    onRunBackgroundCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    val latest = syncRuns.firstOrNull()
    Column(modifier.fillMaxSize().background(colors.appBg)) {
        Row(Modifier.fillMaxWidth().padding(QztcSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回", tint = colors.ink) }
            Column(Modifier.weight(1f)) {
                Text("同步中心", style = QztcTypography.pageTitle, color = colors.ink)
                Text("本机同步记录与会话检查", style = QztcTypography.meta, color = colors.mut)
            }
            Icon(Icons.Outlined.Refresh, "同步", tint = colors.mut, modifier = Modifier.padding(end = 16.dp))
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(QztcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
        ) {
            item {
                GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, null, tint = colors.accent)
                            Text(
                                text = " ${latest?.statusLabel() ?: "尚未检查"}",
                                style = QztcTypography.courseTitle,
                                color = colors.ink,
                            )
                        }
                        Text(
                            "最近记录：${latest?.finishedAt?.let(::formatSyncTime) ?: "暂无"}",
                            style = QztcTypography.body,
                            color = colors.mut,
                        )
                        if (pendingCount > 0) {
                            Text("发现 $pendingCount 项待确认变化，课表尚未改动。", style = QztcTypography.body, color = colors.warn)
                        }
                        Button(onClick = onOpenForegroundCheck, modifier = Modifier.fillMaxWidth()) {
                            Text("立即打开教务系统检查当前课表")
                        }
                        if (syncEnabled) {
                            Button(onClick = onRunBackgroundCheck, modifier = Modifier.fillMaxWidth()) {
                                Text("安排一次后台检查")
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    if (syncEnabled) "自动同步已开启：仅在已授权会话仍有效且网络可用时检查。"
                    else "自动同步已关闭：可随时在前台完成一次检查。",
                    style = QztcTypography.body,
                    color = colors.mut,
                )
            }
            item { Text("同步记录", style = QztcTypography.section, color = colors.mut) }
            if (syncRuns.isEmpty()) {
                item { Text("还没有同步记录", style = QztcTypography.body, color = colors.mut) }
            } else {
                items(syncRuns.take(20), key = { it.id }) { run ->
                    GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(run.statusLabel(), style = QztcTypography.courseTitle, color = run.statusColor(colors))
                            Text(formatSyncTime(run.startedAt), style = QztcTypography.meta, color = colors.mut)
                            run.errorMessage?.takeIf { it.isNotBlank() }?.let {
                                Text("原因：$it", style = QztcTypography.meta, color = colors.warn)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun SyncRunEntity.statusLabel(): String = when (runCatching { SyncRunStatus.valueOf(status) }.getOrNull()) {
    SyncRunStatus.SUCCESS_NO_CHANGE -> "课表没有变化"
    SyncRunStatus.SUCCESS_PENDING -> "发现待确认变化"
    SyncRunStatus.SUCCESS_APPLIED -> "已写入本机课表"
    SyncRunStatus.FAILED -> "同步或解析失败"
    null -> status
}

private fun SyncRunEntity.statusColor(colors: cn.qztc.timetable.core.ui.theme.QztcColors): Color = when (
    runCatching { SyncRunStatus.valueOf(status) }.getOrNull()
) {
    SyncRunStatus.FAILED -> colors.warn
    else -> colors.ink
}

private fun formatSyncTime(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis)
    .atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
