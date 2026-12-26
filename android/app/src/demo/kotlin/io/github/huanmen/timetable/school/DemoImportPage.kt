package io.github.huanmen.timetable.school

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.huanmen.timetable.core.school.ImportEvents
import io.github.huanmen.timetable.core.school.ImportKind
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetablePageTopBar
import io.github.huanmen.timetable.core.ui.theme.TimetableButton
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography

/** 真实学校在这里放登录页和学期选择，读完把课表交给 [ImportEvents.imported]。 */
@Composable
internal fun DemoImportPage(kind: ImportKind, events: ImportEvents) {
    val colors = LocalTimetableColors.current
    val changes = kind == ImportKind.CHANGES
    Column(Modifier.fillMaxSize().background(colors.solid2).statusBarsPadding()) {
        TimetablePageTopBar(if (changes) "停课调课" else "导入课表", onBack = events::back)
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(56.dp), tint = colors.accent)
            Text(DemoSchool.name, style = TimetableTypography.courseTitle, color = colors.ink)
            TimetableButton(onClick = { events.imported(DemoData.timetable(withChanges = changes)) }, modifier = Modifier.fillMaxWidth()) {
                Text(if (changes) "查询" else "导入示例课表")
            }
        }
    }
}
