package io.github.huanmen.timetable.core.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import io.github.huanmen.timetable.core.ui.glass.LocalBackdropColor
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the component library over synthetic photo backdrops so the look and
 * contrast can be reviewed without a device. Run with -Pgallery=true; images go
 * to core/ui/build/gallery.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w392dp-h1400dp-xxhdpi")
class ComponentGalleryTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun render(name: String, dark: Boolean, photo: List<Color>) {
        assumeTrue(System.getProperty("timetable.gallery") == "true")
        rule.setContent {
            TimetableTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalBackdropColor provides photo[1]) {
                    Box(Modifier.fillMaxSize()) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawRect(Brush.verticalGradient(photo))
                            drawCircle(photo[2], size.minDimension * .45f, Offset(size.width * .9f, size.height * .2f))
                            drawCircle(photo[0], size.minDimension * .35f, Offset(size.width * .1f, size.height * .65f))
                        }
                        Gallery()
                    }
                }
            }
        }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val out = File("build/gallery").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun lightOnBrightPhoto() = render("light-bright", false, listOf(Color(0xFFBFE3F2), Color(0xFFE9F3EE), Color(0xFFF6D9A8)))
    @Test fun lightOnDarkPhoto() = render("light-dark", false, listOf(Color(0xFF15202E), Color(0xFF2B3C4A), Color(0xFF7A4A2A)))
    @Test fun darkOnDarkPhoto() = render("dark-dark", true, listOf(Color(0xFF0B1320), Color(0xFF14202C), Color(0xFF2B4A5A)))
    @Test fun darkOnBrightPhoto() = render("dark-bright", true, listOf(Color(0xFFF2E6C8), Color(0xFFDDEFF5), Color(0xFFFFFFFF)))
}

@Composable
private fun Gallery() {
    Column(Modifier.fillMaxSize().background(timetableVeil()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TimetableSectionHeader("常用", actionLabel = "全部", onAction = {})
        TimetableCard(contentPadding = PaddingValues(0.dp), verticalArrangement = Arrangement.Top) {
            TimetableListRow("提醒设置", subtitle = "开关、时间、显示方式", icon = Icons.Outlined.Notifications, hue = TimetableHue.Amber, value = "提前 10 分钟", divider = true, onClick = {})
            TimetableListRow("显示与外观", subtitle = "深色模式、背景与玻璃", icon = Icons.Outlined.Palette, hue = TimetableHue.Violet, divider = true, onClick = {})
            TimetableListRow("成绩与学分", icon = Icons.Outlined.School, hue = TimetableHue.Blue, onClick = {}, trailing = { TimetableSwitch(true, {}) })
        }
        TimetableTipCard("在校历里向左滑动一项，就能把它加入课表。", title = "小技巧", onDismiss = {}, actionLabel = "去看看", onAction = {})
        TimetableCard {
            TimetableCardHeader("控件", icon = Icons.Outlined.CalendarMonth, trailing = { TimetablePill("未读") })
            TimetableSegmented(listOf(0 to "自动铺满", 1 to "默认", 2 to "自定义"), 1, {})
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimetableFilterChip(true, {}, { Text("单周") })
                TimetableFilterChip(false, {}, { Text("双周") })
                TimetableSwitch(false, {})
                TimetableCheckbox(true, {})
                TimetableRadioButton(true, {})
            }
            TimetableSlider(.4f, {}, steps = 4)
            TimetableTextField("高等数学", {}, label = { Text("课程名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TimetableTextField("", {}, label = { Text("地点") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimetableButton({}, Modifier.weight(1f), tone = TimetableButtonTone.Quiet) { Text("取消") }
                TimetableButton({}, Modifier.weight(2f)) { Text("保存") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimetableButton({}, tone = TimetableButtonTone.Tonal, small = true) { Text("恢复快照") }
                TimetableButton({}, tone = TimetableButtonTone.Danger, small = true) { Text("删除") }
            }
        }
        TimetableEmptyState("欢迎使用课程表", "导入课表后即可使用", pose = TimetableMascotPose.Welcome,
            primaryLabel = "导入课表", onPrimary = {}, steps = listOf("登录教务系统", "确认导入的学期"))
        TimetableCard { TimetableEmptyHint("暂无活动安排", pose = TimetableMascotPose.Calendar, detail = "考试、比赛和自己的安排都可以加进来。", actionLabel = "添加", onAction = {}) }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(TimetableMascotPose.Avatar, TimetableMascotPose.Thinking, TimetableMascotPose.Searching, TimetableMascotPose.Sorry, TimetableMascotPose.Celebrate)
                .forEach { TimetableMascot(it, size = 52.dp) }
        }
        Text("直接写在薄纱上的说明文字", color = LocalTimetableColors.current.ink)
        Text("次要说明 mut", color = LocalTimetableColors.current.mut)
    }
}
