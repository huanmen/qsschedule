package cn.qztc.timetable.feature.timetable

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SweepGradient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import cn.qztc.timetable.core.ui.glass.GlassQuality
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.glass.LocalGlassSettings
import cn.qztc.timetable.core.ui.motion.MotionSpec
import cn.qztc.timetable.core.ui.motion.pressable
import cn.qztc.timetable.core.ui.theme.CoursePalette
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.delay

private enum class OccurrenceStatus { UPCOMING, CURRENT, ENDED, CANCELLED }
private enum class FocusState { BEFORE, IN_CLASS, BETWEEN, AFTER_LAST, NO_CLASS, PREVIEW }

data class CourseEditDraft(
    val name: String,
    val teacher: String,
    val room: String,
    val weekday: Int,
    val periodStart: Int,
    val periodEnd: Int,
    val weeks: List<Int>,
    val color: Int,
)

@Composable
fun TodayScreen(
    scheduleState: DemoScheduleState,
    coursePresetColors: List<Int> = CoursePalette.indices.toList(),
    amapWebKey: String = "",
    amapSecurityJsCode: String = "",
    onOpenSync: () -> Unit = {},
    reminderMinutes: Int = 15,
    reminderOverrideFor: (String) -> Int? = { null },
    onReminderOverrideChange: (String, Int?) -> Unit = { _, _ -> },
    onSaveCourseEdit: (DemoOccurrence, CourseEditDraft) -> Unit = { _, _ -> },
    onDeleteCourse: (DemoOccurrence) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    val week = scheduleState.currentWeek
    val todayDay = scheduleState.todayWeekday
    val viewedDay = scheduleState.selectedDay
    var dateSheetOpen by remember { mutableStateOf(false) }
    var courseMenu by remember { mutableStateOf(CourseMenuState()) }
    var detailOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }
    var reminderOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }
    var navigationOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }
    var offlineNavigationOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }
    val listState = rememberLazyListState()
    val isToday = scheduleState.isCurrentDateInImportedSemester && viewedDay == todayDay
    val isReferenceDay = viewedDay == scheduleState.referenceWeekday
    var realNow by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(scheduleState.importedSchedule) {
        if (scheduleState.importedSchedule == null) return@LaunchedEffect
        while (true) {
            realNow = LocalTime.now()
            delay(30_000)
        }
    }
    val now = if (scheduleState.importedSchedule == null) scheduleState.scenario.time else realNow
    val appliedChanges = scheduleState.applied.toSet()
    val occurrences = remember(
        week,
        viewedDay,
        todayDay,
        scheduleState.currentSemesterWeek,
        appliedChanges,
        scheduleState.importedSchedule,
    ) {
        scheduleState.occurrences(week, appliedChanges)
            .filter { it.weekday == viewedDay && !it.ghost }
    }
    val visibleOccurrences = remember(occurrences) { occurrences.filterNot { it.cancelled } }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .filter { it }
            .collect { courseMenu = courseMenu.dismissMenu() }
    }

    detailOccurrence?.let { occurrence ->
        BackHandler { detailOccurrence = null }
        CourseDetailPage(
            occurrence = occurrence,
            presetColors = coursePresetColors,
            amapWebKey = amapWebKey,
            amapSecurityJsCode = amapSecurityJsCode,
            reminderLabel = occurrence.reminderLabel(reminderMinutes, reminderOverrideFor(occurrence.course.id)),
            totalWeeks = scheduleState.importedSchedule?.semester?.totalWeeks ?: 20,
            onSaveEdit = { draft -> onSaveCourseEdit(occurrence, draft) },
            onDelete = { onDeleteCourse(occurrence) },
            onBack = { detailOccurrence = null },
        )
        return
    }

    offlineNavigationOccurrence?.let { occurrence ->
        BackHandler { offlineNavigationOccurrence = null }
        CampusRouteScreen(
            rawDestination = occurrence.room,
            amapWebKey = amapWebKey,
            amapSecurityJsCode = amapSecurityJsCode,
            onBack = { offlineNavigationOccurrence = null },
        )
        return
    }

    Column(
        modifier
            .fillMaxSize()
            .pointerInput(courseMenu.expandedId) {
                if (courseMenu.expandedId != null) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                        } while (event.changes.any { it.pressed })
                        courseMenu = courseMenu.dismissMenu()
                    }
                }
            },
    ) {
        TodayTopBar(
            week = week,
            dateFor = scheduleState::dateFor,
            viewedDay = viewedDay,
            isToday = isToday,
            returnLabel = if (isReferenceDay) null else if (scheduleState.isCurrentDateInImportedSemester) "回今天" else "回本周",
            onSyncClick = onOpenSync,
            onDateClick = {
                courseMenu = courseMenu.dismissMenu()
                if (isReferenceDay) dateSheetOpen = true else scheduleState.selectedDay = scheduleState.referenceWeekday
            },
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = QztcSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
        ) {
            item { FocusCard(occurrences = visibleOccurrences, now = now, isToday = isToday, periodFor = scheduleState::actualPeriodFor) }
            if (isToday && visibleOccurrences.isNotEmpty()) item { DayProgress(visibleOccurrences, now, scheduleState::actualPeriodFor) }
            if (visibleOccurrences.isNotEmpty()) {
                item {
                    Text(
                        if (isToday) "今日安排" else "当天安排",
                        style = QztcTypography.section,
                        color = colors.mut,
                        modifier = Modifier.padding(horizontal = QztcSpacing.xl, vertical = QztcSpacing.xs),
                    )
                }
                items(visibleOccurrences, key = { it.id }) { occurrence ->
                    Column(Modifier.padding(horizontal = QztcSpacing.lg)) {
                        CourseRow(
                            occurrence = occurrence,
                            status = occurrence.statusAt(if (isToday) now else LocalTime.MIN, scheduleState::actualPeriodFor),
                            periodFor = scheduleState::actualPeriodFor,
                            selected = courseMenu.selectedId == occurrence.id,
                            onTap = { fraction -> courseMenu = courseMenu.tap(occurrence.id, fraction) },
                            onOpenMenu = { courseMenu = courseMenu.open(occurrence.id) },
                        )
                        WaterDropCourseMenu(
                            occurrence = occurrence,
                            expanded = courseMenu.expandedId == occurrence.id,
                            anchorFraction = courseMenu.anchorFraction,
                            onDetails = {
                                courseMenu = courseMenu.dismissMenu()
                                detailOccurrence = occurrence
                            },
                            onReminder = {
                                courseMenu = courseMenu.dismissMenu()
                                reminderOccurrence = occurrence
                            },
                            onNavigate = {
                                courseMenu = courseMenu.dismissMenu()
                                navigationOccurrence = occurrence
                            },
                        )
                    }
                }
            }
        }
    }

    if (dateSheetOpen) {
        DateChoiceSheet(
            week = week,
            selectedDay = viewedDay,
            appliedChanges = scheduleState.applied.toSet(),
            semesterLabel = scheduleState.importedSchedule?.semester?.name ?: DemoTimetableRepository.semesterId,
            dateFor = scheduleState::dateFor,
            occurrencesFor = { selectedWeek, changes -> scheduleState.occurrences(selectedWeek, changes) },
            onSelect = { scheduleState.selectedDay = it; dateSheetOpen = false },
            onDismiss = { dateSheetOpen = false },
        )
    }
    reminderOccurrence?.let { occurrence ->
        CourseReminderSheet(
            occurrence = occurrence,
            globalMinutes = reminderMinutes,
            overrideMinutes = reminderOverrideFor(occurrence.course.id),
            onSelect = { minutes ->
                onReminderOverrideChange(occurrence.course.id, minutes)
                reminderOccurrence = null
            },
            onDismiss = { reminderOccurrence = null },
        )
    }
    navigationOccurrence?.let { occurrence ->
        CourseNavigationSheet(
            occurrence = occurrence,
            onOfflineMap = {
                navigationOccurrence = null
                offlineNavigationOccurrence = occurrence
            },
            onDismiss = { navigationOccurrence = null },
        )
    }
}

@Composable
private fun TodayTopBar(
    week: Int,
    dateFor: (Int, Int) -> java.time.LocalDate,
    viewedDay: Int,
    isToday: Boolean,
    returnLabel: String?,
    onSyncClick: () -> Unit,
    onDateClick: () -> Unit,
) {
    val colors = LocalQztcColors.current
    val date = dateFor(week, viewedDay)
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
                Text("${scheduleDateLabel(date)} 周${dayNames[viewedDay - 1]}", style = QztcTypography.courseTitle, color = colors.ink)
                Text("第${week}周", style = QztcTypography.compact, color = colors.mut)
                if (returnLabel != null) {
                    Text(
                        returnLabel,
                        style = QztcTypography.compact,
                        color = colors.accentDeep,
                        modifier = Modifier.clip(CircleShape).background(colors.accentSoft).padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            TopActionButton(Icons.Outlined.Sync, "同步", onSyncClick)
        }
    }
}

@Composable
private fun TopActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val colors = LocalQztcColors.current
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.solid.copy(alpha = if (colors.isDark) .34f else .55f))
            .pressable(),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = colors.ink, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun FocusCard(
    occurrences: List<DemoOccurrence>,
    now: LocalTime,
    isToday: Boolean,
    periodFor: (Int) -> cn.qztc.timetable.core.domain.model.Period,
) {
    val colors = LocalQztcColors.current
    val active = occurrences.filterNot { it.cancelled }
    val current = active.firstOrNull { it.statusAt(now, periodFor) == OccurrenceStatus.CURRENT }
    val next = active.firstOrNull { it.statusAt(now, periodFor) == OccurrenceStatus.UPCOMING }
    val focus = if (isToday) current ?: next else active.firstOrNull()
    val state = when {
        active.isEmpty() -> FocusState.NO_CLASS
        !isToday -> FocusState.PREVIEW
        current != null -> FocusState.IN_CLASS
        next == null -> FocusState.AFTER_LAST
        active.any { it.statusAt(now, periodFor) == OccurrenceStatus.ENDED } -> FocusState.BETWEEN
        else -> FocusState.BEFORE
    }
    val lateNight = isToday && (now.hour >= 23 || now.hour < 6)

    GlassSurface(role = GlassRole.CONTENT, modifier = Modifier.padding(horizontal = QztcSpacing.lg).fillMaxWidth()) {
        if (focus == null) {
            Column(Modifier.padding(QztcSpacing.xl), verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                Text(if (state == FocusState.NO_CLASS) "今天没有课" else "今天的课都结束啦", style = QztcTypography.compact, color = colors.accent)
                Text(if (state == FocusState.NO_CLASS) "好好休息，安排点自己的事吧" else "辛苦啦，明天见", style = QztcTypography.courseTitle, color = colors.mut)
                Text(
                    if (state == FocusState.NO_CLASS) "今天没有需要关注的安排" else "下一次上课会在开始前提醒你",
                    style = QztcTypography.meta,
                    color = colors.mut,
                )
            }
        } else {
            val periodStart = periodFor(focus.periodStart)
            val periodEnd = periodFor(focus.periodEnd)
            val label = when (state) {
                FocusState.IN_CLASS -> "正在上课"
                FocusState.BETWEEN -> "课间休息 · 下一节"
                FocusState.PREVIEW -> "当天第一节"
                else -> "下一节"
            }.let { if (lateNight) "夜深了 · 早点休息" else it }
            val countdown = when (state) {
                FocusState.IN_CLASS -> "距下课还有 ${Duration.between(now, periodEnd.endTime).toMinutes()} 分钟"
                FocusState.BEFORE, FocusState.BETWEEN -> {
                    val minutes = Duration.between(now, periodStart.startTime).toMinutes()
                    if (minutes >= 60) "还有 ${minutes / 60} 小时 ${minutes % 60} 分" else "还有 $minutes 分钟"
                }
                else -> ""
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 150.dp)) {
                Box(Modifier.padding(vertical = QztcSpacing.lg).width(4.dp).fillMaxHeight().background(focus.visualColor(colors.isDark).bar))
                Column(Modifier.padding(QztcSpacing.xl).weight(1f), verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, style = QztcTypography.compact, color = colors.accent)
                        if (countdown.isNotEmpty()) Text(countdown, style = QztcTypography.meta, color = colors.mut)
                    }
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                        Text(periodStart.startTime.format(timeFormatter), style = QztcTypography.timeFocus, color = colors.ink)
                        Text("– ${periodEnd.endTime.format(timeFormatter)} · ${displayPeriodRangeLabel(focus.periodStart, focus.periodEnd)}", style = QztcTypography.meta, color = colors.mut)
                    }
                    Text(focus.course.name, style = QztcTypography.pageTitle, color = colors.ink)
                    Text("${focus.room} · ${focus.teacher}", style = QztcTypography.meta, color = colors.mut)
                }
            }
        }
    }
}

@Composable
private fun DayProgress(
    occurrences: List<DemoOccurrence>,
    now: LocalTime,
    periodFor: (Int) -> cn.qztc.timetable.core.domain.model.Period,
) {
    val colors = LocalQztcColors.current
    val status = when {
        now.hour >= 23 || now.hour < 6 -> "夜深了 · 早点休息"
        occurrences.any { it.statusAt(now, periodFor) == OccurrenceStatus.CURRENT } -> "上课中"
        occurrences.any { it.statusAt(now, periodFor) == OccurrenceStatus.UPCOMING } && occurrences.any { it.statusAt(now, periodFor) == OccurrenceStatus.ENDED } -> "课间休息"
        occurrences.any { it.statusAt(now, periodFor) == OccurrenceStatus.UPCOMING } -> "还没开始上课"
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
                val pStart = periodFor(occurrence.periodStart).startTime.toMinutes()
                val pEnd = periodFor(occurrence.periodEnd).endTime.toMinutes()
                val x1 = ((pStart - start) / total).coerceIn(0f, 1f) * size.width
                val x2 = ((pEnd - start) / total).coerceIn(0f, 1f) * size.width
                drawLine(occurrence.visualColor(colors.isDark).bar.copy(alpha = if (occurrence.cancelled) .25f else .85f), Offset(x1, size.height / 2), Offset(x2, size.height / 2), 5.dp.toPx(), StrokeCap.Round)
            }
            val nowX = ((now.toMinutes() - start) / total).coerceIn(0f, 1f) * size.width
            drawCircle(colors.accent, 5.5.dp.toPx(), Offset(nowX, size.height / 2))
            drawCircle(Color.White, 2.dp.toPx(), Offset(nowX, size.height / 2))
        }
    }
}

@Composable
private fun CourseRow(
    occurrence: DemoOccurrence,
    status: OccurrenceStatus,
    periodFor: (Int) -> cn.qztc.timetable.core.domain.model.Period,
    selected: Boolean,
    onTap: (Float) -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    val settings = LocalGlassSettings.current
    val palette = occurrence.visualColor(colors.isDark)
    var rowSize by remember(occurrence.id) { mutableStateOf(IntSize.Zero) }
    val edgeRotation = remember(occurrence.id) { Animatable(0f) }
    LaunchedEffect(selected, settings.reduceMotion, settings.effectiveQuality) {
        edgeRotation.snapTo(0f)
        if (selected && !settings.reduceMotion && settings.effectiveQuality == GlassQuality.FULL_LENS) {
            while (true) {
                edgeRotation.animateTo(360f, tween(MotionSpec.SELECTED_EDGE_SPIN_MS, easing = LinearEasing))
                edgeRotation.snapTo(0f)
            }
        }
    }
    val chip = when {
        occurrence.cancelled -> "停课"
        occurrence.moved -> "已调课"
        status == OccurrenceStatus.CURRENT -> "上课中"
        status == OccurrenceStatus.ENDED -> "已结束"
        else -> null
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
            .onSizeChanged { rowSize = it }
            .semantics {
                this.selected = selected
                customActions = listOf(
                    CustomAccessibilityAction("打开课程菜单") {
                        onOpenMenu()
                        true
                    },
                )
            }
            .pointerInput(occurrence.id) {
                detectTapGestures { offset -> onTap(offset.x / size.width.coerceAtLeast(1)) }
            }
            .pressable(),
    ) {
        GlassSurface(
            role = GlassRole.CONTENT,
            modifier = Modifier.fillMaxSize().alpha(if (status == OccurrenceStatus.ENDED) .56f else 1f),
            shape = RoundedCornerShape(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(QztcSpacing.md),
            ) {
                val period = periodFor(occurrence.periodStart)
                Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(period.startTime.format(timeFormatter), style = QztcTypography.meta, color = colors.ink)
                    Text(displayPeriodRangeLabel(occurrence.periodStart, occurrence.periodEnd), style = QztcTypography.compact, color = colors.mut)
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
                    Spacer(Modifier.height(3.dp))
                    if (occurrence.teacher.isNotBlank()) {
                        Text(occurrence.teacher, style = QztcTypography.meta, color = colors.mut, maxLines = 1, overflow = TextOverflow.Clip)
                    }
                    Text(occurrence.room, style = QztcTypography.meta, color = colors.mut, maxLines = 1, overflow = TextOverflow.Clip)
                }
            }
        }
        if (selected) {
            val selectedEdgeShader = remember(colors.accent, palette.bar, rowSize) {
                SweepGradient(
                    rowSize.width.coerceAtLeast(1) / 2f,
                    rowSize.height.coerceAtLeast(1) / 2f,
                    intArrayOf(
                        colors.accent.toArgb(),
                        Color.White.copy(alpha = .94f).toArgb(),
                        palette.bar.toArgb(),
                        colors.accent.toArgb(),
                    ),
                    null,
                )
            }
            val selectedEdgeMatrix = remember { Matrix() }
            val selectedEdgePaint = remember {
                Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
            }
            Canvas(Modifier.fillMaxSize()) {
                val strokeWidth = 1.6.dp.toPx()
                if (settings.effectiveQuality == GlassQuality.FULL_LENS) {
                    selectedEdgePaint.strokeWidth = strokeWidth
                    selectedEdgeShader.setLocalMatrix(
                        selectedEdgeMatrix.apply {
                            setRotate(edgeRotation.value, center.x, center.y)
                        },
                    )
                    selectedEdgePaint.shader = selectedEdgeShader
                    drawContext.canvas.nativeCanvas.drawRoundRect(
                        strokeWidth / 2f,
                        strokeWidth / 2f,
                        size.width - strokeWidth / 2f,
                        size.height - strokeWidth / 2f,
                        18.dp.toPx(),
                        18.dp.toPx(),
                        selectedEdgePaint,
                    )
                } else {
                    drawRoundRect(
                        color = colors.accent,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
                        style = Stroke(strokeWidth),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CourseDetailPage(
    occurrence: DemoOccurrence,
    presetColors: List<Int> = CoursePalette.indices.toList(),
    amapWebKey: String = "",
    amapSecurityJsCode: String = "",
    reminderLabel: String = "跟随全局 · 提前 15 分钟",
    totalWeeks: Int = 20,
    onSaveEdit: (CourseEditDraft) -> Unit = {},
    onDelete: () -> Unit = {},
    onBack: () -> Unit,
) {
    val colors = LocalQztcColors.current
    val palette = occurrence.visualColor(colors.isDark)
    var editing by remember(occurrence.id) { mutableStateOf(false) }
    var routing by remember(occurrence.id) { mutableStateOf(false) }
    if (routing) {
        BackHandler { routing = false }
        CampusRouteScreen(
            rawDestination = occurrence.room,
            amapWebKey = amapWebKey,
            amapSecurityJsCode = amapSecurityJsCode,
            onBack = { routing = false },
        )
        return
    }
    if (editing) {
        CourseEditPage(
            occurrence = occurrence,
            presetColors = presetColors,
            totalWeeks = totalWeeks,
            onBack = { editing = false },
            onSave = {
                onSaveEdit(it)
                onBack()
            },
            onDelete = {
                onDelete()
                onBack()
            },
        )
        return
    }

    BackHandler { onBack() }
    Column(Modifier.fillMaxSize()) {
        GlassSurface(
            role = GlassRole.FUNCTIONAL,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).fillMaxWidth(),
            pressGlint = true,
        ) {
            Row(Modifier.height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = colors.ink) }
                Text("课程详情", style = QztcTypography.pageTitle, color = colors.ink, modifier = Modifier.weight(1f))
                IconButton(onClick = { editing = true }) {
                    Icon(Icons.Outlined.Edit, contentDescription = "编辑课程", tint = colors.ink)
                }
            }
        }
        Column(Modifier.padding(QztcSpacing.xl), verticalArrangement = Arrangement.spacedBy(QztcSpacing.lg)) {
            Box(Modifier.width(56.dp).height(6.dp).clip(CircleShape).background(palette.bar))
            Text(occurrence.course.name, style = QztcTypography.pageTitle, color = colors.ink)
            GlassSurface(role = GlassRole.CONTENT, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(QztcSpacing.xl), verticalArrangement = Arrangement.spacedBy(QztcSpacing.md)) {
                    DetailLine("时间", "周${listOf("一", "二", "三", "四", "五", "六", "日")[occurrence.weekday - 1]} · ${displayPeriodRangeLabel(occurrence.periodStart, occurrence.periodEnd)}")
                    DetailLine("教室", occurrence.room)
                    DetailLine("教师", occurrence.teacher)
                    DetailLine("提醒", reminderLabel)
                    ActionRow(Icons.Outlined.NearMe, "校内导航", CampusPlaceResolver.buildingName(occurrence.room)) {
                        routing = true
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseEditPage(
    occurrence: DemoOccurrence,
    presetColors: List<Int>,
    totalWeeks: Int,
    onBack: () -> Unit,
    onSave: (CourseEditDraft) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalQztcColors.current
    val paletteCount = presetColors.size
    val initialWeeks = remember(occurrence.id, totalWeeks) {
        occurrence.weeks.ifEmpty { (1..totalWeeks.coerceAtLeast(1)).toList() }.toSet()
    }
    var name by remember(occurrence.id) { mutableStateOf(occurrence.course.name) }
    var teacher by remember(occurrence.id) { mutableStateOf(occurrence.teacher) }
    var room by remember(occurrence.id) { mutableStateOf(occurrence.room) }
    var weekday by remember(occurrence.id) { mutableStateOf(occurrence.weekday) }
    var startSlotIndex by remember(occurrence.id) { mutableStateOf(displaySlotIndexForActual(occurrence.periodStart)) }
    var endSlotIndex by remember(occurrence.id) { mutableStateOf(displaySlotIndexForActual(occurrence.periodEnd)) }
    var selectedWeeks by remember(occurrence.id, totalWeeks) { mutableStateOf(initialWeeks) }
    val initialColorValue = remember(occurrence.id, paletteCount) {
        occurrence.course.color ?: occurrence.paletteIndex
    }
    var colorValue by remember(occurrence.id, paletteCount) {
        mutableStateOf(initialColorValue)
    }
    var startMenuOpen by remember { mutableStateOf(false) }
    var endMenuOpen by remember { mutableStateOf(false) }
    var deleteDialogOpen by remember { mutableStateOf(false) }

    fun save() {
        if (name.isBlank() || selectedWeeks.isEmpty()) return
        val startSlot = timetableDisplayPeriodSlots[startSlotIndex]
        val endSlot = timetableDisplayPeriodSlots[endSlotIndex]
        onSave(
            CourseEditDraft(
                name = name.trim(),
                teacher = teacher.trim(),
                room = room.trim(),
                weekday = weekday,
                periodStart = startSlot.actualStart,
                periodEnd = endSlot.actualEnd,
                weeks = selectedWeeks.sorted(),
                color = colorValue,
            ),
        )
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = QztcSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
    ) {
        item {
            GlassSurface(
                role = GlassRole.FUNCTIONAL,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).fillMaxWidth(),
                pressGlint = true,
            ) {
                Row(Modifier.height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = colors.ink) }
                    Text("编辑课程", style = QztcTypography.pageTitle, color = colors.ink, modifier = Modifier.weight(1f))
                    IconButton(onClick = ::save, enabled = name.isNotBlank() && selectedWeeks.isNotEmpty()) {
                        Icon(Icons.Outlined.Check, contentDescription = "保存", tint = colors.accentDeep)
                    }
                }
            }
        }
        item {
            Column(
                Modifier.padding(horizontal = QztcSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
            ) {
                EditCourseField("课程名", name, { name = it })
                EditCourseField("教室", room, { room = it })
                EditCourseField("教师", teacher, { teacher = it })
                FormLabel("上课日期")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEachIndexed { index, label ->
                        EditChoice(
                            text = "周$label",
                            selected = weekday == index + 1,
                            modifier = Modifier.weight(1f),
                        ) { weekday = index + 1 }
                    }
                }
                FormLabel("上课时间")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { startMenuOpen = !startMenuOpen; endMenuOpen = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.solid),
                        ) {
                            Text(timetableDisplayPeriodSlots[startSlotIndex].label, maxLines = 1)
                        }
                        if (startMenuOpen) {
                            PeriodChoicePanel(
                                selectedIndex = startSlotIndex,
                                options = timetableDisplayPeriodSlots,
                                onSelect = {
                                    startSlotIndex = it
                                    if (endSlotIndex < it) endSlotIndex = it
                                    startMenuOpen = false
                                },
                            )
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { endMenuOpen = !endMenuOpen; startMenuOpen = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.solid),
                        ) {
                            Text(timetableDisplayPeriodSlots[endSlotIndex].label, maxLines = 1)
                        }
                        if (endMenuOpen) {
                            PeriodChoicePanel(
                                selectedIndex = endSlotIndex,
                                options = timetableDisplayPeriodSlots.drop(startSlotIndex),
                                indexOffset = startSlotIndex,
                                onSelect = { endSlotIndex = it; endMenuOpen = false },
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    FormLabel("上课周数", modifier = Modifier.weight(1f))
                    TextButton(onClick = { selectedWeeks = (1..totalWeeks.coerceAtLeast(1)).toSet() }) { Text("全选") }
                    TextButton(onClick = { selectedWeeks = (1..totalWeeks.coerceAtLeast(1)).filter { it % 2 == 1 }.toSet() }) { Text("单周") }
                    TextButton(onClick = { selectedWeeks = (1..totalWeeks.coerceAtLeast(1)).filter { it % 2 == 0 }.toSet() }) { Text("双周") }
                }
                (1..totalWeeks.coerceAtLeast(1)).toList().chunked(6).forEach { rowWeeks ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowWeeks.forEach { weekNo ->
                            EditChoice(
                                text = weekNo.toString(),
                                selected = weekNo in selectedWeeks,
                                modifier = Modifier.weight(1f),
                            ) {
                                selectedWeeks = if (weekNo in selectedWeeks) {
                                    selectedWeeks - weekNo
                                } else {
                                    selectedWeeks + weekNo
                                }
                            }
                        }
                    }
                }
                FormLabel("颜色")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(coursePresetColor(colorValue)),
                    )
                    Column(Modifier.padding(start = 10.dp).weight(1f)) {
                        Text("当前颜色", style = QztcTypography.compact, color = colors.ink)
                        Text("从下方调色盘选择", style = QztcTypography.meta, color = colors.mut)
                    }
                }
                if (presetColors.isEmpty()) {
                    Text("暂无预选颜色，请先到“我的”管理调色盘。", style = QztcTypography.meta, color = colors.mut)
                }
                presetColors.chunked(6).forEach { rowColors ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowColors.forEach { presetColor ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .background(coursePresetColor(presetColor))
                                    .border(
                                        width = if (colorValue == presetColor) 2.dp else 0.dp,
                                        color = if (colorValue == presetColor) colors.accent else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        colorValue = presetColor
                                    },
                            )
                        }
                        repeat(6 - rowColors.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                OutlinedButton(
                    onClick = { deleteDialogOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("删除课程")
                }
            }
        }
    }

    if (deleteDialogOpen) {
        AlertDialog(
            onDismissRequest = { deleteDialogOpen = false },
            title = { Text("删除这门课程？") },
            text = { Text("删除后会从当前学期课表中移除全部相关课次。") },
            confirmButton = {
                Button(
                    onClick = {
                        deleteDialogOpen = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                ) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { deleteDialogOpen = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun FormLabel(text: String, modifier: Modifier = Modifier) {
    val colors = LocalQztcColors.current
    Text(
        text,
        style = QztcTypography.meta,
        color = colors.ink,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.solid.copy(alpha = .90f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
}

@Composable
private fun PeriodChoicePanel(
    selectedIndex: Int,
    options: List<DisplayPeriodSlot>,
    indexOffset: Int = 0,
    onSelect: (Int) -> Unit,
) {
    val colors = LocalQztcColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.solid)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp)),
    ) {
        options.forEachIndexed { localIndex, option ->
            val index = localIndex + indexOffset
            Text(
                option.label,
                style = QztcTypography.body,
                color = if (index == selectedIndex) colors.accentDeep else colors.ink,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (index == selectedIndex) colors.accentSoft else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun EditCourseField(label: String, value: String, onValueChange: (String) -> Unit) {
    val colors = LocalQztcColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FormLabel(label)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.solid.copy(alpha = .82f))
                .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 13.dp),
            singleLine = true,
            textStyle = QztcTypography.body.copy(color = colors.ink),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        )
    }
}

private fun coursePresetColor(value: Int): Color =
    if (value in CoursePalette.indices) CoursePalette[value].bar else Color(value)

@Composable
private fun EditChoice(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalQztcColors.current
    Box(
        modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.accent else colors.solid.copy(alpha = .78f))
            .border(if (selected) 0.dp else .5.dp, colors.line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = QztcTypography.compact, color = if (selected) colors.onAccent else colors.ink)
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val colors = LocalQztcColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = QztcTypography.meta, color = colors.mut)
        Text(value, style = QztcTypography.body, color = colors.ink)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseReminderSheet(
    occurrence: DemoOccurrence,
    globalMinutes: Int,
    overrideMinutes: Int?,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember(occurrence.id, globalMinutes, overrideMinutes) { mutableStateOf(overrideMinutes ?: -1) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(bottom = QztcSpacing.xxl)) {
            Row(Modifier.padding(horizontal = QztcSpacing.xl, vertical = QztcSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Alarm, contentDescription = null)
                Spacer(Modifier.width(QztcSpacing.md))
                Column {
                    Text("上课提醒", style = QztcTypography.pageTitle)
                    Text(occurrence.course.name, style = QztcTypography.meta)
                }
            }
            listOf(-1, 5, 10, 15, 30, 60, 0).forEach { minutes ->
                ChoiceRow(
                    title = when (minutes) {
                        -1 -> "跟随全局"
                        0 -> "本课不提醒"
                        else -> "提前 $minutes 分钟"
                    },
                    value = if (minutes == -1) "当前：提前 $globalMinutes 分钟" else "",
                    selected = selected == minutes,
                ) {
                    selected = minutes
                    onSelect(minutes.takeIf { it >= 0 })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseNavigationSheet(
    occurrence: DemoOccurrence,
    onOfflineMap: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val normalizedRoom = CampusPlaceResolver.normalize(occurrence.room)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(bottom = QztcSpacing.xxl)) {
            Text("前往 $normalizedRoom", style = QztcTypography.pageTitle, modifier = Modifier.padding(horizontal = QztcSpacing.xl, vertical = QztcSpacing.md))
            ActionRow(Icons.Outlined.NearMe, "校内离线路线", "内置校园路网", onOfflineMap)
            ActionRow(Icons.Outlined.LocationOn, "打开地图导航", "校内地点") {
                CampusPlaceResolver.routeIntent(context, occurrence.room)?.let { intent ->
                    runCatching { context.startActivity(intent) }
                }
                onDismiss()
            }
            ActionRow(Icons.Outlined.ContentCopy, "复制教室名称", occurrence.room) {
                clipboard.setText(AnnotatedString(occurrence.room))
                onDismiss()
            }
        }
    }
}

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String, onClick: () -> Unit) {
    val colors = LocalQztcColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp).clickable(onClick = onClick).padding(horizontal = QztcSpacing.xl),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.accent)
        Text(title, style = QztcTypography.body, color = colors.ink, modifier = Modifier.padding(start = QztcSpacing.md).weight(1f))
        Text(value, style = QztcTypography.meta, color = colors.mut)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateChoiceSheet(
    week: Int,
    selectedDay: Int,
    appliedChanges: Set<String>,
    semesterLabel: String,
    dateFor: (Int, Int) -> java.time.LocalDate,
    occurrencesFor: (Int, Set<String>) -> List<DemoOccurrence>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val names = listOf("一", "二", "三", "四", "五", "六", "日")
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(bottom = QztcSpacing.xxl)) {
            Text("选择日期 · 第${week}周 · $semesterLabel", style = QztcTypography.pageTitle, modifier = Modifier.padding(horizontal = QztcSpacing.xxl, vertical = QztcSpacing.sm))
            (1..7).forEach { day ->
                val date = dateFor(week, day)
                val count = occurrencesFor(week, appliedChanges).count { it.weekday == day && !it.ghost }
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

private fun DemoOccurrence.statusAt(
    now: LocalTime,
    periodFor: (Int) -> cn.qztc.timetable.core.domain.model.Period,
): OccurrenceStatus {
    if (cancelled) return OccurrenceStatus.CANCELLED
    val start = periodFor(periodStart).startTime
    val end = periodFor(periodEnd).endTime
    return when {
        !now.isBefore(end) -> OccurrenceStatus.ENDED
        !now.isBefore(start) -> OccurrenceStatus.CURRENT
        else -> OccurrenceStatus.UPCOMING
    }
}

private fun LocalTime.toMinutes(): Int = hour * 60 + minute
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun DemoOccurrence.reminderLabel(globalMinutes: Int, overrideMinutes: Int?): String = when (overrideMinutes) {
    null -> "跟随全局 · 提前 $globalMinutes 分钟"
    0 -> "本课不提醒"
    else -> "本课覆盖 · 提前 $overrideMinutes 分钟"
}
