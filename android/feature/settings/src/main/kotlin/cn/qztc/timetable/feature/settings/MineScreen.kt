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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ImportExport
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.domain.model.HomePreference
import cn.qztc.timetable.core.domain.model.PeriodScheme
import cn.qztc.timetable.core.domain.model.Semester
import cn.qztc.timetable.core.domain.model.WeekendDisplayMode
import cn.qztc.timetable.core.ui.background.BackgroundMotion
import cn.qztc.timetable.core.ui.background.BackgroundSource
import cn.qztc.timetable.core.ui.glass.GlassQuality
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.glass.LocalGlassSettings
import cn.qztc.timetable.core.ui.motion.pressable
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcPageTopBar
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
    val enabled: Boolean = true,
)

@Composable
fun MineScreen(
    state: MineUiState,
    modifier: Modifier = Modifier,
    onHomePreferenceChange: (HomePreference) -> Unit,
    onWeekendDisplayModeChange: (WeekendDisplayMode) -> Unit,
    onPersonalizationClick: () -> Unit,
    onSyncCenterClick: () -> Unit,
    onReminderSettingsClick: () -> Unit,
    onRemindersEnabledChange: (Boolean) -> Unit,
    onReminderMinutesChange: (Int) -> Unit,
    onEduImportClick: () -> Unit,
    onCampusAliasClick: () -> Unit,
    onCampusMapClick: () -> Unit = onCampusAliasClick,
    onStartDateClick: () -> Unit,
    onSemesterSelect: (String) -> Unit,
    onDataClick: () -> Unit,
    onPrivacyAboutClick: () -> Unit,
) {
    val colors = LocalQztcColors.current
    var homeSheetOpen by remember { mutableStateOf(false) }
    var weekendSheetOpen by remember { mutableStateOf(false) }
    var semesterSheetOpen by remember { mutableStateOf(false) }
    var reminderSheetOpen by remember { mutableStateOf(false) }

    val homeLabel = when (state.homePreference) {
        HomePreference.TODAY -> "今日"
        HomePreference.WEEK -> "周课表"
        HomePreference.LAST -> "记住上次"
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
                "学期与校历",
                "开学日期、放假、调休，可从系统日历或国务院安排填入",
                Icons.Outlined.Schedule,
                value = state.activeSemesterStartDateLabel,
                onClick = onStartDateClick,
            ),
            SettingItem(
                "教务导入",
                "登录、选学期后一键导入个人与班级课表",
                Icons.Outlined.ImportExport,
                value = if (state.eduAccountConfigured) "已保存账号" else "未保存账号",
                onClick = onEduImportClick,
            ),
            SettingItem(
                "课表同步",
                "自动同步、检查频率和待处理变化都在这一页",
                Icons.Outlined.Sync,
                value = when {
                    state.pendingChanges > 0 -> "${state.pendingChanges} 项待处理"
                    state.syncEnabled -> "每 ${state.syncIntervalHours} 小时"
                    else -> "已关闭"
                },
                onClick = onSyncCenterClick,
            ),
            SettingItem(
                "校园地图",
                "本地地图、校内路线和地点编辑",
                Icons.Outlined.Place,
                onClick = onCampusMapClick,
            ),
            SettingItem(
                "地点名称映射",
                "同一地点可有多个名称，搜索和拼音都会匹配",
                Icons.Outlined.Place,
                onClick = onCampusAliasClick,
            ),
        ),
        "提醒" to listOf(
            SettingItem(
                "提醒设置",
                "只按当前学期课表提醒，查看往期课表不会改提醒来源",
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
            SettingItem("显示与外观", "深色模式、课程颜色、背景与玻璃", Icons.Outlined.Palette, value = state.backgroundLabel, onClick = onPersonalizationClick),
        ),
        "数据" to listOf(
            SettingItem("数据与快照", "查看、分享或保存本地记录", Icons.Outlined.Storage, onClick = onDataClick),
            SettingItem("隐私与关于", "本地优先与版本信息", Icons.Outlined.Info, onClick = onPrivacyAboutClick),
        ),
    )

    Column(modifier.fillMaxSize().background(colors.solid2).statusBarsPadding()) {
        LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(
            start = QztcSpacing.lg,
            top = QztcSpacing.sm,
            end = QztcSpacing.lg,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(QztcSpacing.lg),
    ) {
        groups.forEach { (group, items) ->
            item(key = group) {
                SettingGroup(title = group, items = items)
            }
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
            .clickable(enabled = item.enabled, onClick = item.onClick)
            .padding(horizontal = QztcSpacing.lg, vertical = QztcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            item.icon,
            contentDescription = null,
            tint = if (item.enabled) colors.mut else colors.faint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(QztcSpacing.lg))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = QztcTypography.courseTitle, color = if (item.enabled) colors.ink else colors.faint)
            Text(item.subtitle, style = QztcTypography.meta, color = colors.mut)
        }
        Spacer(Modifier.width(QztcSpacing.lg))
        when {
            item.switchValue != null && item.onSwitch != null -> Switch(
                checked = item.switchValue,
                onCheckedChange = item.onSwitch,
                enabled = item.enabled,
            )
            item.value != null -> Text(
                item.value,
                style = QztcTypography.meta,
                color = colors.mut,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
    onResetFunctionalGlassParameters: () -> Unit,
    onResetContentGlassParameters: () -> Unit,
    backgroundSource: BackgroundSource,
    backgroundMotion: BackgroundMotion,
    importedBackgrounds: List<ImportedBackground>,
    selectedBackgroundPath: String?,
    onBackgroundSourceChange: (BackgroundSource) -> Unit,
    onBackgroundMotionChange: (BackgroundMotion) -> Unit,
    onBackgroundImageSelect: (String) -> Unit,
    onChooseBackgroundImage: () -> Unit,
    presetColors: List<Int> = emptyList(),
    onPresetColorsChange: (List<Int>) -> Unit = {},
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
) {
    val colors = LocalQztcColors.current
    val appliedGlass = LocalGlassSettings.current
    var backgroundSheetOpen by remember { mutableStateOf(false) }
    var draftFunctionalAlpha by remember { mutableFloatStateOf(functionalAlpha) }
    var draftFunctionalBlur by remember { mutableFloatStateOf(functionalBlur) }
    var draftContentAlpha by remember { mutableFloatStateOf(contentAlpha) }
    var draftContentBlur by remember { mutableFloatStateOf(contentBlur) }

    CompositionLocalProvider(
        LocalGlassSettings provides appliedGlass.copy(
            functionalAlpha = draftFunctionalAlpha,
            functionalBlur = draftFunctionalBlur.dp,
            contentAlpha = draftContentAlpha,
            contentBlur = draftContentBlur.dp,
        ),
    ) {
    Column(
        modifier = modifier.fillMaxSize().background(colors.solid2),
    ) {
        QztcPageTopBar(title = "显示与外观", onBack = onBack)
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
            Text("课程颜色", style = QztcTypography.section, color = colors.mut)
            CourseColorEditor(
                presetColors = presetColors,
                onColorsChange = onPresetColorsChange,
            )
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
            Text("导航栏玻璃", style = QztcTypography.section, color = colors.mut)
            Text(
                "用在顶部栏和底部今日 / 周课表 / 我的。这块玻璃会浮在页面上面，方便点按。",
                style = QztcTypography.meta,
                color = colors.mut,
            )
            GlassSurface(
                role = GlassRole.FUNCTIONAL,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("导航栏预览", style = QztcTypography.courseTitle, color = colors.ink)
                    Text("拖动下方滑杆，上方导航栏和这块预览会跟着变。松手后再保存。", style = QztcTypography.meta, color = colors.mut)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(QztcCorners.content)).background(colors.solid)
                    .padding(horizontal = QztcSpacing.lg, vertical = QztcSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(QztcSpacing.xs),
            ) {
                GlassParameterSlider(
                    title = "导航栏透明度",
                    valueLabel = "${(draftFunctionalAlpha * 100).toInt()}%",
                    value = draftFunctionalAlpha,
                    range = .15f..0.80f,
                    onValueChange = { value ->
                        draftFunctionalAlpha = value
                    },
                    onValueChangeFinished = {
                        onFunctionalAlphaChange(draftFunctionalAlpha)
                    },
                )
                GlassParameterSlider(
                    title = "导航栏模糊",
                    valueLabel = "${draftFunctionalBlur.toInt()} dp",
                    value = draftFunctionalBlur,
                    range = 0f..30f,
                    onValueChange = { value ->
                        draftFunctionalBlur = value
                    },
                    onValueChangeFinished = {
                        onFunctionalBlurChange(draftFunctionalBlur)
                    },
                )
                OutlinedButton(
                    onClick = {
                        draftFunctionalAlpha = 0.45f
                        draftFunctionalBlur = 13f
                        onResetFunctionalGlassParameters()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("恢复导航栏默认")
                }
            }
            Text("课程卡片玻璃", style = QztcTypography.section, color = colors.mut)
            Text(
                "用在课程卡片、课程详情这类要长时间阅读的信息上，优先保证字能看清。",
                style = QztcTypography.meta,
                color = colors.mut,
            )
            GlassSurface(
                role = GlassRole.CONTENT,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("课程卡片预览", style = QztcTypography.courseTitle, color = colors.ink)
                    Text("拖动下方滑杆，这块预览会跟着变。松手后再保存。", style = QztcTypography.meta, color = colors.mut)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(QztcCorners.content)).background(colors.solid)
                    .padding(horizontal = QztcSpacing.lg, vertical = QztcSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(QztcSpacing.xs),
            ) {
                GlassParameterSlider(
                    title = "课程卡片透明度",
                    valueLabel = "${(draftContentAlpha * 100).toInt()}%",
                    value = draftContentAlpha,
                    range = .20f..0.95f,
                    onValueChange = { value ->
                        draftContentAlpha = value
                    },
                    onValueChangeFinished = {
                        onContentAlphaChange(draftContentAlpha)
                    },
                )
                GlassParameterSlider(
                    title = "课程卡片模糊",
                    valueLabel = "${draftContentBlur.toInt()} dp",
                    value = draftContentBlur,
                    range = 0f..30f,
                    onValueChange = { value ->
                        draftContentBlur = value
                    },
                    onValueChangeFinished = {
                        onContentBlurChange(draftContentBlur)
                    },
                )
                OutlinedButton(
                    onClick = {
                        draftContentAlpha = 0.50f
                        draftContentBlur = 14f
                        onResetContentGlassParameters()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("恢复课程卡片默认")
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
    onValueChangeFinished: () -> Unit,
) {
    val colors = LocalQztcColors.current
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = QztcTypography.body, color = colors.ink, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(QztcSpacing.lg))
            Text(valueLabel, style = QztcTypography.meta, color = colors.mut)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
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
