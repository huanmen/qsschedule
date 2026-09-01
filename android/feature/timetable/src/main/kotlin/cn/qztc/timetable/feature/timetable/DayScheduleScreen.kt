package cn.qztc.timetable.feature.timetable

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography

@Composable
fun DayScheduleScreen(
    scheduleState: DemoScheduleState,
    week: Int,
    day: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    val dayName = listOf("一", "二", "三", "四", "五", "六", "日")[day - 1]
    val date = scheduleState.dateFor(week, day)
    val appliedChanges = scheduleState.applied.toSet()
    val occurrences = remember(week, day, appliedChanges, scheduleState.importedSchedule) {
        scheduleState.occurrences(week, appliedChanges).filter { it.weekday == day && !it.ghost }
    }
    Column(modifier.fillMaxSize().background(colors.solid2)) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = QztcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回周课表", tint = colors.ink)
            }
            Column {
                Text("周${dayName} · ${date.monthValue}月${date.dayOfMonth}日", style = QztcTypography.pageTitle, color = colors.ink)
                Text("第${week}周当天安排", style = QztcTypography.meta, color = colors.mut)
            }
        }
        if (occurrences.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("这一天没有课程", style = QztcTypography.body, color = colors.mut)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(QztcSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
            ) {
                items(occurrences, key = { it.id }) { occurrence ->
                    val periodStart = scheduleState.actualPeriodFor(occurrence.periodStart)
                    val periodEnd = scheduleState.actualPeriodFor(occurrence.periodEnd)
                    GlassSurface(role = GlassRole.CONTENT, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().padding(QztcSpacing.lg),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(occurrence.visualColor(colors.isDark).bar))
                            Spacer(Modifier.width(QztcSpacing.md))
                            Column(Modifier.weight(1f)) {
                                Text(occurrence.course.name, style = QztcTypography.courseTitle, color = colors.ink)
                                Spacer(Modifier.height(4.dp))
                                Text(occurrence.teacher, style = QztcTypography.meta, color = colors.mut)
                                Text("${CampusPlaceResolver.normalize(occurrence.room)} · ${displayPeriodRangeLabel(occurrence.periodStart, occurrence.periodEnd)}", style = QztcTypography.meta, color = colors.mut)
                            }
                            Text("${periodStart.startTime}\n${periodEnd.endTime}", style = QztcTypography.meta, color = colors.mut)
                        }
                    }
                }
            }
        }
    }
}
