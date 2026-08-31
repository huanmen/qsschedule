package cn.qztc.timetable.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.domain.model.PeriodScheme
import cn.qztc.timetable.core.domain.model.Semester
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography
import java.time.LocalDate

@Composable
fun SemesterScheduleSettingsScreen(
    semester: Semester,
    periodScheme: PeriodScheme,
    onSave: (Semester, PeriodScheme) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    var startDate by remember(semester) { mutableStateOf(semester.startDate.toString()) }
    var validationMessage by remember(semester, periodScheme) { mutableStateOf<String?>(null) }

    fun save() {
        val parsedDate = runCatching { LocalDate.parse(startDate.trim()) }.getOrNull()
        if (parsedDate == null) {
            validationMessage = "开学日期格式应为 yyyy-MM-dd"
        } else {
            validationMessage = null
            onSave(semester.copy(startDate = parsedDate), periodScheme)
        }
    }

    Column(modifier.fillMaxSize().background(colors.solid2)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.sm, vertical = QztcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = colors.ink)
            }
            Column(Modifier.weight(1f)) {
                Text("开学日期", style = QztcTypography.pageTitle, color = colors.ink)
                Text(semester.name, style = QztcTypography.meta, color = colors.mut)
            }
            IconButton(onClick = {
                save()
            }) {
                Icon(Icons.Outlined.Save, contentDescription = "保存", tint = colors.accentDeep)
            }
        }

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
                    supportingText = "用于计算当前周次，例如 2026-08-17",
                    modifier = Modifier.fillMaxWidth().padding(top = QztcSpacing.sm),
                )
            }
            item {
                validationMessage?.let {
                    Text(it, style = QztcTypography.meta, color = colors.danger)
                }
                Button(
                    onClick = {
                        save()
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = QztcSpacing.sm),
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null)
                    Text("保存开学日期", modifier = Modifier.padding(start = QztcSpacing.sm))
                }
            }
        }
    }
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
