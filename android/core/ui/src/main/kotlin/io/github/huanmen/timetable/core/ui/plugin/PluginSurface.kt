package io.github.huanmen.timetable.core.ui.plugin

import io.github.huanmen.timetable.core.ui.theme.timetableVeil
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetableCorners
import io.github.huanmen.timetable.core.ui.theme.TimetablePageTopBar
import io.github.huanmen.timetable.core.ui.theme.TimetableSpacing
import io.github.huanmen.timetable.core.ui.theme.timetableGlassCard

@Composable
fun PluginPage(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalTimetableColors.current
    Column(Modifier.fillMaxSize().background(timetableVeil())) {
        TimetablePageTopBar(title = title, onBack = onBack, actions = actions)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(TimetableSpacing.lg).navigationBarsPadding(),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(18.dp), content = content)
    }
}

@Composable
fun PluginCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().timetableGlassCard(), content = content)
}
