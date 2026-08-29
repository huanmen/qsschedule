package cn.qztc.timetable

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.qztc.timetable.core.domain.model.HomeView
import cn.qztc.timetable.background.BackgroundCropScreen
import cn.qztc.timetable.background.BackgroundImageStore
import cn.qztc.timetable.background.CropPosition
import cn.qztc.timetable.background.PageBackground
import cn.qztc.timetable.core.ui.background.BackgroundMotion
import cn.qztc.timetable.core.ui.background.BackgroundSource
import cn.qztc.timetable.core.ui.glass.GlassBackdropHost
import cn.qztc.timetable.core.ui.glass.GlassQuality
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.glass.LocalGlassSettings
import cn.qztc.timetable.core.ui.motion.MotionSpec
import cn.qztc.timetable.core.ui.motion.pressable
import cn.qztc.timetable.core.ui.theme.QztcThemeMode
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcTheme
import cn.qztc.timetable.core.ui.theme.QztcTypography
import cn.qztc.timetable.feature.settings.MineScreen
import cn.qztc.timetable.feature.settings.MineUiState
import cn.qztc.timetable.feature.settings.PersonalizationScreen
import cn.qztc.timetable.feature.timetable.DemoScheduleState
import cn.qztc.timetable.feature.timetable.ChangeCenterScreen
import cn.qztc.timetable.feature.timetable.SyncCenterScreen
import cn.qztc.timetable.feature.timetable.TodayScreen
import cn.qztc.timetable.feature.timetable.WeekScreen
import kotlinx.coroutines.launch

/** 一级目的地。启动首页可配置为今日/周课表/记住上次（T2），“我的”不可为首页。 */
enum class TopDestination(val label: String, val icon: ImageVector) {
    Today("今日", Icons.Outlined.Schedule),
    Week("周课表", Icons.Outlined.CalendarMonth),
    Mine("我的", Icons.Outlined.Person),
}

@Composable
fun QztcApp() {
    val context = LocalContext.current
    val preferencesStore = remember { AppPreferencesStore(context.qztcDataStore) }
    val loadedPreferences by preferencesStore.preferences.collectAsStateWithLifecycle(
        initialValue = null,
    )
    val preferences = loadedPreferences ?: AppPreferences()
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (preferences.themeMode) {
        QztcThemeMode.SYSTEM -> systemDark
        QztcThemeMode.LIGHT -> false
        QztcThemeMode.DARK -> true
    }
    val lowMemory = remember(context) {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).isLowRamDevice
    }

    QztcTheme(
        darkTheme = darkTheme,
        glassSettings = preferences.glassSettings(Build.VERSION.SDK_INT, lowMemory),
    ) {
        val colors = LocalQztcColors.current
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        val demoScheduleState = remember { DemoScheduleState() }
        var current by remember { mutableStateOf<TopDestination?>(null) }
        var weekResetRequest by rememberSaveable { mutableStateOf(0) }
        var secondaryPage by rememberSaveable { mutableStateOf(SecondaryPage.NONE) }
        var cropImagePath by rememberSaveable { mutableStateOf<String?>(null) }
        val backgroundImageStore = remember(context) { BackgroundImageStore(context) }
        val photoPicker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        cropImagePath = backgroundImageStore.import(uri)
                        secondaryPage = SecondaryPage.BACKGROUND_CROP
                    } catch (error: Exception) {
                        snackbarHostState.showSnackbar(error.message ?: "无法读取所选图片")
                    }
                }
            }
        }

        LaunchedEffect(loadedPreferences) {
            if (current == null) current = loadedPreferences?.startDestination()
        }

        LaunchedEffect(current) {
            when (current) {
                TopDestination.Today -> preferencesStore.setLastDestination(HomeView.TODAY)
                TopDestination.Week -> preferencesStore.setLastDestination(HomeView.WEEK)
                else -> Unit
            }
        }

        val destination = current ?: TopDestination.Today
        val showingSecondaryPage = secondaryPage != SecondaryPage.NONE
        val glassSettings = LocalGlassSettings.current

        GlassBackdropHost(
            background = {
                if (destination != TopDestination.Mine && secondaryPage == SecondaryPage.NONE) {
                    PageBackground(
                        preferences = preferences,
                        darkTheme = darkTheme,
                        reduceMotion = glassSettings.reduceMotion,
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(colors.solid2))
                }
            },
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!showingSecondaryPage) {
                        GlassDock(destination) { dest ->
                            if (dest == TopDestination.Today) {
                                demoScheduleState.selectedDay = demoScheduleState.scenario.weekday
                            }
                            if (dest == TopDestination.Week) {
                                weekResetRequest += 1
                            }
                            current = dest
                            secondaryPage = SecondaryPage.NONE
                        }
                    }
                },
            ) { padding ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(if (destination == TopDestination.Mine) colors.solid2 else Color.Transparent)
                        .padding(padding),
                ) {
                    if (showingSecondaryPage) {
                        when (secondaryPage) {
                            SecondaryPage.PERSONALIZATION -> PersonalizationScreen(
                                glassQuality = preferences.glassQuality,
                                onGlassQualityChange = { quality ->
                                    scope.launch { preferencesStore.setGlassQuality(quality) }
                                },
                                functionalAlpha = preferences.functionalAlpha,
                                functionalBlur = preferences.functionalBlur,
                                contentAlpha = preferences.contentAlpha,
                                contentBlur = preferences.contentBlur,
                                onFunctionalAlphaChange = { value ->
                                    scope.launch { preferencesStore.setFunctionalAlpha(value) }
                                },
                                onFunctionalBlurChange = { value ->
                                    scope.launch { preferencesStore.setFunctionalBlur(value) }
                                },
                                onContentAlphaChange = { value ->
                                    scope.launch { preferencesStore.setContentAlpha(value) }
                                },
                                onContentBlurChange = { value ->
                                    scope.launch { preferencesStore.setContentBlur(value) }
                                },
                                onResetGlassParameters = {
                                    scope.launch { preferencesStore.resetGlassParameters() }
                                },
                                backgroundSource = preferences.backgroundSource,
                                backgroundMotion = preferences.backgroundMotion,
                                hasCustomBackground = preferences.backgroundImagePath != null,
                                onBackgroundSourceChange = { source ->
                                    scope.launch {
                                        preferencesStore.setBackgroundSource(source)
                                        if (preferences.backgroundMotion == BackgroundMotion.OFF) {
                                            preferencesStore.setBackgroundMotion(BackgroundMotion.STATIC)
                                        }
                                    }
                                },
                                onBackgroundMotionChange = { motion ->
                                    scope.launch { preferencesStore.setBackgroundMotion(motion) }
                                },
                                onChooseBackgroundImage = {
                                    photoPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                                },
                                onBack = { secondaryPage = SecondaryPage.NONE },
                            )

                            SecondaryPage.BACKGROUND_CROP -> cropImagePath?.let { path ->
                                BackgroundCropScreen(
                                    path = path,
                                    initialPosition = CropPosition(
                                        preferences.backgroundPositionX,
                                        preferences.backgroundPositionY,
                                    ),
                                    onCancel = {
                                        backgroundImageStore.discardCandidate(path)
                                        cropImagePath = null
                                        secondaryPage = SecondaryPage.PERSONALIZATION
                                    },
                                    onApply = { position ->
                                        scope.launch {
                                            preferencesStore.setBackgroundImage(path, position.x, position.y)
                                            cropImagePath = null
                                            secondaryPage = SecondaryPage.PERSONALIZATION
                                        }
                                    },
                                )
                            }

                            SecondaryPage.CHANGE_CENTER -> ChangeCenterScreen(
                                state = demoScheduleState,
                                onBack = { secondaryPage = SecondaryPage.NONE },
                                snackbarHostState = snackbarHostState,
                            )

                            SecondaryPage.SYNC_CENTER -> SyncCenterScreen(
                                state = demoScheduleState,
                                onBack = { secondaryPage = SecondaryPage.NONE },
                            )

                            SecondaryPage.NONE -> Unit
                        }
                    } else {
                        when (destination) {
                            TopDestination.Today -> TodayScreen(
                                scheduleState = demoScheduleState,
                                onOpenSync = { secondaryPage = SecondaryPage.SYNC_CENTER },
                                onOpenChanges = { secondaryPage = SecondaryPage.CHANGE_CENTER },
                            )
                            TopDestination.Week -> WeekScreen(
                                scheduleState = demoScheduleState,
                                onOpenSync = { secondaryPage = SecondaryPage.SYNC_CENTER },
                                resetToCurrentWeekRequest = weekResetRequest,
                                onOpenDay = { day ->
                                    demoScheduleState.selectedDay = day
                                    current = TopDestination.Today
                                },
                            )
                            TopDestination.Mine -> MineScreen(
                                state = MineUiState(
                                    homePreference = preferences.homePreference,
                                    themeMode = preferences.themeMode,
                                    syncEnabled = preferences.syncEnabled,
                                    pendingChanges = demoScheduleState.pending.size,
                                    backgroundLabel = when {
                                        preferences.backgroundMotion == BackgroundMotion.OFF -> "已关闭"
                                        preferences.backgroundSource == BackgroundSource.IMAGE -> "自定义图片"
                                        else -> "内置场景"
                                    },
                                    glassLabel = "功能 ${(preferences.functionalAlpha * 100).toInt()}% · 内容 ${(preferences.contentAlpha * 100).toInt()}%",
                                ),
                                onHomePreferenceChange = { value ->
                                    scope.launch { preferencesStore.setHomePreference(value) }
                                },
                                onThemeModeChange = { value ->
                                    scope.launch { preferencesStore.setThemeMode(value) }
                                },
                                onPersonalizationClick = {
                                    secondaryPage = SecondaryPage.PERSONALIZATION
                                },
                                onChangeCenterClick = { secondaryPage = SecondaryPage.CHANGE_CENTER },
                                onSyncCenterClick = { secondaryPage = SecondaryPage.SYNC_CENTER },
                                onSyncEnabledChange = { value ->
                                    scope.launch { preferencesStore.setSyncEnabled(value) }
                                },
                                onPlaceholderClick = { label ->
                                    scope.launch { snackbarHostState.showSnackbar("${label}将在后续任务接入") }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class SecondaryPage { NONE, PERSONALIZATION, BACKGROUND_CROP, CHANGE_CENTER, SYNC_CENTER }

@Composable
private fun GlassDock(selected: TopDestination, onSelect: (TopDestination) -> Unit) {
    val colors = LocalQztcColors.current
    GlassSurface(
        role = GlassRole.FUNCTIONAL,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp).navigationBarsPadding().fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        pressGlint = true,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(68.dp)) {
            val itemWidth = maxWidth / TopDestination.entries.size
            val selectedPosition by animateFloatAsState(
                targetValue = selected.ordinal.toFloat(),
                animationSpec = tween(360, easing = MotionSpec.DockPill),
                label = "dock-pill",
            )
            Box(
                Modifier
                    .offset(x = itemWidth * selectedPosition + 8.dp, y = 7.dp)
                    .size(itemWidth - 16.dp, 54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.accentSoft)
                    .border(1.dp, colors.accentSoftBorder, RoundedCornerShape(18.dp)),
            )
            Row(Modifier.fillMaxSize()) {
                TopDestination.entries.forEach { destination ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { onSelect(destination) }
                            .pressable(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                destination.icon,
                                contentDescription = destination.label,
                                tint = if (destination == selected) colors.accentDeep else colors.mut,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                        Text(
                            destination.label,
                            style = QztcTypography.meta,
                            color = if (destination == selected) colors.ink else colors.mut,
                        )
                    }
                }
            }
        }
    }
}
