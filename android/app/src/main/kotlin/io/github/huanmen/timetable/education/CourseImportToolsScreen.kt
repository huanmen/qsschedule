package io.github.huanmen.timetable.education

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.huanmen.timetable.core.ui.theme.*

@Composable
internal fun CourseImportToolsScreen(onBack: () -> Unit, onImport: () -> Unit, onCheckChanges: () -> Unit, canCheckChanges: Boolean) {
    val colors = LocalTimetableColors.current
    Column(Modifier.fillMaxSize().background(timetableVeil())) {
        TimetablePageTopBar("教务课表", onBack = onBack)
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("教务课表导入") }
        }
    }
}
