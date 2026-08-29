package cn.qztc.timetable.feature.timetable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.motion.pressable
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcTypography

/**
 * 周课表占位壳。硬约束：周一至周日始终同屏（无横向滚动，横滑=切周）、
 * 午间无课自动折叠、左上角角落格是变化预览按钮的显隐开关。
 * 由任务 T4 实现，规格见 prototype/ 下交接文档。
 */
@Composable
fun WeekScreen(modifier: Modifier = Modifier) {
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
                text = "第 N 周 · 顶部功能栏占位（T4）",
                style = QztcTypography.courseTitle,
                color = colors.ink,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
        Text(
            "7 列网格 / 时间栏玻璃底衬 / 午间折叠 / 按住看变化后（T4）",
            style = QztcTypography.body,
            color = colors.mut,
        )
    }
}
