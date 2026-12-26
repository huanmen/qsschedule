package io.github.huanmen.timetable.feature.settings

import io.github.huanmen.timetable.core.ui.theme.timetableVeil
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.huanmen.timetable.core.ui.glass.GlassRole
import io.github.huanmen.timetable.core.ui.glass.GlassSurface
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetablePageTopBar
import io.github.huanmen.timetable.core.ui.theme.TimetableSpacing
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography

@Composable
fun PrivacyAboutScreen(repository: String, sections: List<Pair<String, String>>, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalTimetableColors.current
    val context = LocalContext.current
    fun open(path: String = "") {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$repository$path"))) }
    }
    Column(modifier.fillMaxSize().background(timetableVeil())) {
        TimetablePageTopBar(title = "隐私与关于", onBack = onBack)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(TimetableSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TimetableSpacing.md),
        ) {
            sections.forEach { (title, body) -> AboutSection(title, body) }
            GlassSurface(role = GlassRole.CONTENT, modifier = Modifier.fillMaxWidth().clickable { open() }) {
                Row(Modifier.fillMaxWidth().padding(TimetableSpacing.xl), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Code, contentDescription = null, tint = colors.accent)
                    Column(Modifier.padding(start = TimetableSpacing.md).weight(1f)) {
                        Text("开源项目", style = TimetableTypography.courseTitle, color = colors.ink)
                        Text("GitHub · $repository", style = TimetableTypography.meta, color = colors.mut)
                    }
                    Text("查看", style = TimetableTypography.meta, color = colors.accentDeep)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("隐私政策", color = colors.accentDeep, style = TimetableTypography.meta,
                    modifier = Modifier.clickable { open("/blob/main/PRIVACY.md") }.padding(TimetableSpacing.sm))
                Text("问题反馈", color = colors.accentDeep, style = TimetableTypography.meta,
                    modifier = Modifier.clickable { open("/issues") }.padding(TimetableSpacing.sm))
            }
        }
    }
}

@Composable
private fun AboutSection(title: String, body: String) {
    val colors = LocalTimetableColors.current
    GlassSurface(role = GlassRole.CONTENT, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TimetableSpacing.xl), verticalArrangement = Arrangement.spacedBy(TimetableSpacing.sm)) {
            Text(title, style = TimetableTypography.courseTitle, color = colors.ink)
            Text(body, style = TimetableTypography.body, color = colors.mut)
        }
    }
}
