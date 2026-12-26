package io.github.huanmen.timetable.feature.timetable

import io.github.huanmen.timetable.core.ui.theme.timetableVeil
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.huanmen.timetable.core.domain.model.ScheduleActivity
import io.github.huanmen.timetable.core.domain.schedule.ActivityWeekLayout
import io.github.huanmen.timetable.core.ui.glass.GlassRole
import io.github.huanmen.timetable.core.ui.glass.GlassSurface
import io.github.huanmen.timetable.core.ui.motion.pressable
import io.github.huanmen.timetable.core.ui.theme.CoursePalette
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetablePageTopBar
import io.github.huanmen.timetable.core.ui.theme.TimetableSpacing
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography

@Composable
fun DayScheduleScreen(
    scheduleState: DemoScheduleState,
    week: Int,
    day: Int,
    onBack: () -> Unit,
    reminderState: CourseReminderUiState = CourseReminderUiState(),
    onSaveReminder: (String, Int?, String?) -> Unit = { _, _, _ -> },
    coursePresetColors: List<Int> = CoursePalette.indices.toList(),
    onOpenCalendar: (java.time.LocalDate) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalTimetableColors.current
    val dayName = listOf("一", "二", "三", "四", "五", "六", "日")[day - 1]
    val date = scheduleState.dateFor(week, day)
    val appliedChanges = scheduleState.applied.toSet()
    val occurrences = remember(week, day, appliedChanges, scheduleState.importedSchedule) {
        scheduleState.occurrences(week, appliedChanges).filter { it.weekday == day && !it.ghost }
    }
    val dayActivities = remember(week, day, scheduleState.importedSchedule) {
        scheduleState.activitiesOn(week, day)
    }
    var reminderOccurrence by remember { mutableStateOf<DemoOccurrence?>(null) }
    val totalWeeks = scheduleState.importedSchedule?.semester?.totalWeeks ?: 20

    reminderOccurrence?.let { occurrence ->
        CourseReminderSheet(
            occurrence = occurrence,
            state = reminderState,
            onSave = { minutes, message -> onSaveReminder(occurrence.course.id, minutes, message) },
            onDismiss = { reminderOccurrence = null },
        )
    }
    Column(modifier.fillMaxSize().background(timetableVeil())) {
        TimetablePageTopBar(
            title = "周${dayName} · ${date.monthValue}月${date.dayOfMonth}日",
            subtitle = scheduleState.academicCaption(week, day) ?: "第${week}周当天安排",
            onBack = onBack,
        )
        val dayCaption = scheduleState.academicCaption(week, day)
        if (occurrences.isEmpty() && dayActivities.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(dayCaption ?: "这一天没有课程或活动", style = TimetableTypography.body, color = colors.mut)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(TimetableSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(TimetableSpacing.md),
            ) {
                items(dayActivities, key = { it.id }) { activity ->
                    GlassSurface(
                        role = GlassRole.CONTENT,
                        modifier = Modifier.fillMaxWidth().clickable { onOpenCalendar(date) }.pressable(),
                    ) {
                        Column(Modifier.padding(TimetableSpacing.lg), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(activity.name, style = TimetableTypography.courseTitle, color = colors.ink)
                            Text(ActivityWeekLayout.displayTime(activity, LocalPeriods.current), style = TimetableTypography.meta, color = colors.mut)
                            if (activity.note.isNotBlank()) {
                                Text(activity.note, style = TimetableTypography.meta, color = colors.mut)
                            }
                        }
                    }
                }
                itemsIndexed(occurrences, key = { index, occurrence -> "${occurrence.id}-$index" }) { _, occurrence ->
                    val periodStart = scheduleState.periodFor(occurrence.periodStart)
                    val periodEnd = scheduleState.periodFor(occurrence.periodEnd)
                    GlassSurface(role = GlassRole.CONTENT, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().padding(TimetableSpacing.lg),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(occurrence.visualColor(colors.isDark).bar))
                            Spacer(Modifier.width(TimetableSpacing.md))
                            Column(Modifier.weight(1f)) {
                                Text(occurrence.course.name, style = TimetableTypography.courseTitle, color = colors.ink)
                                Spacer(Modifier.height(4.dp))
                                Text(occurrence.teacher, style = TimetableTypography.meta, color = colors.mut)
                                androidx.compose.material3.TextButton(onClick = { reminderOccurrence = occurrence }) {
                                    Text("提醒设置")
                                }
                                Text("${LocalCampusMap.current?.roomName(occurrence.room) ?: occurrence.room} · ${displayPeriodRangeLabel(occurrence.periodStart, occurrence.periodEnd)}", style = TimetableTypography.meta, color = colors.mut)
                            }
                            Text("${periodStart.startTime}\n${periodEnd.endTime}", style = TimetableTypography.meta, color = colors.mut)
                        }
                    }
                }
            }
        }
    }
}
