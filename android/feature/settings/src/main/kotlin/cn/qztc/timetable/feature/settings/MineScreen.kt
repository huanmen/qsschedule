package cn.qztc.timetable.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.theme.LocalQztcColors

/**
 * “我的”占位壳。硬约束：整页实色（小米 HyperOS 设置风格），
 * 不使用液态玻璃、动态背景或进场动画装饰；开关与整行导航是两个命中区。
 * 由任务 T2 实现完整分组；此处仅示意分组列表骨架。
 */
@Composable
fun MineScreen(modifier: Modifier = Modifier) {
    val colors = LocalQztcColors.current
    Column(
        modifier = modifier.fillMaxSize().background(colors.solid2).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "我的",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.ink,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        listOf(
            "学期" to "当前学期 · 开学日期",
            "导入与同步" to "教务导入 · 自动同步 · 待处理变化",
            "作息与提醒" to "节次与作息 · 提醒设置",
            "个性化" to "首页视图 · 深色模式 · 动态背景与玻璃 · 玻璃透明度",
            "数据" to "数据与快照 · 隐私与关于",
        ).forEach { (group, rows) ->
            Column {
                Text(
                    group,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mut,
                    modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.solid)
                        .heightIn(min = 54.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(rows, style = MaterialTheme.typography.bodyMedium, color = colors.ink)
                }
            }
        }
    }
}
