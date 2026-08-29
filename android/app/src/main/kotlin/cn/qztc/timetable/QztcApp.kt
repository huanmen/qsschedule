package cn.qztc.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcTheme
import cn.qztc.timetable.feature.settings.MineScreen
import cn.qztc.timetable.feature.timetable.TodayScreen
import cn.qztc.timetable.feature.timetable.WeekScreen

/** 一级目的地。启动首页可配置为今日/周课表/记住上次（T2），“我的”不可为首页。 */
enum class TopDestination(val label: String, val icon: ImageVector) {
    Today("今日", Icons.Outlined.Schedule),
    Week("周课表", Icons.Outlined.CalendarMonth),
    Mine("我的", Icons.Outlined.Person),
}

@Composable
fun QztcApp() {
    QztcTheme {
        val colors = LocalQztcColors.current
        var current by rememberSaveable { mutableStateOf(TopDestination.Today) }

        // TODO(T5): NavigationBar 替换为原型的玻璃 Dock（共享底座 + 移动选中胶囊）。
        Scaffold(
            containerColor = colors.appBg,
            bottomBar = {
                NavigationBar(containerColor = colors.solid) {
                    TopDestination.entries.forEach { dest ->
                        NavigationBarItem(
                            selected = current == dest,
                            onClick = { current = dest },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) },
                        )
                    }
                }
            },
        ) { padding ->
            // TODO(T7): 背景系统接入后，此层之下渲染内置场景或自定义壁纸；“我的”除外。
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.appBg)
                    .padding(padding),
            ) {
                when (current) {
                    TopDestination.Today -> TodayScreen()
                    TopDestination.Week -> WeekScreen()
                    TopDestination.Mine -> MineScreen()
                }
            }
        }
    }
}
