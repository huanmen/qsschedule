package cn.qztc.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.qztc.timetable.core.domain.model.HomeView
import cn.qztc.timetable.core.ui.theme.QztcThemeMode
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcTheme
import cn.qztc.timetable.feature.settings.MineScreen
import cn.qztc.timetable.feature.settings.MineUiState
import cn.qztc.timetable.feature.settings.PersonalizationScreen
import cn.qztc.timetable.feature.timetable.DemoScheduleState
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

    QztcTheme(darkTheme = darkTheme) {
        val colors = LocalQztcColors.current
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        val demoScheduleState = remember { DemoScheduleState() }
        var current by remember { mutableStateOf<TopDestination?>(null) }
        var secondaryPage by rememberSaveable { mutableStateOf(SecondaryPage.NONE) }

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
        val showingSecondaryPage = destination == TopDestination.Mine &&
            secondaryPage == SecondaryPage.PERSONALIZATION

        Scaffold(
            containerColor = colors.appBg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!showingSecondaryPage) {
                    NavigationBar(containerColor = colors.solid) {
                        TopDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = destination == dest,
                                onClick = {
                                    current = dest
                                    secondaryPage = SecondaryPage.NONE
                                },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(if (destination == TopDestination.Mine) colors.solid2 else colors.appBg)
                    .padding(padding),
            ) {
                if (showingSecondaryPage) {
                    PersonalizationScreen(onBack = { secondaryPage = SecondaryPage.NONE })
                } else {
                    when (destination) {
                        TopDestination.Today -> TodayScreen(demoScheduleState)
                        TopDestination.Week -> WeekScreen(
                            scheduleState = demoScheduleState,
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

private enum class SecondaryPage { NONE, PERSONALIZATION }
