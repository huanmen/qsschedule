package cn.qztc.timetable.feature.timetable

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import cn.qztc.timetable.core.domain.schedule.MeetingConflict
import cn.qztc.timetable.core.domain.schedule.MeetingConflictHit
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.motion.pressable
import cn.qztc.timetable.core.ui.theme.CoursePalette
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcPageTopBar
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTopIconButton
import cn.qztc.timetable.core.ui.theme.QztcTypography
import cn.qztc.timetable.core.domain.model.ActivityKind
import cn.qztc.timetable.core.domain.model.ScheduleActivity
import cn.qztc.timetable.core.domain.schedule.ActivityWeekLayout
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
    val location: cn.qztc.timetable.core.domain.model.ScheduleLocation = cn.qztc.timetable.core.domain.model.ScheduleLocation(name = room),
)

internal data class PendingCourseSave(
    val draft: CourseEditDraft,
    val ignoreMeetingId: String?,
    val originOccurrence: DemoOccurrence?,
    val apply: () -> Unit,
)

internal fun findCourseConflicts(
    draft: CourseEditDraft,
    scheduleState: DemoScheduleState,
    ignoreMeetingId: String? = null,
): List<MeetingConflictHit> {
    val schedule = scheduleState.importedSchedule ?: return emptyList()
    return MeetingConflict.overlapping(
        weekday = draft.weekday,
        periodStart = draft.periodStart,
        periodEnd = draft.periodEnd,
        weeks = draft.weeks,
        state = schedule.state,
        semester = schedule.semester,
        ignoreMeetingId = ignoreMeetingId,
    )
}

data class ActivityEditDraft(
    val id: String? = null,
    val name: String,
    val note: String = "",
    val timeText: String = "",
    val kind: ActivityKind,
    val weekday: Int,
    val periodStart: Int,
    val periodEnd: Int,
    val weeks: List<Int>,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val color: Int,
    val sessions: List<cn.qztc.timetable.core.domain.model.ActivitySession> = emptyList(),
    val restoreCoursesOnDelete: Boolean = true,
)

@Composable
fun TodayScreen(
    scheduleState: DemoScheduleState,
    coursePresetColors: List<Int> = CoursePalette.indices.toList(),
    reminderMinutes: Int = 15,
    reminderOverrideFor: (String) -> Int? = { null },
    onReminderOverrideChange: (String, Int?) -> Unit = { _, _ -> },
    onSaveCourseEdit: (DemoOccurrence, CourseEditDraft) -> Unit = { _, _ -> },
    onDeleteCourse: (DemoOccurrence) -> Unit = {},
    onSaveActivity: (ActivityEditDraft, removeMeetingIds: List<String>) -> Unit = { _, _ -> },
    onDeleteActivity: (String, Boolean) -> Unit = { _, _ -> },
    onCoverBottomBar: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    val context = LocalContext.current
    val campusPlaces = remember(context) { CampusPlaceRepository.load(context) }
    val week = scheduleState.currentWeek
    val todayDay = scheduleState.todayWeekday
    val viewedDay = scheduleState.selectedDay
    var dateSheetOpen by remember { mutableStateOf(false) }
    var courseMenu by remember { mutableStateOf(CourseMenuState()) }
    var detailOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }
    var detailActivity by remember { mutableStateOf<ScheduleActivity?>(null) }
    var pendingActivitySave by remember { mutableStateOf<PendingActivitySave?>(null) }
    var pendingCourseSave by remember { mutableStateOf<PendingCourseSave?>(null) }
    var reminderOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }
    var navigationOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }
    var mapNavigationOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }
    val listState = rememberLazyListState()
    val isToday = scheduleState.isCurrentDateInImportedSemester && viewedDay == todayDay
    val isReferenceDay = viewedDay == scheduleState.referenceWeekday
    var realNow by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(scheduleState.importedSchedule, isToday) {
        if (scheduleState.importedSchedule == null || !isToday) return@LaunchedEffect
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
    val dayActivities = remember(week, viewedDay, scheduleState.importedSchedule) {
        scheduleState.activitiesOn(week, viewedDay)
    }
    val nextUpcomingId = remember(visibleOccurrences, now, isToday) {
        if (!isToday) {
            null
        } else if (visibleOccurrences.any { it.statusAt(now, scheduleState::actualPeriodFor) == OccurrenceStatus.CURRENT }) {
            null
        } else {
            visibleOccurrences.firstOrNull { it.statusAt(now, scheduleState::actualPeriodFor) == OccurrenceStatus.UPCOMING }?.id
        }
    }
    LaunchedEffect(viewedDay) { courseMenu = CourseMenuState() }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .filter { it }
            .collect { courseMenu = courseMenu.dismiss() }
    }

    detailOccurrence?.let { occurrence ->
        BackHandler {
            if (pendingCourseSave != null) pendingCourseSave = null else detailOccurrence = null
        }
        Box(Modifier.fillMaxSize()) {
            CourseDetailPage(
                occurrence = occurrence,
                presetColors = coursePresetColors,
                reminderLabel = occurrence.reminderLabel(reminderMinutes, reminderOverrideFor(occurrence.course.id)),
                totalWeeks = scheduleState.importedSchedule?.semester?.totalWeeks ?: 20,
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
                    totalWeeks = scheduleState.importedSchedule?.semester?.totalWeeks ?: 20,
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

    detailActivity?.let { activity ->
        DisposableEffect(Unit) {
            onCoverBottomBar(true)
            onDispose { onCoverBottomBar(false) }
        }
        val totalWeeks = scheduleState.importedSchedule?.semester?.totalWeeks ?: 20
        ActivityDetailPage(
            activity = activity,
            presetColors = coursePresetColors,
            totalWeeks = totalWeeks,
            fallbackWeekday = viewedDay,
            fallbackDate = scheduleState.dateFor(week, viewedDay),
            onBack = { detailActivity = null },
            onSave = { draft ->
                val hits = findActivityConflicts(draft, scheduleState)
                if (hits.isEmpty()) {
                    onSaveActivity(draft, emptyList())
                    detailActivity = null
                } else {
                    pendingActivitySave = PendingActivitySave(draft, hits) { detailActivity = null }
                }
            },
            onDelete = {
                onDeleteActivity(activity.id, it)
                detailActivity = null
            },
        )
        pendingActivitySave?.let { pending ->
            ActivityConflictDialog(
                hits = pending.hits,
                onRemoveCourses = {
                    onSaveActivity(pending.draft, pending.hits.map { it.meeting.id })
                    pending.afterSave()
                    pendingActivitySave = null
                },
                onKeepCourses = {
                    onSaveActivity(pending.draft, emptyList())
                    pending.afterSave()
                    pendingActivitySave = null
                },
                onDismiss = { pendingActivitySave = null },
            )
        }
        return
    }

    mapNavigationOccurrence?.let { occurrence ->
        BackHandler { mapNavigationOccurrence = null }
        CampusRouteScreen(
            rawDestination = occurrence.room,
            destinationLocation = occurrence.location,
            onBack = { mapNavigationOccurrence = null },
            onCoverBottomBar = onCoverBottomBar,
        )
        return
    }

    Column(modifier.fillMaxSize()) {
        TodayTopBar(
            week = week,
            dateFor = scheduleState::dateFor,
            viewedDay = viewedDay,
            returnLabel = if (isReferenceDay) null else "回本日",
            dayCaption = scheduleState.academicCaption(week, viewedDay),
            onDateClick = {
                courseMenu = courseMenu.dismiss()
                if (isReferenceDay) dateSheetOpen = true else scheduleState.selectedDay = scheduleState.referenceWeekday
            },
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = QztcSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
        ) {
            item {
                FocusCard(
                    occurrences = visibleOccurrences,
                    now = now,
                    isToday = isToday,
                    periodFor = scheduleState::actualPeriodFor,
                    dayCaption = scheduleState.academicCaption(week, viewedDay),
                )
            }
            if (isToday && visibleOccurrences.isNotEmpty()) item { DayProgress(visibleOccurrences, now, scheduleState::actualPeriodFor) }
            if (dayActivities.isNotEmpty()) {
                item {
                    Text(
                        "活动安排",
                        style = QztcTypography.section,
                        color = colors.mut,
                        modifier = Modifier.padding(horizontal = QztcSpacing.xl, vertical = QztcSpacing.xs),
                    )
                }
                items(dayActivities, key = { it.id }) { activity ->
                    GlassSurface(
                        role = GlassRole.CONTENT,
                        modifier = Modifier
                            .padding(horizontal = QztcSpacing.lg)
                            .fillMaxWidth()
                            .clickable { detailActivity = activity }
                            .pressable(),
                    ) {
                        Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(activity.name, style = QztcTypography.courseTitle, color = colors.ink)
                            Text(ActivityWeekLayout.displayTime(activity), style = QztcTypography.meta, color = colors.mut)
                            if (activity.note.isNotBlank()) {
                                Text(activity.note, style = QztcTypography.meta, color = colors.mut)
                            }
                        }
                    }
                }
            }
            if (visibleOccurrences.isNotEmpty()) {
                item {
                    Text(
                        if (isToday) "今日安排" else "当天安排",
                        style = QztcTypography.section,
                        color = colors.mut,
                        modifier = Modifier
                            .padding(horizontal = QztcSpacing.lg)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (colors.isDark) colors.solid else Color.White)
                            .padding(horizontal = QztcSpacing.md, vertical = QztcSpacing.sm),
                    )
                }
                itemsIndexed(visibleOccurrences, key = { index, occurrence -> "${occurrence.id}-$index" }) { _, occurrence ->
                    SwipeRevealCourseRow(
                        occurrence = occurrence,
                        status = occurrence.statusAt(if (isToday) now else LocalTime.MIN, scheduleState::actualPeriodFor),
                        periodFor = scheduleState::actualPeriodFor,
                        badge = when {
                            occurrence.cancelled -> "停课"
                            occurrence.moved -> "已调课"
                            occurrence.statusAt(if (isToday) now else LocalTime.MIN, scheduleState::actualPeriodFor) == OccurrenceStatus.CURRENT -> "当前"
                            occurrence.id == nextUpcomingId -> "下一节"
                            occurrence.statusAt(if (isToday) now else LocalTime.MIN, scheduleState::actualPeriodFor) == OccurrenceStatus.ENDED -> "已结束"
                            else -> null
                        },
                        revealed = courseMenu.revealedId == occurrence.id,
                        onRevealChange = { open ->
                            courseMenu = if (open) courseMenu.reveal(occurrence.id) else courseMenu.dismiss()
                        },
                        onOpenDetails = { detailOccurrence = occurrence },
                        onReminder = { reminderOccurrence = occurrence },
                        onNavigate = { navigationOccurrence = occurrence },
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
            semesterLabel = scheduleState.importedSchedule?.semester?.name ?: DemoTimetableRepository.semesterId,
            dateFor = scheduleState::dateFor,
            markFor = { day -> scheduleState.academicCaption(week, day) },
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
            onInAppMap = {
                navigationOccurrence = null
                mapNavigationOccurrence = occurrence
            },
            onExternalNavigation = {
                navigationOccurrence = null
                campusPlaces.resolve(occurrence.room)?.let { destination ->
                    openCampusExternalNavigation(context, null, destination)
                }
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
    returnLabel: String?,
    dayCaption: String?,
    onDateClick: () -> Unit,
) {
    val colors = LocalQztcColors.current
    val date = dateFor(week, viewedDay)
    val dayNames = listOf("一", "二", "三", "四", "五", "六", "日")
    GlassSurface(
        role = GlassRole.FUNCTIONAL,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        pressGlint = true,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp),
        ) {
            Text(
                compactYearMonth(date),
                style = QztcTypography.compact,
                color = colors.mut,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(QztcCorners.functional))
                    .clickable(onClick = onDateClick)
                    .pressable()
                    .padding(horizontal = QztcSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text("第${week}周 · 周${dayNames[viewedDay - 1]}", style = QztcTypography.courseTitle, color = colors.ink)
                if (returnLabel != null) {
                    Spacer(Modifier.width(QztcSpacing.sm))
                    Text(
                        returnLabel,
                        style = QztcTypography.compact,
                        color = colors.accentDeep,
                        modifier = Modifier.clip(CircleShape).background(colors.accentSoft).padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
    if (!dayCaption.isNullOrBlank()) {
        Text(
            dayCaption,
            style = QztcTypography.meta,
            color = colors.accentDeep,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = QztcSpacing.lg, vertical = 4.dp),
        )
    }
}

@Composable
private fun FocusCard(
    occurrences: List<DemoOccurrence>,
    now: LocalTime,
    isToday: Boolean,
    periodFor: (Int) -> cn.qztc.timetable.core.domain.model.Period,
    dayCaption: String? = null,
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
                Text(
                    when {
                        !dayCaption.isNullOrBlank() && dayCaption.contains("放假") -> dayCaption
                        state == FocusState.NO_CLASS -> "今天没有课"
                        else -> "今天的课都结束啦"
                    },
                    style = QztcTypography.compact,
                    color = colors.accent,
                )
                Text(
                    when {
                        !dayCaption.isNullOrBlank() && dayCaption.contains("放假") -> "按校历当天无课"
                        state == FocusState.NO_CLASS -> "好好休息，安排点自己的事吧"
                        else -> "辛苦啦，明天见"
                    },
                    style = QztcTypography.courseTitle,
                    color = colors.mut,
                )
                Text(
                    when {
                        !dayCaption.isNullOrBlank() -> dayCaption
                        state == FocusState.NO_CLASS -> "今天没有需要关注的安排"
                        else -> "下一次上课会在开始前提醒你"
                    },
                    style = QztcTypography.meta,
                    color = colors.mut,
                )
            }
        } else {
            val periodStart = periodFor(focus.periodStart)
            val periodEnd = periodFor(focus.periodEnd)
            val label = when {
                lateNight -> "夜深了 · 早点休息"
                state == FocusState.IN_CLASS -> "正在上课"
                state == FocusState.BETWEEN -> "课间休息 · 下一节"
                state == FocusState.PREVIEW -> "当天第一节"
                else -> "下一节"
            }
            val countdown = when {
                !isToday -> ""
                state == FocusState.IN_CLASS ->
                    "距下课还有 ${Duration.between(now, periodEnd.endTime).toMinutes()} 分钟"
                state == FocusState.BEFORE || state == FocusState.BETWEEN -> {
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
private fun SwipeRevealCourseRow(
    occurrence: DemoOccurrence,
    status: OccurrenceStatus,
    periodFor: (Int) -> cn.qztc.timetable.core.domain.model.Period,
    badge: String?,
    revealed: Boolean,
    onRevealChange: (Boolean) -> Unit,
    onOpenDetails: () -> Unit,
    onReminder: () -> Unit,
    onNavigate: () -> Unit,
) {
    val colors = LocalQztcColors.current
    val density = LocalDensity.current
    val menuWidth = 168.dp
    val menuPx = with(density) { menuWidth.toPx() }
    val corner = QztcCorners.content
    var dragging by remember(occurrence.id) { mutableStateOf(false) }
    var target by remember(occurrence.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(revealed, occurrence.id) {
        if (!dragging) target = if (revealed) menuPx else 0f
    }
    val animatedReveal by animateFloatAsState(
        targetValue = target,
        animationSpec = if (dragging) snap() else spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "course-glass-reveal",
    )
    val reveal = if (dragging) target else animatedReveal
    val openFraction = if (menuPx <= 0f) 0f else (reveal / menuPx).coerceIn(0f, 1f)
    val rightCorner = if (openFraction in 0.06f..0.94f) 0.dp else corner
    BoxWithConstraints(
        Modifier
            .padding(horizontal = QztcSpacing.lg)
            .fillMaxWidth(),
    ) {
        val viewport = maxWidth
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(topStart = corner, bottomStart = corner, topEnd = rightCorner, bottomEnd = rightCorner))
                .pointerInput(occurrence.id, menuPx) {
                    val tracker = VelocityTracker()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        tracker.resetTracking()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var locked: Boolean? = null
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val dx = change.positionChange().x
                            val adx = abs(change.position.x - down.position.x)
                            val ady = abs(change.position.y - down.position.y)
                            if (locked == null) {
                                val slop = viewConfiguration.touchSlop
                                when {
                                    adx > slop && adx > ady * 1.15f -> {
                                        locked = true
                                        dragging = true
                                    }
                                    ady > slop -> locked = false
                                }
                            }
                            if (locked == true) {
                                change.consume()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                target = (target - dx).coerceIn(0f, menuPx)
                            }
                            if (!change.pressed) break
                        }
                        if (locked == true) {
                            val velocity = tracker.calculateVelocity().x
                            val open = when {
                                velocity < -650f -> true
                                velocity > 650f -> false
                                else -> target > menuPx * 0.28f
                            }
                            target = if (open) menuPx else 0f
                            onRevealChange(open)
                        }
                        dragging = false
                    }
                },
        ) {
            GlassSurface(
                role = GlassRole.CONTENT,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .wrapContentWidth(unbounded = true, align = Alignment.Start)
                    .requiredWidth(viewport + menuWidth)
                    .offset { IntOffset(-reveal.roundToInt(), 0) },
                shape = RoundedCornerShape(corner),
                pressGlint = false,
            ) {
                Row(Modifier.height(IntrinsicSize.Min)) {
                    CourseRowContent(
                        occurrence = occurrence,
                        status = status,
                        periodFor = periodFor,
                        badge = badge,
                        modifier = Modifier
                            .requiredWidth(viewport)
                            .clickable {
                                when {
                                    dragging -> Unit
                                    reveal > 24f -> {
                                        target = 0f
                                        onRevealChange(false)
                                    }
                                    else -> onOpenDetails()
                                }
                            },
                    )
                    Row(
                        Modifier
                            .requiredWidth(menuWidth)
                            .fillMaxHeight(),
                    ) {
                        SwipeActionChip("详情", colors.ink, onClick = { onRevealChange(false); onOpenDetails() })
                        SwipeActionChip("提醒", colors.accentDeep, onClick = { onRevealChange(false); onReminder() })
                        SwipeActionChip("导航", colors.accent, onClick = { onRevealChange(false); onNavigate() })
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeActionChip(label: String, color: Color, onClick: () -> Unit) {
    val colors = LocalQztcColors.current
    Box(
        Modifier
            .width(56.dp)
            .fillMaxHeight()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = QztcTypography.compact, color = color)
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(0.5.dp)
                .background(colors.line.copy(alpha = .45f)),
        )
    }
}

@Composable
private fun CourseRowContent(
    occurrence: DemoOccurrence,
    status: OccurrenceStatus,
    periodFor: (Int) -> cn.qztc.timetable.core.domain.model.Period,
    badge: String?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    val palette = occurrence.visualColor(colors.isDark)
    Row(
        modifier = modifier
            .alpha(if (status == OccurrenceStatus.ENDED) .56f else 1f)
            .heightIn(min = 80.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(QztcSpacing.md),
    ) {
            val period = periodFor(occurrence.periodStart)
            Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(period.startTime.format(timeFormatter), style = QztcTypography.meta, color = colors.ink)
                Text(displayPeriodRangeLabel(occurrence.periodStart, occurrence.periodEnd), style = QztcTypography.compact, color = colors.mut)
            }
            Box(Modifier.width(4.dp).height(48.dp).clip(CircleShape).background(palette.bar))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        occurrence.course.name,
                        style = QztcTypography.courseTitle.copy(textDecoration = if (occurrence.cancelled) TextDecoration.LineThrough else null),
                        color = if (occurrence.cancelled) colors.faint else colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (badge != null) {
                        Spacer(Modifier.width(QztcSpacing.sm))
                        Text(
                            badge,
                            style = QztcTypography.compact,
                            color = when (badge) {
                                "停课" -> colors.danger
                                "已调课" -> colors.warn
                                else -> colors.accentDeep
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when (badge) {
                                        "停课" -> colors.dangerSoft
                                        "已调课" -> colors.warnSoft
                                        else -> colors.accentSoft
                                    },
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                if (occurrence.teacher.isNotBlank()) {
                    Text(occurrence.teacher, style = QztcTypography.meta, color = colors.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(occurrence.room, style = QztcTypography.meta, color = colors.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
    }
}

@Composable
internal fun CourseDetailPage(
    occurrence: DemoOccurrence,
    presetColors: List<Int> = CoursePalette.indices.toList(),
    reminderLabel: String = "跟随全局 · 提前 15 分钟",
    totalWeeks: Int = 20,
    onSaveEdit: (CourseEditDraft) -> Unit = {},
    onDelete: () -> Unit = {},
    onBack: () -> Unit,
    onCoverBottomBar: (Boolean) -> Unit = {},
) {
    val colors = LocalQztcColors.current
    val palette = occurrence.visualColor(colors.isDark)
    var editing by remember(occurrence.id) { mutableStateOf(false) }
    var routing by remember(occurrence.id) { mutableStateOf(false) }
    if (routing) {
        BackHandler { routing = false }
        CampusRouteScreen(
            rawDestination = occurrence.room,
            onBack = { routing = false },
            onCoverBottomBar = onCoverBottomBar,
        )
        return
    }
    if (editing) {
        CourseEditPage(
            title = "编辑课程",
            editorKey = occurrence.id,
            initial = occurrence.toEditDraft(),
            presetColors = presetColors,
            totalWeeks = totalWeeks,
            showDelete = true,
            onBack = { editing = false },
            onSave = { onSaveEdit(it) },
            onDelete = {
                onDelete()
                onBack()
            },
        )
        return
    }

    BackHandler { onBack() }
    Column(Modifier.fillMaxSize()) {
        QztcPageTopBar(
            title = "课程详情",
            onBack = onBack,
            actions = {
                QztcTopIconButton(
                    icon = Icons.Outlined.Edit,
                    contentDescription = "编辑课程",
                    onClick = { editing = true },
                )
            },
        )
        Column(Modifier.padding(QztcSpacing.xl), verticalArrangement = Arrangement.spacedBy(QztcSpacing.lg)) {
            Box(Modifier.width(56.dp).height(6.dp).clip(CircleShape).background(palette.bar))
            Text(occurrence.course.name, style = QztcTypography.pageTitle, color = colors.ink)
            GlassSurface(role = GlassRole.CONTENT, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(QztcSpacing.xl), verticalArrangement = Arrangement.spacedBy(QztcSpacing.md)) {
                    DetailLine("时间", "周${listOf("一", "二", "三", "四", "五", "六", "日")[occurrence.weekday - 1]} · ${displayPeriodRangeLabel(occurrence.periodStart, occurrence.periodEnd)}")
                    DetailLine("教室", occurrence.room)
                    DetailLine("教师", occurrence.teacher)
                    occurrence.course.nature?.takeIf { it.isNotBlank() }?.let { DetailLine("课程性质", it) }
                    occurrence.course.credits?.takeIf { it.isNotBlank() }?.let { DetailLine("学分", it) }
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
internal fun CourseEditPage(
    title: String,
    editorKey: String,
    initial: CourseEditDraft,
    presetColors: List<Int>,
    totalWeeks: Int,
    showDelete: Boolean,
    onBack: () -> Unit,
    onSave: (CourseEditDraft) -> Unit,
    onDelete: () -> Unit = {},
    warning: String? = null,
) {
    val colors = LocalQztcColors.current
    val paletteCount = presetColors.size
    val initialWeeks = remember(editorKey, totalWeeks) {
        initial.weeks.ifEmpty { (1..totalWeeks.coerceAtLeast(1)).toList() }.toSet()
    }
    var name by remember(editorKey) { mutableStateOf(initial.name) }
    var teacher by remember(editorKey) { mutableStateOf(initial.teacher) }
    var location by remember(editorKey) { mutableStateOf(initial.location) }
    var weekday by remember(editorKey) { mutableStateOf(initial.weekday) }
    var startSlotIndex by remember(editorKey) { mutableStateOf(displaySlotIndexForActual(initial.periodStart)) }
    var endSlotIndex by remember(editorKey) { mutableStateOf(displaySlotIndexForActual(initial.periodEnd)) }
    var selectedWeeks by remember(editorKey, totalWeeks) { mutableStateOf(initialWeeks) }
    val initialColorValue = remember(editorKey, paletteCount) {
        initial.color
    }
    var colorValue by remember(editorKey, paletteCount) {
        mutableStateOf(initialColorValue)
    }
    var startMenuOpen by remember { mutableStateOf(false) }
    var endMenuOpen by remember { mutableStateOf(false) }
    var deleteDialogOpen by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    fun save() {
        if (name.isBlank() || selectedWeeks.isEmpty()) return
        val startSlot = timetableDisplayPeriodSlots[startSlotIndex]
        val endSlot = timetableDisplayPeriodSlots[endSlotIndex]
        onSave(
            CourseEditDraft(
                name = name.trim(),
                teacher = teacher.trim(),
                room = location.name.trim(),
                weekday = weekday,
                periodStart = startSlot.actualStart,
                periodEnd = endSlot.actualEnd,
                weeks = selectedWeeks.sorted(),
                color = colorValue,
                location = location,
            ),
        )
    }

    LazyColumn(
        Modifier.fillMaxSize().background(if (colors.isDark) colors.solid2 else Color.White),
        contentPadding = PaddingValues(bottom = QztcSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
    ) {
        item {
            QztcPageTopBar(
                title = title,
                onBack = onBack,
                actions = {
                    QztcTopIconButton(
                        icon = Icons.Outlined.Check,
                        contentDescription = "保存",
                        onClick = ::save,
                        enabled = name.isNotBlank() && selectedWeeks.isNotEmpty(),
                    )
                },
            )
        }
        item {
            Column(
                Modifier.padding(horizontal = QztcSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
            ) {
                EditCourseField("课程名", name, { name = it })
                if (!warning.isNullOrBlank()) {
                    Text(warning, style = QztcTypography.meta, color = colors.danger)
                }
                ScheduleLocationField(location) { location = it }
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
                    WeekSelectionShortcuts(totalWeeks = totalWeeks, selectedWeeks = selectedWeeks) { selectedWeeks = it }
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
                if (showDelete) {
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

internal fun DemoOccurrence.toEditDraft(): CourseEditDraft = CourseEditDraft(
    name = course.name,
    teacher = teacher,
    room = room,
    weekday = weekday,
    periodStart = periodStart,
    periodEnd = periodEnd,
    weeks = weeks,
    color = course.color ?: paletteIndex,
    location = location,
)

@Composable
internal fun WeekSelectionShortcuts(
    totalWeeks: Int,
    selectedWeeks: Set<Int>,
    onChange: (Set<Int>) -> Unit,
) {
    val weeks = (1..totalWeeks.coerceAtLeast(1)).toList()
    val allWeeks = weeks.toSet()
    val allSelected = allWeeks.isNotEmpty() && selectedWeeks.containsAll(allWeeks)
    TextButton(
        onClick = { onChange(if (allSelected) emptySet() else allWeeks) },
    ) { Text(if (allSelected) "取消全选" else "全选") }
    TextButton(onClick = { onChange(weeks.filter { it % 2 == 1 }.toSet()) }) { Text("单周") }
    TextButton(onClick = { onChange(weeks.filter { it % 2 == 0 }.toSet()) }) { Text("双周") }
}

@Composable
internal fun FormLabel(text: String, modifier: Modifier = Modifier) {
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
internal fun PeriodChoicePanel(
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
internal fun EditCourseField(label: String, value: String, onValueChange: (String) -> Unit) {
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

internal fun coursePresetColor(value: Int): Color =
    if (value in CoursePalette.indices) CoursePalette[value].bar else Color(value)

@Composable
internal fun EditChoice(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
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
    onInAppMap: () -> Unit,
    onExternalNavigation: () -> Unit,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val normalizedRoom = CampusPlaceResolver.normalize(occurrence.room)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(bottom = QztcSpacing.xxl)) {
            Text("前往 $normalizedRoom", style = QztcTypography.pageTitle, modifier = Modifier.padding(horizontal = QztcSpacing.xl, vertical = QztcSpacing.md))
            ActionRow(Icons.Outlined.NearMe, "在 APP 内查看路线", "服务器高德路线", onInAppMap)
            ActionRow(Icons.Outlined.NearMe, "在地图软件中导航", "高德地图或浏览器", onExternalNavigation)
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
    markFor: (Int) -> String? = { null },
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
                val mark = markFor(day)
                val value = buildString {
                    if (count == 0) append("无课") else append("$count 节课")
                    if (!mark.isNullOrBlank()) append(" · ${mark.substringBefore(" · ")}")
                }
                ChoiceRow("周${names[day - 1]} · ${date.monthValue}月${date.dayOfMonth}日", value, selectedDay == day) { onSelect(day) }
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
