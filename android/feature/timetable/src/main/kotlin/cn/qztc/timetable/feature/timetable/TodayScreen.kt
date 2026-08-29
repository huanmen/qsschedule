package cn.qztc.timetable.feature.timetable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.motion.pressable
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcTypography

/**
 * 今日页占位壳。最终结构（自上而下）：
 * 顶部玻璃栏（日期/周次 + 同步 + 待处理变化）→ 下一节聚焦卡 →
 * 今日进程线 → 课程列表（点选=光边，再点=水滴菜单）。
 * 由任务 T3（内容层）与 T6（水滴菜单）实现，规格见 prototype/ 下交接文档。
 */
@Composable
fun TodayScreen(modifier: Modifier = Modifier) {
    val colors = LocalQztcColors.current
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassSurface(
            role = GlassRole.FUNCTIONAL,
            modifier = Modifier.fillMaxWidth().pressable(),
            pressGlint = true,
        ) {
            Text(
                text = "今日 · 顶部功能栏占位（T3）",
                style = QztcTypography.courseTitle,
                color = colors.ink,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
        GlassSurface(
            role = GlassRole.CONTENT,
            modifier = Modifier.fillMaxWidth().pressable(),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("下一节聚焦卡占位", style = QztcTypography.pageTitle, color = colors.ink)
                Text(
                    "内容层玻璃表面：课程名/时间/教室在此，正文对比度优先",
                    style = QztcTypography.body,
                    color = colors.mut,
                )
            }
        }
        Text(
            "课程列表 · 水滴菜单（T3/T6 实现）",
            style = QztcTypography.section,
            color = colors.mut,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}
