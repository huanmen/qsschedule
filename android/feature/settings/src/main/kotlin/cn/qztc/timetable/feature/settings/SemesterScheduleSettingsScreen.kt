package cn.qztc.timetable.feature.settings

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.domain.calendar.AcademicDay
import cn.qztc.timetable.core.domain.calendar.AcademicDayKind
import cn.qztc.timetable.core.domain.calendar.AcademicDayRange
import cn.qztc.timetable.core.domain.calendar.AcademicDayRanges
import cn.qztc.timetable.core.domain.calendar.SemesterCalendar
import cn.qztc.timetable.core.domain.calendar.WEEKDAY_SHORT_NAMES
import cn.qztc.timetable.core.domain.calendar.weekdayLabel
import cn.qztc.timetable.core.domain.model.PeriodScheme
import cn.qztc.timetable.core.domain.model.Semester
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcPageTopBar
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTopIconButton
import cn.qztc.timetable.core.ui.theme.QztcTypography
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SemesterScheduleSettingsScreen(
    semester: Semester,
    periodScheme: PeriodScheme,
    academicDays: List<AcademicDay> = emptyList(),
    onSave: (Semester, PeriodScheme, List<AcademicDay>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    val context = LocalContext.current
    var startDate by remember(semester) { mutableStateOf(semester.startDate.toString()) }
    var days by remember(academicDays, semester.id) { mutableStateOf(AcademicDayRanges.normalize(academicDays)) }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    var syncMessage by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<AcademicDay?>(null) }
    var editingOriginal by remember { mutableStateOf(emptyList<AcademicDay>()) }
    var editingEnd by remember { mutableStateOf<LocalDate?>(null) }
    val parsedStart = runCatching { LocalDate.parse(startDate.trim()) }.getOrNull()
    val workingSemester = parsedStart?.let { semester.copy(startDate = it) } ?: semester
    val latestSemester by rememberUpdatedState(workingSemester)
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    val holidayRanges = remember(days) { AcademicDayRanges.group(days.filter { it.kind == AcademicDayKind.HOLIDAY }) }
    val makeupRanges = remember(days) { AcademicDayRanges.group(days.filter { it.kind == AcademicDayKind.MAKEUP }) }

    fun loadOfficialHolidays() {
        if (importing) return
        if (parsedStart == null) { validationMessage = "请先填写有效的开学日期"; return }
        val requestSemester = workingSemester
        importing = true
        syncMessage = "正在获取年度校历安排"
        scope.launch {
            try {
                val years = (SemesterCalendar.dateOf(requestSemester, 1, 1).year..SemesterCalendar.dateOf(requestSemester, requestSemester.totalWeeks, 7).year).toList()
                val schoolYear = "${requestSemester.schoolYear}-${requestSemester.schoolYear + 1}"
                val result = withContext(Dispatchers.IO) {
                    val school = runCatching { SchoolCalendarApi.load(context, schoolYear, requestSemester.id) }.getOrNull()
                    val official = runCatching { OfficialHolidayApi.load(context, years, requestSemester.id) }.getOrDefault(emptyList())
                    if (school == null && official.isEmpty()) error("年度校历暂不可用，已保留本地设置")
                    Triple(school, official, school?.days.orEmpty() + official)
                }
                if (latestSemester != requestSemester) {
                    syncMessage = "学期日期已变化，请重新导入"
                } else {
                    val school = result.first
                    val first = SemesterCalendar.dateOf(requestSemester, 1, 1)
                    val last = SemesterCalendar.dateOf(requestSemester, requestSemester.totalWeeks, 7)
                    val allowed = result.third.map { it.copy(name = it.name.trim()) }
                        .filter { it.date in first..last && setOf("元旦","清明","劳动","端午","中秋","国庆").any { token -> it.name.contains(token) } }
                    val merged = days + allowed.distinctBy { it.date }.filter { candidate -> days.none { it.date == candidate.date } }
                    val added = merged.size - days.size
                    days = AcademicDayRanges.normalize(merged)
                    val suggestedStart = if (requestSemester.term == cn.qztc.timetable.core.domain.model.Term.SPRING) school?.secondSemesterStart else school?.firstSemesterStart
                    if (suggestedStart != null && startDate == semester.startDate.toString()) startDate = suggestedStart.toString()
                    syncMessage = if (added == 0) "这些日期已在校历中，保留原有设置" else "已加入 $added 天；调休日请指定补课星期，点击保存后生效"
                }
            } catch (error: Exception) {
                syncMessage = error.message ?: "校历服务暂不可用，已保留本地设置"
            } finally { importing = false }
        }
    }

    fun save() {
        if (importing) { syncMessage = "正在读取日历，请稍候保存"; return }
        val parsedDate = runCatching { LocalDate.parse(startDate.trim()) }.getOrNull()
        if (parsedDate == null) {
            validationMessage = "开学日期格式应为 yyyy-MM-dd"
        } else {
            validationMessage = null
            onSave(semester.copy(startDate = parsedDate), periodScheme, days)
        }
    }

    val draft = editing
    if (draft != null) {
        AcademicDayEditor(
            semester = workingSemester,
            draft = draft,
            onChange = { editing = it },
            endDate = editingEnd ?: draft.date,
            onEndDateChange = { editingEnd = it },
            onConfirm = { next ->
                days = AcademicDayRanges.replace(days, editingOriginal, next.copy(semesterId = semester.id), editingEnd ?: next.date)
                editing = null
            },
            onCancel = { editing = null },
        )
        return
    }

    Column(modifier.fillMaxSize().background(colors.solid2)) {
        QztcPageTopBar(
            title = "学期与校历",
            subtitle = semester.name,
            onBack = onBack,
            actions = {
                QztcTopIconButton(
                    icon = Icons.Outlined.Save,
                    contentDescription = "保存",
                    onClick = { save() },
                )
            },
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = QztcSpacing.lg, end = QztcSpacing.lg, bottom = QztcSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
        ) {
            item {
                Text("开学日期", style = QztcTypography.section, color = colors.mut)
                ScheduleTextField(
                    value = startDate,
                    label = "第 1 周开始日期",
                    onValueChange = { startDate = it; validationMessage = null },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    supportingText = "用于计算当前周次，例如 2026-08-31",
                    modifier = Modifier.fillMaxWidth().padding(top = QztcSpacing.sm),
                )
            }
            item {
                Text("放假与调休", style = QztcTypography.section, color = colors.mut)
                Text(
                    "放假当天按无课显示节假日名称。调休日可指定要用哪一周、周几的课；当周、当天会标成「本周」「本日」。可从年度校历服务或手动填入。",
                    style = QztcTypography.meta,
                    color = colors.mut,
                    modifier = Modifier.padding(top = QztcSpacing.sm),
                )
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                    OutlinedButton(
                        onClick = {
                            editingOriginal = emptyList(); editingEnd = null
                            editing = AcademicDay(
                                id = "",
                                semesterId = semester.id,
                                date = parsedStart ?: LocalDate.now(),
                                kind = AcademicDayKind.HOLIDAY,
                                name = "",
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("添加放假") }
                    OutlinedButton(
                        onClick = {
                            editingOriginal = emptyList(); editingEnd = null
                            editing = AcademicDay(
                                id = "",
                                semesterId = semester.id,
                                date = parsedStart ?: LocalDate.now(),
                                kind = AcademicDayKind.MAKEUP,
                                name = "调休",
                                useCurrentWeek = true,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("添加调休") }
                }
            }
            item {
                OutlinedButton(onClick = { loadOfficialHolidays() }, enabled = !importing, modifier = Modifier.fillMaxWidth()) {
                    Text("更新年度校历")
                }
                validationMessage?.let { Text(it, style = QztcTypography.meta, color = colors.danger) }
                syncMessage?.let { Text(it, style = QztcTypography.meta, color = colors.mut) }
            }
            item { Text("放假", style = QztcTypography.section, color = colors.mut) }
            items(holidayRanges, key = { "holiday-${it.start}" }) { range ->
                AcademicDayRangeRow(range, onDelete = { days = days.filterNot { it.date in range.start..range.end && it.kind == AcademicDayKind.HOLIDAY } }, onEdit = { editingOriginal=range.days; editingEnd=range.end; editing=range.days.first() })
            }
            item { Text("调休", style = QztcTypography.section, color = colors.mut) }
            items(makeupRanges, key = { "makeup-${it.start}" }) { range ->
                AcademicDayRangeRow(range, summary = daySummary(workingSemester,range.days.first()), onDelete = { days = days.filterNot { it.date in range.start..range.end && it.kind == AcademicDayKind.MAKEUP } }, onEdit = { editingOriginal=range.days; editingEnd=range.end; editing=range.days.first() })
            }
        }
    }
}

@Composable
private fun AcademicDayRangeRow(range: AcademicDayRange, summary: String? = null, onDelete: () -> Unit, onEdit: () -> Unit) {
    val colors = LocalQztcColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.solid).clickable(onClick = onEdit).padding(QztcSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val dateText = if (range.start == range.end) range.start.toString() else "${range.start} 至 ${range.end}"
            Text("$dateText · ${range.name}", style = QztcTypography.body, color = colors.ink)
            Text("共 ${range.days.size} 天", style = QztcTypography.meta, color = colors.mut)
            summary?.let { Text(it, style = QztcTypography.meta, color = colors.mut) }
        }
        Icon(Icons.Outlined.Delete, contentDescription = "删除", tint = colors.danger, modifier = Modifier.clickable { onDelete() }.padding(QztcSpacing.sm))
    }
}

private fun daySummary(semester: Semester, day: AcademicDay): String = when (day.kind) {
    AcademicDayKind.HOLIDAY -> "放假"
    AcademicDayKind.MAKEUP -> {
        val weekPart = if (day.useCurrentWeek) {
            val week = SemesterCalendar.weekOf(semester, day.date)
            if (week != null) "本周（第${week}周）" else "本周"
        } else {
            day.sourceWeek?.let { "第${it}周" } ?: "未选周次"
        }
        val dayPart = if (day.useCurrentWeekday) {
            "本日（${weekdayLabel(SemesterCalendar.weekdayOf(day.date))}）"
        } else {
            day.sourceWeekday?.let { weekdayLabel(it) } ?: "未选星期"
        }
        "调休 · 上${weekPart}${dayPart}的课"
    }
}

@Composable
private fun AcademicDayEditor(
    semester: Semester,
    draft: AcademicDay,
    onChange: (AcademicDay) -> Unit,
    endDate: LocalDate,
    onEndDateChange: (LocalDate) -> Unit,
    onConfirm: (AcademicDay) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalQztcColors.current
    val context = LocalContext.current
    val currentWeek = SemesterCalendar.weekOf(semester, draft.date)
    val currentWeekday = SemesterCalendar.weekdayOf(draft.date)
    val makeupReady = draft.kind == AcademicDayKind.HOLIDAY ||
        draft.useCurrentWeek || draft.sourceWeek != null
    val makeupDayReady = draft.kind == AcademicDayKind.HOLIDAY ||
        draft.useCurrentWeekday || draft.sourceWeekday != null
    BackHandler(onBack = onCancel)

    Column(Modifier.fillMaxSize().background(colors.solid2)) {
        QztcPageTopBar(
            title = if (draft.kind == AcademicDayKind.HOLIDAY) "放假日期" else "调休日期",
            onBack = onCancel,
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(QztcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
        ) {
            item {
                Text("名称", style = QztcTypography.compact, color = colors.mut)
                ScheduleTextField(
                    value = draft.name,
                    label = if (draft.kind == AcademicDayKind.HOLIDAY) "节假日名称，例如国庆节" else "调休名称，例如国庆调休",
                    onValueChange = { onChange(draft.copy(name = it)) },
                    keyboardOptions = KeyboardOptions.Default,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
            item {
                Text("开始日期", style = QztcTypography.compact, color = colors.mut)
                OutlinedButton(
                    onClick = {
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                val next = LocalDate.of(year, month + 1, day)
                                onChange(draft.copy(date = next))
                                if (endDate < next) onEndDateChange(next)
                            },
                            draft.date.year,
                            draft.date.monthValue - 1,
                            draft.date.dayOfMonth,
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("${draft.date.year}年${draft.date.monthValue}月${draft.date.dayOfMonth}日")
                }
            }
            item {
                Text("结束日期", style = QztcTypography.compact, color = colors.mut)
                OutlinedButton(onClick = {
                    DatePickerDialog(context, { _, year, month, day -> onEndDateChange(LocalDate.of(year,month+1,day)) },
                        endDate.year, endDate.monthValue-1, endDate.dayOfMonth).show()
                }, modifier = Modifier.fillMaxWidth()) { Text(endDate.toString()) }
                if(endDate < draft.date || endDate > draft.date.plusYears(1)) Text("请选择开始日期之后、一年以内的日期", style = QztcTypography.meta, color = colors.danger)
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                    ChoiceChip("放假", draft.kind == AcademicDayKind.HOLIDAY, Modifier.weight(1f)) {
                        onChange(draft.copy(kind = AcademicDayKind.HOLIDAY, sourceWeek = null, sourceWeekday = null, useCurrentWeek = false, useCurrentWeekday = false))
                    }
                    ChoiceChip("调休", draft.kind == AcademicDayKind.MAKEUP, Modifier.weight(1f)) {
                        onChange(draft.copy(kind = AcademicDayKind.MAKEUP, useCurrentWeek = true, name = draft.name.ifBlank { "调休" }))
                    }
                }
            }
            if (draft.kind == AcademicDayKind.MAKEUP) {
                item {
                    Text("用哪一周的课", style = QztcTypography.compact, color = colors.mut)
                    val weekOptions = buildList {
                        add(null to if (currentWeek != null) "本周" else "本周（不在学期内）")
                        (1..semester.totalWeeks).forEach { add(it to "$it") }
                    }
                    weekOptions.chunked(6).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { (weekNo, label) ->
                                val selected = if (weekNo == null) draft.useCurrentWeek else !draft.useCurrentWeek && draft.sourceWeek == weekNo
                                ChoiceChip(label, selected, Modifier.weight(1f), enabled = weekNo != null || currentWeek != null) {
                                    onChange(
                                        if (weekNo == null) draft.copy(useCurrentWeek = true, sourceWeek = null)
                                        else draft.copy(useCurrentWeek = false, sourceWeek = weekNo),
                                    )
                                }
                            }
                            repeat(6 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                item {
                    Text("用周几的课", style = QztcTypography.compact, color = colors.mut)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceChip("本日", draft.useCurrentWeekday, Modifier.weight(1f)) {
                            onChange(draft.copy(useCurrentWeekday = true, sourceWeekday = null))
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WEEKDAY_SHORT_NAMES.forEachIndexed { index, label ->
                            val weekday = index + 1
                            ChoiceChip(
                                label,
                                !draft.useCurrentWeekday && draft.sourceWeekday == weekday,
                                Modifier.weight(1f),
                            ) {
                                onChange(draft.copy(useCurrentWeekday = false, sourceWeekday = weekday))
                            }
                        }
                    }
                    if (currentWeek != null) {
                        Text(
                            "这一天是第${currentWeek}周${weekdayLabel(currentWeekday)}，可直接点本周或本日。",
                            style = QztcTypography.meta,
                            color = colors.mut,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
            item {
                Button(
                    onClick = { onConfirm(draft) },
                    enabled = makeupReady && makeupDayReady && endDate >= draft.date && endDate <= draft.date.plusYears(1),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("加入校历") }
            }
        }
    }
}

@Composable
private fun ChoiceChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalQztcColors.current
    Text(
        text,
        style = QztcTypography.compact,
        color = if (selected) colors.onAccent else colors.ink,
        textAlign = TextAlign.Center,
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.accent else colors.solid)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        maxLines = 1,
    )
}

@Composable
private fun ScheduleTextField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
) {
    val colors = LocalQztcColors.current
    Column(modifier) {
        Text(label, style = QztcTypography.compact, color = colors.mut)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .height(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.solid2)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 11.dp),
            textStyle = QztcTypography.body.copy(color = colors.ink),
            cursorBrush = SolidColor(colors.accent),
            singleLine = true,
            keyboardOptions = keyboardOptions,
        )
        supportingText?.let {
            Text(
                it,
                style = QztcTypography.meta,
                color = colors.mut,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
            )
        }
    }
}
