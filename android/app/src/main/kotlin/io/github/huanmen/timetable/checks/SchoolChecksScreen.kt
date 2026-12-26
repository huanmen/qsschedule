package io.github.huanmen.timetable.checks

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.huanmen.timetable.core.domain.model.ReminderDisplayMode
import io.github.huanmen.timetable.core.ui.plugin.PluginPage
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetableCard
import io.github.huanmen.timetable.core.ui.theme.TimetableDivider
import io.github.huanmen.timetable.core.ui.theme.TimetableHue
import io.github.huanmen.timetable.core.ui.theme.TimetableListRow
import io.github.huanmen.timetable.core.ui.theme.TimetableSectionHeader
import io.github.huanmen.timetable.core.ui.theme.TimetableSpacing
import io.github.huanmen.timetable.core.ui.theme.TimetableSwitch
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography
import io.github.huanmen.timetable.notifications.TimetableNotifications
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** [campusOnly]：检查时要先连校园网。 */
@Composable
fun SchoolChecksScreen(checks: SchoolChecks, campusOnly: Boolean, onBack: () -> Unit) =
    PluginPage("定时检查", onBack) { SchoolChecksOptions(checks, campusOnly) }

/** 放进校园网页面里的一节，比设置页多一个标题。 */
@Composable
fun SchoolChecksCard(checks: SchoolChecks) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    TimetableSectionHeader("定时检查")
    SchoolChecksOptions(checks, campusOnly = true)
}

@Composable
private fun SchoolChecksOptions(checks: SchoolChecks, campusOnly: Boolean) {
    val settings by checks.settings.collectAsStateWithLifecycle(SchoolCheckSettings())
    val last by checks.last.collectAsStateWithLifecycle(null)
    val running by checks.running.collectAsStateWithLifecycle(false)
    val colors = LocalTimetableColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var notifiable by remember { mutableStateOf(TimetableNotifications.canPost(context)) }
    val power = remember { context.getSystemService(PowerManager::class.java) }
    var unrestricted by remember { mutableStateOf(power.isIgnoringBatteryOptimizations(context.packageName)) }
    // 允许后台运行后才能用准点闹钟，按原设置重排一次。
    LaunchedEffect(unrestricted) { if (unrestricted) checks.update(checks.settings.first()) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(settings, last) { now = LocalDateTime.now() }
    LifecycleResumeEffect(Unit) {
        notifiable = TimetableNotifications.canPost(context)
        unrestricted = power.isIgnoringBatteryOptimizations(context.packageName)
        now = LocalDateTime.now()
        onPauseOrDispose {}
    }
    val askToNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifiable = TimetableNotifications.canPost(context) }
    fun change(next: SchoolCheckSettings) {
        if (next.enabled && !settings.enabled && !notifiable && Build.VERSION.SDK_INT >= 33) askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        scope.launch { checks.update(next) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TimetableCard(contentPadding = PaddingValues(0.dp), verticalArrangement = Arrangement.Top) {
            CheckRow("停课与调课", Icons.Outlined.EventRepeat, TimetableHue.Amber, settings.schedule, divider = true) {
                change(settings.copy(schedule = it))
            }
            CheckRow("新作业", Icons.Outlined.Assignment, TimetableHue.Blue, settings.homework, divider = settings.enabled) {
                change(settings.copy(homework = it))
            }
            if (settings.enabled) {
                CheckTiming(settings, ::change)
                TimetableDivider(Modifier.padding(start = TimetableSpacing.lg))
                if (!notifiable) TimetableListRow("通知未开启", value = "去开启", icon = Icons.Outlined.NotificationsOff,
                    hue = TimetableHue.Rose, divider = true,
                    onClick = { context.startActivity(TimetableNotifications.reminderSettingsIntent(context, ReminderDisplayMode.NOTIFICATION_BAR)) })
                if (!unrestricted) TimetableListRow("后台运行受限", value = "去开启", icon = Icons.Outlined.BatteryAlert,
                    hue = TimetableHue.Rose, divider = true, onClick = {
                        @SuppressLint("BatteryLife") // 到点查学校网站，不经应用商店分发。
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.fromParts("package", context.packageName, null))
                        context.startActivity(intent)
                    })
                TimetableListRow("立即检查", subtitle = if (running) "正在检查…" else last?.text(), icon = Icons.Outlined.Refresh,
                    hue = TimetableHue.Teal, onClick = checks::runNow, enabled = !running,
                    trailing = if (running) ({ CircularProgressIndicator(Modifier.size(18.dp), color = colors.accent, strokeWidth = 2.dp) }) else null)
            }
        }
        if (settings.enabled) Text("${nextText(remember(settings, last, now) { settings.next(now) }, now.toLocalDate())} · 划掉后台可能停止" +
            if (campusOnly) "\n校外检查会断开电脑端 EasyConnect" else "",
            Modifier.padding(horizontal = 6.dp), style = TimetableTypography.meta, color = colors.mut)
    }
}

@Composable
private fun CheckRow(title: String, icon: ImageVector, hue: TimetableHue, checked: Boolean, divider: Boolean, onChange: (Boolean) -> Unit) {
    TimetableListRow(title, icon = icon, hue = hue, divider = divider,
        trailing = { TimetableSwitch(checked, onChange, Modifier.semantics { contentDescription = title }) })
}

internal fun LocalDateTime.short(today: LocalDate): String =
    format(DateTimeFormatter.ofPattern(if (toLocalDate() == today) "HH:mm" else "M月d日 HH:mm"))

internal fun nextText(next: LocalDateTime?, today: LocalDate) = if (next == null) "日期已结束" else "下次 ${next.short(today)}"

internal fun SchoolCheckResult.text(today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    val at = Instant.ofEpochMilli(atMillis).atZone(zone)
    val time = at.toLocalDateTime().short(today)
    val found = listOfNotNull(
        "$scheduleChanges 项停调课".takeIf { scheduleChanges > 0 },
        "$newHomework 项新作业".takeIf { newHomework > 0 },
    )
    return when {
        found.isNotEmpty() -> "$time 发现 ${found.joinToString("、")}" + failure?.let { "；$it" }.orEmpty()
        failure != null -> "$time 失败：$failure"
        else -> "$time 无变化"
    }
}
