package cn.qztc.timetable.feature.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.motion.pressable
import cn.qztc.timetable.core.ui.theme.CoursePalette
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography
import kotlin.math.abs

private val timeColumnWidth = 44.dp
private val periodHeight = 58.dp
private val lunchFoldedHeight = 30.dp
private val lunchExpandedHeight = 64.dp
private const val currentWeek = 2

@Composable
fun WeekScreen(
    scheduleState: DemoScheduleState,
    onOpenDay: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var week by remember { mutableStateOf(currentWeek) }
    var weekSheetOpen by remember { mutableStateOf(false) }
    var previewControlsVisible by remember { mutableStateOf(false) }
    var previewPressed by remember { mutableStateOf(false) }
    var previewLocked by remember { mutableStateOf(false) }
    var lunchExpandedByUser by remember(week) { mutableStateOf(false) }
    var horizontalDrag by remember { mutableFloatStateOf(0f) }

    val canPreview = week == currentWeek && scheduleState.pending.isNotEmpty()
    val previewing = canPreview && (previewPressed || previewLocked)
    val previewChanges = if (previewing) scheduleState.applied.toSet() + scheduleState.pending else scheduleState.applied.toSet()
    val occurrences = DemoTimetableRepository.occurrences(
        week = week,
        appliedChanges = previewChanges,
        includeMovedGhost = previewing && "ch1" in scheduleState.pending,
    )
    val hasLunchClass = occurrences.any { !it.ghost && it.periodStart <= 6 && it.periodEnd >= 5 }
    val compactWeekend = occurrences.none { !it.ghost && it.weekday >= 6 }
    val lunchExpanded = hasLunchClass || lunchExpandedByUser
    val lunchHeight = if (lunchExpanded) lunchExpandedHeight else lunchFoldedHeight

    Column(modifier.fillMaxSize()) {
        WeekTopBar(
            week = week,
            onPrevious = { week = (week - 1).coerceAtLeast(1) },
            onNext = { week = (week + 1).coerceAtMost(20) },
            onTitleClick = { weekSheetOpen = true },
            onCurrentWeek = { week = currentWeek },
        )
        if (previewing) PreviewPill(previewLocked)
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(week) {
                    detectHorizontalDragGestures(
                        onDragStart = { horizontalDrag = 0f },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            horizontalDrag += amount
                        },
                        onDragEnd = {
                            if (abs(horizontalDrag) >= 60.dp.toPx()) {
                                week = (week + if (horizontalDrag < 0) 1 else -1).coerceIn(1, 20)
                            }
                            horizontalDrag = 0f
                        },
                        onDragCancel = { horizontalDrag = 0f },
                    )
                },
        ) {
            Column(Modifier.fillMaxSize()) {
                WeekHeader(
                    week = week,
                    todayDay = scheduleState.scenario.weekday,
                    compactWeekend = compactWeekend,
                    previewAvailable = canPreview,
                    previewControlsVisible = previewControlsVisible,
                    onTogglePreviewControls = {
                        previewControlsVisible = !previewControlsVisible
                        if (!previewControlsVisible) previewLocked = false
                    },
                    onOpenDay = onOpenDay,
                )
                BoxWithConstraints(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    WeekGrid(
                        occurrences = occurrences,
                        lunchHeight = lunchHeight,
                        lunchExpanded = lunchExpanded,
                        hasLunchClass = hasLunchClass,
                        compactWeekend = compactWeekend,
                        onToggleLunch = { if (!hasLunchClass) lunchExpandedByUser = !lunchExpandedByUser },
                        gridWidth = maxWidth,
                    )
                }
            }
            if (canPreview && previewControlsVisible) {
                PreviewControls(
                    locked = previewLocked,
                    onPressedChange = { previewPressed = it },
                    onToggleLocked = { previewLocked = !previewLocked },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }

    if (weekSheetOpen) {
        WeekChoiceSheet(
            selected = week,
            onSelect = { week = it; weekSheetOpen = false },
            onDismiss = { weekSheetOpen = false },
        )
    }
}

@Composable
private fun WeekTopBar(
    week: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onTitleClick: () -> Unit,
    onCurrentWeek: () -> Unit,
) {
    val colors = LocalQztcColors.current
    GlassSurface(
        role = GlassRole.FUNCTIONAL,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
        pressGlint = true,
    ) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "上一周", tint = colors.ink)
            }
            Row(
                modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(QztcCorners.functional)).clickable(onClick = onTitleClick).pressable(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("第 $week 周", style = QztcTypography.courseTitle, color = colors.ink)
                Spacer(Modifier.size(8.dp))
                if (week == currentWeek) {
                    Text("本周", style = QztcTypography.compact, color = colors.accentDeep)
                } else {
                    Text(
                        "回本周",
                        style = QztcTypography.compact,
                        color = colors.accentDeep,
                        modifier = Modifier.clip(CircleShape).background(colors.accentSoft).clickable(onClick = onCurrentWeek).padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }
            }
            IconButton(onClick = onNext) {
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "下一周", tint = colors.ink)
            }
        }
    }
}

@Composable
private fun WeekHeader(
    week: Int,
    todayDay: Int,
    compactWeekend: Boolean,
    previewAvailable: Boolean,
    previewControlsVisible: Boolean,
    onTogglePreviewControls: () -> Unit,
    onOpenDay: (Int) -> Unit,
) {
    val colors = LocalQztcColors.current
    val names = listOf("一", "二", "三", "四", "五", "六", "日")
    Row(Modifier.fillMaxWidth().height(54.dp)) {
        GlassSurface(
            role = GlassRole.CONTENT,
            modifier = Modifier.size(timeColumnWidth, 54.dp).clickable(enabled = previewAvailable, onClick = onTogglePreviewControls),
            shape = RoundedCornerShape(0.dp),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (previewAvailable) {
                    Icon(
                        if (previewControlsVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = if (previewControlsVisible) "隐藏变化预览" else "显示变化预览",
                        tint = if (previewControlsVisible) colors.accent else colors.faint,
                        modifier = Modifier.size(20.dp),
                    )
                    Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(6.dp).clip(CircleShape).background(colors.warn))
                }
            }
        }
        names.forEachIndexed { index, name ->
            val day = index + 1
            val date = DemoTimetableRepository.dateFor(week, day)
            val isToday = week == currentWeek && day == todayDay
            Box(
                Modifier
                    .weight(if (compactWeekend && day >= 6) .55f else 1f)
                    .fillMaxSize()
                    .background(if (isToday) colors.accent else colors.solid.copy(alpha = .78f))
                    .border(.5.dp, colors.line)
                    .clickable { onOpenDay(day) }
                    .pressable(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("周$name", style = QztcTypography.compact, color = if (isToday) colors.onAccent else colors.ink)
                    Text("${date.monthValue}/${date.dayOfMonth}", style = QztcTypography.compact, color = if (isToday) colors.onAccent else colors.mut)
                }
            }
        }
    }
}

@Composable
private fun WeekGrid(
    occurrences: List<DemoOccurrence>,
    lunchHeight: Dp,
    lunchExpanded: Boolean,
    hasLunchClass: Boolean,
    compactWeekend: Boolean,
    onToggleLunch: () -> Unit,
    gridWidth: Dp,
) {
    val totalHeight = periodHeight * 11 + lunchHeight
    val unitWidth = (gridWidth - timeColumnWidth) / if (compactWeekend) 6.1f else 7f
    Box(Modifier.fillMaxWidth().height(totalHeight)) {
        Column(Modifier.fillMaxWidth()) {
            (1..4).forEach { PeriodGridRow(it, compactWeekend) }
            LunchGridRow(lunchHeight, lunchExpanded, hasLunchClass, onToggleLunch)
            (7..13).forEach { PeriodGridRow(it, compactWeekend) }
        }
        occurrences.forEach { occurrence ->
            CourseBlock(
                occurrence = occurrence,
                unitWidth = unitWidth,
                compactWeekend = compactWeekend,
                lunchHeight = lunchHeight,
            )
        }
    }
}

@Composable
private fun PeriodGridRow(periodNo: Int, compactWeekend: Boolean) {
    val colors = LocalQztcColors.current
    val period = DemoTimetableRepository.periods.first { it.no == periodNo }
    Row(Modifier.fillMaxWidth().height(periodHeight)) {
        Box(
            Modifier.size(timeColumnWidth, periodHeight).background(colors.solid.copy(alpha = .72f)).border(.5.dp, colors.line),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(periodNo.toString(), style = QztcTypography.compact, color = colors.ink)
                Text(period.startTime.toString(), style = QztcTypography.compact, color = colors.mut)
            }
        }
        repeat(7) { index ->
            Box(
                Modifier
                    .weight(if (compactWeekend && index >= 5) .55f else 1f)
                    .fillMaxSize()
                    .background(colors.solid.copy(alpha = .34f))
                    .border(.5.dp, colors.line),
            )
        }
    }
}

@Composable
private fun LunchGridRow(height: Dp, expanded: Boolean, hasClass: Boolean, onClick: () -> Unit) {
    val colors = LocalQztcColors.current
    Row(Modifier.fillMaxWidth().height(height).clickable(enabled = !hasClass, onClick = onClick)) {
        Box(
            Modifier.size(timeColumnWidth, height).background(colors.solid.copy(alpha = .76f)).border(.5.dp, colors.line),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (expanded) "午间\n5-6" else "午间", style = QztcTypography.compact, color = colors.mut, textAlign = TextAlign.Center)
        }
        Box(
            Modifier.weight(1f).fillMaxSize().background(colors.solid.copy(alpha = .44f)).border(.5.dp, colors.line),
            contentAlignment = Alignment.Center,
        ) {
            if (!hasClass) Text(if (expanded) "12:20—14:00 · 点击折叠" else "12:00—14:20 · 点击展开", style = QztcTypography.compact, color = colors.faint)
        }
    }
}

@Composable
private fun CourseBlock(occurrence: DemoOccurrence, unitWidth: Dp, compactWeekend: Boolean, lunchHeight: Dp) {
    val colors = LocalQztcColors.current
    val palette = CoursePalette[occurrence.paletteIndex]
    val y = when {
        occurrence.periodStart <= 4 -> periodHeight * (occurrence.periodStart - 1)
        occurrence.periodStart <= 6 -> periodHeight * 4
        else -> periodHeight * 4 + lunchHeight + periodHeight * (occurrence.periodStart - 7)
    }
    val height = when {
        occurrence.periodStart <= 4 -> periodHeight * (occurrence.periodEnd - occurrence.periodStart + 1)
        occurrence.periodStart <= 6 -> lunchHeight
        else -> periodHeight * (occurrence.periodEnd - occurrence.periodStart + 1)
    }
    val shape = RoundedCornerShape(QztcCorners.courseBlock)
    val precedingWeight = (1 until occurrence.weekday).sumOf { day ->
        if (compactWeekend && day >= 6) .55 else 1.0
    }.toFloat()
    val dayWeight = if (compactWeekend && occurrence.weekday >= 6) .55f else 1f
    val blockModifier = Modifier
        .offset(x = timeColumnWidth + unitWidth * precedingWeight, y = y)
        .padding(2.dp)
        .size(unitWidth * dayWeight - 1.dp, height - 1.dp)
        .alpha(if (occurrence.cancelled || occurrence.ghost) .58f else 1f)

    if (occurrence.ghost) {
        Box(
            blockModifier.border(1.dp, colors.warn, shape).clip(shape).background(colors.warnSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text("已调至\n周四", style = QztcTypography.compact, color = colors.warn, textAlign = TextAlign.Center)
        }
        return
    }

    GlassSurface(role = GlassRole.CONTENT, modifier = blockModifier, shape = shape) {
        Column(
            Modifier.fillMaxSize().background(palette.bg(colors.isDark).copy(alpha = .82f)).padding(horizontal = 4.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (occurrence.cancelled || occurrence.moved) {
                Text(
                    if (occurrence.cancelled) "停" else "调",
                    style = QztcTypography.compact,
                    color = if (occurrence.cancelled) colors.danger else colors.warn,
                    modifier = Modifier.align(Alignment.End),
                )
            }
            Text(
                occurrence.course.name,
                style = QztcTypography.compact.copy(textDecoration = if (occurrence.cancelled) TextDecoration.LineThrough else null),
                color = palette.tx(colors.isDark),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(occurrence.room, style = QztcTypography.compact, color = palette.tx(colors.isDark).copy(alpha = .78f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PreviewPill(locked: Boolean) {
    val colors = LocalQztcColors.current
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.Center) {
        Text(
            if (locked) "正在固定显示变化后" else "正在预览变化后",
            style = QztcTypography.compact,
            color = colors.warn,
            modifier = Modifier.clip(CircleShape).background(colors.warnSoft).padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun PreviewControls(
    locked: Boolean,
    onPressedChange: (Boolean) -> Unit,
    onToggleLocked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    GlassSurface(
        role = GlassRole.FUNCTIONAL,
        modifier = modifier.padding(12.dp).fillMaxWidth(),
        pressGlint = true,
    ) {
        Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(colors.accentSoft)
                    .pointerInput(Unit) {
                        detectTapGestures(onPress = {
                            onPressedChange(true)
                            tryAwaitRelease()
                            onPressedChange(false)
                        })
                    },
                contentAlignment = Alignment.Center,
            ) { Text("按住看变化后", style = QztcTypography.body, color = colors.accentDeep) }
            Spacer(Modifier.size(8.dp))
            Box(
                Modifier.height(46.dp).clip(CircleShape).clickable(onClick = onToggleLocked).pressable().padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text(if (locked) "恢复" else "切换", style = QztcTypography.body, color = colors.ink) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeekChoiceSheet(selected: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(bottom = QztcSpacing.xxl)) {
            Text("选择周次", style = QztcTypography.pageTitle, modifier = Modifier.padding(horizontal = QztcSpacing.xxl, vertical = QztcSpacing.sm))
            (1..20).chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.lg)) {
                    row.forEach { week ->
                        Row(
                            Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(12.dp)).clickable { onSelect(week) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = week == selected, onClick = { onSelect(week) })
                            Text(week.toString(), style = QztcTypography.meta)
                        }
                    }
                }
            }
        }
    }
}
