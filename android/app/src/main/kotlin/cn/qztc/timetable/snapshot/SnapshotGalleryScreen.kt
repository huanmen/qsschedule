package cn.qztc.timetable.snapshot

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SnapshotGalleryScreen(
    records: List<SnapshotRecord>,
    onBack: () -> Unit,
    onShare: (SnapshotRecord) -> Unit,
    onSave: (SnapshotRecord) -> Unit,
    onDelete: (SnapshotRecord) -> Unit,
    hasSchedule: Boolean,
    onExportJson: () -> Unit,
    onExportIcs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    Column(modifier.fillMaxSize().background(colors.solid2)) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = QztcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = colors.ink)
            }
            Text("数据与快照", style = QztcTypography.pageTitle, color = colors.ink)
        }
        if (hasSchedule) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm),
            ) {
                Text("导出本学期", style = QztcTypography.meta, color = colors.mut, modifier = Modifier.weight(1f).padding(top = 12.dp))
                TextButton(onClick = onExportJson) { Text("JSON") }
                TextButton(onClick = onExportIcs) { Text("ICS") }
            }
        }
        if (records.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("还没有保存的课表快照", style = QztcTypography.body, color = colors.mut)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
            ) {
                item {
                    Text(
                        "变更对比和你主动截取的教务课表仅保存在本机。",
                        style = QztcTypography.meta,
                        color = colors.mut,
                        modifier = Modifier.padding(horizontal = QztcSpacing.lg, vertical = QztcSpacing.sm),
                    )
                }
                items(records, key = { it.file.absolutePath }) { record ->
                    SnapshotRow(record, onShare, onSave, onDelete)
                }
                item { Spacer(Modifier.height(QztcSpacing.xxl)) }
            }
        }
    }
}

@Composable
private fun SnapshotRow(
    record: SnapshotRecord,
    onShare: (SnapshotRecord) -> Unit,
    onSave: (SnapshotRecord) -> Unit,
    onDelete: (SnapshotRecord) -> Unit,
) {
    val colors = LocalQztcColors.current
    val bitmap = remember(record.file.absolutePath, record.file.lastModified()) {
        BitmapFactory.decodeFile(record.file.absolutePath)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = QztcSpacing.lg)
            .background(colors.solid, RoundedCornerShape(QztcCorners.content))
            .padding(QztcSpacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(record.label, style = QztcTypography.courseTitle, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm")
                        .format(Instant.ofEpochMilli(record.createdAt).atZone(ZoneId.systemDefault())),
                    style = QztcTypography.meta,
                    color = if (record.pending) colors.accentDeep else colors.mut,
                )
            }
            IconButton(onClick = { onShare(record) }) {
                Icon(Icons.Outlined.Share, contentDescription = "分享快照", tint = colors.mut)
            }
            IconButton(onClick = { onSave(record) }) {
                Icon(Icons.Outlined.Download, contentDescription = "保存到相册", tint = colors.mut)
            }
            IconButton(onClick = { onDelete(record) }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除快照", tint = colors.mut)
            }
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = record.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .padding(top = QztcSpacing.sm)
                    .fillMaxWidth()
                    .height(168.dp)
                    .background(colors.solid2, RoundedCornerShape(QztcCorners.content))
                    .clickable { onShare(record) },
            )
        }
    }
}
