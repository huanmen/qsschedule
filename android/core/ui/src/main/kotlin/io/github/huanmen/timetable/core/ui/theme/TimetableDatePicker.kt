package io.github.huanmen.timetable.core.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableDatePicker(date: LocalDate?, onDismiss: () -> Unit, onClear: (() -> Unit)? = null, clearLabel: String = "待定",
    markedDates: Set<LocalDate> = emptySet(), referenceDates:Set<LocalDate> = emptySet(), onChoose: (LocalDate) -> Unit) {
    var selected by remember(date) { mutableStateOf(date ?: LocalDate.now()) }
    var month by remember(date) { mutableStateOf(YearMonth.from(selected)) }
    TimetableCalendarSheet(
        title = "选择日期",
        onDismiss = onDismiss,
        onConfirm = { onChoose(selected) },
        onClear = onClear?.let { { it(); onDismiss() } },
        clearLabel = clearLabel,
        onToday = { selected = LocalDate.now(); month = YearMonth.from(selected) },
    ) {
        TimetableCalendarMonth(month, selected, selected, { month = it }, {
            selected = it; month = YearMonth.from(it)
        }, markedDates = markedDates,referenceDates=referenceDates)
    }
}

/** Shared bottom sheet keeps the title, month navigation and confirmation in separate rows. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun TimetableCalendarSheet(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onClear: (() -> Unit)? = null,
    clearLabel: String = "待定",
    confirmEnabled: Boolean = true,
    onToday: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    TimetableBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().semantics { testTagsAsResourceId = true }.testTag("calendar-sheet")) {
            TimetableSheetTitle(title, Modifier.padding(horizontal = 20.dp)) {
                if (onToday != null) TimetableButton(onClick = onToday, tone = TimetableButtonTone.Tonal, small = true) { Text("回今日") }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                content()
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onClear != null) TimetableButton(onClick = onClear, tone = TimetableButtonTone.Quiet, modifier = Modifier.weight(1f)) { Text(clearLabel) }
                TimetableButton(onClick = onConfirm, enabled = confirmEnabled, modifier = Modifier.weight(2f)) { Text("确定") }
            }
        }
    }
}

@Composable
fun TimetableCalendarMonth(
    month: YearMonth,
    start: LocalDate,
    end: LocalDate,
    onMonthChange: (YearMonth) -> Unit,
    onDate: (LocalDate) -> Unit,
    markedDates: Set<LocalDate> = emptySet(),
    isDateEnabled:(LocalDate)->Boolean = {true},
    minimumMonth:YearMonth? = null,
    maximumMonth:YearMonth? = null,
    referenceDates:Set<LocalDate> = emptySet(),
) {
    val colors = LocalTimetableColors.current
    val first = month.atDay(1)
    val gridStart = first.minusDays((first.dayOfWeek.value - 1).toLong())
    Column(Modifier.fillMaxWidth().calendarMonthSwipe(month,minimumMonth,maximumMonth,onMonthChange)
        .padding(horizontal = 16.dp, vertical = 4.dp)) {
        val navColors = IconButtonDefaults.filledIconButtonColors(containerColor = colors.ink.copy(alpha = if (colors.isDark) .10f else .06f),
            contentColor = colors.ink, disabledContainerColor = Color.Transparent, disabledContentColor = colors.faint)
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledIconButton(onClick = { onMonthChange(month.minusMonths(1)) },enabled=minimumMonth==null||month>minimumMonth,
                modifier = Modifier.size(36.dp), colors = navColors) {
                Icon(Icons.Outlined.ChevronLeft, contentDescription = "上个月", modifier = Modifier.size(20.dp))
            }
            Text("${month.year}年${month.monthValue}月", Modifier.weight(1f),
                textAlign = TextAlign.Center, style = TimetableTypography.courseTitle, color = colors.ink)
            FilledIconButton(onClick = { onMonthChange(month.plusMonths(1)) },enabled=maximumMonth==null||month<maximumMonth,
                modifier = Modifier.size(36.dp), colors = navColors) {
                Icon(Icons.Outlined.ChevronRight, contentDescription = "下个月", modifier = Modifier.size(20.dp))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { day ->
                Text(day, Modifier.weight(1f).padding(vertical = 6.dp), textAlign = TextAlign.Center,
                    style = TimetableTypography.meta, color = colors.mut)
            }
        }
        val today = LocalDate.now()
        repeat(6) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { day ->
                    val date = gridStart.plusDays((week * 7 + day).toLong())
                    val inRange = date >= start && date <= end
                    val edge = date == start || date == end
                    val reference=date in referenceDates
                    val enabled=isDateEnabled(date)
                    val isToday = date == today
                    val cellShape = RoundedCornerShape(12.dp)
                    Column(Modifier.weight(1f).heightIn(min = 46.dp)
                        .padding(horizontal = 1.5.dp, vertical = 2.dp)
                        .background(if(reference)colors.solid else if (edge) colors.accent else if (inRange) colors.accentSoft else Color.Transparent,
                            cellShape)
                        .then(if(reference)Modifier.border(2.dp,colors.accent,cellShape)
                            else if(isToday&&!edge)Modifier.border(1.5.dp,colors.accentSoftBorder,cellShape) else Modifier)
                        .clip(cellShape)
                        .clickable(enabled=enabled) { onDate(date) }.testTag("calendar-date-$date"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Text(date.dayOfMonth.toString(), style = TimetableTypography.body.copy(fontFeatureSettings = "tnum",
                            fontWeight = if (edge || isToday) FontWeight(700) else TimetableTypography.body.fontWeight),
                            color = if(!enabled)colors.mut.copy(alpha=.3f) else if(reference)colors.accentDeep else if (edge) colors.onAccent
                                else if (isToday) colors.accentDeep else if (date.monthValue == month.monthValue) colors.ink else colors.faint)
                        Box(Modifier.size(5.dp).background(if(date in markedDates) {
                            if(edge&&!reference) colors.onAccent else colors.accent
                        } else androidx.compose.ui.graphics.Color.Transparent, androidx.compose.foundation.shape.CircleShape)
                            .testTag(if(date in markedDates) "activity-dot-$date" else "empty-dot-$date"))
                    }
                }
            }
        }
    }
}
