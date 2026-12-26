package io.github.huanmen.timetable.feature.timetable

import io.github.huanmen.timetable.core.ui.theme.TimetableTextField
import io.github.huanmen.timetable.core.ui.theme.TimetableButton
import io.github.huanmen.timetable.core.ui.theme.TimetableButtonTone
import io.github.huanmen.timetable.core.ui.theme.TimetableBottomSheet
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.huanmen.timetable.core.ui.glass.GlassRole
import io.github.huanmen.timetable.core.ui.glass.GlassSurface
import io.github.huanmen.timetable.core.ui.glass.LocalGlassSettings
import io.github.huanmen.timetable.core.ui.motion.MotionSpec
import io.github.huanmen.timetable.core.ui.motion.pressable
import io.github.huanmen.timetable.core.ui.theme.CoursePalette
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetableCorners
import io.github.huanmen.timetable.core.ui.theme.TimetableSpacing
import io.github.huanmen.timetable.core.ui.theme.TimetableTopIconButton
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography
import io.github.huanmen.timetable.core.ui.theme.TimetableOnceTip
import io.github.huanmen.timetable.core.ui.theme.TimetableDatePicker
import io.github.huanmen.timetable.core.ui.theme.FontSizeMode
import io.github.huanmen.timetable.core.domain.model.ActivityKind
import io.github.huanmen.timetable.core.domain.model.ScheduleActivity
import io.github.huanmen.timetable.core.domain.model.Semester
import io.github.huanmen.timetable.core.domain.model.WeekendDisplayMode
import io.github.huanmen.timetable.core.domain.calendar.AcademicDay
import io.github.huanmen.timetable.core.domain.calendar.AcademicDayKind
import io.github.huanmen.timetable.core.domain.calendar.AcademicCalendar
import io.github.huanmen.timetable.core.domain.calendar.SemesterCalendar
import io.github.huanmen.timetable.core.domain.model.DaySegment
import io.github.huanmen.timetable.core.domain.model.Period
import io.github.huanmen.timetable.core.domain.schedule.ActivityWeekBlock
import io.github.huanmen.timetable.core.domain.schedule.ActivityWeekLayout
import kotlin.math.abs

private val timeColumnWidth = 44.dp
private val gridGap = weekGridGapDp.dp
private val defaultWeekHeaderHeight = 32.dp
private val weekHeaderGap = 4.dp

@Composable
fun WeekScreen(
    scheduleState: DemoScheduleState,
    onOpenDay: (Int, Int) -> Unit,
    reminderState: CourseReminderUiState = CourseReminderUiState(),
    onSaveReminder: (String, Int?, String?) -> Unit = { _, _, _ -> },
    coursePresetColors: List<Int> = CoursePalette.indices.toList(),
    onOpenSync: () -> Unit = {},
    onSaveCourseEdit: (DemoOccurrence, CourseEditDraft) -> Unit = { _, _ -> },
    onDeleteCourse: (DemoOccurrence) -> Unit = {},
    onAddCourse: (CourseEditDraft) -> Unit = {},
    onOpenCalendar: (java.time.LocalDate) -> Unit = {},
    resetToCurrentWeekRequest: Int = 0,
    weekendDisplayMode: WeekendDisplayMode = WeekendDisplayMode.HIDE_EMPTY,
    fontSizeMode: FontSizeMode = FontSizeMode.DEFAULT,
    fontScale: Float = 1f,
    onVisualTransition: () -> Unit = {},
    onCoverBottomBar: (Boolean) -> Unit = {},
    initialWeek: Int? = null,
    onWeekChanged: (Int) -> Unit = {},
    active: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val currentWeek = scheduleState.currentWeek
    var week by rememberSaveable(scheduleState.importedSchedule?.semester?.id) { mutableStateOf(initialWeek ?: currentWeek) }
    var weekSheetOpen by remember { mutableStateOf(false) }
    var previewPressed by remember { mutableStateOf(false) }
    var holidayView by rememberSaveable(scheduleState.importedSchedule?.semester?.id) { mutableStateOf(false) }
    var detailOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }
    var addingCourse by remember { mutableStateOf(false) }
    var pendingCourseSave by remember { mutableStateOf<PendingCourseSave?>(null) }
    val totalWeeks = scheduleState.importedSchedule?.semester?.totalWeeks ?: 20
    val reduceMotion = LocalGlassSettings.current.reduceMotion
    val textFitCache = remember { WeekTextFitCache() }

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
            onVisualTransition()
            week = target
            onWeekChanged(target)
        }
    }

    detailOccurrence?.takeIf { active }?.let { occurrence ->
        BackHandler {
            if (pendingCourseSave != null) pendingCourseSave = null else detailOccurrence = null
        }
        Box(Modifier.fillMaxSize()) {
            CourseDetailPage(
                occurrence = occurrence,
                editScheduleState = scheduleState,
                periodFor = scheduleState::periodFor,
                reminderState = reminderState,
                onSaveReminder = onSaveReminder,
                presetColors = coursePresetColors,
                totalWeeks = totalWeeks,
                onSaveEdit = { draft ->
                    val hits = findCourseConflicts(draft, scheduleState, occurrence.meetingId)
                    if (hits.isEmpty() || draft.overwriteConflicts) {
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

    if (addingCourse && active) {
        DisposableEffect(Unit) {
            onCoverBottomBar(true)
            onDispose { onCoverBottomBar(false) }
        }
        Box(Modifier.fillMaxSize()) {
            CourseEditPage(
                title = "添加课程",
                conflictsFor = { findCourseConflicts(it, scheduleState) },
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
                    if (hits.isEmpty() || draft.overwriteConflicts) {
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

    val canPreview = scheduleState.pending.isNotEmpty() || scheduleState.hasScheduleChange(week)
    val previewing = canPreview && previewPressed
    val previewChanges = if (previewing) scheduleState.applied.toSet() + scheduleState.pending else scheduleState.applied.toSet()
    val includeMovedGhost = previewing && "ch1" in scheduleState.pending
    val weekDates = remember(week, scheduleState.importedSchedule) {
        (1..7).map { day -> scheduleState.dateFor(week, day) }
    }
    val monthTitle = remember(weekDates) { weekMonthTitle(weekDates) }
    val onCourseClick = remember<(DemoOccurrence) -> Unit> { { detailOccurrence = it } }
    val onActivityClick: (ActivityWeekBlock) -> Unit = { block ->
        onOpenCalendar(scheduleState.dateFor(week, block.startWeekday))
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
            onEditClick = { addingCourse = true },
        )
        if (scheduleState.importedSchedule != null) TimetableOnceTip(
            key = "week-gestures-v1",
            title = "周课表小技巧",
            text = "左右滑动切换周次。点左上角书本切换课程与活动，出现小圆点时按住可看原课表。",
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(week) {
                    var horizontalDrag = 0f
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
                val weekActivities = remember(displayedWeek, scheduleState.importedSchedule) {
                    scheduleState.timetableActivities()
                }
                val holidayAvailable = remember(displayedWeek, scheduleState.importedSchedule) {
                    hasWeekActivityView(scheduleState.importedSchedule, displayedWeek)
                }
                val showHolidayView = holidayView && !previewing
                val previewOriginalSchedule = previewing && scheduleState.hasScheduleChange(displayedWeek)
                val occurrences = remember(displayedWeek, previewChanges, includeMovedGhost, showHolidayView, previewOriginalSchedule, scheduleState.importedSchedule) {
                    scheduleState.occurrences(
                        week = displayedWeek,
                        appliedChanges = previewChanges,
                        includeMovedGhost = includeMovedGhost,
                        // The course view always shows the original weekly plan.
                        // Holiday hiding and makeup remapping belong exclusively
                        // to the activity/calendar view.
                        respectAcademicCalendar = showHolidayView,
                        includeHolidayCourses = false,
                        includeScheduleChanges = !previewOriginalSchedule,
                    )
                }
                val holidayBlocks = remember(displayedWeek, scheduleState.importedSchedule) {
                    holidayBlocksForWeek(displayedWeek, scheduleState)
                }
                val periods = scheduleState.periods
                val hasLunchClass = remember(occurrences, weekActivities, displayedWeek, periods) {
                    val noon = periods.filter { it.segment == DaySegment.NOON }.map { it.no }
                    occurrences.any { !it.ghost && noon.any { no -> no in it.periodStart..it.periodEnd } } ||
                        weekActivities.any { ActivityWeekLayout.occupiesLunch(it, displayedWeek, periods) }
                }
                val rows = remember(periods, hasLunchClass) { weekRows(periods, showNoon = hasLunchClass) }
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
                val activityBlocks = remember(displayedWeek, visibleDays, hasLunchClass, showHolidayView, scheduleState.importedSchedule) {
                    if (showHolidayView) {
                        val holidays = holidayBlocksForWeek(displayedWeek, scheduleState, visibleDays)
                        val activities = scheduleState.activityBlocks(displayedWeek, visibleDays, includeLunchPeriods = hasLunchClass)
                        holidays + activities.flatMap { block ->
                            val days = (block.startWeekday..block.endWeekday).filter { day ->
                                scheduleState.academicDayOn(displayedWeek, day)?.kind != AcademicDayKind.HOLIDAY
                            }
                            val spans = mutableListOf<IntRange>()
                            for (day in days) {
                                val previous = spans.lastOrNull()
                                if (previous != null && previous.last + 1 == day) spans[spans.lastIndex] = previous.first..day
                                else spans += day..day
                            }
                            spans.map { block.copy(startWeekday=it.first,endWeekday=it.last) }
                        }
                    } else emptyList()
                }
                val replacedOccurrences = remember(occurrences) { replaceWeekCellContents(occurrences) }
                val shownOccurrences = remember(replacedOccurrences, showHolidayView, activityBlocks) {
                    if (!showHolidayView) replacedOccurrences else replacedOccurrences.flatMap { occurrence ->
                    val keep = (occurrence.periodStart..occurrence.periodEnd).filter { period ->
                        activityBlocks.none { occurrence.weekday in it.startWeekday..it.endWeekday && period in it.periodStart..it.periodEnd }
                    }
                    val runs = mutableListOf<IntRange>()
                    for (period in keep) {
                        val last = runs.lastOrNull()
                        if (last != null && last.last + 1 == period) runs[runs.lastIndex] = last.first..period
                        else runs += period..period
                    }
                    runs.map { occurrence.copy(periodStart=it.first,periodEnd=it.last,layoutPeriodStart=it.first,layoutPeriodEnd=it.last) }
                    }
                }
                val displayedCanPreview = scheduleState.pending.isNotEmpty() || scheduleState.hasScheduleChange(displayedWeek)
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
                        academicDayFor = { day -> scheduleState.academicDayOn(displayedWeek, day) },
                        calendarHighlighted = { day -> io.github.huanmen.timetable.core.domain.schedule.CalendarActivityDisplay.courseAlpha(
                            scheduleState.dateFor(displayedWeek, day), displayedWeek, day,
                            scheduleState.importedSchedule?.academicDays.orEmpty(), weekActivities) < 1f },
                        semester = scheduleState.importedSchedule?.semester,
                        compactWeekend = compactWeekend,
                        visibleDays = visibleDays,
                        headerHeight = defaultWeekHeaderHeight,
                        previewAvailable = displayedCanPreview,
                        holidayView = showHolidayView,
                        holidayAvailable = holidayAvailable,
                        onToggleHolidayView = { holidayView = !holidayView },
                        onPreviewPress = {
                            previewPressed = it
                        },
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
                            rows = rows,
                        ).dp
                        val defaultCourseFontSize = TimetableTypography.compact.fontSize
                        val courseFontSize = when (fontSizeMode) {
                            FontSizeMode.AUTO_FILL -> autoWeekCourseFontSize(shownOccurrences, visibleDays, compactWeekend, gridWidth, periodHeight, textFitCache)
                            FontSizeMode.CUSTOM -> (defaultCourseFontSize.value * fontScale.coerceIn(.75f, 1.6f)).sp
                            FontSizeMode.DEFAULT -> defaultCourseFontSize
                        }
                        val measuredHeight = measuredWeekPeriodHeight(
                            shownOccurrences, activityBlocks, visibleDays, compactWeekend, gridWidth, periodHeight, courseFontSize, textFitCache,
                        )
                        // Fill the available viewport when all text fits. Only
                        // grow beyond it when the densest cell really needs a
                        // scrollable grid, avoiding both clipped labels and a
                        // large empty area below eleven periods.
                        val fittedHeight = maxOf(periodHeight, measuredHeight)
                        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        WeekGrid(
                            occurrences = shownOccurrences,
                            activityBlocks = activityBlocks,
                            rows = rows,
                            compactWeekend = compactWeekend,
                            visibleDays = visibleDays,
                            onCourseClick = onCourseClick,
                            onActivityClick = onActivityClick,
                            gridWidth = gridWidth,
                            periodHeight = fittedHeight,
                            periodFor = scheduleState::periodFor,
                            courseFontSize = courseFontSize,
                            fadedDays = if (showHolidayView) emptySet() else visibleDays.filter { day -> io.github.huanmen.timetable.core.domain.schedule.CalendarActivityDisplay.courseAlpha(
                                scheduleState.dateFor(displayedWeek, day), displayedWeek, day,
                                scheduleState.importedSchedule?.academicDays.orEmpty(), weekActivities) < 1f }.toSet(),
                        )
                        }
                    }
                }
            }
        }
    }

    if (weekSheetOpen && active) {
        WeekChoiceSheet(
            selected = week,
            totalWeeks = totalWeeks,
            currentWeek = currentWeek,
            onSelect = { changeWeek(it); weekSheetOpen = false },
            onDismiss = { weekSheetOpen = false },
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
    val colors = LocalTimetableColors.current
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
                TimetableTopIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "上一周",
                    onClick = onPrevious,
                )
                if (monthTitle.isNotBlank()) {
                    Text(
                        monthTitle,
                        style = TimetableTypography.compact,
                        color = io.github.huanmen.timetable.core.ui.glass.LocalGlassForeground.current?.copy(alpha = .78f) ?: colors.mut,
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
                    .clip(RoundedCornerShape(TimetableCorners.functional))
                    .clickable(onClick = onTitleClick)
                    .pressable()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("第${week}周", style = TimetableTypography.courseTitle, color = io.github.huanmen.timetable.core.ui.glass.LocalGlassForeground.current ?: colors.ink)
                Spacer(Modifier.size(8.dp))
                if (week == currentWeek) {
                    Text("本周", style = TimetableTypography.courseTitle, color = io.github.huanmen.timetable.core.ui.glass.LocalGlassForeground.current ?: colors.accentDeep)
                } else {
                    Text(
                        "回本周",
                        style = TimetableTypography.compact,
                        color = colors.accentDeep,
                        modifier = Modifier.clip(CircleShape).background(colors.accentSoft).clickable(onClick = onCurrentWeek).padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
            Row(
                Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TimetableTopIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = "下一周",
                    onClick = onNext,
                )
                TimetableTopIconButton(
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

@Composable
private fun WeekHeader(
    week: Int,
    currentWeek: Int,
    todayDay: Int,
    isCurrentSemesterDate: Boolean,
    dateFor: (Int, Int) -> java.time.LocalDate,
    academicDayFor: (Int) -> io.github.huanmen.timetable.core.domain.calendar.AcademicDay?,
    calendarHighlighted: (Int) -> Boolean,
    semester: io.github.huanmen.timetable.core.domain.model.Semester?,
    compactWeekend: Boolean,
    visibleDays: List<Int>,
    headerHeight: Dp,
    previewAvailable: Boolean,
    holidayView: Boolean,
    holidayAvailable: Boolean,
    onToggleHolidayView: () -> Unit,
    onPreviewPress: (Boolean) -> Unit,
    onOpenDay: (Int) -> Unit,
) {
    val colors = LocalTimetableColors.current
    val names = listOf("一", "二", "三", "四", "五", "六", "日")
    Row(
        Modifier
            .fillMaxWidth()
            .height(headerHeight)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(gridGap),
    ) {
        run {
            GlassSurface(
                    role = GlassRole.CONTENT,
                    modifier = Modifier
                        .width(timeColumnWidth)
                        .height(headerHeight)
                        .pointerInput(previewAvailable, holidayAvailable) {
                            detectTapGestures(
                                onLongPress = { if (previewAvailable) onPreviewPress(true) },
                                onPress = {
                                    tryAwaitRelease()
                                    if (previewAvailable) onPreviewPress(false)
                                },
                                onTap = { onToggleHolidayView() },
                            )
                        },
                    shape = RoundedCornerShape(10.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (holidayView) Icons.Outlined.Book else Icons.Outlined.MenuBook,
                        contentDescription = (if (holidayView) "切换课程视图" else "切换活动视图") +
                            if (previewAvailable) "，长按查看变化预览" else "",
                        tint = if (holidayView || previewAvailable) colors.accent else colors.mut,
                        modifier = Modifier.size(14.dp).testTag(if (holidayView) "week-book-closed" else "week-book-open"),
                    )
                    if (previewAvailable) Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(6.dp).clip(CircleShape).background(colors.warn))
                }
            }
        }
        val groups = mutableListOf<MutableList<Int>>()
        visibleDays.forEach { day ->
            val previous = groups.lastOrNull()?.lastOrNull()
            val mark = academicDayFor(day)
            if (holidayView && mark?.kind == AcademicDayKind.HOLIDAY && previous == day-1 &&
                academicDayFor(previous)?.name == mark.name) groups.last().add(day)
            else groups.add(mutableListOf(day))
        }
        BoxWithConstraints(Modifier.weight(1f).height(headerHeight)) {
        val unit = (maxWidth - gridGap * (visibleDays.size - 1)) / visibleDays.sumOf { dayColumnWeight(it,compactWeekend).toDouble() }.toFloat()
        groups.forEach { group ->
            val day = group.first()
            val mark = academicDayFor(day)
            val holiday = holidayView && mark?.kind == AcademicDayKind.HOLIDAY
            val sourceDate = if (mark?.kind == AcademicDayKind.MAKEUP && semester != null) {
                val resolved = scheduleStateDate(semester, mark)
                resolved ?: dateFor(week,day)
            } else dateFor(week,day)
            val isToday = isCurrentSemesterDate && week == currentWeek && todayDay in group
            val color = when {
                isToday -> Color.White
                calendarHighlighted(day) -> if (colors.isDark) Color(0xFFA9DABB) else Color(0xFF89B99B)
                mark?.kind == AcademicDayKind.MAKEUP -> colors.danger
                else -> colors.ink
            }
            val before = visibleDays.takeWhile { it != day }
            val x = unit * before.sumOf { dayColumnWeight(it,compactWeekend).toDouble() }.toFloat() + gridGap * before.size
            val width = unit * group.sumOf { dayColumnWeight(it,compactWeekend).toDouble() }.toFloat() + gridGap * (group.size-1)
            Box(Modifier.offset(x=x).width(width)
                .height(headerHeight).clip(RoundedCornerShape(10.dp))
                .background(if(isToday) colors.accent else colors.solid.copy(alpha=.78f))
                .clickable { onOpenDay(day) }, contentAlignment=Alignment.Center) {
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(if(holiday) mark!!.name.take(2) else "周${names[sourceDate.dayOfWeek.value-1]}",style=TimetableTypography.compact,color=color)
                    val actualDate = dateFor(week, day)
                    val weekStartDate = dateFor(week, 1)
                    Text(if(holiday && group.size>1) "${scheduleDayNumber(actualDate)}–${scheduleDayNumber(dateFor(week,group.last()))}"
                        else scheduleDayLabel(actualDate, weekStartDate),style=TimetableTypography.compact,color=color)
                }
            }
        }
        }
    }
}

internal fun hasWeekActivityView(schedule: ImportedSchedule?, week: Int): Boolean =
    schedule?.let {
        val dates = (1..7).associateWith { day -> SemesterCalendar.dateOf(it.semester, week, day) }
        val first = dates.getValue(1)
        val last = dates.getValue(7)
        it.academicDays.any { day -> day.date in first..last } ||
            it.activities.filter(io.github.huanmen.timetable.core.domain.schedule.CalendarActivityDisplay::inTimetable).any { activity ->
                dates.any { (weekday, date) -> activity.appliesOn(week, weekday, date) }
            }
    } == true

private fun holidayBlocksForWeek(
    week: Int,
    scheduleState: DemoScheduleState,
    visibleDays: List<Int> = (1..7).toList(),
): List<ActivityWeekBlock> {
    val days = visibleDays.mapNotNull { day ->
        scheduleState.academicDayOn(week, day)
            ?.takeIf { it.kind == AcademicDayKind.HOLIDAY }
            ?.let { day to it.name.ifBlank { "放假" } }
    }
    if (days.isEmpty()) return emptyList()
    val result = mutableListOf<ActivityWeekBlock>()
    var from = days.first().first
    var previous = from
    var name = days.first().second
    fun append() {
        result += ActivityWeekBlock(
            activityId = "holiday:$week:$from",
            name = name,
            note = AcademicCalendar.holidayGreeting(name),
            timeText = "全天",
            color = 0,
            startWeekday = from,
            endWeekday = previous,
            periodStart = scheduleState.periods.first().no,
            periodEnd = scheduleState.periods.last().no,
        )
    }
    days.drop(1).forEach { (day, dayName) ->
        if (day == previous + 1 && dayName == name) {
            previous = day
        } else {
            append()
            from = day
            previous = day
            name = dayName
        }
    }
    append()
    return result
}

/**
 * Week switches compose a fresh grid inside measure. Most weeks repeat the same
 * cells, so text-fit results are kept per screen and keyed by what was measured.
 */
internal class WeekTextFitCache {
    private val entries = object : LinkedHashMap<Any, Any>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, Any>?) = size > 48
    }
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> getOrPut(key: Any, compute: () -> T): T = entries.getOrPut(key, compute) as T
}

private data class FitText(val text: String, val widthPx: Int)
private data class FitCard(val texts: List<FitText>, val heightPx: Dp)
private data class FontFitKey(val cards: List<FitCard>, val fontScale: Float, val density: Float)
private data class HeightText(val text: String, val width: Dp)
private data class HeightCell(val texts: List<HeightText>, val badge: String?, val extra: Dp, val periods: Int)
private data class HeightKey(val cells: List<HeightCell>, val minimum: Dp, val fontSize: TextUnit, val density: Float, val fontScale: Float)

@Composable
private fun measuredWeekPeriodHeight(
    occurrences: List<DemoOccurrence>, blocks: List<ActivityWeekBlock>, visibleDays: List<Int>,
    compactWeekend: Boolean, width: Dp, minimum: Dp, courseFontSize: TextUnit, cache: WeekTextFitCache,
): Dp {
    val measurer = rememberTextMeasurer(cacheSize = 128)
    val density = LocalDensity.current
    val style = TimetableTypography.compact.copy(fontSize = courseFontSize, lineHeight = courseFontSize * 1.24f)
    return remember(occurrences,blocks,visibleDays,compactWeekend,width,minimum,density,style) {
        val weight = visibleDays.sumOf { dayColumnWeight(it,compactWeekend).toDouble() }.toFloat()
        val unit = (width-timeColumnWidth-gridGap*visibleDays.size)/weight
        val cells = buildList {
            for (o in occurrences.filter { it.weekday in visibleDays && !it.ghost }) {
                val available = unit*dayColumnWeight(o.weekday,compactWeekend)-8.dp-1.dp
                val badge = if (o.cancelled) "停" else if (o.moved) "调" else null
                val detailGap = if (o.teacher.isNotBlank() && o.room.isNotBlank()) 1.dp else 0.dp
                add(HeightCell(listOf(HeightText(o.course.name, available), HeightText(o.teacher, available), HeightText(o.room, available)),
                    badge, detailGap + 12.dp, o.layoutPeriodEnd-o.layoutPeriodStart+1))
            }
            for (block in blocks) {
                val span = visibleDays.filter { it in block.startWeekday..block.endWeekday }
                if(span.isEmpty())continue
                val columns = span.sumOf { dayColumnWeight(it,compactWeekend).toDouble() }.toFloat()
                val available = unit*columns+gridGap*(span.size-1)-8.dp
                add(HeightCell(listOf(HeightText(block.name, available), HeightText(block.note, available)), null,
                    10.dp, block.periodEnd-block.periodStart+1))
            }
        }
        val key = HeightKey(cells, minimum, courseFontSize, density.density, density.fontScale)
        cache.getOrPut(key) {
            fun height(text: String, available: Dp): Dp {
                if(text.isBlank())return 0.dp
                val pixels = with(density) { kotlin.math.floor(available.toPx()).toInt().coerceAtLeast(1) }
                return with(density) { measurer.measure(text,style,constraints=Constraints(maxWidth=pixels)).size.height.toDp() }
            }
            var required = minimum.coerceAtMost(44.dp)
            for (cell in cells) {
                val badgeWidth = cell.badge?.let { with(density) { measurer.measure(it, style).size.width.toDp() } + 2.dp } ?: 0.dp
                val needed = cell.texts.mapIndexed { index, text ->
                    height(text.text, if (index == 0) text.width - badgeWidth else text.width)
                }.fold(0.dp) { sum, value -> sum + value } + cell.extra
                val count = cell.periods.coerceAtLeast(1)
                val perPeriod = (needed-gridGap*(count-1))/count
                val rounded = with(density) { kotlin.math.ceil(perPeriod.toPx()).toInt().toDp() }
                required = maxOf(required, rounded)
            }
            required
        }
    }
}

@Composable
private fun autoWeekCourseFontSize(
    occurrences: List<DemoOccurrence>,
    visibleDays: List<Int>,
    compactWeekend: Boolean,
    width: Dp,
    periodHeight: Dp,
    cache: WeekTextFitCache,
): TextUnit {
    val measurer = rememberTextMeasurer(cacheSize = 128)
    val density = LocalDensity.current
    return remember(occurrences, visibleDays, compactWeekend, width, periodHeight, density) {
        val weight = visibleDays.sumOf { dayColumnWeight(it, compactWeekend).toDouble() }.toFloat()
        val unit = (width - timeColumnWidth - gridGap * visibleDays.size) / weight
        val cards = occurrences.filter { it.weekday in visibleDays && !it.ghost }.map { occurrence ->
            val available = unit * dayColumnWeight(occurrence.weekday, compactWeekend) - 9.dp
            val statusWidth = if (occurrence.cancelled || occurrence.moved) 10.dp else 0.dp
            val texts = listOf(
                occurrence.course.name to (available - statusWidth).coerceAtLeast(1.dp),
                occurrence.teacher to available,
                occurrence.room to available,
            ).filter { (text, _) -> text.isNotBlank() }
                .map { (text, space) -> FitText(text, with(density) { space.roundToPx().coerceAtLeast(1) }) }
            val count = (occurrence.layoutPeriodEnd - occurrence.layoutPeriodStart + 1).coerceAtLeast(1)
            val availableHeight = periodHeight * count + gridGap * (count - 1) - 12.dp
            FitCard(texts, availableHeight)
        }
        if (cards.isEmpty()) return@remember TimetableTypography.compact.fontSize
        val key = FontFitKey(cards, density.fontScale, density.density)
        cache.getOrPut(key) {
            fun fits(fontSize: TextUnit): Boolean {
                val style = TimetableTypography.compact.copy(fontSize = fontSize, lineHeight = fontSize * 1.24f)
                return cards.all { card ->
                    val textHeight = card.texts.sumOf { text ->
                        measurer.measure(text.text, style, constraints = Constraints(maxWidth = text.widthPx)).size.height
                    }
                    val needed = textHeight + with(density) { (card.texts.size - 1).coerceAtLeast(0).dp.toPx().toInt() }
                    with(density) { needed.toDp() } <= card.heightPx
                }
            }

            var low = 21
            var high = 56
            var largestFit = 21
            while (low <= high) {
                val mid = (low + high) / 2
                if (fits((mid / 2f).sp)) {
                    largestFit = mid
                    low = mid + 1
                } else high = mid - 1
            }
            (largestFit / 2f).sp
        }
    }
}

@Composable
private fun WeekGrid(
    occurrences: List<DemoOccurrence>,
    activityBlocks: List<ActivityWeekBlock>,
    rows: List<WeekRow>,
    compactWeekend: Boolean,
    visibleDays: List<Int>,
    onCourseClick: (DemoOccurrence) -> Unit,
    onActivityClick: (ActivityWeekBlock) -> Unit,
    gridWidth: Dp,
    periodHeight: Dp,
    periodFor: (Int) -> Period,
    courseFontSize: TextUnit,
    fadedDays: Set<Int> = emptySet(),
) {
    val totalWeight = visibleDays.sumOf { dayColumnWeight(it, compactWeekend).toDouble() }.toFloat()
    val unitWidth = (gridWidth - timeColumnWidth - gridGap * visibleDays.size) / totalWeight
    val density = LocalDensity.current
    val periodPx = with(density) { periodHeight.roundToPx() }
    val breakPx = with(density) { weekBreakHeightDp.dp.roundToPx() }
    val gapPx = with(density) { gridGap.roundToPx() }
    val snappedPeriodHeight = with(density) { periodPx.toDp() }
    val snappedBreakHeight = with(density) { breakPx.toDp() }
    val positions = remember(rows, periodPx, breakPx, gapPx) { WeekRowPositions(rows, periodPx, breakPx, gapPx) }
    // Merged cells own their slots. Drawing empty cells below transparent merged
    // cells makes the individual borders show through like an overlay.
    val occupiedSlots = remember(occurrences, activityBlocks) {
        buildSet {
            occurrences.forEach { occurrence ->
                for (period in occurrence.layoutPeriodStart..occurrence.layoutPeriodEnd) add(occurrence.weekday to period)
            }
            activityBlocks.forEach { block ->
                for (day in block.startWeekday..block.endWeekday) {
                    for (period in block.periodStart..block.periodEnd) add(day to period)
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(with(density) { positions.total.toDp() })) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(with(density) { gapPx.toDp() }),
        ) {
            rows.forEach { row ->
                when (row) {
                    is WeekRow.Lesson -> PeriodGridRow(periodFor(row.period), visibleDays, compactWeekend, snappedPeriodHeight, occupiedSlots)
                    is WeekRow.Break -> BreakRow(row.label, snappedBreakHeight)
                }
            }
        }
        occurrences.forEachIndexed { index, occurrence ->
            key(occurrence.id, index, occurrence.weekday, occurrence.periodStart, occurrence.periodEnd) {
                MergedCourseCell(
                    occurrence = occurrence,
                    unitWidth = unitWidth,
                    compactWeekend = compactWeekend,
                    positions = positions,
                    visibleDays = visibleDays,
                    courseFontSize = courseFontSize,
                    holidayAlpha = if (occurrence.weekday in fadedDays) .42f else 1f,
                    onClick = onCourseClick,
                )
            }
        }
        // Keep lunch and evening separators visible beneath all-day holidays.
        val separatedBlocks = activityBlocks.flatMap { block ->
            if (!block.activityId.startsWith("holiday:")) listOf(block)
            else rows.lessonRuns().map { block.copy(periodStart = it.first, periodEnd = it.last) }
        }
        separatedBlocks.forEachIndexed { index, block ->
            key(block.activityId, block.sessionId, index, block.startWeekday, block.endWeekday, block.periodStart, block.periodEnd) {
                MergedActivityCell(
                    block = block,
                    unitWidth = unitWidth,
                    compactWeekend = compactWeekend,
                    positions = positions,
                    visibleDays = visibleDays,
                    onClick = onActivityClick,
                )
            }
        }
    }
}

@Composable
private fun PeriodGridRow(
    period: Period,
    visibleDays: List<Int>,
    compactWeekend: Boolean,
    height: Dp,
    occupiedSlots: Set<Pair<Int, Int>>,
) {
    val colors = LocalTimetableColors.current
    val contentAlpha = LocalGlassSettings.current.contentAlpha
    val periodNo = period.no
    val density = LocalDensity.current
    val lineHeight = minOf(TimetableTypography.compact.lineHeight.value,
        (height.value - 6f) / (3f * density.fontScale)).sp
    val timeStyle = TimetableTypography.compact.copy(
        fontSize = minOf(TimetableTypography.compact.fontSize.value, lineHeight.value / 1.3f,
            13f / density.fontScale).sp,
        lineHeight = lineHeight,
        letterSpacing = 0.sp,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
    )
    Row(
        Modifier.fillMaxWidth().height(height).clipToBounds(),
        horizontalArrangement = Arrangement.spacedBy(gridGap),
    ) {
        Box(
            modifier = Modifier
                .width(timeColumnWidth)
                .height(height)
                .background(colors.solid.copy(alpha = LocalGlassSettings.current.functionalAlpha.coerceIn(.20f, .80f)), RoundedCornerShape(9.dp)),
        ) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(period.gridLabel(), Modifier.fillMaxWidth(), style = timeStyle, color = colors.ink, maxLines = 1)
                Text(period.startTime.toString(), Modifier.fillMaxWidth().testTag("week-period-start-$periodNo"),
                    style = timeStyle, color = colors.mut, maxLines = 1)
                Text(period.endTime.toString(), Modifier.fillMaxWidth().testTag("week-period-end-$periodNo"),
                    style = timeStyle, color = colors.mut, maxLines = 1)
            }
        }
        Row(
            Modifier
                .weight(1f)
                .height(height),
            horizontalArrangement = Arrangement.spacedBy(gridGap),
        ) {
            visibleDays.forEach { day ->
                val slotModifier = Modifier.weight(dayColumnWeight(day, compactWeekend)).fillMaxHeight()
                if ((day to periodNo) in occupiedSlots) {
                    Spacer(slotModifier)
                    return@forEach
                }
                Box(
                    slotModifier
                        .testTag("week-empty-$day-$periodNo")
                        .background(colors.solid.copy(alpha = (contentAlpha * 0.55f).coerceIn(.12f, .55f)), RoundedCornerShape(10.dp))
                        .border(0.5.dp, colors.line, RoundedCornerShape(10.dp)),
                )
            }
        }
    }
}

@Composable
private fun BreakRow(label: String, height: Dp) {
    val colors = LocalTimetableColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .background(colors.solid.copy(alpha = LocalGlassSettings.current.functionalAlpha.coerceIn(.20f, .80f)), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = TimetableTypography.compact, color = colors.mut)
    }
}

@Composable
private fun MergedCourseCell(
    occurrence: DemoOccurrence,
    unitWidth: Dp,
    compactWeekend: Boolean,
    positions: WeekRowPositions,
    visibleDays: List<Int>,
    courseFontSize: TextUnit,
    holidayAlpha: Float,
    onClick: (DemoOccurrence) -> Unit,
) {
    if (occurrence.weekday !in visibleDays) return
    val (topPx, heightPx) = positions.of(occurrence.layoutPeriodStart, occurrence.layoutPeriodEnd) ?: return
    val colors = LocalTimetableColors.current
    val palette = occurrence.visualColor(colors.isDark)
    val contentAlpha = LocalGlassSettings.current.contentAlpha
    val density = LocalDensity.current
    val (y, height) = with(density) { topPx.toDp() to heightPx.toDp() }
    val periodCount = occurrence.layoutPeriodEnd - occurrence.layoutPeriodStart + 1
    val shape = RoundedCornerShape(TimetableCorners.courseBlock)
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
        .testTag("week-course-${occurrence.id}")
        // Alpha must apply after positioning. A parent alpha layer at the grid
        // origin clips offset holiday courses outside its own cell-sized bounds.
        .alpha(holidayAlpha * if (occurrence.cancelled || occurrence.ghost) .58f else 1f)
        .clickable(enabled = !occurrence.ghost) { onClick(occurrence) }
        .pressable()

    if (occurrence.ghost) {
        Box(
            blockModifier.border(1.dp, colors.warn, shape).clip(shape).background(colors.warnSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text("已调至\n周四", style = TimetableTypography.compact, color = colors.warn, textAlign = TextAlign.Center)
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
                    style = TimetableTypography.compact.copy(fontSize = courseFontSize, lineHeight = courseFontSize * 1.24f, textDecoration = if (occurrence.cancelled) TextDecoration.LineThrough else null),
                    color = palette.tx(colors.isDark),
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.weight(1f),
                )
                if (occurrence.cancelled || occurrence.moved) {
                    Text(
                        if (occurrence.cancelled) "停" else "调",
                        style = TimetableTypography.compact,
                        color = if (occurrence.cancelled) colors.danger else colors.warn,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                if (occurrence.teacher.isNotBlank()) {
                    Text(
                        occurrence.teacher,
                        style = TimetableTypography.compact.copy(fontSize = courseFontSize, lineHeight = courseFontSize * 1.24f),
                        color = palette.tx(colors.isDark).copy(alpha = .84f),
                        overflow = TextOverflow.Clip,
                    )
                }
                Text(
                    occurrence.room,
                    style = TimetableTypography.compact.copy(fontSize = courseFontSize, lineHeight = courseFontSize * 1.24f),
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
    positions: WeekRowPositions,
    visibleDays: List<Int>,
    onClick: (ActivityWeekBlock) -> Unit,
) {
    val spanned = visibleDays.filter { it in block.startWeekday..block.endWeekday }
    if (spanned.isEmpty()) return
    val (topPx, heightPx) = positions.of(block.periodStart, block.periodEnd) ?: return
    val colors = LocalTimetableColors.current
    val palette = visualCourseColor(block.color ?: 0)
    val contentAlpha = LocalGlassSettings.current.contentAlpha
    val density = LocalDensity.current
    val (y, height) = with(density) { topPx.toDp() to heightPx.toDp() }
    val shape = RoundedCornerShape(TimetableCorners.courseBlock)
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
                style = TimetableTypography.compact,
                color = palette.tx(colors.isDark),
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center,
            )
            if (block.note.isNotBlank()) {
                Text(
                    block.note,
                    style = TimetableTypography.compact,
                    color = palette.tx(colors.isDark).copy(alpha = .72f),
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** 左侧窄栏里的写法：“第5节”写成 5，“午间1节”写成 午1。 */
private fun Period.gridLabel(): String = label.removePrefix("第").removeSuffix("节").replace("午间", "午")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AcademicDayEditSheet(
    day: AcademicDay,
    semester: Semester,
    onSave: (AcademicDay) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val colors = LocalTimetableColors.current
    var date by remember(day.id) { mutableStateOf(day.date) }
    var name by remember(day.id) { mutableStateOf(day.name) }
    var sourceDate by remember(day.id) { mutableStateOf(scheduleStateDate(semester, day)) }
    var error by remember(day.id) { mutableStateOf<String?>(null) }
    var pickingSource by remember(day.id) { mutableStateOf<Boolean?>(null) }
    pickingSource?.let { source ->
        TimetableDatePicker(if (source) sourceDate ?: date else date, onDismiss = { pickingSource = null }) {
            if (source) sourceDate = it else date = it
            error = null
            pickingSource = null
        }
    }
    TimetableBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .testTag("week-academic-day-editor")
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TimetableSpacing.xl)
                .padding(bottom = TimetableSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(TimetableSpacing.md),
        ) {
            Text(
                if (day.kind == AcademicDayKind.HOLIDAY) "放假设置" else "调休设置",
                style = TimetableTypography.pageTitle,
                color = colors.ink,
            )
            TimetableTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(if (day.kind == AcademicDayKind.HOLIDAY) "节假日名称" else "调休名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (day.kind == AcademicDayKind.HOLIDAY) WeekDateChoice(
                label = "放假日期",
                date = date,
            ) { date = it; error = null }
            if (day.kind == AcademicDayKind.MAKEUP) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimetableButton(
                        onClick = { pickingSource = true },
                        modifier = Modifier.weight(1f),tone = TimetableButtonTone.Quiet, small = true) { Text(sourceDate?.let(::weekDateLabel) ?: "哪天") }
                    Text("的课调到", style = TimetableTypography.body, color = colors.ink)
                    TimetableButton(
                        onClick = { pickingSource = false },
                        modifier = Modifier.weight(1f),tone = TimetableButtonTone.Quiet, small = true) { Text(weekDateLabel(date)) }
                }
                if (sourceDate != null) {
                    TextButton(onClick = { sourceDate = null }) { Text("暂不指定原课程日期") }
                }
            }
            error?.let { Text(it, style = TimetableTypography.meta, color = colors.danger) }
            TimetableButton(
                onClick = {
                    val sourceWeek = sourceDate?.let { SemesterCalendar.weekOf(semester, it) }
                    onSave(
                        day.copy(
                            id = AcademicDay.idFor(day.semesterId, date),
                            date = date,
                            name = name.trim().ifBlank { if (day.kind == AcademicDayKind.HOLIDAY) "放假" else "调休" },
                            sourceWeek = sourceWeek,
                            sourceWeekday = sourceDate?.dayOfWeek?.value,
                            useCurrentWeek = false,
                            useCurrentWeekday = false,
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),tone = TimetableButtonTone.Primary) { Text("完成") }
            onDelete?.let { delete ->
                TimetableButton(onClick = delete, modifier = Modifier.fillMaxWidth(), tone = TimetableButtonTone.Danger) {
                    Icon(Icons.Outlined.Delete, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("删除这项设置")
                }
            }
        }
    }
}

@Composable
private fun WeekDateChoice(
    label: String,
    date: java.time.LocalDate,
    value: String = weekDateLabel(date),
    onChange: (java.time.LocalDate) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    val colors = LocalTimetableColors.current
    if (picking) TimetableDatePicker(date, onDismiss = { picking = false }) {
        onChange(it)
        picking = false
    }
    Row(
        Modifier
            .fillMaxWidth()
            .testTag("week-date-$label")
            .clickable { picking = true }
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = TimetableTypography.body, color = colors.ink)
        Text(value, style = TimetableTypography.body, color = colors.accentDeep)
    }
}

private fun weekDateLabel(date: java.time.LocalDate): String =
    "%04d/%02d/%02d".format(date.year, date.monthValue, date.dayOfMonth)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeekChoiceSheet(selected: Int, totalWeeks: Int, currentWeek: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalTimetableColors.current
    TimetableBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = TimetableSpacing.xl).padding(bottom = TimetableSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("选择周次", style = TimetableTypography.pageTitle, modifier = Modifier.padding(vertical = TimetableSpacing.sm))
            (1..totalWeeks.coerceAtLeast(1)).chunked(5).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { week ->
                        Box(
                            Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (week == selected) colors.accent else colors.solid)
                                .border(if (week == currentWeek) 2.dp else 1.dp,
                                    if (week == currentWeek) colors.accentDeep else colors.line, RoundedCornerShape(8.dp))
                                .clickable { onSelect(week) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(week.toString(), style = TimetableTypography.body,
                                color = if (week == selected) colors.onAccent else colors.ink)
                        }
                    }
                    repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}


private fun scheduleStateDate(semester: io.github.huanmen.timetable.core.domain.model.Semester, mark: io.github.huanmen.timetable.core.domain.calendar.AcademicDay): java.time.LocalDate? {
    val week = if(mark.useCurrentWeek) io.github.huanmen.timetable.core.domain.calendar.SemesterCalendar.weekOf(semester,mark.date) else mark.sourceWeek
    val day = if(mark.useCurrentWeekday) mark.date.dayOfWeek.value else mark.sourceWeekday
    return if(week != null && day != null) io.github.huanmen.timetable.core.domain.calendar.SemesterCalendar.dateOf(semester,week,day) else null
}
