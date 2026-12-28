package io.github.huanmen.timetable.feature.settings
import androidx.compose.material.icons.outlined.Assignment

import androidx.compose.foundation.background
import io.github.huanmen.timetable.core.ui.theme.*
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material.icons.outlined.VpnLock
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.ImportExport
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import kotlin.math.atan2
import kotlin.math.hypot
import io.github.huanmen.timetable.core.domain.model.HomePreference
import io.github.huanmen.timetable.core.domain.model.PeriodScheme
import io.github.huanmen.timetable.core.domain.model.Semester
import io.github.huanmen.timetable.core.domain.model.WeekendDisplayMode
import io.github.huanmen.timetable.core.ui.background.BackgroundMotion
import io.github.huanmen.timetable.core.ui.background.BackgroundSource
import io.github.huanmen.timetable.core.ui.glass.GlassQuality
import io.github.huanmen.timetable.core.ui.glass.GlassRole
import io.github.huanmen.timetable.core.ui.glass.GlassSurface
import io.github.huanmen.timetable.core.ui.glass.LocalGlassSettings
import io.github.huanmen.timetable.core.ui.motion.pressable
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetableCorners
import io.github.huanmen.timetable.core.ui.theme.TimetablePageTopBar
import io.github.huanmen.timetable.core.ui.theme.TimetableSpacing
import io.github.huanmen.timetable.core.ui.theme.TimetableThemeMode
import io.github.huanmen.timetable.core.ui.theme.TimetablePalette
import io.github.huanmen.timetable.core.ui.theme.FontSizeMode
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography
import io.github.huanmen.timetable.core.domain.model.ReminderDisplayMode

data class ImportedBackground(
    val path: String,
    val label: String,
)

data class MineUiState(
    val homePreference: HomePreference = HomePreference.TODAY,
    val themeMode: TimetableThemeMode = TimetableThemeMode.SYSTEM,
    val schoolChecksLabel: String = "已关闭",
    val campusNetworkLabel: String = "",
    val remindersEnabled: Boolean = true,
    val reminderMinutes: Int = 15,
    val reminderDisplayMode: ReminderDisplayMode = ReminderDisplayMode.SCREEN_POPUP,
    val fontSizeMode: FontSizeMode = FontSizeMode.DEFAULT,
    val fontScale: Float = 1f,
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
    val updateLabel: String = "检查最新版本",
    val currentVersionName: String = "",
    val teachingWeeks: Int? = null,
)

data class MineSemesterOption(val id: String, val label: String)
data class MinePinnedPlugin(val name: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val hue: TimetableHue, val onClick: () -> Unit)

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
    listState: LazyListState = rememberLazyListState(),
    onHomePreferenceChange: (HomePreference) -> Unit,
    onWeekendDisplayModeChange: (WeekendDisplayMode) -> Unit,
    onPersonalizationClick: () -> Unit,
    onReminderSettingsClick: () -> Unit,
    onFontSizeModeChange: (FontSizeMode) -> Unit = {},
    onFontScaleChange: (Float) -> Unit = {},
    onEduImportClick: () -> Unit,
    // 学校没有的功能传空，入口就不显示。
    onStudyClick: (() -> Unit)? = null,
    onCheckChangesClick: (() -> Unit)? = null,
    onHomeworkClick: (() -> Unit)? = null,
    onSchoolChecksClick: (() -> Unit)? = null,
    onCampusMapClick: (() -> Unit)? = null,
    onCampusNetworkClick: (() -> Unit)? = null,
    onStartDateClick: () -> Unit,
    onSchoolCalendarClick: () -> Unit = onStartDateClick,
    onSemesterSelect: (String) -> Unit,
    onDataClick: () -> Unit,
    onStorageClick: () -> Unit = {},
    onPluginMarketClick: () -> Unit = {},
    onAnnouncementsClick: (() -> Unit)? = {},
    unreadAnnouncements: Int = 0,
    onPrivacyAboutClick: () -> Unit,
    onCheckUpdateClick: (() -> Unit)? = {},
    onCalendarClick: () -> Unit = {},
    onSettingsVisibilityChange: (Boolean) -> Unit = {},
    pinnedPlugins: List<MinePinnedPlugin> = emptyList(),
    active: Boolean = true,
) {
    val colors = LocalTimetableColors.current
    var homeSheetOpen by remember { mutableStateOf(false) }
    var weekendSheetOpen by remember { mutableStateOf(false) }
    var semesterSheetOpen by remember { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val settingsScrollState = rememberLazyListState()
    BackHandler(enabled = settingsOpen && active) { settingsOpen = false }
    LaunchedEffect(settingsOpen, active) { onSettingsVisibilityChange(settingsOpen && active) }
    DisposableEffect(Unit) { onDispose { onSettingsVisibilityChange(false) } }

    // Dispose interactive UI when covered, retaining screen and scroll state above.
    if (!active) return
    if (!settingsOpen) {
        Column(modifier.fillMaxSize().background(colors.solid2).statusBarsPadding()) {
            TimetablePageTopBar("我的", centeredTitle = true, navigation = if (onAnnouncementsClick == null) null else ({
                IconButton(onClick = onAnnouncementsClick) {
                    Box {
                    Icon(Icons.Outlined.Notifications, if (unreadAnnouncements > 0) "公告 · $unreadAnnouncements 条未读" else "公告", tint = colors.ink)
                    if (unreadAnnouncements > 0) Box(Modifier.size(7.dp).align(Alignment.TopEnd)
                        .background(androidx.compose.ui.graphics.Color(0xFFE34D59), androidx.compose.foundation.shape.CircleShape))
                    }
                }
            }), actions = {
                IconButton(onClick = { settingsOpen = true }) { Icon(Icons.Outlined.Settings, "设置", tint = colors.ink) }
            })
            LazyColumn(Modifier.weight(1f), state = listState, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                item {
                    SemesterProgressCard(state.activeSemester, state.teachingWeeks, "导入课表", onEduImportClick,
                        onSemesterSwitch = if (state.activeSemester != null) ({ semesterSheetOpen = true }) else null)
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOfNotNull(onCheckChangesClick?.let { Triple("停课与调课", Icons.Outlined.EventRepeat, it) },
                            onStudyClick?.let { Triple("成绩与学分", Icons.Outlined.School, it) },
                            Triple("活动安排", Icons.Outlined.CalendarMonth, onStartDateClick)).forEach { (label, icon, action) ->
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(colors.solid).clickable(enabled = active, interactionSource = null, indication = null, onClick = action).padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(icon, null, Modifier.size(22.dp), tint = colors.accentDeep)
                                Text(label, style = TimetableTypography.compact, color = colors.ink, maxLines = 1)
                            }
                        }
                    }
                    SettingGroup("常用工具", listOfNotNull(
                        onHomeworkClick?.let { SettingItem("作业查询", "", Icons.Outlined.Assignment, onClick = it) },
                        SettingItem("校历查询", "", Icons.Outlined.CalendarMonth, onClick = onSchoolCalendarClick),
                        onCampusMapClick?.let { SettingItem("校园地图", "", Icons.Outlined.Map, onClick = it) },
                        onCampusNetworkClick?.let {
                            SettingItem("校园网", "", Icons.Outlined.VpnLock, value = state.campusNetworkLabel, onClick = it)
                        },
                    ))
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = TimetableSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                            Text("插件市场", Modifier.weight(1f), style = TimetableTypography.section, color = colors.mut)
                            Row(Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onPluginMarketClick), verticalAlignment = Alignment.CenterVertically) {
                                Text("查看更多", style = TimetableTypography.compact, color = colors.accentDeep)
                                Text(" >", style = TimetableTypography.compact, color = colors.accentDeep)
                            }
                        }
                        SettingGroup("", if (pinnedPlugins.isEmpty()) listOf(
                            SettingItem("浏览插件", "", Icons.Outlined.AutoAwesome, onClick = onPluginMarketClick)
                        ) else pinnedPlugins.map { SettingItem(it.name, "", it.icon, onClick = it.onClick) })
                    }
                }
            }
        }
        if (semesterSheetOpen && active) ChoiceSheet(
            title = "切换学期", options = state.semesters.map { it.id to it.label }, selected = state.activeSemesterId.orEmpty(),
            onSelect = { semesterSheetOpen = false; onSemesterSelect(it) }, onDismiss = { semesterSheetOpen = false })
        return
    }

    val homeLabel = when (state.homePreference) {
        HomePreference.TODAY -> "今日"
        HomePreference.WEEK -> "周课表"
        HomePreference.CALENDAR -> "日历"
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
        "提醒" to listOfNotNull(
            SettingItem(
                "提醒设置",
                "",
                Icons.Outlined.Notifications,
                value = reminderLabel,
                onClick = onReminderSettingsClick,
            ),
            onSchoolChecksClick?.let {
                SettingItem("定时检查", "停调课、新作业", Icons.Outlined.EventRepeat, value = state.schoolChecksLabel, onClick = it)
            },
        ),
        "课表显示" to listOf(
            SettingItem("周末列显示", "", Icons.Outlined.ViewWeek, value = weekendLabel, onClick = { weekendSheetOpen = true }),
        ),
        "个性化" to listOf(
            SettingItem("首页视图", "", Icons.Outlined.Home, value = homeLabel, onClick = { homeSheetOpen = true }),
            SettingItem("显示与外观", "主题、颜色与背景", Icons.Outlined.Palette, value = state.backgroundLabel, onClick = onPersonalizationClick),
        ),
        "数据" to listOfNotNull(
            SettingItem("数据与存储", "", Icons.Outlined.Storage, onClick = onStorageClick),
            onCheckUpdateClick?.let { check ->
                SettingItem("检查更新", if (state.updateLabel == "检查最新版本") "检查并安装新版本" else state.updateLabel,
                    Icons.Outlined.SystemUpdate, value = state.currentVersionName, onClick = check)
            },
            SettingItem("隐私与关于", "", Icons.Outlined.Info, onClick = onPrivacyAboutClick),
        ),
    )

    Column(modifier.fillMaxSize().background(colors.solid2).statusBarsPadding()) {
        TimetablePageTopBar("设置", onBack = { settingsOpen = false })
        LazyColumn(
        modifier = Modifier.weight(1f),
        state = settingsScrollState,
        contentPadding = PaddingValues(
            start = TimetableSpacing.lg,
            top = TimetableSpacing.sm,
            end = TimetableSpacing.lg,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(TimetableSpacing.lg),
    ) {
        groups.forEach { (group, items) ->
            item(key = group) {
                SettingGroup(title = group, items = items)
            }
            if (group == "个性化") {
                item(key = "font-size-setting") {
                    FontSizeSetting(
                        mode = state.fontSizeMode,
                        scale = state.fontScale,
                        onModeChange = onFontSizeModeChange,
                        onScaleChange = onFontScaleChange,
                    )
                }
            }
        }
    }
    }

    if (homeSheetOpen && active) {
        ChoiceSheet(
            title = "首页视图",
            options = listOf(
                HomePreference.TODAY to "今日",
                HomePreference.WEEK to "周课表",
                HomePreference.CALENDAR to "日历",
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

    if (weekendSheetOpen && active) {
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

    if (semesterSheetOpen && active && state.semesters.isNotEmpty()) {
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


}

@Composable
private fun FontSizeSetting(
    mode: FontSizeMode,
    scale: Float,
    onModeChange: (FontSizeMode) -> Unit,
    onScaleChange: (Float) -> Unit,
) {
    val colors = LocalTimetableColors.current
    var draftScale by remember(scale) { androidx.compose.runtime.mutableFloatStateOf(scale) }
    Column(verticalArrangement = Arrangement.spacedBy(TimetableSpacing.sm)) {
        Text("字体大小", style = TimetableTypography.section, color = colors.mut, modifier = Modifier.padding(start = TimetableSpacing.sm))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(TimetableCorners.content)).background(colors.solid)
                .padding(TimetableSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TimetableSpacing.sm),
        ) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(TimetableSpacing.md)).background(colors.solid2).padding(3.dp)) {
                listOf(
                    FontSizeMode.AUTO_FILL to "自动铺满",
                    FontSizeMode.DEFAULT to "默认",
                    FontSizeMode.CUSTOM to "自定义",
                ).forEach { (option, label) ->
                    Text(
                        label,
                        style = TimetableTypography.meta,
                        color = if (mode == option) colors.onAccent else colors.mut,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(TimetableSpacing.sm))
                            .background(if (mode == option) colors.accent else colors.solid2)
                            .clickable { onModeChange(option) }
                            .padding(vertical = TimetableSpacing.sm),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TimetableSpacing.md)) {
                Text(
                    "课程示例\nA101",
                    style = TimetableTypography.body,
                    fontSize = (14f * scale.coerceIn(.75f, 1.6f)).sp,
                    lineHeight = (19f * scale.coerceIn(.75f, 1.6f)).sp,
                    color = colors.ink,
                    modifier = Modifier.width(78.dp),
                )
                Column(Modifier.weight(1f)) {
                    Slider(
                        value = draftScale.coerceIn(.75f, 1.6f),
                        onValueChange = { draftScale = it },
                        onValueChangeFinished = { onScaleChange(draftScale) },
                        valueRange = .75f..1.6f,
                        steps = 16,
                        enabled = mode == FontSizeMode.CUSTOM,
                    )
                    Text(
                        if (mode == FontSizeMode.CUSTOM) "${(draftScale * 100).toInt()}%" else "自定义模式可调整",
                        style = TimetableTypography.compact,
                        color = colors.mut,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingGroup(title: String, items: List<SettingItem>) {
    val colors = LocalTimetableColors.current
    Column {
        if (title.isNotBlank()) Text(
            text = title,
            style = TimetableTypography.section,
            color = colors.mut,
            modifier = Modifier.padding(start = TimetableSpacing.sm, bottom = TimetableSpacing.sm),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(TimetableCorners.content))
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
    val colors = LocalTimetableColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(enabled = item.enabled, interactionSource = null, indication = null, onClick = item.onClick)
            .padding(horizontal = TimetableSpacing.lg, vertical = TimetableSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            item.icon,
            contentDescription = null,
            tint = if (item.enabled) colors.mut else colors.faint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(TimetableSpacing.lg))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = TimetableTypography.courseTitle,
                color = if (item.enabled) colors.ink else colors.faint)
            if (item.subtitle.isNotBlank()) Text(item.subtitle, style = TimetableTypography.meta, color = colors.mut)
        }
        Spacer(Modifier.width(TimetableSpacing.lg))
        when {
            item.switchValue != null && item.onSwitch != null -> Switch(
                checked = item.switchValue,
                onCheckedChange = item.onSwitch,
                enabled = item.enabled,
            )
            item.value != null -> Text(
                item.value,
                style = TimetableTypography.meta,
                color = colors.mut,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            else -> Text("›", style = TimetableTypography.pageTitle, color = colors.faint)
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
        Column(Modifier.padding(bottom = TimetableSpacing.xxl)) {
            Text(
                title,
                style = TimetableTypography.pageTitle,
                modifier = Modifier.padding(horizontal = TimetableSpacing.xxl, vertical = TimetableSpacing.sm),
            )
            options.forEach { (value, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clickable { onSelect(value) }
                        .padding(horizontal = TimetableSpacing.xl),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected == value, onClick = { onSelect(value) })
                    Text(label, style = TimetableTypography.body, modifier = Modifier.padding(start = TimetableSpacing.md))
                }
            }
        }
    }
}

@Composable
fun PersonalizationScreen(
    themeMode: TimetableThemeMode,
    onThemeModeChange: (TimetableThemeMode) -> Unit,
    palette: TimetablePalette = TimetablePalette.ORIGINAL,
    onPaletteChange: (TimetablePalette) -> Unit = {},
    glassQuality: GlassQuality,
    onGlassQualityChange: (GlassQuality) -> Unit,
    functionalAlpha: Float,
    functionalBlur: Float,
    contentAlpha: Float,
    contentBlur: Float,
    widgetBackgroundAlpha: Float,
    glassWidgetBackgroundAlpha: Float,
    onWidgetBackgroundAlphaChange: (Float, Boolean) -> Unit,
    onFunctionalAlphaChange: (Float) -> Unit,
    onFunctionalBlurChange: (Float) -> Unit,
    onContentAlphaChange: (Float) -> Unit,
    onContentBlurChange: (Float) -> Unit,
    onResetFunctionalGlassParameters: () -> Unit,
    onResetContentGlassParameters: () -> Unit,
    backgroundSource: BackgroundSource,
    backgroundMotion: BackgroundMotion,
    backgroundCarouselEnabled: Boolean,
    backgroundCarouselIntervalSeconds: Int,
    personalizationScrollState: ScrollState,
    importedBackgrounds: List<ImportedBackground>,
    selectedBackgroundPath: String?,
    onBackgroundSourceChange: (BackgroundSource) -> Unit,
    onBackgroundMotionChange: (BackgroundMotion) -> Unit,
    onBackgroundCarouselEnabledChange: (Boolean) -> Unit,
    onBackgroundCarouselIntervalSecondsChange: (Int) -> Unit,
    onBackgroundImageSelect: (String) -> Unit,
    onBackgroundImageDelete: (String) -> Unit = {},
    onChooseBackgroundImage: () -> Unit,
    presetColors: List<Int> = emptyList(),
    onPresetColorsChange: (List<Int>) -> Unit = {},
    onEditCurrentCourseColors: () -> Unit = {},
    textPrimaryColor: Int? = null,
    textSecondaryColor: Int? = null,
    textTertiaryColor: Int? = null,
    onTextPrimaryColorChange: (Int?) -> Unit = {},
    onTextSecondaryColorChange: (Int?) -> Unit = {},
    onTextTertiaryColorChange: (Int?) -> Unit = {},
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
) {
    val colors = LocalTimetableColors.current
    val appliedGlass = LocalGlassSettings.current
    var backgroundSheetOpen by remember { mutableStateOf(false) }
    var draftFunctionalAlpha by remember { mutableFloatStateOf(functionalAlpha) }
    var draftFunctionalBlur by remember { mutableFloatStateOf(functionalBlur) }
    var draftContentAlpha by remember { mutableFloatStateOf(contentAlpha) }
    var draftContentBlur by remember { mutableFloatStateOf(contentBlur) }
    var widgetTransparency by remember(widgetBackgroundAlpha) { mutableFloatStateOf(1f - widgetBackgroundAlpha) }
    var glassWidgetTransparency by remember(glassWidgetBackgroundAlpha) { mutableFloatStateOf(1f - glassWidgetBackgroundAlpha) }

    CompositionLocalProvider(
        LocalGlassSettings provides appliedGlass.copy(
            functionalAlpha = draftFunctionalAlpha,
            functionalBlur = draftFunctionalBlur.dp,
            contentAlpha = draftContentAlpha,
            contentBlur = draftContentBlur.dp,
        ),
    ) {
    Column(
        modifier = modifier.fillMaxSize().background(timetableVeil()),
    ) {
        TimetablePageTopBar(title = "显示与外观", onBack = onBack)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(personalizationScrollState).padding(TimetableSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TimetableSpacing.lg),
        ) {
            TimetableSectionHeader("主题")
            TimetableCard(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        Triple(TimetablePalette.ORIGINAL, "森林青苔", listOf(Color(0xFF0C8174), Color(0xFF0B6A86))),
                        Triple(TimetablePalette.SODA, "海盐汽水", listOf(Color(0xFF237FA0), Color(0xFF0F7F83))),
                        Triple(TimetablePalette.CITRUS, "青柠晴空", listOf(Color(0xFFB9D46E), Color(0xFFEBD77F))),
                    ).forEach { (option, name, swatch) ->
                        val chosen = palette == option
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                .background(if (chosen) colors.accentSoft else colors.ink.copy(alpha = .04f))
                                .border(if (chosen) 1.5.dp else 1.dp, if (chosen) colors.accent.copy(alpha = .6f) else colors.line, RoundedCornerShape(16.dp))
                                .clickable { onPaletteChange(option) }.padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.size(34.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Brush.linearGradient(swatch))
                                .border(2.dp, Color.White.copy(alpha = .8f), androidx.compose.foundation.shape.CircleShape))
                            Text(name, style = TimetableTypography.meta, color = if (chosen) colors.accentDeep else colors.ink, textAlign = TextAlign.Center)
                        }
                    }
                }
                TimetableSegmented(listOf(TimetableThemeMode.SYSTEM to "跟随系统", TimetableThemeMode.LIGHT to "浅色", TimetableThemeMode.DARK to "深色"),
                    themeMode, onThemeModeChange)
            }

            TimetableSectionHeader("背景")
            TimetableCard(contentPadding = PaddingValues(vertical = 6.dp, horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BackgroundChoiceRow(
                    title = "内置晨空 / 夜空",
                    selected = backgroundSource == BackgroundSource.SCENE && backgroundMotion != BackgroundMotion.OFF,
                ) { onBackgroundSourceChange(BackgroundSource.SCENE) }
                BackgroundChoiceRow(
                    title = if (importedBackgrounds.isEmpty()) "导入背景图片" else "已导入图片",
                    subtitle = if (importedBackgrounds.isEmpty()) "从相册选择" else "${importedBackgrounds.size} 张 · 管理与轮播",
                    selected = backgroundSource == BackgroundSource.IMAGE && backgroundMotion != BackgroundMotion.OFF,
                ) {
                    if (importedBackgrounds.isEmpty()) onChooseBackgroundImage() else backgroundSheetOpen = true
                }
                BackgroundChoiceRow(
                    title = "关闭背景",
                    selected = backgroundMotion == BackgroundMotion.OFF,
                ) { onBackgroundMotionChange(BackgroundMotion.OFF) }
                if (backgroundMotion != BackgroundMotion.OFF) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("场景运动", style = TimetableTypography.meta, color = colors.mut)
                        TimetableSegmented(listOf(BackgroundMotion.DYNAMIC to "动态", BackgroundMotion.STATIC to "静态"),
                            backgroundMotion, onBackgroundMotionChange)
                    }
                }
            }

            TimetableSectionHeader("玻璃材质")
            TimetableCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TimetableSegmented(listOf(GlassQuality.FULL_LENS to "完整", GlassQuality.BLUR_TINT to "模糊", GlassQuality.SOLID_SURFACE to "实色"),
                    glassQuality, onGlassQualityChange)
                Text("旧手机或强光下建议用实色",
                    style = TimetableTypography.meta, color = colors.mut)
            }
            TimetableCard(verticalArrangement = Arrangement.spacedBy(TimetableSpacing.xs)) {
                TimetableCardHeader("导航栏玻璃", subtitle = "顶部栏和底部导航")
                GlassSurface(role = GlassRole.FUNCTIONAL, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(Modifier.padding(TimetableSpacing.lg), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("导航栏预览", style = TimetableTypography.courseTitle, color = colors.ink)
                    }
                }
                GlassParameterSlider(
                    title = "导航栏透明度",
                    valueLabel = "${(draftFunctionalAlpha * 100).toInt()}%",
                    value = draftFunctionalAlpha,
                    range = .15f..0.80f,
                    onValueChange = { value -> draftFunctionalAlpha = value },
                    onValueChangeFinished = { onFunctionalAlphaChange(draftFunctionalAlpha) },
                )
                GlassParameterSlider(
                    title = "导航栏模糊",
                    valueLabel = "${draftFunctionalBlur.toInt()} dp",
                    value = draftFunctionalBlur,
                    range = 0f..30f,
                    onValueChange = { value -> draftFunctionalBlur = value },
                    onValueChangeFinished = { onFunctionalBlurChange(draftFunctionalBlur) },
                )
                TimetableButton(
                    onClick = {
                        draftFunctionalAlpha = 0.45f
                        draftFunctionalBlur = 13f
                        onResetFunctionalGlassParameters()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    tone = TimetableButtonTone.Quiet,
                    small = true,
                ) { Text("恢复导航栏默认") }
            }
            TimetableCard(verticalArrangement = Arrangement.spacedBy(TimetableSpacing.xs)) {
                TimetableCardHeader("课程卡片玻璃", subtitle = "课程卡片与详情")
                GlassSurface(role = GlassRole.CONTENT, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(Modifier.padding(TimetableSpacing.lg), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("课程卡片预览", style = TimetableTypography.courseTitle, color = colors.ink)
                    }
                }
                GlassParameterSlider(
                    title = "课程卡片透明度",
                    valueLabel = "${(draftContentAlpha * 100).toInt()}%",
                    value = draftContentAlpha,
                    range = .20f..0.95f,
                    onValueChange = { value -> draftContentAlpha = value },
                    onValueChangeFinished = { onContentAlphaChange(draftContentAlpha) },
                )
                GlassParameterSlider(
                    title = "课程卡片模糊",
                    valueLabel = "${draftContentBlur.toInt()} dp",
                    value = draftContentBlur,
                    range = 0f..30f,
                    onValueChange = { value -> draftContentBlur = value },
                    onValueChangeFinished = { onContentBlurChange(draftContentBlur) },
                )
                TimetableButton(
                    onClick = {
                        draftContentAlpha = 0.50f
                        draftContentBlur = 14f
                        onResetContentGlassParameters()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    tone = TimetableButtonTone.Quiet,
                    small = true,
                ) { Text("恢复课程卡片默认") }
            }

            TimetableSectionHeader("课程颜色", actionLabel = "调整当前课程颜色", onAction = onEditCurrentCourseColors)
            CourseColorEditor(
                presetColors = presetColors,
                onColorsChange = onPresetColorsChange,
            )

            TimetableSectionHeader("桌面小部件")
            TimetableCard(verticalArrangement = Arrangement.spacedBy(TimetableSpacing.md)) {
                TimetableCardHeader("文字颜色", subtitle = "恢复默认后跟随主题")
                TextColorChoice("主要文字", "课程名、标题", textPrimaryColor, colors.ink, onTextPrimaryColorChange)
                TextColorChoice("说明文字", "地点、教师、副标题", textSecondaryColor, colors.mut, onTextSecondaryColorChange)
                TextColorChoice("辅助信息", "箭头、次要标注", textTertiaryColor, colors.faint, onTextTertiaryColorChange)
            }
            TimetableCard(verticalArrangement = Arrangement.spacedBy(TimetableSpacing.xs)) {
                TimetableCardHeader("背景透明度", subtitle = "100% 为完全透明")
                GlassParameterSlider(
                    title = "普通小部件",
                    valueLabel = "${kotlin.math.round(widgetTransparency * 100).toInt()}%",
                    value = widgetTransparency, range = 0f..1f,
                    onValueChange = { widgetTransparency = it },
                    onValueChangeFinished = { onWidgetBackgroundAlphaChange(1f - widgetTransparency, false) },
                )
                GlassParameterSlider(
                    title = "玻璃小部件",
                    valueLabel = "${kotlin.math.round(glassWidgetTransparency * 100).toInt()}%",
                    value = glassWidgetTransparency, range = 0f..1f,
                    onValueChange = { glassWidgetTransparency = it },
                    onValueChangeFinished = { onWidgetBackgroundAlphaChange(1f - glassWidgetTransparency, true) },
                )
                TimetableButton(onClick = {
                    widgetTransparency = .04f
                    glassWidgetTransparency = .15f
                    onWidgetBackgroundAlphaChange(.96f, false)
                    onWidgetBackgroundAlphaChange(.85f, true)
                }, modifier = Modifier.fillMaxWidth(), tone = TimetableButtonTone.Quiet, small = true) { Text("恢复小部件默认") }
            }
            Spacer(Modifier.height(24.dp))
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
            onDelete = onBackgroundImageDelete,
            carouselEnabled = backgroundCarouselEnabled,
            carouselIntervalSeconds = backgroundCarouselIntervalSeconds,
            onCarouselEnabledChange = onBackgroundCarouselEnabledChange,
            onCarouselIntervalChange = onBackgroundCarouselIntervalSecondsChange,
            onImport = {
                backgroundSheetOpen = false
                onChooseBackgroundImage()
            },
            onDismiss = { backgroundSheetOpen = false },
        )
    }
}

@Composable
private fun TextColorChoice(
    label: String,
    description: String,
    selectedColor: Int?,
    previewColor: androidx.compose.ui.graphics.Color,
    onChange: (Int?) -> Unit,
) {
    val colors = LocalTimetableColors.current
    val current = selectedColor?.let(::Color) ?: previewColor
    val currentHex = String.format("#%06X", current.toArgb() and 0xFFFFFF)
    var colorPickerOpen by remember { mutableStateOf(false) }
    var optionsOpen by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(TimetableSpacing.xs)) {
        Row(
            Modifier.fillMaxWidth().clickable { optionsOpen = true }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TimetableSpacing.md),
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(current)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
            )
            Column(Modifier.weight(1f)) {
                Text(label, style = TimetableTypography.body, color = colors.ink)
                Text(
                    if (selectedColor == null) "跟随主题 · $description" else "$currentHex · $description",
                    style = TimetableTypography.meta,
                    color = colors.mut,
                )
            }
        }
    }
    if (optionsOpen) TimetableAlertDialog(
        onDismissRequest = { optionsOpen = false },
        title = { Text(label) },
        text = {
            Column {
                Text("当前 $currentHex", style = TimetableTypography.meta)
                Text("跟随主题", Modifier.fillMaxWidth().clickable { onChange(null); optionsOpen = false }.padding(vertical = 14.dp))
                Text("打开调色盘", Modifier.fillMaxWidth().clickable { optionsOpen = false; colorPickerOpen = true }.padding(vertical = 14.dp))
            }
        },
        confirmButton = { TimetableButton(onClick = { optionsOpen = false }, tone = TimetableButtonTone.Quiet) { Text("取消") } },
    )
    if (colorPickerOpen) {
        ColorWheelDialog(
            label = label,
            initialColor = current.toArgb(),
            onApply = { onChange(it); colorPickerOpen = false },
            onDismiss = { colorPickerOpen = false },
        )
    }
}

@Composable
private fun ColorWheelDialog(
    label: String,
    initialColor: Int,
    onApply: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalTimetableColors.current
    var selectedArgb by remember(initialColor) { mutableIntStateOf(initialColor) }
    val hsv = remember(selectedArgb) { FloatArray(3).also { android.graphics.Color.colorToHSV(selectedArgb, it) } }
    var hex by remember(initialColor) {
        mutableStateOf(String.format("#%06X", selectedArgb and 0xFFFFFF))
    }

    fun selectColor(argb: Int) {
        selectedArgb = argb
        hex = String.format("#%06X", argb and 0xFFFFFF)
    }

    fun selectWheel(position: Offset, width: Float, height: Float) {
        val radius = minOf(width, height) / 2f
        val dx = position.x - width / 2f
        val dy = position.y - height / 2f
        val hue = ((Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 360f) % 360f)
        val saturation = (hypot(dx, dy) / radius).coerceIn(0f, 1f)
        val currentHsv = FloatArray(3)
        android.graphics.Color.colorToHSV(selectedArgb, currentHsv)
        selectColor(Color.hsv(hue, saturation, currentHsv[2]).toArgb())
    }

    TimetableAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(label) },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(TimetableSpacing.md),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(
                        Modifier
                            .size(216.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { selectWheel(it, size.width.toFloat(), size.height.toFloat()) }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { selectWheel(it, size.width.toFloat(), size.height.toFloat()) },
                                    onDrag = { change, _ ->
                                        selectWheel(change.position, size.width.toFloat(), size.height.toFloat())
                                        change.consume()
                                    },
                                )
                            },
                    ) {
                        val radius = size.minDimension / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(
                                    Color.Red,
                                    Color.Yellow,
                                    Color.Green,
                                    Color.Cyan,
                                    Color.Blue,
                                    Color.Magenta,
                                    Color.Red,
                                ),
                                center = center,
                            ),
                            radius = radius,
                            center = center,
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, Color.Transparent),
                                center = center,
                                radius = radius,
                            ),
                            radius = radius,
                            center = center,
                        )
                        if (hsv[2] < .999f) {
                            drawCircle(Color.Black.copy(alpha = 1f - hsv[2]), radius, center)
                        }
                        val angle = Math.toRadians(hsv[0].toDouble())
                        val markerRadius = radius * hsv[1]
                        val marker = Offset(
                            center.x + kotlin.math.cos(angle).toFloat() * markerRadius,
                            center.y + kotlin.math.sin(angle).toFloat() * markerRadius,
                        )
                        drawCircle(Color.White, 9.dp.toPx(), marker)
                        drawCircle(Color.Black, 9.dp.toPx(), marker, style = Stroke(2.dp.toPx()))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TimetableSpacing.md)) {
                    Box(
                        Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(Color(selectedArgb))
                            .border(1.dp, colors.line, RoundedCornerShape(9.dp)),
                    )
                    Column(Modifier.weight(1f)) {
                        Text("亮度", style = TimetableTypography.meta, color = colors.mut)
                        TimetableSlider(
                            value = hsv[2],
                            onValueChange = { value -> selectColor(Color.hsv(hsv[0], hsv[1], value).toArgb()) },
                            valueRange = 0f..1f,
                        )
                    }
                }
                TimetableTextField(
                    value = hex,
                    onValueChange = { input ->
                        val cleaned = input.filter { it == '#' || it.isDigit() || it.lowercaseChar() in 'a'..'f' }.take(9)
                        hex = cleaned
                        val parsed = parseColorCode(cleaned)
                        if (parsed != null) selectedArgb = parsed
                    },
                    label = { Text("色号") },
                    placeholder = { Text("#RRGGBB 或 #AARRGGBB") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TimetableButton(onClick = { onApply(selectedArgb) }, enabled = parseColorCode(hex) != null, tone = TimetableButtonTone.Primary) {
                Text("应用颜色")
            }
        },
        dismissButton = { TimetableButton(onClick = onDismiss, tone = TimetableButtonTone.Quiet) { Text("取消") } },
    )
}

private fun parseColorCode(value: String): Int? {
    val digits = value.trim().removePrefix("#")
    val expanded = if (digits.length == 3) digits.map { "$it$it" }.joinToString("") else digits
    return when (expanded.length) {
        6 -> expanded.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
        8 -> expanded.toLongOrNull(16)?.toInt()
        else -> null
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
    val colors = LocalTimetableColors.current
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = TimetableTypography.body, color = colors.ink, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(TimetableSpacing.lg))
            Text(valueLabel, style = TimetableTypography.meta, color = colors.mut)
        }
        TimetableSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range,
            modifier = Modifier.fillMaxWidth().height(30.dp),
        )
    }
}

@Composable
private fun BackgroundChoiceRow(title: String, selected: Boolean, subtitle: String? = null, onClick: () -> Unit) {
    TimetableChoiceRow(title, selected, subtitle = subtitle, onClick = onClick)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackgroundImageSheet(
    images: List<ImportedBackground>,
    selectedPath: String?,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    carouselEnabled: Boolean,
    carouselIntervalSeconds: Int,
    onCarouselEnabledChange: (Boolean) -> Unit,
    onCarouselIntervalChange: (Int) -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalTimetableColors.current
    var pendingDelete by remember { mutableStateOf<ImportedBackground?>(null) }
    TimetableBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = TimetableSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TimetableSpacing.sm),
        ) {
            Text("已导入图片", style = TimetableTypography.pageTitle, color = colors.ink)
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(images, key = { it.path }) { image ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            BackgroundChoiceRow(
                                title = image.label,
                                selected = image.path == selectedPath,
                                onClick = { onSelect(image.path) },
                            )
                        }
                        IconButton(onClick = { pendingDelete = image }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "删除${image.label}", tint = colors.mut)
                        }
                    }
                }
            }
            TimetableButton(onClick = onImport, modifier = Modifier.fillMaxWidth(), tone = TimetableButtonTone.Tonal) {
                Text("导入背景图片")
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("背景图片轮播", style = TimetableTypography.body, color = colors.ink)
                    Text(
                        if (images.size < 2) "再导入一张图片即可轮播" else "在已导入的图片间自动切换",
                        style = TimetableTypography.meta,
                        color = colors.mut,
                    )
                }
                TimetableSwitch(
                    checked = carouselEnabled,
                    enabled = images.size >= 2,
                    onCheckedChange = onCarouselEnabledChange,
                )
            }
            if (images.size >= 2 && carouselEnabled) {
                val safeInterval = carouselIntervalSeconds.coerceIn(1, 86_400)
                var hoursText by remember(carouselIntervalSeconds) { mutableStateOf((safeInterval / 3600).toString()) }
                var minutesText by remember(carouselIntervalSeconds) { mutableStateOf(((safeInterval % 3600) / 60).toString()) }
                var secondsText by remember(carouselIntervalSeconds) { mutableStateOf((safeInterval % 60).toString()) }
                fun commitInterval() {
                    val hours = (hoursText.toIntOrNull() ?: 0).coerceIn(0, 24)
                    val minutes = (minutesText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val seconds = (secondsText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    onCarouselIntervalChange((hours * 3600 + minutes * 60 + seconds).coerceIn(1, 86_400))
                }
                Text("切换间隔", style = TimetableTypography.meta, color = colors.mut)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TimetableSpacing.sm),
                ) {
                    TimetableTextField(
                        value = hoursText,
                        onValueChange = { hoursText = it.filter(Char::isDigit).take(2); commitInterval() },
                        modifier = Modifier.weight(1f),
                        label = { Text("时") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    TimetableTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter(Char::isDigit).take(2); commitInterval() },
                        modifier = Modifier.weight(1f),
                        label = { Text("分") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    TimetableTextField(
                        value = secondsText,
                        onValueChange = { secondsText = it.filter(Char::isDigit).take(2); commitInterval() },
                        modifier = Modifier.weight(1f),
                        label = { Text("秒") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Text("请输入 0-24 小时、0-59 分、0-59 秒", style = TimetableTypography.meta, color = colors.mut)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    pendingDelete?.let { image ->
        TimetableAlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除背景图片") },
            text = { Text("要删除${image.label}吗？") },
            confirmButton = {
                TimetableButton(onClick = {
                    onDelete(image.path)
                    pendingDelete = null
                }, tone = TimetableButtonTone.Danger) { Text("删除") }
            },
            dismissButton = { TimetableButton(onClick = { pendingDelete = null }, tone = TimetableButtonTone.Quiet) { Text("取消") } },
        )
    }
}

private fun formatCarouselInterval(seconds: Int): String {
    val safe = seconds.coerceAtLeast(60)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}小时${minutes}分钟"
        hours > 0 -> "${hours}小时"
        else -> "${minutes}分钟"
    }
}
