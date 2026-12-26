package io.github.huanmen.timetable.feature.timetable

import io.github.huanmen.timetable.core.ui.theme.timetableVeil
import io.github.huanmen.timetable.core.ui.theme.TimetableButton
import io.github.huanmen.timetable.core.ui.theme.TimetableButtonTone
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.huanmen.timetable.core.domain.calendar.weekdayLabel
import io.github.huanmen.timetable.core.domain.schedule.MeetingConflictHit
import io.github.huanmen.timetable.core.ui.glass.GlassRole
import io.github.huanmen.timetable.core.ui.glass.GlassSurface
import io.github.huanmen.timetable.core.ui.motion.pressable
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetablePageTopBar
import io.github.huanmen.timetable.core.ui.theme.TimetableSpacing
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography

internal data class CourseConflictSession(
    val draft: CourseEditDraft,
    val ignoreMeetingId: String?,
    val originOccurrence: DemoOccurrence?,
)

internal fun MeetingConflictHit.toDemoOccurrence(scheduleState: DemoScheduleState): DemoOccurrence? {
    val schedule = scheduleState.importedSchedule ?: return null
    val course = schedule.state.courses.firstOrNull { it.id == courseId } ?: return null
    val meeting = meeting ?: return null
    return DemoOccurrence(
        course = course,
        paletteIndex = course.color ?: 0,
        weekday = meeting.weekday,
        periodStart = meeting.periodStart,
        periodEnd = meeting.periodEnd,
        room = meeting.room.orEmpty(),
        teacher = meeting.teacher.orEmpty(),
        meetingId = meeting.id,
        weeks = meeting.weekRule.weeks,
    )
}

@Composable
internal fun MeetingConflictHit.summary(): String {
    val rule = meeting?.weekRule?.weeks ?: weeks
    val parity = when {
        rule.isNotEmpty() && rule.all { it % 2 == 1 } -> "单周 · "
        rule.isNotEmpty() && rule.all { it % 2 == 0 } -> "双周 · "
        else -> ""
    }
    val weekText = if (weeks.isEmpty()) "相关周次" else "第 " + weeks.joinToString("、") + " 周"
    return "${weekdayLabel(weekday)} · ${displayPeriodRangeLabel(periodStart, periodEnd)} · $parity$weekText"
}

@Composable
internal fun CourseConflictResolveScreen(
    session: CourseConflictSession,
    scheduleState: DemoScheduleState,
    presetColors: List<Int>,
    totalWeeks: Int,
    onSaveConflictCourse: (DemoOccurrence, CourseEditDraft) -> Unit,
    onDeleteConflictCourse: (DemoOccurrence) -> Unit,
    onCommitOriginal: () -> Unit,
    onDismiss: () -> Unit,
    onCoverBottomBar: (Boolean) -> Unit = {},
) {
    val colors = LocalTimetableColors.current
    var hits by remember { mutableStateOf(findCourseConflicts(session.draft, scheduleState, session.ignoreMeetingId)) }
    var selectedIndex by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<DemoOccurrence?>(null) }
    var editorWarning by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(scheduleState.importedSchedule, session.draft, session.ignoreMeetingId) {
        hits = findCourseConflicts(session.draft, scheduleState, session.ignoreMeetingId)
        if (selectedIndex >= hits.size) selectedIndex = 0
    }

    DisposableEffect(Unit) {
        onCoverBottomBar(true)
        onDispose { onCoverBottomBar(false) }
    }

    editing?.let { occurrence ->
        BackHandler { editing = null; editorWarning = null }
        CourseEditPage(
            title = "改冲突课程",
            editorKey = "conflict-${occurrence.meetingId ?: occurrence.id}",
            initial = occurrence.toEditDraft(scheduleState),
            conflictsFor = { findCourseConflicts(it, scheduleState, occurrence.meetingId) },
            presetColors = presetColors,
            totalWeeks = totalWeeks,
            showDelete = true,
            warning = editorWarning,
            onBack = { editing = null; editorWarning = null },
            onSave = { draft ->
                val nested = findCourseConflicts(draft, scheduleState, occurrence.meetingId)
                if (nested.isEmpty() || draft.overwriteConflicts) {
                    onSaveConflictCourse(occurrence, draft)
                    editing = null
                    editorWarning = null
                } else {
                    editorWarning = "仍和 ${nested.joinToString("、") { it.courseName }} 冲突，请改时间或周次，或先改那些课"
                }
            },
            onDelete = {
                onDeleteConflictCourse(occurrence)
                editing = null
                editorWarning = null
            },
        )
        return
    }

    BackHandler(onBack = onDismiss)
    Column(Modifier.fillMaxSize().background(timetableVeil())) {
        TimetablePageTopBar(
            title = "时间冲突",
            subtitle = "没有重叠后才能保存",
            onBack = onDismiss,
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = TimetableSpacing.lg, end = TimetableSpacing.lg, bottom = TimetableSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(TimetableSpacing.md),
        ) {
            item {
                Text(
                    "当前要保存的是「${session.draft.name}」· ${weekdayLabel(session.draft.weekday)} · ${displayPeriodRangeLabel(session.draft.periodStart, session.draft.periodEnd)}。停课或已调走的位置可占用。",
                    style = TimetableTypography.meta,
                    color = colors.mut,
                )
            }
            if (hits.isEmpty()) {
                item {
                    GlassSurface(role = GlassRole.CONTENT, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(TimetableSpacing.lg), verticalArrangement = Arrangement.spacedBy(TimetableSpacing.sm)) {
                            Text("冲突已经消除", style = TimetableTypography.courseTitle, color = colors.ink)
                            Text("可以保存了", style = TimetableTypography.meta, color = colors.mut)
                        }
                    }
                }
            } else {
                item {
                    Text("点课程去修改", style = TimetableTypography.section, color = colors.mut)
                }
                if (hits.size > 1) {
                    item {
                        hits.chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth().padding(bottom = TimetableSpacing.sm), horizontalArrangement = Arrangement.spacedBy(TimetableSpacing.sm)) {
                                row.forEach { hit ->
                                    val index = hits.indexOf(hit)
                                    EditChoice(
                                        text = hit.courseName.take(6),
                                        selected = selectedIndex == index,
                                        modifier = Modifier.weight(1f),
                                    ) { selectedIndex = index.coerceAtLeast(0) }
                                }
                                repeat(3 - row.size) {
                                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                itemsIndexed(hits, key = { _, hit -> hit.meeting?.id ?: "${hit.courseId}-${hit.weeks}" }) { index, hit ->
                    GlassSurface(
                        role = GlassRole.CONTENT,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable()
                            .then(
                                if (selectedIndex == index) Modifier else Modifier,
                            ),
                    ) {
                        Column(Modifier.padding(TimetableSpacing.lg), verticalArrangement = Arrangement.spacedBy(TimetableSpacing.sm)) {
                            Text(hit.courseName, style = TimetableTypography.courseTitle, color = colors.ink)
                            Text(hit.summary(), style = TimetableTypography.meta, color = colors.mut)
                            if (hit.meeting == null) {
                                Text("该时间已被调课占用，请改当前课程或先处理调课", style = TimetableTypography.meta, color = colors.danger)
                            } else {
                                TimetableButton(
                                    onClick = {
                                        selectedIndex = index
                                        val target = hit.toDemoOccurrence(scheduleState)
                                        if (target != null) {
                                            editorWarning = null
                                            editing = target
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    tone = TimetableButtonTone.Quiet,
                                ) {
                                    Text(if (selectedIndex == index) "修改这门课" else "改成这门课")
                                }
                            }
                        }
                    }
                }
            }
        }
        Column(
            Modifier.padding(horizontal = TimetableSpacing.lg, vertical = TimetableSpacing.md),
            verticalArrangement = Arrangement.spacedBy(TimetableSpacing.sm),
        ) {
            TimetableButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth(), tone = TimetableButtonTone.Quiet) {
                Text("返回修改当前课程")
            }
            Button(
                onClick = onCommitOriginal,
                enabled = hits.isEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("保存当前课程")
            }
        }
    }
}
