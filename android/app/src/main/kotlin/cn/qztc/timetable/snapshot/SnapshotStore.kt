package cn.qztc.timetable.snapshot

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import cn.qztc.timetable.core.domain.diff.TimetableDiff
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class SnapshotKind { CHANGE, WEB_PAGE }

data class SnapshotRecord(
    val file: File,
    val kind: SnapshotKind,
    val pending: Boolean,
    val createdAt: Long,
) {
    val label: String
        get() = when (kind) {
            SnapshotKind.CHANGE -> if (pending) "待确认的课表变化" else "已处理的课表变化"
            SnapshotKind.WEB_PAGE -> "教务课表页面"
        }
}

/**
 * Stores only images under filesDir. Pending change previews are never trimmed; resolved and
 * manual page captures keep the newest five each to bound storage without losing open work.
 */
class SnapshotStore(private val context: Context) {
    private val directory = File(context.filesDir, "snapshots").apply { mkdirs() }

    fun saveChangePreview(changeSetId: String, diff: TimetableDiff): File {
        val file = File(directory, "pending-$changeSetId.png")
        renderChangePreview(diff).writePng(file)
        return file
    }

    fun saveWebPage(bitmap: Bitmap): File {
        val file = File(directory, "web-${System.currentTimeMillis()}.png")
        bitmap.writePng(file)
        trim(SnapshotKind.WEB_PAGE)
        return file
    }

    fun markChangeResolved(changeSetId: String) {
        val pending = File(directory, "pending-$changeSetId.png")
        if (pending.exists()) pending.renameTo(File(directory, "resolved-$changeSetId.png"))
        trim(SnapshotKind.CHANGE)
    }

    fun records(): List<SnapshotRecord> = directory.listFiles()
        .orEmpty()
        .mapNotNull(::recordFor)
        .sortedByDescending(SnapshotRecord::createdAt)

    fun remove(record: SnapshotRecord) {
        record.file.delete()
    }

    fun share(record: SnapshotRecord) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", record.file)
        context.startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND)
                    .setType("image/png")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                "分享课表快照",
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun saveToGallery(record: SnapshotRecord): Result<Unit> = runCatching {
        val displayName = "泉师课程表_${record.createdAt}.png"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/泉师课程表")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("无法创建相册文件")
        try {
            FileInputStream(record.file).use { input ->
                resolver.openOutputStream(uri)?.use { output -> input.copyTo(output) }
                    ?: error("无法写入相册文件")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun recordFor(file: File): SnapshotRecord? {
        val name = file.name
        if (!file.isFile || !name.endsWith(".png")) return null
        return when {
            name.startsWith("pending-") -> SnapshotRecord(file, SnapshotKind.CHANGE, pending = true, createdAt = file.lastModified())
            name.startsWith("resolved-") -> SnapshotRecord(file, SnapshotKind.CHANGE, pending = false, createdAt = file.lastModified())
            name.startsWith("web-") -> SnapshotRecord(file, SnapshotKind.WEB_PAGE, pending = false, createdAt = file.lastModified())
            else -> null
        }
    }

    private fun trim(kind: SnapshotKind) {
        records()
            .filter { it.kind == kind && !it.pending }
            .drop(MAX_RESOLVED_PER_KIND)
            .forEach { it.file.delete() }
    }

    private fun renderChangePreview(diff: TimetableDiff): Bitmap {
        val bitmap = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.rgb(242, 249, 246))
            val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(27, 70, 61)
                textSize = 58f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(56, 91, 83)
                textSize = 38f
            }
            val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(18, 137, 118) }
            val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            drawRoundRect(60f, 64f, 1020f, 1286f, 46f, 46f, card)
            drawRoundRect(60f, 64f, 88f, 1286f, 14f, 14f, accent)
            drawText("课表变化对比", 132f, 180f, title)
            drawText("来源：泉师教务系统", 132f, 242f, body)
            val lines = listOf(
                "新增 ${diff.addedCount} 项",
                "调整 ${diff.changedCount} 项",
                "移除 ${diff.removedCount} 项",
                "原课表仍保持不变",
                "请在 App 的变化中心确认是否采用",
            )
            lines.forEachIndexed { index, line ->
                val y = 390f + index * 130f
                drawCircle(150f, y - 12f, 10f, accent)
                drawText(line, 190f, y, body)
            }
            val time = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm")
                .format(Instant.ofEpochMilli(System.currentTimeMillis()).atZone(ZoneId.systemDefault()))
            drawText("生成时间：$time", 132f, 1160f, body)
        }
        return bitmap
    }

    private fun Bitmap.writePng(file: File) {
        FileOutputStream(file).use { output ->
            check(compress(Bitmap.CompressFormat.PNG, 92, output)) { "快照写入失败" }
        }
        recycle()
    }

    private companion object {
        const val MAX_RESOLVED_PER_KIND = 5
    }
}
