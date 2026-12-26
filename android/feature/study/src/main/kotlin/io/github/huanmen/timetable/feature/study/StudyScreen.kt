package io.github.huanmen.timetable.feature.study

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CreditScore
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import io.github.huanmen.timetable.core.school.School
import io.github.huanmen.timetable.core.school.SchoolAccount
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetablePageTopBar
import io.github.huanmen.timetable.core.ui.theme.TimetableSpacing
import io.github.huanmen.timetable.core.ui.theme.timetableVeil
import kotlinx.coroutines.delay

enum class StudyTab(val label: String, val icon: ImageVector) {
    GRADES("成绩", Icons.Outlined.Assessment),
    CREDITS("学分", Icons.Outlined.CreditScore),
}

/** 学校支持的学习页签。 */
val School.studyTabs: List<StudyTab> get() = listOfNotNull(
    StudyTab.GRADES.takeIf { grades != null },
    StudyTab.CREDITS.takeIf { credits != null },
)

@Composable
fun StudyScreen(
    school: School,
    account: SchoolAccount?,
    onBack: () -> Unit,
    onConfigureAccount: () -> Unit,
    initialTab: StudyTab = StudyTab.GRADES,
) {
    val tabs = remember(school) { school.studyTabs }
    val history = rememberGradeHistory(school, account)
    var gradeMessage by remember { mutableStateOf("") }
    LaunchedEffect(history.status, history.attempt) {
        if (history.attempt > 0 && history.status.isNotBlank()) {
            gradeMessage = history.status; delay(3500); gradeMessage = ""
        }
    }
    var tab by rememberSaveable { mutableStateOf(initialTab.takeIf { it in tabs } ?: tabs.first()) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(timetableVeil())) {
            TimetablePageTopBar("学习情况", onBack = onBack)
            if (tabs.size > 1) Row(
                Modifier.fillMaxWidth().padding(horizontal = TimetableSpacing.lg, vertical = TimetableSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(TimetableSpacing.xs),
            ) {
                tabs.forEach { TabButton(it, selected = tab == it, Modifier.weight(1f)) { tab = it } }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (StudyTab.GRADES in tabs) RetainedTab(tab == StudyTab.GRADES) { GradeHistoryPanel(history, onConfigureAccount) }
                if (StudyTab.CREDITS in tabs) RetainedTab(tab == StudyTab.CREDITS) {
                    CreditProgressPanel(school, account, onConfigureAccount, active = tab == StudyTab.CREDITS)
                }
            }
        }
        GradeHistoryLoader(history, school, account)
        if (tab == StudyTab.GRADES && gradeMessage.isNotBlank()) {
            Snackbar(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)) { Text(gradeMessage) }
        }
    }
}

@Composable
private fun TabButton(tab: StudyTab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalTimetableColors.current
    val tint = if (selected) colors.accentDeep else colors.mut
    TextButton(onClick, modifier.background(if (selected) colors.accentSoft else Color.Transparent, RoundedCornerShape(TimetableSpacing.md))) {
        Icon(tab.icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = tint)
        Spacer(Modifier.width(5.dp))
        Text(tab.label, color = tint)
    }
}

/** 切走的页面保留数据、筛选和滚动位置，只是不显示。 */
@Composable
fun RetainedTab(visible: Boolean, content: @Composable () -> Unit) {
    // 隐藏时也按完整尺寸测量。量成 0×0 会丢掉列表里的每一项，切回来要整页重排。
    Layout(content = content, modifier = Modifier.fillMaxSize()) { children, constraints ->
        val pages = children.map { it.measure(constraints) }
        if (visible) {
            layout(constraints.maxWidth, constraints.maxHeight) { pages.forEach { it.placeRelative(0, 0) } }
        } else {
            layout(0, 0) {}
        }
    }
}
