package cn.qztc.timetable.feature.timetable

import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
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
import cn.qztc.timetable.core.domain.model.WeekendDisplayMode
import kotlin.math.abs

private val timeColumnWidth = 44.dp
// These are the compact defaults. Narrow columns get a taller row below so text is never
// compressed into a clipped single-line course cell.
private val defaultPeriodHeight = 58.dp
private val defaultLunchFoldedHeight = 26.dp
private val defaultLunchExpandedHeight = 58.dp
private val defaultEveningBreakHeight = 26.dp
private val gridGap = 2.dp
private val defaultWeekHeaderHeight = 36.dp
private val weekHeaderGap = 5.dp

private data class WeekGridMetrics(
    val periodHeight: Dp,
    val lunchFoldedHeight: Dp,
    val lunchExpandedHeight: Dp,
    val eveningBreakHeight: Dp,
    val headerHeight: Dp,
) {
    fun lunchHeight(hasClass: Boolean, expanded: Boolean): Dp = when {
        hasClass -> periodHeight + periodHeight + gridGap
        expanded -> lunchExpandedHeight
        else -> lunchFoldedHeight
    }
}

private fun weekGridMetrics(gridWidth: Dp, visibleDays: List<Int>, compactWeekend: Boolean): WeekGridMetrics {
    val totalWeight = visibleDays.sumOf { dayWeight(it, compactWeekend).toDouble() }.toFloat()
    val unitWidth = (gridWidth - timeColumnWidth - gridGap * visibleDays.size) / totalWeight.coerceAtLeast(1f)
    val rowHeight = when {
        unitWidth < 50.dp -> 84.dp
        unitWidth < 62.dp -> 72.dp
        else -> defaultPeriodHeight
    }
    return WeekGridMetrics(
        periodHeight = rowHeight,
        lunchFoldedHeight = defaultLunchFoldedHeight,
        lunchExpandedHeight = if (rowHeight > defaultPeriodHeight) 64.dp else defaultLunchExpandedHeight,
        eveningBreakHeight = defaultEveningBreakHeight,
        headerHeight = if (unitWidth < 58.dp) 42.dp else defaultWeekHeaderHeight,
    )
}

private data class DisplayCell(val weekday: Int, val period: Int)

private fun dayWeight(day: Int, compactWeekend: Boolean): Float =
    if (compactWeekend && day >= 6) .55f else 1f

@Composable
fun WeekScreen(
    scheduleState: DemoScheduleState,
    onOpenDay: (Int, Int) -> Unit,
    coursePresetColors: List<Int> = CoursePalette.indices.toList(),
    amapWebKey: String = "",
    amapSecurityJsCode: String = "",
    onOpenSync: () -> Unit = {},
    onSaveCourseEdit: (DemoOccurrence, CourseEditDraft) -> Unit = { _, _ -> },
    onDeleteCourse: (DemoOccurrence) -> Unit = {},
    resetToCurrentWeekRequest: Int = 0,
    weekendDisplayMode: WeekendDisplayMode = WeekendDisplayMode.HIDE_EMPTY,
    onVisualTransition: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val currentWeek = scheduleState.currentWeek
    var week by remember { mutableStateOf(currentWeek) }
    var weekSheetOpen by remember { mutableStateOf(false) }
    var previewControlsVisible by remember { mutableStateOf(false) }
    var previewPressed by remember { mutableStateOf(false) }
    var previewLocked by remember { mutableStateOf(false) }
    var lunchExpandedByUser by remember(week) { mutableStateOf(false) }
    var horizontalDrag by remember { mutableFloatStateOf(0f) }
    var detailOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }

    LaunchedEffect(resetToCurrentWeekRequest) {
        if (resetToCurrentWeekRequest > 0 && week != currentWeek) {
            onVisualTransition()
            week = currentWeek
        }
    }

    LaunchedEffect(scheduleState.importedSchedule) {
        week = scheduleState.currentWeek
    }

    fun changeWeek(next: Int) {
        val target = next.coerceIn(1, 20)
        if (target != week) {
            week = target
        }
    }

    detailOccurrence?.let { occurrence ->
        BackHandler { detailOccurrence = null }
        CourseDetailPage(
            occurrence = occurrence,
            presetColors = coursePresetColors,
            amapWebKey = amapWebKey,
            amapSecurityJsCode = amapSecurityJsCode,
            totalWeeks = scheduleState.importedSchedule?.semester?.totalWeeks ?: 20,
            onSaveEdit = { draft -> onSaveCourseEdit(occurrence, draft) },
            onDelete = { onDeleteCourse(occurrence) },
            onBack = { detailOccurrence = null },
        )
        return
    }

    val canPreview = week == currentWeek && scheduleState.pending.isNotEmpty()
    val previewing = canPreview && (previewPressed || previewLocked)
    val previewChanges = if (previewing) scheduleState.applied.toSet() + scheduleState.pending else scheduleState.applied.toSet()
    val includeMovedGhost = previewing && "ch1" in scheduleState.pending
    val occurrences = remember(week, previewChanges, includeMovedGhost, scheduleState.importedSchedule) {
        scheduleState.occurrences(
            week = week,
            appliedChanges = previewChanges,
            includeMovedGhost = includeMovedGhost,
        )
    }
    val occupiedCells = remember(occurrences) {
        occurrences
            .filterNot { it.ghost }
            .flatMap { occurrence ->
                (occurrence.layoutPeriodStart..occurrence.layoutPeriodEnd).map { period ->
                    DisplayCell(occurrence.weekday, period)
                }
            }
            .toSet()
    }
    // The noon band folds only when both original noon periods are empty.
    val hasLunchClass = occurrences.any { it.periodStart in 5..6 && !it.ghost }
    val weekendHasClass = occurrences.any { !it.ghost && it.weekday >= 6 }
    val compactWeekend = !weekendHasClass && weekendDisplayMode == WeekendDisplayMode.FOLD_EMPTY
    val hideWeekend = !weekendHasClass && weekendDisplayMode == WeekendDisplayMode.HIDE_EMPTY
    val visibleDays = if (hideWeekend) (1..5).toList() else (1..7).toList()
    val lunchExpanded = hasLunchClass || lunchExpandedByUser

    Column(modifier.fillMaxSize()) {
        WeekTopBar(
            week = week,
            currentWeek = currentWeek,
            onPrevious = { changeWeek(week - 1) },
            onNext = { changeWeek(week + 1) },
            onTitleClick = { weekSheetOpen = true },
            onCurrentWeek = { changeWeek(currentWeek) },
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
                                changeWeek(week + if (horizontalDrag < 0) 1 else -1)
                            }
                            horizontalDrag = 0f
                        },
                        onDragCancel = { horizontalDrag = 0f },
                    )
                },
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val gridWidth = (maxWidth - 28.dp).coerceAtLeast(0.dp)
                val metrics = remember(gridWidth, visibleDays, compactWeekend) {
                    weekGridMetrics(gridWidth, visibleDays, compactWeekend)
                }
                Column(Modifier.fillMaxSize()) {
                    WeekHeader(
                        week = week,
                        currentWeek = currentWeek,
                        todayDay = scheduleState.todayWeekday,
                        isCurrentSemesterDate = scheduleState.isCurrentDateInImportedSemester,
                        dateFor = scheduleState::dateFor,
                        compactWeekend = compactWeekend,
                        visibleDays = visibleDays,
                        headerHeight = metrics.headerHeight,
                        previewAvailable = canPreview,
                        previewControlsVisible = previewControlsVisible,
                        onTogglePreviewControls = {
                            previewControlsVisible = !previewControlsVisible
                            if (!previewControlsVisible) previewLocked = false
                        },
                        onOpenDay = { day -> onOpenDay(week, day) },
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            // The scaffold already reserves space for the dock. Keep only a small
                            // scroll tail so the final teaching period stays easy to reach.
                            .padding(start = 14.dp, end = 14.dp, top = weekHeaderGap, bottom = 24.dp),
                    ) {
                        WeekGrid(
                            occurrences = occurrences,
                            occupiedCells = occupiedCells,
                            lunchExpanded = lunchExpanded,
                            hasLunchClass = hasLunchClass,
                            compactWeekend = compactWeekend,
                            visibleDays = visibleDays,
                            onToggleLunch = { if (!hasLunchClass) lunchExpandedByUser = !lunchExpandedByUser },
                            onCourseClick = { detailOccurrence = it },
                            gridWidth = gridWidth,
                            metrics = metrics,
                            periodFor = scheduleState::periodFor,
                        )
                    }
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
            onSelect = { changeWeek(it); weekSheetOpen = false },
            onDismiss = { weekSheetOpen = false },
        )
    }
}

@Composable
private fun WeekTopBar(
    week: Int,
    currentWeek: Int,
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
    currentWeek: Int,
    todayDay: Int,
    isCurrentSemesterDate: Boolean,
    dateFor: (Int, Int) -> java.time.LocalDate,
    compactWeekend: Boolean,
    visibleDays: List<Int>,
    headerHeight: Dp,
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
            .height(headerHeight)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(gridGap),
    ) {
        if (previewAvailable) {
            GlassSurface(
                    role = GlassRole.CONTENT,
                    modifier = Modifier
                        .width(timeColumnWidth)
                        .height(headerHeight)
                        .clickable(onClick = onTogglePreviewControls),
                    shape = RoundedCornerShape(10.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.Visibility,
                        contentDescription = if (previewControlsVisible) "隐藏变化预览" else "显示变化预览",
                        tint = if (previewControlsVisible) colors.accent else colors.faint,
                        modifier = Modifier.size(20.dp),
                    )
                    Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(6.dp).clip(CircleShape).background(colors.warn))
                }
            }
        } else {
            Box(
                Modifier
                    .width(timeColumnWidth)
                    .height(headerHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.solid.copy(alpha = .78f)),
            )
        }
        visibleDays.forEach { day ->
            val name = names[day - 1]
            val date = dateFor(week, day)
            val isToday = isCurrentSemesterDate && week == currentWeek && day == todayDay
            Box(
                Modifier
                    .weight(if (compactWeekend && day >= 6) .55f else 1f)
                    .height(headerHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isToday) colors.accent else colors.solid.copy(alpha = .78f))
                    .clickable { onOpenDay(day) }
                    .pressable(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("周$name", style = QztcTypography.compact, color = if (isToday) colors.onAccent else colors.ink)
                    Text(scheduleDateLabel(date), style = QztcTypography.compact, color = if (isToday) colors.onAccent else colors.mut)
                }
            }
        }
    }
}

@Composable
private fun WeekGrid(
    occurrences: List<DemoOccurrence>,
    occupiedCells: Set<DisplayCell>,
    lunchExpanded: Boolean,
    hasLunchClass: Boolean,
    compactWeekend: Boolean,
    visibleDays: List<Int>,
    onToggleLunch: () -> Unit,
    onCourseClick: (DemoOccurrence) -> Unit,
    gridWidth: Dp,
    metrics: WeekGridMetrics,
    periodFor: (Int) -> cn.qztc.timetable.core.domain.model.Period,
) {
    val totalWeight = visibleDays.sumOf { dayWeight(it, compactWeekend).toDouble() }.toFloat()
    val unitWidth = (gridWidth - timeColumnWidth - gridGap * visibleDays.size) / totalWeight
    val lunchHeight = metrics.lunchHeight(hasLunchClass, lunchExpanded)
    val totalHeight = if (hasLunchClass) {
        // 13 actual teaching rows + one late-evening separator.
        metrics.periodHeight * 13 + metrics.eveningBreakHeight + gridGap * 13
    } else {
        // Four morning, four afternoon and three evening rows around a folded noon band.
        metrics.periodHeight * 11 + lunchHeight + metrics.eveningBreakHeight + gridGap * 12
    }
    Box(Modifier.fillMaxWidth().height(totalHeight)) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(gridGap),
        ) {
            (1..4).forEach { PeriodGridRow(it, visibleDays, compactWeekend, periodFor, occupiedCells, metrics) }
            LunchGridRow(
                height = lunchHeight,
                expanded = lunchExpanded,
                hasClass = hasLunchClass,
                visibleDays = visibleDays,
                compactWeekend = compactWeekend,
                periodFor = periodFor,
                occupiedCells = occupiedCells,
                metrics = metrics,
                onClick = onToggleLunch,
            )
            (7..10).forEach { PeriodGridRow(it, visibleDays, compactWeekend, periodFor, occupiedCells, metrics) }
            EveningBreakRow(metrics)
            (11..13).forEach { PeriodGridRow(it, visibleDays, compactWeekend, periodFor, occupiedCells, metrics) }
        }
        occurrences.forEach { occurrence ->
            MergedCourseCell(
                occurrence = occurrence,
                unitWidth = unitWidth,
                compactWeekend = compactWeekend,
                lunchHeight = lunchHeight,
                hasLunchClass = hasLunchClass,
                eveningBreakHeight = metrics.eveningBreakHeight,
                visibleDays = visibleDays,
                metrics = metrics,
                onClick = { if (!occurrence.ghost) onCourseClick(occurrence) },
            )
        }
    }
}

@Composable
private fun PeriodGridRow(
    periodNo: Int,
    visibleDays: List<Int>,
    compactWeekend: Boolean,
    periodFor: (Int) -> cn.qztc.timetable.core.domain.model.Period,
    occupiedCells: Set<DisplayCell>,
    metrics: WeekGridMetrics,
    numberLabel: String = gridPeriodLabel(periodNo),
) {
    val colors = LocalQztcColors.current
    val period = periodFor(periodNo)
    Row(
        Modifier.fillMaxWidth().height(metrics.periodHeight),
        horizontalArrangement = Arrangement.spacedBy(gridGap),
    ) {
        Box(
            modifier = Modifier
                .width(timeColumnWidth)
                .height(metrics.periodHeight)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.solid.copy(alpha = .80f)),
        ) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(numberLabel, style = QztcTypography.compact, color = colors.ink)
                Text(period.startTime.toString(), style = QztcTypography.compact, color = colors.mut)
                Text(period.endTime.toString(), style = QztcTypography.compact, color = colors.mut)
            }
        }
        Canvas(
            Modifier
                .weight(1f)
                .height(metrics.periodHeight),
        ) {
            val gapPx = gridGap.toPx()
            val totalWeight = visibleDays.sumOf { dayWeight(it, compactWeekend).toDouble() }.toFloat()
            val availableWidth = size.width - gapPx * (visibleDays.size - 1).coerceAtLeast(0)
            val unitWidth = availableWidth / totalWeight.coerceAtLeast(1f)
            var left = 0f
            visibleDays.forEachIndexed { index, day ->
                val cellWidth = unitWidth * dayWeight(day, compactWeekend)
                // An occupied range is a real merged course cell. Leave its slot empty
                // so the course surface is not drawn over a stack of visible cells.
                if (DisplayCell(day, periodNo) !in occupiedCells) {
                    drawRoundRect(
                        color = colors.solid.copy(alpha = .34f),
                        topLeft = Offset(left, 0f),
                        size = androidx.compose.ui.geometry.Size(cellWidth, size.height),
                        cornerRadius = CornerRadius(10.dp.toPx()),
                    )
                    drawRoundRect(
                        color = colors.line,
                        topLeft = Offset(left, 0f),
                        size = androidx.compose.ui.geometry.Size(cellWidth, size.height),
                        cornerRadius = CornerRadius(10.dp.toPx()),
                        style = Stroke(width = .5.dp.toPx()),
                    )
                }
                left += cellWidth
                if (index < visibleDays.lastIndex) left += gapPx
            }
        }
    }
}

@Composable
private fun LunchGridRow(
    height: Dp,
    expanded: Boolean,
    hasClass: Boolean,
    visibleDays: List<Int>,
    compactWeekend: Boolean,
    periodFor: (Int) -> cn.qztc.timetable.core.domain.model.Period,
    occupiedCells: Set<DisplayCell>,
    metrics: WeekGridMetrics,
    onClick: () -> Unit,
) {
    val colors = LocalQztcColors.current
    if (hasClass) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gridGap)) {
            PeriodGridRow(5, visibleDays, compactWeekend, periodFor, occupiedCells, metrics, numberLabel = "午1")
            PeriodGridRow(6, visibleDays, compactWeekend, periodFor, occupiedCells, metrics, numberLabel = "午2")
        }
    } else {
        GlassSurface(
            role = GlassRole.CONTENT,
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(10.dp),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (expanded) "午间休息 · 点击收起 ▲" else "午间无课 · 点击展开 ▼",
                    style = QztcTypography.compact,
                    color = colors.mut,
                )
            }
        }
    }
}

@Composable
private fun EveningBreakRow(metrics: WeekGridMetrics) {
    val colors = LocalQztcColors.current
    GlassSurface(
        role = GlassRole.CONTENT,
        modifier = Modifier.fillMaxWidth().height(metrics.eveningBreakHeight),
        shape = RoundedCornerShape(10.dp),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("晚间休息 · 下一节 19:00", style = QztcTypography.compact, color = colors.mut)
        }
    }
}

@Composable
private fun MergedCourseCell(
    occurrence: DemoOccurrence,
    unitWidth: Dp,
    compactWeekend: Boolean,
    lunchHeight: Dp,
    hasLunchClass: Boolean,
    eveningBreakHeight: Dp,
    visibleDays: List<Int>,
    metrics: WeekGridMetrics,
    onClick: () -> Unit,
) {
    if (occurrence.weekday !in visibleDays) return
    val colors = LocalQztcColors.current
    val palette = occurrence.visualColor(colors.isDark)
    val y = gridRowOffset(occurrence.layoutPeriodStart, metrics, lunchHeight, hasLunchClass, eveningBreakHeight)
    val bottom = gridRowOffset(occurrence.layoutPeriodEnd, metrics, lunchHeight, hasLunchClass, eveningBreakHeight) + metrics.periodHeight
    val height = bottom - y
    val periodCount = occurrence.layoutPeriodEnd - occurrence.layoutPeriodStart + 1
    val shape = RoundedCornerShape(QztcCorners.courseBlock)
    val precedingDays = visibleDays.count { it < occurrence.weekday }
    val precedingWeight = visibleDays.filter { it < occurrence.weekday }
        .sumOf { dayWeight(it, compactWeekend).toDouble() }
        .toFloat()
    val currentDayWeight = dayWeight(occurrence.weekday, compactWeekend)
    val blockModifier = Modifier
        .offset(
            x = timeColumnWidth + gridGap + unitWidth * precedingWeight + gridGap * precedingDays,
            y = y,
        )
        .size(unitWidth * currentDayWeight, height)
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

    Box(
        modifier = blockModifier
            .clip(shape)
            .background(palette.bg(colors.isDark)),
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Text(
                    occurrence.course.name,
                    style = QztcTypography.compact.copy(textDecoration = if (occurrence.cancelled) TextDecoration.LineThrough else null),
                    color = palette.tx(colors.isDark),
                    maxLines = if (periodCount == 1) 4 else 7,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.weight(1f),
                )
                if (occurrence.cancelled || occurrence.moved) {
                    Text(
                        if (occurrence.cancelled) "停" else "调",
                        style = QztcTypography.compact,
                        color = if (occurrence.cancelled) colors.danger else colors.warn,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Column {
                if (occurrence.teacher.isNotBlank()) {
                    Text(
                        occurrence.teacher,
                        style = QztcTypography.compact,
                        color = palette.tx(colors.isDark).copy(alpha = .84f),
                        maxLines = if (periodCount == 1) 3 else 5,
                        overflow = TextOverflow.Clip,
                    )
                }
                Text(
                    occurrence.room,
                    style = QztcTypography.compact,
                    color = palette.tx(colors.isDark).copy(alpha = .72f),
                    maxLines = if (periodCount == 1) 3 else 5,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

/** Maps real QNU periods to the vertical rows. There is no shared or virtual row. */
private fun gridRowOffset(
    periodNo: Int,
    metrics: WeekGridMetrics,
    lunchHeight: Dp,
    hasLunchClass: Boolean,
    eveningBreakHeight: Dp,
): Dp = when (periodNo) {
    in 1..4 -> (metrics.periodHeight + gridGap) * (periodNo - 1)
    in 5..6 -> (metrics.periodHeight + gridGap) * 4 + (metrics.periodHeight + gridGap) * (periodNo - 5)
    in 7..10 -> {
        val afternoonStart = if (hasLunchClass) {
            (metrics.periodHeight + gridGap) * 6
        } else {
            (metrics.periodHeight + gridGap) * 4 + lunchHeight + gridGap
        }
        afternoonStart + (metrics.periodHeight + gridGap) * (periodNo - 7)
    }
    in 11..13 -> {
        val eveningStart = gridRowOffset(10, metrics, lunchHeight, hasLunchClass, eveningBreakHeight) +
            metrics.periodHeight + gridGap + eveningBreakHeight + gridGap
        eveningStart + (metrics.periodHeight + gridGap) * (periodNo - 11)
    }
    else -> error("Unsupported QNU period: $periodNo")
}

private fun gridPeriodLabel(periodNo: Int): String = when (periodNo) {
    in 1..4 -> periodNo.toString()
    5 -> "午1"
    6 -> "午2"
    in 7..13 -> (periodNo - 2).toString()
    else -> periodNo.toString()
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
