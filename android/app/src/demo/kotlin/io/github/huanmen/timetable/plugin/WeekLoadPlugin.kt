package io.github.huanmen.timetable.plugin

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.huanmen.timetable.core.domain.model.CourseMeeting
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetableHue
import io.github.huanmen.timetable.core.ui.theme.TimetablePageTopBar
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography

/** 示例插件：读当前课表，画出每天有几节课。 */
internal object WeekLoadPlugin : PluginController {
    private const val PREFS = "plugin_week_load"

    override val descriptor = PluginDescriptor("week-load", "每周课时", "看看哪天课最多", version = 1, bundled = true)
    override val icon = PluginIcon(Icons.Outlined.BarChart, TimetableHue.Blue)
    override val entry = PluginEntry.Screen { host -> WeekLoadScreen(host.schedule?.state?.meetings.orEmpty(), host::close) }

    override fun installedVersion(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("version", 0)

    override suspend fun install(context: Context) = runCatching {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("version", descriptor.version).apply()
    }

    override suspend fun uninstall(context: Context) = context.deletePluginPreferences(PREFS)
}

/** 周一到周日各有几节课。 */
internal fun weekLoad(meetings: List<CourseMeeting>): List<Int> = (1..7).map { day ->
    meetings.filter { it.weekday == day }.sumOf { it.periodEnd - it.periodStart + 1 }
}

@Composable
private fun WeekLoadScreen(meetings: List<CourseMeeting>, onBack: () -> Unit) {
    val colors = LocalTimetableColors.current
    val load = weekLoad(meetings)
    val most = load.max()
    Column(Modifier.fillMaxSize().background(colors.solid2).statusBarsPadding()) {
        TimetablePageTopBar(WeekLoadPlugin.descriptor.name, onBack = onBack)
        if (most == 0) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("还没有课表", style = TimetableTypography.courseTitle, color = colors.mut)
        } else Row(
            Modifier.fillMaxWidth().padding(24.dp).height(260.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            load.forEachIndexed { index, count ->
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$count", style = TimetableTypography.meta, color = colors.ink)
                            Box(Modifier.fillMaxWidth().fillMaxHeight(0.85f * count / most)
                                .background(colors.accent, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)))
                        }
                    }
                    Text("一二三四五六日"[index].toString(), style = TimetableTypography.meta, color = colors.mut)
                }
            }
        }
    }
}
