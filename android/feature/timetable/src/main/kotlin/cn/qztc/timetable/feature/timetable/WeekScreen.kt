package cn.qztc.timetable.feature.timetable

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.glass.LocalGlassSettings
import cn.qztc.timetable.core.ui.motion.MotionSpec
import cn.qztc.timetable.core.ui.motion.pressable
import cn.qztc.timetable.core.ui.theme.CoursePalette
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTopIconButton
import cn.qztc.timetable.core.ui.theme.QztcTypography
import cn.qztc.timetable.core.domain.model.ActivityKind
import cn.qztc.timetable.core.domain.model.ScheduleActivity
import cn.qztc.timetable.core.domain.model.WeekendDisplayMode
import cn.qztc.timetable.core.domain.schedule.ActivityWeekBlock
import cn.qztc.timetable.core.domain.schedule.ActivityWeekLayout
import kotlin.math.abs

private val timeColumnWidth = 44.dp
private val defaultLunchFoldedHeight = weekLunchFoldedHeightDp.dp
private val defaultLunchExpandedHeight = weekLunchExpandedHeightDp.dp
private val defaultEveningBreakHeight = weekEveningBreakHeightDp.dp
private val gridGap = weekGridGapDp.dp
private val defaultWeekHeaderHeight = 32.dp
private val weekHeaderGap = 4.dp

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

private fun weekGridMetrics(periodHeight: Dp): WeekGridMetrics = WeekGridMetrics(
    periodHeight = periodHeight,
    lunchFoldedHeight = defaultLunchFoldedHeight,
    lunchExpandedHeight = maxOf(defaultLunchExpandedHeight, periodHeight),
    eveningBreakHeight = defaultEveningBreakHeight,
    headerHeight = defaultWeekHeaderHeight,
)

private data class DisplayCell(val weekday: Int, val period: Int)

@Composable
fun WeekScreen(
    scheduleState: DemoScheduleState,
    onOpenDay: (Int, Int) -> Unit,
    coursePresetColors: List<Int> = CoursePalette.indices.toList(),
    onOpenSync: () -> Unit = {},
    onSaveCourseEdit: (DemoOccurrence, CourseEditDraft) -> Unit = { _, _ -> },
    onDeleteCourse: (DemoOccurrence) -> Unit = {},
    onAddCourse: (CourseEditDraft) -> Unit = {},
    onSaveActivity: (ActivityEditDraft, removeMeetingIds: List<String>) -> Unit = { _, _ -> },
    onDeleteActivity: (String, Boolean) -> Unit = { _, _ -> },
    resetToCurrentWeekRequest: Int = 0,
    weekendDisplayMode: WeekendDisplayMode = WeekendDisplayMode.HIDE_EMPTY,
    onVisualTransition: () -> Unit = {},
    onCoverBottomBar: (Boolean) -> Unit = {},
    initialWeek: Int? = null,
    onWeekChanged: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val currentWeek = scheduleState.currentWeek
    var week by rememberSaveable(scheduleState.importedSchedule?.semester?.id) { mutableStateOf(initialWeek ?: currentWeek) }
    var weekSheetOpen by remember { mutableStateOf(false) }
    var previewControlsVisible by remember { mutableStateOf(false) }
    var previewPressed by remember { mutableStateOf(false) }
    var previewLocked by remember { mutableStateOf(false) }
    var horizontalDrag by remember { mutableFloatStateOf(0f) }
    var detailOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }
    var addingCourse by remember { mutableStateOf(false) }
    var detailActivity by remember { mutableStateOf<ScheduleActivity?>(null) }
    var editingActivity by remember { mutableStateOf<ScheduleActivity?>(null) }
    var pendingActivitySave by remember { mutableStateOf<PendingActivitySave?>(null) }
    var pendingCourseSave by remember { mutableStateOf<PendingCourseSave?>(null) }
    var addSheetOpen by remember { mutableStateOf(false) }
    val totalWeeks = scheduleState.importedSchedule?.semester?.totalWeeks ?: 20
    val reduceMotion = LocalGlassSettings.current.reduceMotion

    LaunchedEffect(resetToCurrentWeekRequest) {
        if (resetToCurrentWeekRequest > 0 && week != currentWeek) {
            week = currentWeek
        }
    }

    LaunchedEffect(scheduleState.importedSchedule?.semester?.id, totalWeeks) {
        week = week.coerceIn(1, totalWeeks.coerceAtLeast(1))
    }
    LaunchedEffect(week) { onWeekChanged(week) }

    fun changeWeek(next: Int) {
        val target = next.coerceIn(1, totalWeeks.coerceAtLeast(1))
        if (target != week) {
            week = target
            onWeekChanged(target)
        }
    }

    fun closeActivityPages() {
        editingActivity = null
        detailActivity = null
    }

    fun trySaveActivity(draft: ActivityEditDraft, afterSave: () -> Unit) {
        val hits = findActivityConflicts(draft, scheduleState)
        if (hits.isEmpty()) {
            onSaveActivity(draft, emptyList())
            afterSave()
        } else {
            pendingActivitySave = PendingActivitySave(draft, hits, afterSave)
        }
    }

    detailOccurrence?.let { occurrence ->
        BackHandler {
            if (pendingCourseSave != null) pendingCourseSave = null else detailOccurrence = null
        }
        Box(Modifier.fillMaxSize()) {
            CourseDetailPage(
                occurrence = occurrence,
                presetColors = coursePresetColors,
                totalWeeks = totalWeeks,
                onSaveEdit = { draft ->
                    val hits = findCourseConflicts(draft, scheduleState, occurrence.meetingId)
                    if (hits.isEmpty()) {
                        onSaveCourseEdit(occurrence, draft)
                        detailOccurrence = null
                    } else {
                        pendingCourseSave = PendingCourseSave(draft, occurrence.meetingId, occurrence) {
                            onSaveCourseEdit(occurrence, draft)
                            detailOccurrence = null
                        }
                    }
                },
                onDelete = { onDeleteCourse(occurrence) },
                onBack = { detailOccurrence = null },
                onCoverBottomBar = onCoverBottomBar,
            )
            pendingCourseSave?.let { pending ->
                CourseConflictResolveScreen(
                    session = CourseConflictSession(pending.draft, pending.ignoreMeetingId, pending.originOccurrence),
                    scheduleState = scheduleState,
                    presetColors = coursePresetColors,
                    totalWeeks = totalWeeks,
                    onSaveConflictCourse = onSaveCourseEdit,
                    onDeleteConflictCourse = onDeleteCourse,
                    onCommitOriginal = {
                        pending.apply()
                        pendingCourseSave = null
                    },
                    onDismiss = { pendingCourseSave = null },
                    onCoverBottomBar = onCoverBottomBar,
                )
            }
        }
        return
    }

    if (addingCourse) {
        DisposableEffect(Unit) {
            onCoverBottomBar(true)
            onDispose { onCoverBottomBar(false) }
        }
        Box(Modifier.fillMaxSize()) {
            CourseEditPage(
                title = "添加课程",
                editorKey = "add-course-$week",
                initial = CourseEditDraft(
                    name = "",
                    teacher = "",
                    room = "",
                    weekday = if (week == currentWeek) scheduleState.todayWeekday else 1,
                    periodStart = 1,
                    periodEnd = 2,
                    weeks = (1..totalWeeks.coerceAtLeast(1)).toList(),
                    color = coursePresetColors.firstOrNull() ?: 0,
                ),
                presetColors = coursePresetColors,
                totalWeeks = totalWeeks,
                showDelete = false,
                onBack = { addingCourse = false },
                onSave = { draft ->
                    val hits = findCourseConflicts(draft, scheduleState)
                    if (hits.isEmpty()) {
                        onAddCourse(draft)
                        addingCourse = false
                    } else {
                        pendingCourseSave = PendingCourseSave(draft, null, null) {
                            onAddCourse(draft)
                            addingCourse = false
                        }
                    }
                },
            )
            pendingCourseSave?.let { pending ->
                CourseConflictResolveScreen(
                    session = CourseConflictSession(pending.draft, pending.ignoreMeetingId, pending.originOccurrence),
                    scheduleState = scheduleState,
                    presetColors = coursePresetColors,
                    totalWeeks = totalWeeks,
                    onSaveConflictCourse = onSaveCourseEdit,
                    onDeleteConflictCourse = onDeleteCourse,
                    onCommitOriginal = {
                        pending.apply()
                        pendingCourseSave = null
                    },
                    onDismiss = { pendingCourseSave = null },
                    onCoverBottomBar = onCoverBottomBar,
                )
            }
        }
        return
    }

    editingActivity?.let { activity ->
        val isNew = activity.id.isBlank()
        DisposableEffect(Unit) {
            onCoverBottomBar(true)
            onDispose { onCoverBottomBar(false) }
        }
        ActivityEditPage(
            title = if (isNew) "添加活动" else "编辑活动",
            editorKey = activity.id.ifBlank { "add-activity-$week" },
            initial = activity.toEditDraft(
                fallbackWeekday = if (week == currentWeek) scheduleState.todayWeekday else 1,
                fallbackDate = scheduleState.dateFor(week, 1),
                totalWeeks = totalWeeks,
            ),
            presetColors = coursePresetColors,
            totalWeeks = totalWeeks,
            showDelete = !isNew,
            onBack = { editingActivity = null },
            onSave = { draft -> trySaveActivity(draft, ::closeActivityPages) },
            onDelete = {
                                onDeleteActivity(activity.id, it)
                closeActivityPages()
            },
        )
        ActivitySaveConflictHost(
            pending = pendingActivitySave,
            onConfirm = { pending, removeCourses ->
                onSaveActivity(
                    pending.draft,
                    if (removeCourses) pending.hits.map { it.meeting.id } else emptyList(),
                )
                pending.afterSave()
                pendingActivitySave = null
            },
            onDismiss = { pendingActivitySave = null },
        )
        return
    }

    detailActivity?.let { activity ->
        DisposableEffect(Unit) {
            onCoverBottomBar(true)
            onDispose { onCoverBottomBar(false) }
        }
        ActivityDetailPage(
            activity = activity,
            presetColors = coursePresetColors,
            totalWeeks = totalWeeks,
            fallbackWeekday = if (week == currentWeek) scheduleState.todayWeekday else 1,
            fallbackDate = scheduleState.dateFor(week, 1),
            onBack = { detailActivity = null },
            onSave = { draft -> trySaveActivity(draft, ::closeActivityPages) },
            onDelete = {
                onDeleteActivity(activity.id, it)
                closeActivityPages()
            },
        )
        ActivitySaveConflictHost(
            pending = pendingActivitySave,
            onConfirm = { pending, removeCourses ->
                onSaveActivity(
                    pending.draft,
                    if (removeCourses) pending.hits.map { it.meeting.id } else emptyList(),
                )
                pending.afterSave()
                pendingActivitySave = null
            },
            onDismiss = { pendingActivitySave = null },
        )
        return
    }

    val canPreview = week == currentWeek && scheduleState.pending.isNotEmpty()
    val previewing = canPreview && (previewPressed || previewLocked)
    val previewChanges = if (previewing) scheduleState.applied.toSet() + scheduleState.pending else scheduleState.applied.toSet()
    val includeMovedGhost = previewing && "ch1" in scheduleState.pending
    val weekDates = remember(week, scheduleState.importedSchedule) {
        (1..7).map { day -> scheduleState.dateFor(week, day) }
    }
    val monthTitle = remember(weekDates) { weekMonthTitle(weekDates) }
    val onCourseClick = remember<(DemoOccurrence) -> Unit> { { detailOccurrence = it } }
    val onActivityClick = remember<(ActivityWeekBlock) -> Unit> {
        { block ->
            detailActivity = scheduleState.activities().firstOrNull { it.id == block.activityId }
        }
    }
    val onTogglePreviewControls = remember {
        {
            previewControlsVisible = !previewControlsVisible
            if (!previewControlsVisible) previewLocked = false
        }
    }

    Column(modifier.fillMaxSize()) {
        WeekTopBar(
            week = week,
            currentWeek = currentWeek,
            monthTitle = monthTitle,
            onPrevious = { changeWeek(week - 1) },
            onNext = { changeWeek(week + 1) },
            onTitleClick = { weekSheetOpen = true },
            onCurrentWeek = { changeWeek(currentWeek) },
            onEditClick = { addSheetOpen = true },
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
            AnimatedContent(
                targetState = week,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(120)) togetherWith fadeOut(tween(80))
                    } else {
                        val dir = if (targetState > initialState) 1 else -1
                        slideInHorizontally(
                            animationSpec = tween(MotionSpec.CONTENT_SWAP_MS),
                            initialOffsetX = { fullWidth -> dir * fullWidth },
                        ) togetherWith slideOutHorizontally(
                            animationSpec = tween(MotionSpec.CONTENT_SWAP_MS),
                            targetOffsetX = { fullWidth -> -dir * fullWidth },
                        )
                    }.using(SizeTransform(clip = false, sizeAnimationSpec = { _, _ -> snap() }))
                },
                label = "week-switch",
            ) { displayedWeek ->
                val occurrences = remember(displayedWeek, previewChanges, includeMovedGhost, scheduleState.importedSchedule) {
                    scheduleState.occurrences(
                        week = displayedWeek,
                        appliedChanges = previewChanges,
                        includeMovedGhost = includeMovedGhost,
                    )
                }
                val weekActivities = remember(displayedWeek, scheduleState.importedSchedule) {
                    scheduleState.activities()
                }
                val hasLunchClass = occurrences.any { it.periodStart in 5..6 && !it.ghost } ||
                    weekActivities.any { ActivityWeekLayout.occupiesLunch(it, displayedWeek) }
                val weekendHasClass = occurrences.any { !it.ghost && it.weekday >= 6 } ||
                    weekActivities.any { activity ->
                        (6..7).any { day ->
                            activity.appliesOn(displayedWeek, day, scheduleState.dateFor(displayedWeek, day))
                        }
                    } ||
                    (6..7).any { scheduleState.academicDayOn(displayedWeek, it) != null }
                val compactWeekend = !weekendHasClass && weekendDisplayMode == WeekendDisplayMode.FOLD_EMPTY
                val hideWeekend = !weekendHasClass && weekendDisplayMode == WeekendDisplayMode.HIDE_EMPTY
                val visibleDays = if (hideWeekend) (1..5).toList() else (1..7).toList()
                val dayMarks = visibleDays.associateWith { scheduleState.academicHeaderMark(displayedWeek, it) }
                val headerHasMarks = dayMarks.values.any { !it.isNullOrBlank() }
                val activityBlocks = remember(displayedWeek, visibleDays, hasLunchClass, scheduleState.importedSchedule) {
                    scheduleState.activityBlocks(displayedWeek, visibleDays, includeLunchPeriods = hasLunchClass)
                }
                val occupiedCells = remember(occurrences, activityBlocks) {
                    val activityOccupied = activityBlocks.flatMap { block ->
                        (block.startWeekday..block.endWeekday).flatMap { day ->
                            (block.periodStart..block.periodEnd).map { period -> DisplayCell(day, period) }
                        }
                    }
                    occurrences
                        .filterNot { it.ghost }
                        .flatMap { occurrence ->
                            (occurrence.layoutPeriodStart..occurrence.layoutPeriodEnd).map { period ->
                                DisplayCell(occurrence.weekday, period)
                            }
                        }
                        .toSet() + activityOccupied
                }
                val displayedCanPreview = displayedWeek == currentWeek && scheduleState.pending.isNotEmpty()
                val onOpenDisplayedDay = remember(displayedWeek, onOpenDay) {
                    { day: Int -> onOpenDay(displayedWeek, day) }
                }
                Column(Modifier.fillMaxSize()) {
                    WeekHeader(
                        week = displayedWeek,
                        currentWeek = currentWeek,
                        todayDay = scheduleState.todayWeekday,
                        isCurrentSemesterDate = scheduleState.isCurrentDateInImportedSemester,
                        dateFor = scheduleState::dateFor,
                        compactWeekend = compactWeekend,
                        visibleDays = visibleDays,
                        headerHeight = if (headerHasMarks) 48.dp else defaultWeekHeaderHeight,
                        dayMarks = dayMarks,
                        previewAvailable = displayedCanPreview,
                        previewControlsVisible = previewControlsVisible,
                        onTogglePreviewControls = onTogglePreviewControls,
                        onOpenDay = onOpenDisplayedDay,
                    )
                    BoxWithConstraints(
                        Modifier
                            .weight(1f)
                            .padding(start = 14.dp, end = 14.dp, top = weekHeaderGap, bottom = 2.dp),
                    ) {
                        val gridWidth = maxWidth
                        val periodHeight = weekFittedPeriodHeightDp(
                            availableHeightDp = maxHeight.value,
                            hasLunchClass = hasLunchClass,
                        ).dp
                        val fittedHeight = measuredWeekPeriodHeight(occurrences,activityBlocks,visibleDays,compactWeekend,gridWidth,periodHeight)
                        val metrics = weekGridMetrics(fittedHeight)
                        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        WeekGrid(
                            occurrences = occurrences,
                            activityBlocks = activityBlocks,
                            occupiedCells = occupiedCells,
                            lunchExpanded = hasLunchClass,
                            hasLunchClass = hasLunchClass,
                            compactWeekend = compactWeekend,
                            visibleDays = visibleDays,
                            onCourseClick = onCourseClick,
                            onActivityClick = onActivityClick,
                            gridWidth = gridWidth,
                            metrics = metrics,
                            periodFor = scheduleState::periodFor,
                        )
                        }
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
    if (addSheetOpen) {
        WeekAddSheet(
            onAddCourse = {
                addSheetOpen = false
                addingCourse = true
            },
            onAddActivity = {
                addSheetOpen = false
                editingActivity = ScheduleActivity(
                    id = "",
                    semesterId = scheduleState.importedSchedule?.semester?.id.orEmpty(),
                    name = "",
                    kind = ActivityKind.PERIOD,
                    weekday = if (week == currentWeek) scheduleState.todayWeekday else 1,
                    periodStart = 1,
                    periodEnd = 2,
                    weeks = listOf(week.coerceIn(1, totalWeeks.coerceAtLeast(1))),
                    startDate = scheduleState.dateFor(week, 1),
                    endDate = scheduleState.dateFor(week, 5),
                    color = coursePresetColors.firstOrNull() ?: 0,
                )
            },
            onDismiss = { addSheetOpen = false },
        )
    }
}

@Composable
private fun WeekTopBar(
    week: Int,
    currentWeek: Int,
    monthTitle: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onTitleClick: () -> Unit,
    onCurrentWeek: () -> Unit,
    onEditClick: () -> Unit,
) {
    val colors = LocalQztcColors.current
    GlassSurface(
        role = GlassRole.FUNCTIONAL,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        pressGlint = true,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 2.dp),
        ) {
            Row(
                Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QztcTopIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "上一周",
                    onClick = onPrevious,
                )
                if (monthTitle.isNotBlank()) {
                    Text(
                        monthTitle,
                        style = QztcTypography.compact,
                        color = colors.mut,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .height(40.dp)
                    .clip(RoundedCornerShape(QztcCorners.functional))
                    .clickable(onClick = onTitleClick)
                    .pressable()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("第${week}周", style = QztcTypography.courseTitle, color = colors.ink)
                Spacer(Modifier.size(8.dp))
                if (week == currentWeek) {
                    Text("本周", style = QztcTypography.courseTitle, color = colors.accentDeep)
                } else {
                    Text(
                        "回本周",
                        style = QztcTypography.compact,
                        color = colors.accentDeep,
                        modifier = Modifier.clip(CircleShape).background(colors.accentSoft).clickable(onClick = onCurrentWeek).padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
            Row(
                Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QztcTopIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = "下一周",
                    onClick = onNext,
                )
                QztcTopIconButton(
                    icon = Icons.Outlined.Edit,
                    contentDescription = "编辑课表",
                    onClick = onEditClick,
                )
            }
        }
    }
}

@Composable
private fun ActivitySaveConflictHost(
    pending: PendingActivitySave?,
    onConfirm: (PendingActivitySave, removeCourses: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    pending ?: return
    ActivityConflictDialog(
        hits = pending.hits,
        onRemoveCourses = { onConfirm(pending, true) },
        onKeepCourses = { onConfirm(pending, false) },
        onDismiss = onDismiss,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeekAddSheet(
    onAddCourse: () -> Unit,
    onAddActivity: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalQztcColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.padding(bottom = QztcSpacing.xxl)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .clickable(onClick = onAddCourse)
                    .padding(horizontal = QztcSpacing.xl),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, tint = colors.accent)
                Column(Modifier.padding(start = QztcSpacing.md).weight(1f)) {
                    Text("添加课程", style = QztcTypography.body, color = colors.ink)
                    Text("自行填写课程名、时间和教室", style = QztcTypography.meta, color = colors.mut)
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .clickable(onClick = onAddActivity)
                    .padding(horizontal = QztcSpacing.xl),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Event, contentDescription = null, tint = colors.accent)
                Column(Modifier.padding(start = QztcSpacing.md).weight(1f)) {
                    Text("添加活动", style = QztcTypography.body, color = colors.ink)
                    Text("按课程时间合并格子，或按日期跨天合并", style = QztcTypography.meta, color = colors.mut)
                }
            }
        }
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
    dayMarks: Map<Int, String?>,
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
                    Text(scheduleDayNumber(date), style = QztcTypography.compact, color = if (isToday) colors.onAccent else colors.mut)
                    val mark = dayMarks[day]
                    if (!mark.isNullOrBlank()) {
                        Text(
                            mark,
                            style = QztcTypography.compact,
                            color = if (isToday) colors.onAccent else colors.accentDeep,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun measuredWeekPeriodHeight(
    occurrences: List<DemoOccurrence>, blocks: List<ActivityWeekBlock>, visibleDays: List<Int>,
    compactWeekend: Boolean, width: Dp, minimum: Dp,
): Dp {
    val measurer = rememberTextMeasurer(cacheSize = 128)
    val density = LocalDensity.current
    val style = QztcTypography.compact
    return remember(occurrences,blocks,visibleDays,compactWeekend,width,minimum,density,style) {
        val weight = visibleDays.sumOf { dayColumnWeight(it,compactWeekend).toDouble() }.toFloat()
        val unit = (width-timeColumnWidth-gridGap*visibleDays.size)/weight
        fun height(text: String, available: Dp): Dp {
            if(text.isBlank())return 0.dp
            val pixels = with(density) { available.roundToPx().coerceAtLeast(1) }
            return with(density) { measurer.measure(text,style,constraints=Constraints(maxWidth=pixels)).size.height.toDp() }
        }
        var required = minimum.coerceAtMost(44.dp)
        for (o in occurrences.filter { it.weekday in visibleDays && !it.ghost }) {
            val available = unit*dayColumnWeight(o.weekday,compactWeekend)-8.dp
            val titleWidth = available-if(o.cancelled||o.moved) 16.dp else 0.dp
            val needed = height(o.course.name,titleWidth)+height(o.teacher,available)+height(o.room,available)+12.dp
            required = maxOf(required,(needed/(o.layoutPeriodEnd-o.layoutPeriodStart+1).coerceAtLeast(1)).coerceIn(40.dp,48.dp))
        }
        for (block in blocks) {
            val span = visibleDays.filter { it in block.startWeekday..block.endWeekday }
            if(span.isEmpty())continue
            val columns = span.sumOf { dayColumnWeight(it,compactWeekend).toDouble() }.toFloat()
            val available = unit*columns+gridGap*(span.size-1)-8.dp
            val needed = height(block.name,available)+height(block.note,available)+10.dp
            required = maxOf(required,(needed/(block.periodEnd-block.periodStart+1).coerceAtLeast(1)).coerceIn(40.dp,48.dp))
        }
        required
    }
}

@Composable
private fun WeekGrid(
    occurrences: List<DemoOccurrence>,
    activityBlocks: List<ActivityWeekBlock>,
    occupiedCells: Set<DisplayCell>,
    lunchExpanded: Boolean,
    hasLunchClass: Boolean,
    compactWeekend: Boolean,
    visibleDays: List<Int>,
    onCourseClick: (DemoOccurrence) -> Unit,
    onActivityClick: (ActivityWeekBlock) -> Unit,
    gridWidth: Dp,
    metrics: WeekGridMetrics,
    periodFor: (Int) -> cn.qztc.timetable.core.domain.model.Period,
) {
    val totalWeight = visibleDays.sumOf { dayColumnWeight(it, compactWeekend).toDouble() }.toFloat()
    val unitWidth = (gridWidth - timeColumnWidth - gridGap * visibleDays.size) / totalWeight
    val lunchHeight = metrics.lunchHeight(hasLunchClass, lunchExpanded)
    val density = LocalDensity.current
    val periodPx = with(density) { metrics.periodHeight.roundToPx() }
    val gapPx = with(density) { gridGap.roundToPx() }
    val lunchPx = with(density) { lunchHeight.roundToPx() }
    val eveningPx = with(density) { metrics.eveningBreakHeight.roundToPx() }
    val snappedPeriodHeight = with(density) { periodPx.toDp() }
    val snappedGap = with(density) { gapPx.toDp() }
    val snappedLunchHeight = with(density) { lunchPx.toDp() }
    val snappedEveningHeight = with(density) { eveningPx.toDp() }
    val snappedMetrics = metrics.copy(
        periodHeight = snappedPeriodHeight,
        eveningBreakHeight = snappedEveningHeight,
    )
    val totalHeight = with(density) {
        val totalPx = if (hasLunchClass) {
            periodPx * 13 + eveningPx + gapPx * 13
        } else {
            periodPx * 11 + lunchPx + eveningPx + gapPx * 12
        }
        totalPx.toDp()
    }
    Box(Modifier.fillMaxWidth().height(totalHeight)) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(snappedGap),
        ) {
            (1..4).forEach { PeriodGridRow(it, visibleDays, compactWeekend, periodFor, occupiedCells, snappedMetrics) }
            if (hasLunchClass) {
                PeriodGridRow(5, visibleDays, compactWeekend, periodFor, occupiedCells, snappedMetrics, numberLabel = "午1")
                PeriodGridRow(6, visibleDays, compactWeekend, periodFor, occupiedCells, snappedMetrics, numberLabel = "午2")
            } else {
                LunchFoldedRow(snappedLunchHeight)
            }
            (7..10).forEach { PeriodGridRow(it, visibleDays, compactWeekend, periodFor, occupiedCells, snappedMetrics) }
            EveningBreakRow(snappedMetrics)
            (11..13).forEach { PeriodGridRow(it, visibleDays, compactWeekend, periodFor, occupiedCells, snappedMetrics) }
        }
        occurrences.forEachIndexed { index, occurrence ->
            key(occurrence.id, index, occurrence.weekday, occurrence.periodStart, occurrence.periodEnd) {
                MergedCourseCell(
                    occurrence = occurrence,
                    unitWidth = unitWidth,
                    compactWeekend = compactWeekend,
                    lunchHeightPx = lunchPx,
                    hasLunchClass = hasLunchClass,
                    eveningBreakHeightPx = eveningPx,
                    periodHeightPx = periodPx,
                    gridGapPx = gapPx,
                    visibleDays = visibleDays,
                    metrics = snappedMetrics,
                    onClick = onCourseClick,
                )
            }
        }
        activityBlocks.forEachIndexed { index, block ->
            key(block.activityId, block.sessionId, index, block.startWeekday, block.endWeekday, block.periodStart, block.periodEnd) {
                MergedActivityCell(
                    block = block,
                    unitWidth = unitWidth,
                    compactWeekend = compactWeekend,
                    lunchHeightPx = lunchPx,
                    hasLunchClass = hasLunchClass,
                    eveningBreakHeightPx = eveningPx,
                    periodHeightPx = periodPx,
                    gridGapPx = gapPx,
                    visibleDays = visibleDays,
                    metrics = snappedMetrics,
                    onClick = onActivityClick,
                )
            }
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
    val contentAlpha = LocalGlassSettings.current.contentAlpha
    val period = periodFor(periodNo)
    Row(
        Modifier.fillMaxWidth().height(metrics.periodHeight).clipToBounds(),
        horizontalArrangement = Arrangement.spacedBy(gridGap),
    ) {
        Box(
            modifier = Modifier
                .width(timeColumnWidth)
                .height(metrics.periodHeight)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.solid.copy(alpha = LocalGlassSettings.current.functionalAlpha.coerceIn(.20f, .80f))),
        ) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(numberLabel, style = QztcTypography.compact, color = colors.ink)
                Text(period.startTime.toString(), style = QztcTypography.compact, color = colors.mut)
                if (metrics.periodHeight >= 48.dp) {
                    Text(period.endTime.toString(), style = QztcTypography.compact, color = colors.mut)
                }
            }
        }
        Row(
            Modifier
                .weight(1f)
                .height(metrics.periodHeight),
            horizontalArrangement = Arrangement.spacedBy(gridGap),
        ) {
            visibleDays.forEach { day ->
                val occupied = DisplayCell(day, periodNo) in occupiedCells
                Box(
                    Modifier
                        .weight(dayColumnWeight(day, compactWeekend))
                        .fillMaxHeight()
                        .then(
                            if (occupied) Modifier
                            else Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.solid.copy(alpha = (contentAlpha * 0.55f).coerceIn(.12f, .55f)))
                                .border(0.5.dp, colors.line, RoundedCornerShape(10.dp)),
                        ),
                )
            }
        }
    }
}

@Composable
private fun LunchFoldedRow(height: Dp) {
    val colors = LocalQztcColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.solid.copy(alpha = LocalGlassSettings.current.functionalAlpha.coerceIn(.20f, .80f))),
        contentAlignment = Alignment.Center,
    ) {
        Text("午间休息", style = QztcTypography.compact, color = colors.mut)
    }
}

@Composable
private fun EveningBreakRow(metrics: WeekGridMetrics) {
    val colors = LocalQztcColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(metrics.eveningBreakHeight)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.solid.copy(alpha = LocalGlassSettings.current.functionalAlpha.coerceIn(.20f, .80f))),
        contentAlignment = Alignment.Center,
    ) {
        Text("晚间休息", style = QztcTypography.compact, color = colors.mut)
    }
}

@Composable
private fun MergedCourseCell(
    occurrence: DemoOccurrence,
    unitWidth: Dp,
    compactWeekend: Boolean,
    lunchHeightPx: Int,
    hasLunchClass: Boolean,
    eveningBreakHeightPx: Int,
    periodHeightPx: Int,
    gridGapPx: Int,
    visibleDays: List<Int>,
    metrics: WeekGridMetrics,
    onClick: (DemoOccurrence) -> Unit,
) {
    if (occurrence.weekday !in visibleDays) return
    val colors = LocalQztcColors.current
    val palette = occurrence.visualColor(colors.isDark)
    val contentAlpha = LocalGlassSettings.current.contentAlpha
    val density = LocalDensity.current
    val y = with(density) {
        weekGridRowOffsetPx(
            occurrence.layoutPeriodStart,
            periodHeightPx,
            lunchHeightPx,
            hasLunchClass,
            eveningBreakHeightPx,
            gridGapPx,
        ).toDp()
    }
    val height = with(density) {
        (
            weekGridRowOffsetPx(
                occurrence.layoutPeriodEnd,
                periodHeightPx,
                lunchHeightPx,
                hasLunchClass,
                eveningBreakHeightPx,
                gridGapPx,
            ) + periodHeightPx -
                weekGridRowOffsetPx(
                    occurrence.layoutPeriodStart,
                    periodHeightPx,
                    lunchHeightPx,
                    hasLunchClass,
                    eveningBreakHeightPx,
                    gridGapPx,
                )
            ).toDp()
    }
    val periodCount = occurrence.layoutPeriodEnd - occurrence.layoutPeriodStart + 1
    val shape = RoundedCornerShape(QztcCorners.courseBlock)
    val precedingDays = visibleDays.count { it < occurrence.weekday }
    val precedingWeight = visibleDays.filter { it < occurrence.weekday }
        .sumOf { dayColumnWeight(it, compactWeekend).toDouble() }
        .toFloat()
    val currentDayWeight = dayColumnWeight(occurrence.weekday, compactWeekend)
    val blockModifier = Modifier
        .offset(
            x = timeColumnWidth + gridGap + unitWidth * precedingWeight + gridGap * precedingDays,
            y = y,
        )
        .size(unitWidth * currentDayWeight, height)
        .alpha(if (occurrence.cancelled || occurrence.ghost) .58f else 1f)
        .clickable(enabled = !occurrence.ghost) { onClick(occurrence) }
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
            .background(palette.glassBg(colors.isDark, contentAlpha)),
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Text(
                    occurrence.course.name,
                    style = QztcTypography.compact.copy(textDecoration = if (occurrence.cancelled) TextDecoration.LineThrough else null),
                    color = palette.tx(colors.isDark),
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
            Spacer(Modifier.height(2.dp))
            Column {
                if (occurrence.teacher.isNotBlank()) {
                    Text(
                        occurrence.teacher,
                        style = QztcTypography.compact,
                        color = palette.tx(colors.isDark).copy(alpha = .84f),
                        overflow = TextOverflow.Clip,
                    )
                }
                Text(
                    occurrence.room,
                    style = QztcTypography.compact,
                    color = palette.tx(colors.isDark).copy(alpha = .72f),
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

@Composable
private fun MergedActivityCell(
    block: ActivityWeekBlock,
    unitWidth: Dp,
    compactWeekend: Boolean,
    lunchHeightPx: Int,
    hasLunchClass: Boolean,
    eveningBreakHeightPx: Int,
    periodHeightPx: Int,
    gridGapPx: Int,
    visibleDays: List<Int>,
    metrics: WeekGridMetrics,
    onClick: (ActivityWeekBlock) -> Unit,
) {
    val spanned = visibleDays.filter { it in block.startWeekday..block.endWeekday }
    if (spanned.isEmpty()) return
    val colors = LocalQztcColors.current
    val palette = visualCourseColor(block.color ?: 0)
    val contentAlpha = LocalGlassSettings.current.contentAlpha
    val density = LocalDensity.current
    val y = with(density) {
        weekGridRowOffsetPx(
            block.periodStart,
            periodHeightPx,
            lunchHeightPx,
            hasLunchClass,
            eveningBreakHeightPx,
            gridGapPx,
        ).toDp()
    }
    val height = with(density) {
        (
            weekGridRowOffsetPx(
                block.periodEnd,
                periodHeightPx,
                lunchHeightPx,
                hasLunchClass,
                eveningBreakHeightPx,
                gridGapPx,
            ) + periodHeightPx -
                weekGridRowOffsetPx(
                    block.periodStart,
                    periodHeightPx,
                    lunchHeightPx,
                    hasLunchClass,
                    eveningBreakHeightPx,
                    gridGapPx,
                )
            ).toDp()
    }
    val shape = RoundedCornerShape(QztcCorners.courseBlock)
    val precedingDays = visibleDays.count { it < spanned.first() }
    val precedingWeight = visibleDays.filter { it < spanned.first() }
        .sumOf { dayColumnWeight(it, compactWeekend).toDouble() }
        .toFloat()
    val spanWeight = spanned.sumOf { dayColumnWeight(it, compactWeekend).toDouble() }.toFloat()
    val innerGaps = (spanned.size - 1).coerceAtLeast(0)
    val blockModifier = Modifier
        .offset(
            x = timeColumnWidth + gridGap + unitWidth * precedingWeight + gridGap * precedingDays,
            y = y,
        )
        .size(unitWidth * spanWeight + gridGap * innerGaps, height)
        .clickable { onClick(block) }
        .pressable()
    val compact = block.periodEnd - block.periodStart + 1 <= 1
    Box(
        modifier = blockModifier
            .clip(shape)
            .background(palette.glassBg(colors.isDark, contentAlpha)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                block.name,
                style = QztcTypography.compact,
                color = palette.tx(colors.isDark),
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center,
            )
            if (block.note.isNotBlank()) {
                Text(
                    block.note,
                    style = QztcTypography.compact,
                    color = palette.tx(colors.isDark).copy(alpha = .72f),
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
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
