package cn.qztc.timetable.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ImportExport
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.domain.model.HomePreference
import cn.qztc.timetable.core.domain.model.PeriodScheme
import cn.qztc.timetable.core.domain.model.Semester
import cn.qztc.timetable.core.domain.model.WeekendDisplayMode
import cn.qztc.timetable.core.ui.background.BackgroundMotion
import cn.qztc.timetable.core.ui.background.BackgroundSource
import cn.qztc.timetable.core.ui.glass.GlassQuality
import cn.qztc.timetable.core.ui.motion.pressable
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcThemeMode
import cn.qztc.timetable.core.ui.theme.QztcTypography

data class ImportedBackground(
    val path: String,
    val label: String,
)

data class MineUiState(
    val homePreference: HomePreference = HomePreference.TODAY,
    val themeMode: QztcThemeMode = QztcThemeMode.SYSTEM,
    val syncEnabled: Boolean = false,
    val syncIntervalHours: Int = 2,
    val remindersEnabled: Boolean = true,
    val reminderMinutes: Int = 15,
    val pendingChanges: Int = 0,
    val backgroundLabel: String = "内置场景",
    val weekendDisplayMode: WeekendDisplayMode = WeekendDisplayMode.HIDE_EMPTY,
    val eduAccountConfigured: Boolean = false,
    val activeSemesterId: String? = null,
    val activeSemesterLabel: String = "尚未导入",
    val activeSemesterStartDateLabel: String = "未设置",
    val activeSemester: Semester? = null,
    val periodScheme: PeriodScheme? = null,
    val semesters: List<MineSemesterOption> = emptyList(),
)

data class MineSemesterOption(val id: String, val label: String)

private data class SettingItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val value: String? = null,
    val switchValue: Boolean? = null,
    val onClick: () -> Unit,
    val onSwitch: ((Boolean) -> Unit)? = null,
)

@Composable
fun MineScreen(
    state: MineUiState,
    modifier: Modifier = Modifier,
    onHomePreferenceChange: (HomePreference) -> Unit,
    onThemeModeChange: (QztcThemeMode) -> Unit,
    onWeekendDisplayModeChange: (WeekendDisplayMode) -> Unit,
    onCourseColorsClick: () -> Unit,
    onPersonalizationClick: () -> Unit,
    onChangeCenterClick: () -> Unit,
    onSyncCenterClick: () -> Unit,
    onSyncEnabledChange: (Boolean) -> Unit,
    onSyncIntervalChange: (Int) -> Unit,
    onReminderSettingsClick: () -> Unit,
    onRemindersEnabledChange: (Boolean) -> Unit,
    onReminderMinutesChange: (Int) -> Unit,
    onEduAccountClick: () -> Unit,
    onEduImportClick: () -> Unit,
    onStartDateClick: () -> Unit,
    onSemesterSelect: (String) -> Unit,
    onDataClick: () -> Unit,
    onPrivacyAboutClick: () -> Unit,
) {
    val colors = LocalQztcColors.current
    var homeSheetOpen by remember { mutableStateOf(false) }
    var themeSheetOpen by remember { mutableStateOf(false) }
    var weekendSheetOpen by remember { mutableStateOf(false) }
    var semesterSheetOpen by remember { mutableStateOf(false) }
    var reminderSheetOpen by remember { mutableStateOf(false) }
    var syncIntervalSheetOpen by remember { mutableStateOf(false) }

    val homeLabel = when (state.homePreference) {
        HomePreference.TODAY -> "今日"
        HomePreference.WEEK -> "周课表"
        HomePreference.LAST -> "记住上次"
    }
    val themeLabel = when (state.themeMode) {
        QztcThemeMode.SYSTEM -> "跟随系统"
        QztcThemeMode.LIGHT -> "浅色"
        QztcThemeMode.DARK -> "深色"
    }
    val weekendLabel = when (state.weekendDisplayMode) {
        WeekendDisplayMode.SHOW_ALL -> "始终显示"
        WeekendDisplayMode.FOLD_EMPTY -> "无课时收窄"
        WeekendDisplayMode.HIDE_EMPTY -> "无课时隐藏"
    }
    val reminderLabel = when {
        !state.remindersEnabled || state.reminderMinutes == 0 -> "已关闭"
        else -> "提前 ${state.reminderMinutes} 分钟"
    }

    val groups = listOf(
        "学期" to listOf(
            SettingItem(
                "当前学期",
                "切换已导入的课表",
                Icons.Outlined.CalendarMonth,
                value = state.activeSemesterLabel,
                onClick = {
                    if (state.semesters.isEmpty()) onEduImportClick() else semesterSheetOpen = true
                },
            ),
            SettingItem(
                "开学日期",
                "用于计算当前周次",
                Icons.Outlined.Schedule,
                value = state.activeSemesterStartDateLabel,
                onClick = onStartDateClick,
            ),
        ),
        "导入与同步" to listOf(
            SettingItem(
                "教务账号",
                "用于登录页自动填充",
                Icons.Outlined.Lock,
                value = if (state.eduAccountConfigured) "已加密保存" else "未保存",
                onClick = onEduAccountClick,
            ),
            SettingItem("教务导入", "打开泉师教务页面导入课表", Icons.Outlined.ImportExport, onClick = onEduImportClick),
            SettingItem(
                "自动同步",
                "定期检查课表是否有变化",
                Icons.Outlined.Sync,
                switchValue = state.syncEnabled,
                onClick = onSyncCenterClick,
                onSwitch = onSyncEnabledChange,
            ),
            SettingItem(
                "同步频率",
                "连接网络后检查教务变化",
                Icons.Outlined.Schedule,
                value = "每 ${state.syncIntervalHours} 小时",
                onClick = { syncIntervalSheetOpen = true },
            ),
            SettingItem(
                "待处理变化",
                "查看调课、停课和补课变化",
                Icons.Outlined.Tune,
                value = if (state.pendingChanges > 0) "${state.pendingChanges} 项" else "无",
                onClick = onChangeCenterClick,
            ),
        ),
        "提醒" to listOf(
            SettingItem(
                "提醒设置",
                "仅安排未来 7 天的本机提醒",
                Icons.Outlined.Notifications,
                value = reminderLabel,
                switchValue = state.remindersEnabled,
                onClick = {
                    onReminderSettingsClick()
                    reminderSheetOpen = true
                },
                onSwitch = onRemindersEnabledChange,
            ),
        ),
        "课表显示" to listOf(
            SettingItem("周末列显示", "周六、周日无课时的显示方式", Icons.Outlined.CalendarMonth, value = weekendLabel, onClick = { weekendSheetOpen = true }),
        ),
        "个性化" to listOf(
            SettingItem("首页视图", "启动时先打开的页面", Icons.Outlined.CalendarMonth, value = homeLabel, onClick = { homeSheetOpen = true }),
            SettingItem("深色模式", "系统、浅色或深色外观", Icons.Outlined.DarkMode, value = themeLabel, onClick = { themeSheetOpen = true }),
            SettingItem("课程颜色", "管理编辑课程时使用的预选颜色", Icons.Outlined.Palette, onClick = onCourseColorsClick),
            SettingItem("动态背景与玻璃", "调整页面外观与材质", Icons.Outlined.Palette, value = state.backgroundLabel, onClick = onPersonalizationClick),
        ),
        "数据" to listOf(
            SettingItem("数据与快照", "查看、分享或保存本地记录", Icons.Outlined.Storage, onClick = onDataClick),
            SettingItem("隐私与关于", "本地优先与版本信息", Icons.Outlined.Info, onClick = onPrivacyAboutClick),
        ),
    )

    LazyColumn(
        modifier = modifier.fillMaxSize().background(colors.solid2),
        contentPadding = PaddingValues(
            start = QztcSpacing.lg,
            top = QztcSpacing.lg,
            end = QztcSpacing.lg,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(QztcSpacing.lg),
    ) {
        item {
            Text("我的", style = QztcTypography.pageTitle, color = colors.ink)
        }
        groups.forEach { (group, items) ->
            item(key = group) {
                SettingGroup(title = group, items = items)
            }
        }
    }

    if (homeSheetOpen) {
        ChoiceSheet(
            title = "首页视图",
            options = listOf(
                HomePreference.TODAY to "今日",
                HomePreference.WEEK to "周课表",
                HomePreference.LAST to "记住上次",
            ),
            selected = state.homePreference,
            onSelect = { value ->
                homeSheetOpen = false
                onHomePreferenceChange(value)
            },
            onDismiss = { homeSheetOpen = false },
        )
    }

    if (themeSheetOpen) {
        ChoiceSheet(
            title = "深色模式",
            options = listOf(
                QztcThemeMode.SYSTEM to "跟随系统",
                QztcThemeMode.LIGHT to "浅色",
                QztcThemeMode.DARK to "深色",
            ),
            selected = state.themeMode,
            onSelect = { value ->
                themeSheetOpen = false
                onThemeModeChange(value)
            },
            onDismiss = { themeSheetOpen = false },
        )
    }

    if (weekendSheetOpen) {
        ChoiceSheet(
            title = "周末列显示",
            options = listOf(
                WeekendDisplayMode.SHOW_ALL to "始终显示",
                WeekendDisplayMode.FOLD_EMPTY to "无课时收窄",
                WeekendDisplayMode.HIDE_EMPTY to "无课时隐藏",
            ),
            selected = state.weekendDisplayMode,
            onSelect = { value ->
                weekendSheetOpen = false
                onWeekendDisplayModeChange(value)
            },
            onDismiss = { weekendSheetOpen = false },
        )
    }

    if (semesterSheetOpen && state.semesters.isNotEmpty()) {
        ChoiceSheet(
            title = "切换查看学期",
            options = state.semesters.map { it.id to it.label },
            selected = state.activeSemesterId.orEmpty(),
            onSelect = { semesterId ->
                semesterSheetOpen = false
                onSemesterSelect(semesterId)
            },
            onDismiss = { semesterSheetOpen = false },
        )
    }

    if (reminderSheetOpen) {
        ChoiceSheet(
            title = "上课提醒",
            options = listOf(5, 10, 15, 30, 60).map { it to "提前 $it 分钟" },
            selected = state.reminderMinutes.takeIf { it > 0 } ?: 15,
            onSelect = { minutes ->
                reminderSheetOpen = false
                onReminderMinutesChange(minutes)
                if (!state.remindersEnabled) onRemindersEnabledChange(true)
            },
            onDismiss = { reminderSheetOpen = false },
        )
    }

    if (syncIntervalSheetOpen) {
        ChoiceSheet(
            title = "自动同步频率",
            options = listOf(1, 2, 4, 8, 12, 24).map { it to "每 $it 小时" },
            selected = state.syncIntervalHours,
            onSelect = { hours ->
                syncIntervalSheetOpen = false
                onSyncIntervalChange(hours)
            },
            onDismiss = { syncIntervalSheetOpen = false },
        )
    }
}

@Composable
private fun SettingGroup(title: String, items: List<SettingItem>) {
    val colors = LocalQztcColors.current
    Column {
        Text(
            text = title,
            style = QztcTypography.section,
            color = colors.mut,
            modifier = Modifier.padding(start = QztcSpacing.sm, bottom = QztcSpacing.sm),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(QztcCorners.content))
                .background(colors.solid),
        ) {
            items.forEachIndexed { index, item ->
                SettingRow(item)
                if (index != items.lastIndex) {
                    Spacer(
                        Modifier
                            .padding(start = 58.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.line),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingRow(item: SettingItem) {
    val colors = LocalQztcColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(onClick = item.onClick)
            .padding(horizontal = QztcSpacing.lg, vertical = QztcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(item.icon, contentDescription = null, tint = colors.mut, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(QztcSpacing.lg))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = QztcTypography.courseTitle, color = colors.ink)
            Text(item.subtitle, style = QztcTypography.meta, color = colors.mut)
        }
        when {
            item.switchValue != null && item.onSwitch != null -> Switch(
                checked = item.switchValue,
                onCheckedChange = item.onSwitch,
            )
            item.value != null -> Text(item.value, style = QztcTypography.meta, color = colors.mut)
            else -> Text("›", style = QztcTypography.pageTitle, color = colors.faint)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ChoiceSheet(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.padding(bottom = QztcSpacing.xxl)) {
            Text(
                title,
                style = QztcTypography.pageTitle,
                modifier = Modifier.padding(horizontal = QztcSpacing.xxl, vertical = QztcSpacing.sm),
            )
            options.forEach { (value, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clickable { onSelect(value) }
                        .padding(horizontal = QztcSpacing.xl),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected == value, onClick = { onSelect(value) })
                    Text(label, style = QztcTypography.body, modifier = Modifier.padding(start = QztcSpacing.md))
                }
            }
        }
    }
}

@Composable
fun PersonalizationScreen(
    themeMode: QztcThemeMode,
    onThemeModeChange: (QztcThemeMode) -> Unit,
    glassQuality: GlassQuality,
    onGlassQualityChange: (GlassQuality) -> Unit,
    functionalAlpha: Float,
    functionalBlur: Float,
    contentAlpha: Float,
    contentBlur: Float,
    onFunctionalAlphaChange: (Float) -> Unit,
    onFunctionalBlurChange: (Float) -> Unit,
    onContentAlphaChange: (Float) -> Unit,
    onContentBlurChange: (Float) -> Unit,
    onResetGlassParameters: () -> Unit,
    backgroundSource: BackgroundSource,
    backgroundMotion: BackgroundMotion,
    importedBackgrounds: List<ImportedBackground>,
    selectedBackgroundPath: String?,
    onBackgroundSourceChange: (BackgroundSource) -> Unit,
    onBackgroundMotionChange: (BackgroundMotion) -> Unit,
    onBackgroundImageSelect: (String) -> Unit,
    onChooseBackgroundImage: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
) {
    val colors = LocalQztcColors.current
    var backgroundSheetOpen by remember { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxSize().background(colors.solid2),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.sm, vertical = QztcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = colors.ink)
            }
            Text("动态背景与玻璃", style = QztcTypography.pageTitle, color = colors.ink)
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(QztcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(QztcSpacing.lg),
        ) {
            Text("外观预览", style = QztcTypography.section, color = colors.mut)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(QztcCorners.content))
                    .background(colors.solid)
                    .padding(QztcSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(QztcSpacing.xs),
            ) {
                listOf(
                    QztcThemeMode.SYSTEM to "跟随系统",
                    QztcThemeMode.LIGHT to "浅色",
                    QztcThemeMode.DARK to "深色",
                ).forEach { (mode, label) ->
                    Text(
                        label,
                        style = QztcTypography.meta,
                        color = if (themeMode == mode) colors.onAccent else colors.mut,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(QztcSpacing.md))
                            .background(if (themeMode == mode) colors.accent else colors.solid)
                            .clickable { onThemeModeChange(mode) }
                            .padding(vertical = QztcSpacing.md),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Text("玻璃档位", style = QztcTypography.section, color = colors.mut)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(QztcCorners.content))
                    .background(colors.solid)
                    .padding(QztcSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(QztcSpacing.xs),
            ) {
                listOf(
                    GlassQuality.FULL_LENS to "完整",
                    GlassQuality.BLUR_TINT to "模糊",
                    GlassQuality.SOLID_SURFACE to "实色",
                ).forEach { (quality, label) ->
                    Text(
                        label,
                        style = QztcTypography.meta,
                        color = if (glassQuality == quality) colors.onAccent else colors.mut,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(QztcSpacing.md))
                            .background(if (glassQuality == quality) colors.accent else colors.solid)
                            .clickable { onGlassQualityChange(quality) }
                            .pressable()
                            .padding(vertical = QztcSpacing.md),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Text(
                "完整档包含背景模糊与光学边缘，模糊档保留色调，实色档提供最高对比度。",
                style = QztcTypography.body,
                color = colors.mut,
            )
            Text("玻璃参数", style = QztcTypography.section, color = colors.mut)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(QztcCorners.content)).background(colors.solid)
                    .padding(horizontal = QztcSpacing.lg, vertical = QztcSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(QztcSpacing.xs),
            ) {
                GlassParameterSlider("功能层透明度", "${(functionalAlpha * 100).toInt()}%", functionalAlpha, .15f..0.80f, onFunctionalAlphaChange)
                GlassParameterSlider("功能层模糊", "${functionalBlur.toInt()} dp", functionalBlur, 0f..30f, onFunctionalBlurChange)
                GlassParameterSlider("内容层透明度", "${(contentAlpha * 100).toInt()}%", contentAlpha, .20f..0.95f, onContentAlphaChange)
                GlassParameterSlider("内容层模糊", "${contentBlur.toInt()} dp", contentBlur, 0f..30f, onContentBlurChange)
                OutlinedButton(onClick = onResetGlassParameters, modifier = Modifier.fillMaxWidth()) {
                    Text("恢复默认")
                }
            }
            Text("背景", style = QztcTypography.section, color = colors.mut)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(QztcCorners.content)).background(colors.solid),
            ) {
                BackgroundChoiceRow(
                    title = "内置晨空 / 夜空",
                    selected = backgroundSource == BackgroundSource.SCENE && backgroundMotion != BackgroundMotion.OFF,
                ) { onBackgroundSourceChange(BackgroundSource.SCENE) }
                BackgroundChoiceRow(
                    title = if (importedBackgrounds.isEmpty()) "导入背景图片" else "已导入图片",
                    selected = backgroundSource == BackgroundSource.IMAGE && backgroundMotion != BackgroundMotion.OFF,
                ) {
                    if (importedBackgrounds.isEmpty()) onChooseBackgroundImage() else backgroundSheetOpen = true
                }
                BackgroundChoiceRow(
                    title = "关闭背景",
                    selected = backgroundMotion == BackgroundMotion.OFF,
                ) { onBackgroundMotionChange(BackgroundMotion.OFF) }
            }
            if (backgroundMotion != BackgroundMotion.OFF) {
                Text("场景运动", style = QztcTypography.section, color = colors.mut)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(QztcCorners.content)).background(colors.solid).padding(QztcSpacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(QztcSpacing.xs),
                ) {
                    listOf(BackgroundMotion.DYNAMIC to "动态", BackgroundMotion.STATIC to "静态").forEach { (motion, label) ->
                        Text(
                            label,
                            style = QztcTypography.meta,
                            color = if (backgroundMotion == motion) colors.onAccent else colors.mut,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(QztcSpacing.md))
                                .background(if (backgroundMotion == motion) colors.accent else colors.solid)
                                .clickable { onBackgroundMotionChange(motion) }.pressable()
                                .padding(vertical = QztcSpacing.md),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    if (backgroundSheetOpen) {
        BackgroundImageSheet(
            images = importedBackgrounds,
            selectedPath = selectedBackgroundPath,
            onSelect = { path ->
                backgroundSheetOpen = false
                onBackgroundImageSelect(path)
            },
            onImport = {
                backgroundSheetOpen = false
                onChooseBackgroundImage()
            },
            onDismiss = { backgroundSheetOpen = false },
        )
    }
}

@Composable
private fun GlassParameterSlider(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val colors = LocalQztcColors.current
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = QztcTypography.body, color = colors.ink, modifier = Modifier.weight(1f))
            Text(valueLabel, style = QztcTypography.meta, color = colors.mut)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth().height(30.dp),
        )
    }
}

@Composable
private fun BackgroundChoiceRow(title: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalQztcColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(onClick = onClick).padding(horizontal = QztcSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(title, style = QztcTypography.body, color = colors.ink, modifier = Modifier.padding(start = QztcSpacing.md))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackgroundImageSheet(
    images: List<ImportedBackground>,
    selectedPath: String?,
    onSelect: (String) -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalQztcColors.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm),
        ) {
            Text("已导入图片", style = QztcTypography.pageTitle, color = colors.ink)
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(images, key = { it.path }) { image ->
                    BackgroundChoiceRow(
                        title = image.label,
                        selected = image.path == selectedPath,
                        onClick = { onSelect(image.path) },
                    )
                }
            }
            OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                Text("导入背景图片")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
