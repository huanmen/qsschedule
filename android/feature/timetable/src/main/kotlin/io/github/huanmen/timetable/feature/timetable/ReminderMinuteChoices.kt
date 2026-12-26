package io.github.huanmen.timetable.feature.timetable

import io.github.huanmen.timetable.core.ui.theme.TimetableFilterChip
import io.github.huanmen.timetable.core.ui.theme.TimetableTextField
import io.github.huanmen.timetable.core.ui.theme.TimetableAlertDialog
import io.github.huanmen.timetable.core.ui.theme.TimetableButton
import io.github.huanmen.timetable.core.ui.theme.TimetableButtonTone
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/** -1 follows the default; 0 disables only this course. */
@Composable
fun ReminderMinuteChoices(value: Int, onChange: (Int) -> Unit, allowDefault: Boolean = false, enabled: Boolean = true) {
    var showCustom by rememberSaveable { mutableStateOf(false) }
    var customText by rememberSaveable { mutableStateOf("") }
    val presets = listOf(5, 10, 15)
    Column {
        if (allowDefault) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimetableFilterChip(value == -1, { onChange(-1) }, enabled = enabled, label = { Text("跟随默认") })
            TimetableFilterChip(value == 0, { onChange(0) }, enabled = enabled, label = { Text("本课不提醒") })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            presets.forEach { minutes ->
                TimetableFilterChip(value == minutes, { onChange(minutes) }, enabled = enabled, modifier = Modifier.weight(1f),
                    label = { Text("$minutes 分钟", style = MaterialTheme.typography.labelSmall, maxLines = 1) })
            }
            TimetableFilterChip(value > 0 && value !in presets, {
                customText = value.takeIf { it > 0 }?.toString().orEmpty()
                showCustom = true
            }, enabled = enabled, modifier = Modifier.weight(1f), label = {
                Text("自定义", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            })
        }
        if (value > 0 && value !in presets) Text("自定义：提前 $value 分钟", style = MaterialTheme.typography.bodySmall)
    }
    LaunchedEffect(enabled) { if (!enabled) showCustom = false }
    if (showCustom && enabled) {
        val minutes = customText.toIntOrNull()
        val valid = minutes != null && minutes in 1..60
        TimetableAlertDialog(
            onDismissRequest = { showCustom = false }, title = { Text("自定义提前时间") },
            text = { TimetableTextField(customText, { customText = it.filter(Char::isDigit).take(3) },
                label = { Text("提前多少分钟") }, suffix = { Text("分钟") },
                supportingText = { Text("请输入 1–60 分钟") },
                isError = customText.isNotEmpty() && !valid, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) },
            confirmButton = { TimetableButton(enabled = valid, onClick = {
                minutes?.takeIf { it in 1..60 }?.let(onChange)
                showCustom = false
            }, tone = TimetableButtonTone.Primary) { Text("确定") } },
            dismissButton = { TimetableButton(onClick = { showCustom = false }, tone = TimetableButtonTone.Quiet) { Text("取消") } },
        )
    }
}
