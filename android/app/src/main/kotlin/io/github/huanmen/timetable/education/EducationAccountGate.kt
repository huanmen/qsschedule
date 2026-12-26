package io.github.huanmen.timetable.education

import io.github.huanmen.timetable.core.ui.theme.TimetableAlertDialog
import io.github.huanmen.timetable.core.ui.theme.TimetableButton
import io.github.huanmen.timetable.core.ui.theme.TimetableButtonTone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

/** Check before opening a query, so an unconfigured account never starts a request. */
@Composable
internal fun rememberEducationAccountGate(
    configured: Boolean,
    onConfigure: () -> Unit,
): (() -> Unit) -> Unit {
    var required by rememberSaveable { mutableStateOf(false) }
    if (required) TimetableAlertDialog(
        onDismissRequest = { required = false },
        title = { Text("请先配置教务账号") },
        confirmButton = { TimetableButton(onClick = { required = false; onConfigure() }, tone = TimetableButtonTone.Primary) { Text("去配置") } },
        dismissButton = { TimetableButton(onClick = { required = false }, tone = TimetableButtonTone.Quiet) { Text("取消") } },
    )
    return { action -> if (configured) action() else required = true }
}
