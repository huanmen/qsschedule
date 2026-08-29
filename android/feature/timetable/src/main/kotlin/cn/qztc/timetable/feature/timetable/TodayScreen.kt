package cn.qztc.timetable.feature.timetable

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.motion.pressable
import cn.qztc.timetable.core.ui.theme.CoursePalette
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography
import java.time.Duration
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private enum class OccurrenceStatus { UPCOMING, CURRENT, ENDED, CANCELLED }
private enum class FocusState { BEFORE, IN_CLASS, BETWEEN, AFTER_LAST, NO_CLASS, PREVIEW }

@Composable
fun TodayScreen(scheduleState: DemoScheduleState, modifier: Modifier = Modifier) {
    val colors = LocalQztcColors.current
    val week = 2
    val todayDay = scheduleState.scenario.weekday
    val viewedDay = scheduleState.selectedDay
    var dateSheetOpen by remember { mutableStateOf(false) }
    var scenarioSheetOpen by remember { mutableStateOf(false) }
    val isToday = viewedDay == todayDay
    val now = scheduleState.scenario.time
    val occurrences = DemoTimetableRepository.occurrences(week, scheduleState.applied.toSet())
        .filter { it.weekday == viewedDay && !it.ghost }

    Column(modifier.fillMaxSize()) {
        TodayTopBar(
            week = week,
            viewedDay = viewedDay,
            isToday = isToday,
            pendingCount = scheduleState.pending.size,
            onDateClick = { if (isToday) dateSheetOpen = true else scheduleState.selectedDay = todayDay },
            onScenarioClick = { scenarioSheetOpen = true },
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = QztcSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
        ) {
            item { FocusCard(occurrences = occurrences, now = now, isToday = isToday) }
            if (isToday && occurrences.isNotEmpty()) item { DayProgress(occurrences, now) }
            if (occurrences.isNotEmpty()) {
                item {
                    Text(
                        if (isToday) "今日安排" else "当天安排",
                        style = QztcTypography.section,
                        color = colors.mut,
                        modifier = Modifier.padding(horizontal = QztcSpacing.xl, vertical = QztcSpacing.xs),
                    )
                }
                items(occurrences, key = { it.id }) { occurrence ->
                    CourseRow(
                        occurrence = occurrence,
                        status = occurrence.statusAt(if (isToday) now else LocalTime.MIN),
                        modifier = Modifier.padding(horizontal = QztcSpacing.lg),
                    )
                }
            }
        }
    }

    if (dateSheetOpen) {
        DateChoiceSheet(
            week = week,
            selectedDay = viewedDay,
            appliedChanges = scheduleState.applied.toSet(),
            onSelect = { scheduleState.selectedDay = it; dateSheetOpen = false },
            onDismiss = { dateSheetOpen = false },
        )
    }
    if (scenarioSheetOpen) {
        ScenarioSheet(
            selected = scheduleState.scenario,
            onSelect = {
                scheduleState.scenario = it
                scheduleState.selectedDay = it.weekday
                scenarioSheetOpen = false
            },
            onDismiss = { scenarioSheetOpen = false },
        )
    }
}

@Composable
private fun TodayTopBar(
    week: Int,
    viewedDay: Int,
    isToday: Boolean,
    pendingCount: Int,
    onDateClick: () -> Unit,
    onScenarioClick: () -> Unit,
) {
    val colors = LocalQztcColors.current
    val date = DemoTimetableRepository.dateFor(week, viewedDay)
    val dayNames = listOf("一", "二", "三", "四", "五", "六", "日")
    GlassSurface(
        role = GlassRole.FUNCTIONAL,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).fillMaxWidth(),
        pressGlint = true,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(QztcCorners.functional)).clickable(onClick = onDateClick).pressable(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm),
            ) {
                Text("${date.monthValue}月${date.dayOfMonth}日 周${dayNames[viewedDay - 1]}", style = QztcTypography.courseTitle, color = colors.ink)
                Text("第${week}周", style = QztcTypography.compact, color = colors.mut)
                if (!isToday) {
                    Text(
                        "回今天",
                        style = QztcTypography.compact,
                        color = colors.accentDeep,
                        modifier = Modifier.clip(CircleShape).background(colors.accentSoft).padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            IconButton(onClick = onScenarioClick) {
                Icon(Icons.Outlined.BugReport, contentDescription = "切换时间场景", tint = colors.mut)
            }
            Box {
                IconButton(onClick = { }) { Icon(Icons.Outlined.Sync, contentDescription = "同步", tint = colors.ink) }
                if (pendingCount > 0) {
                    Box(
                        modifier = Modifier.align(Alignment.TopEnd).size(20.dp).clip(CircleShape).background(colors.warn),
                        contentAlignment = Alignment.Center,
                    ) { Text(pendingCount.toString(), style = QztcTypography.compact, color = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun FocusCard(occurrences: List<DemoOccurrence>, now: LocalTime, isToday: Boolean) {
    val colors = LocalQztcColors.current
    val active = occurrences.filterNot { it.cancelled }
    val current = active.firstOrNull { it.statusAt(now) == OccurrenceStatus.CURRENT }
    val next = active.firstOrNull { it.statusAt(now) == OccurrenceStatus.UPCOMING }
    val focus = if (isToday) current ?: next else active.firstOrNull()
    val state = when {
        active.isEmpty() -> FocusState.NO_CLASS
        !isToday -> FocusState.PREVIEW
        current != null -> FocusState.IN_CLASS
        next == null -> FocusState.AFTER_LAST
        active.any { it.statusAt(now) == OccurrenceStatus.ENDED } -> FocusState.BETWEEN
        else -> FocusState.BEFORE
    }

    GlassSurface(role = GlassRole.CONTENT, modifier = Modifier.padding(horizontal = QztcSpacing.lg).fillMaxWidth()) {
        if (focus == null) {
            Column(Modifier.padding(QztcSpacing.xl), verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                Text(if (state == FocusState.NO_CLASS) "今天没有课" else "今天的课都结束啦", style = QztcTypography.compact, color = colors.accent)
                Text(if (state == FocusState.NO_CLASS) "好好休息，安排点自己的事吧" else "辛苦啦，明天见", style = QztcTypography.courseTitle, color = colors.mut)
                Text("下一次上课：下周一 08:20 · 操作系统 · 慈山201", style = QztcTypography.meta, color = colors.mut)
            }
        } else {
            val periodStart = DemoTimetableRepository.periods[focus.periodStart - 1]
            val periodEnd = DemoTimetableRepository.periods[focus.periodEnd - 1]
            val label = when (state) {
                FocusState.IN_CLASS -> "正在上课"
                FocusState.BETWEEN -> "课间休息 · 下一节"
                FocusState.PREVIEW -> "当天第一节"
                else -> "下一节"
            }
            val countdown = when (state) {
                FocusState.IN_CLASS -> "距下课还有 ${Duration.between(now, periodEnd.endTime).toMinutes()} 分钟"
                FocusState.BEFORE, FocusState.BETWEEN -> {
                    val minutes = Duration.between(now, periodStart.startTime).toMinutes()
                    if (minutes >= 60) "还有 ${minutes / 60} 小时 ${minutes % 60} 分" else "还有 $minutes 分钟"
                }
                else -> ""
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 150.dp)) {
                Box(Modifier.padding(vertical = QztcSpacing.lg).width(4.dp).fillMaxHeight().background(CoursePalette[focus.paletteIndex].bar))
                Column(Modifier.padding(QztcSpacing.xl).weight(1f), verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, style = QztcTypography.compact, color = colors.accent)
                        if (countdown.isNotEmpty()) Text(countdown, style = QztcTypography.meta, color = colors.mut)
                    }
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                        Text(periodStart.startTime.format(timeFormatter), style = QztcTypography.timeFocus, color = colors.ink)
                        Text("– ${periodEnd.endTime.format(timeFormatter)} · 第${focus.periodStart}-${focus.periodEnd}节", style = QztcTypography.meta, color = colors.mut)
                    }
                    Text(focus.course.name, style = QztcTypography.pageTitle, color = colors.ink)
                    Text("${focus.room} · ${focus.teacher}", style = QztcTypography.meta, color = colors.mut)
                }
            }
        }
    }
}

@Composable
private fun DayProgress(occurrences: List<DemoOccurrence>, now: LocalTime) {
    val colors = LocalQztcColors.current
    val status = when {
        occurrences.any { it.statusAt(now) == OccurrenceStatus.CURRENT } -> "上课中"
        occurrences.any { it.statusAt(now) == OccurrenceStatus.UPCOMING } && occurrences.any { it.statusAt(now) == OccurrenceStatus.ENDED } -> "课间休息"
        occurrences.any { it.statusAt(now) == OccurrenceStatus.UPCOMING } -> "还没开始上课"
        else -> "今日课程已结束"
    }
    Column(Modifier.padding(horizontal = QztcSpacing.xl)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$status · ${now.format(timeFormatter)}", style = QztcTypography.compact, color = colors.mut)
            Text("共 ${occurrences.count { !it.cancelled }} 节", style = QztcTypography.compact, color = colors.mut)
        }
        Canvas(Modifier.fillMaxWidth().height(18.dp).padding(top = 7.dp)) {
            val start = 7 * 60 + 50
            val end = 21 * 60 + 10
            val total = (end - start).toFloat()
            drawLine(colors.endSoft, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 5.dp.toPx(), StrokeCap.Round)
            occurrences.forEach { occurrence ->
                val pStart = DemoTimetableRepository.periods[occurrence.periodStart - 1].startTime.toMinutes()
                val pEnd = DemoTimetableRepository.periods[occurrence.periodEnd - 1].endTime.toMinutes()
                val x1 = ((pStart - start) / total).coerceIn(0f, 1f) * size.width
                val x2 = ((pEnd - start) / total).coerceIn(0f, 1f) * size.width
                drawLine(CoursePalette[occurrence.paletteIndex].bar.copy(alpha = if (occurrence.cancelled) .25f else .85f), Offset(x1, size.height / 2), Offset(x2, size.height / 2), 5.dp.toPx(), StrokeCap.Round)
            }
            val nowX = ((now.toMinutes() - start) / total).coerceIn(0f, 1f) * size.width
            drawCircle(colors.accent, 5.5.dp.toPx(), Offset(nowX, size.height / 2))
            drawCircle(Color.White, 2.dp.toPx(), Offset(nowX, size.height / 2))
        }
    }
}

@Composable
private fun CourseRow(occurrence: DemoOccurrence, status: OccurrenceStatus, modifier: Modifier = Modifier) {
    val colors = LocalQztcColors.current
    val palette = CoursePalette[occurrence.paletteIndex]
    val chip = when {
        occurrence.cancelled -> "停课"
        occurrence.moved -> "已调课"
        status == OccurrenceStatus.CURRENT -> "上课中"
        status == OccurrenceStatus.ENDED -> "已结束"
        else -> null
    }
    GlassSurface(
        role = GlassRole.CONTENT,
        modifier = modifier.fillMaxWidth().alpha(if (status == OccurrenceStatus.ENDED) .56f else 1f).pressable(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(QztcSpacing.md),
        ) {
            val period = DemoTimetableRepository.periods[occurrence.periodStart - 1]
            Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(period.startTime.format(timeFormatter), style = QztcTypography.meta, color = colors.ink)
                Text("${occurrence.periodStart}-${occurrence.periodEnd}节", style = QztcTypography.compact, color = colors.mut)
            }
            Box(Modifier.width(4.dp).height(48.dp).clip(CircleShape).background(palette.bar))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        occurrence.course.name,
                        style = QztcTypography.courseTitle.copy(textDecoration = if (occurrence.cancelled) TextDecoration.LineThrough else null),
                        color = if (occurrence.cancelled) colors.faint else colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (chip != null) {
                        Spacer(Modifier.width(QztcSpacing.sm))
                        Text(
                            chip,
                            style = QztcTypography.compact,
                            color = when (chip) { "停课" -> colors.danger; "已调课" -> colors.warn; else -> colors.accentDeep },
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(when (chip) { "停课" -> colors.dangerSoft; "已调课" -> colors.warnSoft; else -> colors.accentSoft }).padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text("${occurrence.room} · ${occurrence.teacher}", style = QztcTypography.meta, color = colors.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateChoiceSheet(week: Int, selectedDay: Int, appliedChanges: Set<String>, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    val names = listOf("一", "二", "三", "四", "五", "六", "日")
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(bottom = QztcSpacing.xxl)) {
            Text("选择日期 · 第${week}周 · ${DemoTimetableRepository.semesterId}", style = QztcTypography.pageTitle, modifier = Modifier.padding(horizontal = QztcSpacing.xxl, vertical = QztcSpacing.sm))
            (1..7).forEach { day ->
                val date = DemoTimetableRepository.dateFor(week, day)
                val count = DemoTimetableRepository.occurrences(week, appliedChanges).count { it.weekday == day && !it.ghost }
                ChoiceRow("周${names[day - 1]} · ${date.monthValue}月${date.dayOfMonth}日", if (count == 0) "无课" else "$count 节课", selectedDay == day) { onSelect(day) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScenarioSheet(selected: TodayScenario, onSelect: (TodayScenario) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(bottom = QztcSpacing.xxl)) {
            Text("调试时间场景", style = QztcTypography.pageTitle, modifier = Modifier.padding(horizontal = QztcSpacing.xxl, vertical = QztcSpacing.sm))
            TodayScenario.entries.forEach { scenario -> ChoiceRow(scenario.label, "", selected == scenario) { onSelect(scenario) } }
        }
    }
}

@Composable
private fun ChoiceRow(title: String, value: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(onClick = onClick).padding(horizontal = QztcSpacing.xl),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(title, style = QztcTypography.body, modifier = Modifier.padding(start = QztcSpacing.md).weight(1f))
        if (value.isNotEmpty()) Text(value, style = QztcTypography.meta)
    }
}

private fun DemoOccurrence.statusAt(now: LocalTime): OccurrenceStatus {
    if (cancelled) return OccurrenceStatus.CANCELLED
    val start = DemoTimetableRepository.periods[periodStart - 1].startTime
    val end = DemoTimetableRepository.periods[periodEnd - 1].endTime
    return when {
        !now.isBefore(end) -> OccurrenceStatus.ENDED
        !now.isBefore(start) -> OccurrenceStatus.CURRENT
        else -> OccurrenceStatus.UPCOMING
    }
}

private fun LocalTime.toMinutes(): Int = hour * 60 + minute
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
