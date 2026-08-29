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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
private val periodHeight = 54.dp
private val lunchFoldedHeight = 30.dp
private val lunchExpandedHeight = 64.dp
private val gridGap = 3.dp
private const val currentWeek = 2

@Composable
fun WeekScreen(
    scheduleState: DemoScheduleState,
    onOpenDay: (Int) -> Unit,
    onOpenSync: () -> Unit = {},
    resetToCurrentWeekRequest: Int = 0,
    modifier: Modifier = Modifier,
) {
    var week by remember { mutableStateOf(currentWeek) }
    var weekSheetOpen by remember { mutableStateOf(false) }
    var previewControlsVisible by remember { mutableStateOf(false) }
    var previewPressed by remember { mutableStateOf(false) }
    var previewLocked by remember { mutableStateOf(false) }
    var lunchExpandedByUser by remember(week) { mutableStateOf(false) }
    var horizontalDrag by remember { mutableFloatStateOf(0f) }
    var detailOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }

    LaunchedEffect(resetToCurrentWeekRequest) {
        if (resetToCurrentWeekRequest > 0) week = currentWeek
    }

    detailOccurrence?.let { occurrence ->
        CourseDetailPage(occurrence = occurrence, onBack = { detailOccurrence = null })
        return
    }

    val canPreview = week == currentWeek && scheduleState.pending.isNotEmpty()
    val previewing = canPreview && (previewPressed || previewLocked)
    val previewChanges = if (previewing) scheduleState.applied.toSet() + scheduleState.pending else scheduleState.applied.toSet()
    val occurrences = DemoTimetableRepository.occurrences(
        week = week,
        appliedChanges = previewChanges,
        includeMovedGhost = previewing && "ch1" in scheduleState.pending,
    )
    // The prototype's ten display periods keep noon outside the course grid.
    // Real imported noon meetings can later disable this band from the domain projection.
    val hasLunchClass = false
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
            onSyncClick = onOpenSync,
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
                BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 14.dp, end = 14.dp, bottom = 150.dp),
                ) {
                    WeekGrid(
                        occurrences = occurrences,
                        lunchHeight = lunchHeight,
                        lunchExpanded = lunchExpanded,
                        hasLunchClass = hasLunchClass,
                        compactWeekend = compactWeekend,
                        onToggleLunch = { if (!hasLunchClass) lunchExpandedByUser = !lunchExpandedByUser },
                        onCourseClick = { detailOccurrence = it },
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
    onSyncClick: () -> Unit,
) {
    val colors = LocalQztcColors.current
    GlassSurface(
        role = GlassRole.FUNCTIONAL,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).fillMaxWidth(),
        pressGlint = true,
    ) {
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "上一周",
                onClick = onPrevious,
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(QztcCorners.functional))
                    .clickable(onClick = onTitleClick)
                    .pressable(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("第${week}周", style = QztcTypography.courseTitle, color = colors.ink)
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
            TopIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = "下一周",
                onClick = onNext,
            )
            Spacer(Modifier.width(8.dp))
            TopIconButton(
                icon = Icons.Outlined.Sync,
                contentDescription = "同步",
                onClick = onSyncClick,
            )
        }
    }
}

@Composable
private fun TopIconButton(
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
    Row(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(gridGap),
    ) {
        GlassSurface(
            role = GlassRole.CONTENT,
            modifier = Modifier
                .width(timeColumnWidth)
                .height(54.dp)
                .clickable(enabled = previewAvailable, onClick = onTogglePreviewControls),
            shape = RoundedCornerShape(10.dp),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (previewAvailable) {
                    Icon(
                        Icons.Outlined.Visibility,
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
                    .height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isToday) colors.accent else colors.solid.copy(alpha = .78f))
                    .border(.5.dp, colors.line)
                    .clickable { onOpenDay(day) }
                    .pressable(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("周$name", style = QztcTypography.compact, color = if (isToday) colors.onAccent else colors.ink)
                    Text("${date.monthValue}.${date.dayOfMonth}", style = QztcTypography.compact, color = if (isToday) colors.onAccent else colors.mut)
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
    onCourseClick: (DemoOccurrence) -> Unit,
    gridWidth: Dp,
) {
    val totalWeight = if (compactWeekend) 5f + .55f * 2f else 7f
    val unitWidth = (gridWidth - timeColumnWidth - gridGap * 7) / totalWeight
    val totalHeight = periodHeight * 10 + lunchHeight + gridGap * 10
    Box(Modifier.fillMaxWidth().height(totalHeight)) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(gridGap),
        ) {
            (1..4).forEach { PeriodGridRow(it, compactWeekend) }
            LunchGridRow(lunchHeight, lunchExpanded, hasLunchClass, onToggleLunch)
            (5..10).forEach { PeriodGridRow(it, compactWeekend) }
        }
        occurrences.forEach { occurrence ->
            CourseBlock(
                occurrence = occurrence,
                unitWidth = unitWidth,
                compactWeekend = compactWeekend,
                lunchHeight = lunchHeight,
                onClick = { if (!occurrence.ghost) onCourseClick(occurrence) },
            )
        }
    }
}

@Composable
private fun PeriodGridRow(periodNo: Int, compactWeekend: Boolean) {
    val colors = LocalQztcColors.current
    val period = DemoTimetableRepository.periodFor(periodNo)
    Row(
        Modifier.fillMaxWidth().height(periodHeight),
        horizontalArrangement = Arrangement.spacedBy(gridGap),
    ) {
        GlassSurface(
            role = GlassRole.CONTENT,
            modifier = Modifier.width(timeColumnWidth).height(periodHeight),
            shape = RoundedCornerShape(9.dp),
        ) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(periodNo.toString(), style = QztcTypography.compact, color = colors.ink)
                Text(period.startTime.toString(), style = QztcTypography.compact, color = colors.mut)
                Text(period.endTime.toString(), style = QztcTypography.compact, color = colors.mut)
            }
        }
        repeat(7) { index ->
            Box(
                Modifier
                    .weight(if (compactWeekend && index >= 5) .55f else 1f)
                    .height(periodHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.solid.copy(alpha = .34f))
                    .border(.5.dp, colors.line),
            )
        }
    }
}

@Composable
private fun LunchGridRow(height: Dp, expanded: Boolean, hasClass: Boolean, onClick: () -> Unit) {
    val colors = LocalQztcColors.current
    GlassSurface(
        role = GlassRole.CONTENT,
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clickable(enabled = !hasClass, onClick = onClick),
        shape = RoundedCornerShape(10.dp),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                if (hasClass) "午间有课" else if (expanded) "午间 12:00 – 14:20 · 点击收起 ▲" else "午间无课 · 点击展开 ▼",
                style = QztcTypography.compact,
                color = colors.mut,
            )
        }
    }
}

@Composable
private fun CourseBlock(
    occurrence: DemoOccurrence,
    unitWidth: Dp,
    compactWeekend: Boolean,
    lunchHeight: Dp,
    onClick: () -> Unit,
) {
    val colors = LocalQztcColors.current
    val palette = CoursePalette[occurrence.paletteIndex]
    val y = when {
        occurrence.periodStart <= 4 -> (periodHeight + gridGap) * (occurrence.periodStart - 1)
        else -> (periodHeight + gridGap) * 4 + gridGap + lunchHeight + gridGap +
            (periodHeight + gridGap) * (occurrence.periodStart - 5)
    }
    val periodCount = occurrence.periodEnd - occurrence.periodStart + 1
    val height = periodHeight * periodCount + gridGap * (periodCount - 1)
    val shape = RoundedCornerShape(QztcCorners.courseBlock)
    val precedingWeight = (1 until occurrence.weekday).sumOf { day ->
        if (compactWeekend && day >= 6) .55 else 1.0
    }.toFloat()
    val dayWeight = if (compactWeekend && occurrence.weekday >= 6) .55f else 1f
    val blockModifier = Modifier
        .offset(
            x = timeColumnWidth + gridGap + unitWidth * precedingWeight + gridGap * (occurrence.weekday - 1),
            y = y,
        )
        .size(unitWidth * dayWeight, height)
        .alpha(if (occurrence.cancelled || occurrence.ghost) .58f else 1f)
        .clickable(enabled = !occurrence.ghost, onClick = onClick)
        .pressable()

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
            verticalArrangement = Arrangement.SpaceBetween,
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
            if (locked) "变化后预览已固定" else "变化后预览中 · 松开恢复",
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
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Outlined.Visibility, contentDescription = null, tint = colors.accentDeep, modifier = Modifier.size(18.dp))
                    Text("按住看变化后", style = QztcTypography.body, color = colors.accentDeep)
                }
            }
            Spacer(Modifier.size(8.dp))
            Box(
                Modifier.height(46.dp).clip(CircleShape).clickable(onClick = onToggleLocked).pressable().padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text(if (locked) "退出预览" else "切换", style = QztcTypography.body, color = colors.ink) }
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
