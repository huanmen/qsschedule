package io.github.huanmen.timetable.checks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetableButton
import io.github.huanmen.timetable.core.ui.theme.TimetableButtonTone
import io.github.huanmen.timetable.core.ui.theme.TimetableDatePicker
import io.github.huanmen.timetable.core.ui.theme.TimetableFilterChip
import io.github.huanmen.timetable.core.ui.theme.TimetableSegmented
import io.github.huanmen.timetable.core.ui.theme.TimetableSpacing
import io.github.huanmen.timetable.core.ui.theme.TimetableTimePicker
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private enum class Picking { At, From, Until, FirstDay, LastDay }

/** 什么时候查：按间隔或每天定点，加上起止日期。 */
@Composable
internal fun CheckTiming(settings: SchoolCheckSettings, onChange: (SchoolCheckSettings) -> Unit) {
    var picking by remember { mutableStateOf<Picking?>(null) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = TimetableSpacing.lg, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TimetableSegmented(listOf(false to "按间隔", true to "每天"), settings.daily, { onChange(settings.copy(daily = it)) })
        if (settings.daily) {
            TimingRow("时间") { Choice("检查时间", settings.at.clock()) { picking = Picking.At } }
        } else {
            TimingRow("间隔") {
                INTERVALS.forEach { hours ->
                    TimetableFilterChip(settings.intervalHours == hours, { onChange(settings.copy(intervalHours = hours)) }, { Text("$hours 小时") })
                }
            }
            TimingRow("时段") {
                Choice("开始时间", settings.from.clock()) { picking = Picking.From }
                Until()
                Choice("结束时间", (if (settings.until <= settings.from) "次日 " else "") + settings.until.clock()) { picking = Picking.Until }
            }
        }
        TimingRow("日期") {
            Choice("开始日期", settings.firstDay?.label() ?: "即日起") { picking = Picking.FirstDay }
            Until()
            Choice("结束日期", settings.lastDay?.label() ?: "长期") { picking = Picking.LastDay }
        }
    }
    val close = { picking = null }
    fun choose(next: SchoolCheckSettings) { close(); onChange(next) }
    when (picking) {
        Picking.At -> TimetableTimePicker(settings.at, close) { choose(settings.copy(at = it)) }
        Picking.From -> TimetableTimePicker(settings.from, close) { choose(settings.copy(from = it)) }
        Picking.Until -> TimetableTimePicker(settings.until, close) { choose(settings.copy(until = it)) }
        // 起止颠倒时，以刚选的为准，另一头跟着移到同一天。
        Picking.FirstDay -> TimetableDatePicker(settings.firstDay, close, settings.firstDay?.let { { onChange(settings.copy(firstDay = null)) } }, "即日起") { day ->
            choose(settings.copy(firstDay = day, lastDay = settings.lastDay?.let { maxOf(it, day) }))
        }
        Picking.LastDay -> TimetableDatePicker(settings.lastDay, close, settings.lastDay?.let { { onChange(settings.copy(lastDay = null)) } }, "长期") { day ->
            choose(settings.copy(lastDay = day, firstDay = settings.firstDay?.let { minOf(it, day) }))
        }
        null -> Unit
    }
}

@Composable
private fun TimingRow(title: String, choices: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = TimetableTypography.body, color = LocalTimetableColors.current.ink)
        choices()
    }

@Composable
private fun Choice(name: String, value: String, onClick: () -> Unit) =
    TimetableButton(onClick, Modifier.semantics { contentDescription = "$name $value" }, TimetableButtonTone.Quiet, small = true) { Text(value) }

@Composable
private fun Until() = Text("至", style = TimetableTypography.meta, color = LocalTimetableColors.current.mut)

private fun LocalTime.clock() = format(DateTimeFormatter.ofPattern("HH:mm"))

private fun LocalDate.label() = format(DateTimeFormatter.ofPattern(if (year == LocalDate.now().year) "M月d日" else "yyyy年M月d日"))

private val INTERVALS = listOf(2, 4, 8)
