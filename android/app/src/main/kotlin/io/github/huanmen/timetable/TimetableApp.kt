package io.github.huanmen.timetable
import io.github.huanmen.timetable.core.ui.theme.TimetableSnackbarHost
import io.github.huanmen.timetable.core.ui.theme.TimetableAlertDialog
import io.github.huanmen.timetable.core.ui.theme.TimetableButton
import io.github.huanmen.timetable.core.ui.theme.TimetableButtonTone
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.clearAndSetSemantics

import android.app.ActivityManager
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import io.github.huanmen.timetable.core.domain.model.ActivityKind
import io.github.huanmen.timetable.core.domain.model.Course
import io.github.huanmen.timetable.core.domain.model.CourseMeeting
import io.github.huanmen.timetable.core.domain.model.HomeView
import io.github.huanmen.timetable.core.domain.model.MeetingField
import io.github.huanmen.timetable.core.domain.model.Period
import io.github.huanmen.timetable.core.domain.model.PeriodScheme
import io.github.huanmen.timetable.core.domain.model.PeriodSchemeFactory
import io.github.huanmen.timetable.core.domain.model.ScheduleActivity
import io.github.huanmen.timetable.core.domain.model.Semester
import io.github.huanmen.timetable.core.domain.model.SourceType
import io.github.huanmen.timetable.core.domain.imports.ImportedSemesters
import io.github.huanmen.timetable.core.domain.imports.ImportedTimetable
import io.github.huanmen.timetable.core.school.ImportEvents
import io.github.huanmen.timetable.core.school.ImportKind
import io.github.huanmen.timetable.core.school.SchoolAccount
import io.github.huanmen.timetable.core.school.SchoolFailure
import io.github.huanmen.timetable.feature.study.StudyCache
import io.github.huanmen.timetable.feature.study.StudyScreen
import io.github.huanmen.timetable.feature.study.StudyTab
import io.github.huanmen.timetable.feature.study.studyTabs
import io.github.huanmen.timetable.feature.timetable.LocalPeriods
import io.github.huanmen.timetable.core.domain.model.WeekRule
import io.github.huanmen.timetable.core.data.db.TimetableDatabase
import io.github.huanmen.timetable.core.data.db.SyncRunEntity
import io.github.huanmen.timetable.core.data.repository.ChangeSetRecord
import io.github.huanmen.timetable.core.data.repository.ChangeSetStatus
import io.github.huanmen.timetable.core.data.repository.ImportOutcome
import io.github.huanmen.timetable.core.data.repository.TimetableRepository
import io.github.huanmen.timetable.background.BackgroundCropScreen
import io.github.huanmen.timetable.background.BackgroundImageStore
import io.github.huanmen.timetable.background.CropPosition
import io.github.huanmen.timetable.background.PageBackground
import io.github.huanmen.timetable.export.ScheduleExportStore
import io.github.huanmen.timetable.core.ui.background.BackgroundMotion
import io.github.huanmen.timetable.core.ui.background.BackgroundSource
import io.github.huanmen.timetable.core.ui.glass.GlassBackdropHost
import io.github.huanmen.timetable.core.ui.glass.GlassQuality
import io.github.huanmen.timetable.core.ui.glass.GlassRole
import io.github.huanmen.timetable.core.ui.glass.GlassSurface
import io.github.huanmen.timetable.core.ui.glass.LocalGlassSettings
import io.github.huanmen.timetable.core.ui.motion.MotionSpec
import io.github.huanmen.timetable.core.ui.theme.TimetableThemeMode
import io.github.huanmen.timetable.core.ui.theme.TimetablePalette
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetableTheme
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography
import io.github.huanmen.timetable.feature.settings.MineScreen
import io.github.huanmen.timetable.feature.settings.ReminderSettingsScreen
import io.github.huanmen.timetable.feature.settings.ReminderTestState
import io.github.huanmen.timetable.core.domain.model.ReminderDisplayMode
import io.github.huanmen.timetable.plugin.PluginEntry
import io.github.huanmen.timetable.plugin.AppPage
import io.github.huanmen.timetable.plugin.PluginHost
import io.github.huanmen.timetable.plugin.PluginMarketScreen
import io.github.huanmen.timetable.plugin.PluginRegistry
import io.github.huanmen.timetable.feature.settings.MineSemesterOption
import io.github.huanmen.timetable.feature.settings.MineUiState
import io.github.huanmen.timetable.feature.settings.ImportedBackground
import io.github.huanmen.timetable.feature.settings.CourseColorSettingsScreen
import io.github.huanmen.timetable.feature.settings.PersonalizationScreen
import io.github.huanmen.timetable.feature.settings.SemesterScheduleSettingsScreen
import io.github.huanmen.timetable.feature.settings.PrivacyAboutScreen
import io.github.huanmen.timetable.feature.timetable.DemoScheduleState
import io.github.huanmen.timetable.feature.settings.toCalendarActivity
import io.github.huanmen.timetable.feature.timetable.CourseEditDraft
import io.github.huanmen.timetable.feature.timetable.ActivityEditDraft
import io.github.huanmen.timetable.feature.timetable.toEditDraft
import io.github.huanmen.timetable.feature.timetable.toScheduleActivity
import io.github.huanmen.timetable.feature.timetable.DemoOccurrence
import io.github.huanmen.timetable.feature.timetable.ImportedSchedule
import io.github.huanmen.timetable.feature.timetable.TodayScreen
import io.github.huanmen.timetable.feature.timetable.WeekScreen
import io.github.huanmen.timetable.feature.timetable.DayScheduleScreen
import io.github.huanmen.timetable.feature.timetable.CourseReminderUiState
import io.github.huanmen.timetable.feature.timetable.CampusRouteScreen
import io.github.huanmen.timetable.feature.timetable.LocalCampusMap
import io.github.huanmen.timetable.campus.CampusHost
import io.github.huanmen.timetable.checks.AndroidSchoolChecks
import io.github.huanmen.timetable.checks.SchoolCheckSettings
import io.github.huanmen.timetable.checks.SchoolChecksScreen
import io.github.huanmen.timetable.campus.CampusNetwork
import io.github.huanmen.timetable.campus.LocalCampusHost
import io.github.huanmen.timetable.reminder.CourseReminderScheduler
import io.github.huanmen.timetable.widget.TodayWidgetProvider
import io.github.huanmen.timetable.notifications.TimetableNotifications
import io.github.huanmen.timetable.snapshot.SnapshotGalleryScreen
import io.github.huanmen.timetable.snapshot.SnapshotRecord
import io.github.huanmen.timetable.snapshot.SnapshotStore
import io.github.huanmen.timetable.sync.UpcomingChangesDialog
import io.github.huanmen.timetable.update.AppUpdateClient
import io.github.huanmen.timetable.announcement.AnnouncementStore
import io.github.huanmen.timetable.announcement.AnnouncementScreen
import io.github.huanmen.timetable.announcement.AnnouncementDeck
import io.github.huanmen.timetable.update.AppUpdateDialog
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

private data class ReminderPermissionAction(val minutes: Int? = null,
    val dailyAgenda: io.github.huanmen.timetable.core.domain.model.DailyAgendaSettings? = null)

private sealed interface AppUpdateState {
    data object Checking : AppUpdateState
    data class Available(
        val manifest: AppUpdateClient.Manifest, val downloading: Boolean = false,
        val downloadedBytes: Long = 0, val file: java.io.File? = null, val clearing: Boolean = false,
    ) : AppUpdateState
    data class Message(val title: String, val detail: String) : AppUpdateState
}

/** 一级目的地。启动首页可配置为今日/周课表/记住上次（T2），“我的”不可为首页。 */
enum class TopDestination(val label: String, val icon: ImageVector) {
    Today("今日", Icons.Outlined.Schedule),
    Week("周课表", Icons.Outlined.ViewWeek),
    Calendar("日历", Icons.Outlined.CalendarMonth),
    Mine("我的", Icons.Outlined.Person),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimetableApp(openTodayOnStart: Boolean = false, openHomeworkOnStart: Boolean = false, openCalendarOnStart: String? = null,openPluginOnStart: String? = null,
    launchRequestId: Int = 0, onReadyToDraw: () -> Unit = {}, openUpdateOnStart: Boolean = false, openChangesOnStart: Boolean = false) {
    val context = LocalContext.current
    val academicPluginInstalled = (PluginRegistry.publicEvents?.revision() ?: 0L) > 0L
    val preferencesStore = remember { AppPreferencesStore(context.timetableDataStore) }
    val school = context.school
    val schoolSemesters = remember(school) { ImportedSemesters(school.id) }
    val timetableDatabase = remember(context) { TimetableDatabase.build(context) }
    val timetableRepository = remember(timetableDatabase) { context.timetableRepository(timetableDatabase) }
    var calendarMemos by remember { mutableStateOf<List<ScheduleActivity>>(emptyList()) }
    var calendarMemosLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(timetableRepository) {
        calendarMemos = timetableRepository.activities("calendar")
        calendarMemosLoaded = true
    }
    LaunchedEffect(calendarMemos, calendarMemosLoaded) {
        if (calendarMemosLoaded) io.github.huanmen.timetable.reminder.ActivityReminderScheduler.update(context, calendarMemos)
    }
    val renderResources = remember(context) { (context.applicationContext as TimetableApplication).renderResources }
    val preparedAppearance by renderResources.appearance.collectAsStateWithLifecycle()
    val loadedPreferences = preparedAppearance?.preferences
    // Do not compose a default theme, dock or wallpaper before the persisted appearance.
    val preferences = loadedPreferences ?: return
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (preferences.themeMode) {
        TimetableThemeMode.SYSTEM -> systemDark
        TimetableThemeMode.LIGHT -> false
        TimetableThemeMode.DARK -> true
    }
    val lowMemory = remember(context) {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).isLowRamDevice
    }

    TimetableTheme(
        darkTheme = darkTheme,
        palette = preferences.palette,
        glassSettings = preferences.glassSettings(Build.VERSION.SDK_INT, lowMemory),
    ) {
        val colors = LocalTimetableColors.current
        LaunchedEffect(preferences.themeMode, preferences.palette, darkTheme) {
            (context as? android.app.Activity)?.let { activity ->
                activity.window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(
                    colors.appBg.toArgb()))
                if (Build.VERSION.SDK_INT >= 31) activity.splashScreen.setSplashScreenTheme(
                    appLaunchTheme(preferences.themeMode, preferences.palette))
            }
        }
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        val courseReminderState = CourseReminderUiState(
            enabled = preferences.remindersEnabled && TimetableNotifications.canPost(context),
            minutes = preferences.reminderMinutes,
            displayMode = preferences.reminderDisplayMode,
            overrides = preferences.courseReminderOverrides,
            messages = preferences.courseReminderMessages,
            remindOnHolidays = preferences.remindOnHolidays,
        )
        val saveReminder: (String, Int?, String?) -> Unit = { courseId, minutes, message ->
            scope.launch { preferencesStore.setCourseReminder(courseId, minutes, message) }
        }
        val demoScheduleState = remember { DemoScheduleState(school.periods) }
        var currentTermSchedule by remember { mutableStateOf<ImportedSchedule?>(null) }
        var reminderDay by remember { mutableStateOf(LocalDate.now()) }
        var current by rememberSaveable { mutableStateOf<TopDestination?>(null) }
        var localScheduleLoaded by remember { mutableStateOf(false) }
        var calendarContentReady by remember { mutableStateOf(false) }
        var firstFrameReported by remember { mutableStateOf(false) }
        var calendarVisited by remember { mutableStateOf(false) }
        val retainedTimetablePages = remember { androidx.compose.runtime.mutableStateListOf<TopDestination>() }
        // Prepare the local calendar after the first frame, outside the navigation tap.
        LaunchedEffect(loadedPreferences != null) {
            if (loadedPreferences != null) {
                withFrameNanos { }
                withFrameNanos { }
                calendarVisited = true
            }
        }
        var transientParentDestination by rememberSaveable { mutableStateOf<TopDestination?>(null) }
        var suspendVisualEffects by remember { mutableStateOf(false) }
        var scrollingVisualEffects by remember { mutableStateOf(false) }
        val lastVisualScrollAt = remember { longArrayOf(0L) }
        val visualScrollObserver = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (available != Offset.Zero) {
                        lastVisualScrollAt[0] = android.os.SystemClock.uptimeMillis()
                        scrollingVisualEffects = true
                    }
                    return Offset.Zero
                }
            }
        }
        // Observed via snapshotFlow: a composition read here would recompose the app body per scroll.
        LaunchedEffect(Unit) {
            androidx.compose.runtime.snapshotFlow { scrollingVisualEffects }.collect { scrolling ->
                if (scrolling) {
                    do { delay(180) } while (android.os.SystemClock.uptimeMillis() - lastVisualScrollAt[0] < 180)
                    scrollingVisualEffects = false
                }
            }
        }
        var visualTransitionToken by remember { mutableIntStateOf(0) }
        var weekResetRequest by rememberSaveable { mutableIntStateOf(0) }
        val settingsListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
        val personalizationScrollState = rememberScrollState()
        var settingsRestorePending by rememberSaveable { mutableStateOf(false) }
        var savedSettingsItemIndex by rememberSaveable { mutableIntStateOf(0) }
        var savedSettingsItemOffset by rememberSaveable { mutableIntStateOf(0) }
        var secondaryPage by rememberSaveable { mutableStateOf(SecondaryPage.NONE) }
        var openPluginId by rememberSaveable { mutableStateOf<String?>(null) }
        var studyInitialTab by rememberSaveable { mutableStateOf(StudyTab.GRADES) }
        val pageStates = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
        var secondaryParents by rememberSaveable { mutableStateOf(emptyList<String>()) }
        val announcementStore = remember(context) { AnnouncementStore(context) }
        val announcementRevision by announcementStore.revision.collectAsStateWithLifecycle()
        val unreadAnnouncementCount = remember(announcementRevision) { announcementStore.unreadCount() }
        var announcementDeck by remember { mutableStateOf<List<io.github.huanmen.timetable.announcement.Announcement>?>(null) }
        LaunchedEffect(announcementStore) { announcementStore.refresh() }
        var upcomingChangesDialog by rememberSaveable { mutableStateOf(false) }
        var upcomingChangesAlreadyChecked by rememberSaveable { mutableStateOf(false) }
        var importReturnPage by rememberSaveable { mutableStateOf(ImportReturnPage.NONE) }
        var credentialRevision by rememberSaveable { mutableIntStateOf(0) }
        var cropImagePath by rememberSaveable { mutableStateOf<String?>(null) }
        var importedSemesters by remember { mutableStateOf<List<Semester>>(emptyList()) }
        var activeSemesterId by rememberSaveable { mutableStateOf<String?>(null) }
        var activeSemester by remember { mutableStateOf<Semester?>(null) }
        var activePeriodScheme by remember { mutableStateOf<PeriodScheme?>(null) }
        var changeSets by remember { mutableStateOf<List<ChangeSetRecord>>(emptyList()) }
        var syncRuns by remember { mutableStateOf<List<SyncRunEntity>>(emptyList()) }
        var snapshots by remember { mutableStateOf<List<SnapshotRecord>>(emptyList()) }
        var importedBackgrounds by remember { mutableStateOf<List<ImportedBackground>>(emptyList()) }
        var dayDetailWeek by rememberSaveable { mutableIntStateOf(1) }
        var dayDetailDay by rememberSaveable { mutableIntStateOf(1) }
        var calendarOpenDate by remember { mutableStateOf<String?>(null) }
        var coverBottomBar by remember { mutableStateOf(false) }
        val imeVisible = WindowInsets.isImeVisible
        val savedCredentials = remember(credentialRevision) { school.accounts.load() }
        var homeworkLaunchHandled by remember(launchRequestId) { mutableStateOf(false) }
        var todayLaunchHandled by remember(launchRequestId) { mutableStateOf(false) }
        var calendarLaunchHandled by remember(launchRequestId) { mutableStateOf(false) }
        LaunchedEffect(launchRequestId, openHomeworkOnStart, current) {
            if (openHomeworkOnStart && current != null && !homeworkLaunchHandled) {
                homeworkLaunchHandled = true
                current = TopDestination.Mine; secondaryPage = SecondaryPage.HOMEWORK
            }
        }
        val backgroundImageStore = remember(context) { BackgroundImageStore(context) }
        val snapshotStore = remember(context) { SnapshotStore(context) }
        val exportStore = remember(context) { ScheduleExportStore(context) }
        var pendingReminderAction by remember { mutableStateOf<ReminderPermissionAction?>(null) }
        var notificationAllowed by remember { mutableStateOf(TimetableNotifications.canPost(context)) }
        var updateState by remember { mutableStateOf<AppUpdateState?>(null) }
        var updateDialogVisible by remember { mutableStateOf(false) }
        var resourceUpdateVisible by remember { mutableStateOf(false) }
        var updateDownloadJob by remember { mutableStateOf<Job?>(null) }
        var updateDownloadControl by remember { mutableStateOf<AppUpdateClient.DownloadControl?>(null) }
        var reminderTestState by remember { mutableStateOf(ReminderTestState()) }
        var reminderTestJob by remember { mutableStateOf<Job?>(null) }
        var retestReminderOnResume by remember { mutableStateOf(false) }
        val permissionHistory = remember(context) { context.getSharedPreferences("startup-permissions", Context.MODE_PRIVATE) }
        val startupPermissions = rememberLauncherForActivityResult(RequestMultiplePermissions()) {
            notificationAllowed = TimetableNotifications.canPost(context)
        }
        val notificationPermission = rememberLauncherForActivityResult(RequestPermission()) { granted ->
            notificationAllowed = granted
            val action = pendingReminderAction
            pendingReminderAction = null
            scope.launch {
                if (action != null) {
                    if (action.dailyAgenda != null) {
                        preferencesStore.setDailyAgenda(action.dailyAgenda.copy(enabled = granted))
                    } else if (granted) {
                        action.minutes?.let { preferencesStore.setReminderMinutes(it) }
                        preferencesStore.setRemindersEnabled(true)
                    } else {
                        preferencesStore.setRemindersEnabled(false)
                    }
                    snackbarHostState.showSnackbar(
                        if (granted) "已允许通知提醒" else "未允许通知，提醒已保持关闭",
                    )
                }
            }
        }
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

        suspend fun refreshSyncState(semesterId: String? = activeSemesterId) {
            if (semesterId == null) {
                changeSets = emptyList()
                syncRuns = emptyList()
            } else {
                changeSets = timetableRepository.changeSets(semesterId)
                syncRuns = timetableRepository.syncRuns(semesterId)
            }
        }

        fun checkApkForUpdates(showResourcesIfCurrent: Boolean = false) {
            if (updateState is AppUpdateState.Available) { updateDialogVisible = true; return }
            if (updateState == AppUpdateState.Checking) return
            updateDialogVisible = false
            updateState = AppUpdateState.Checking
            scope.launch {
                AppUpdateClient.check(BuildConfig.VERSION_CODE).fold(
                    onSuccess = { manifest ->
                        updateState = manifest?.let { AppUpdateState.Available(it) }
                        updateDialogVisible = manifest != null
                        if (manifest == null) {
                            if (showResourcesIfCurrent) resourceUpdateVisible = true
                            else scope.launch { snackbarHostState.showSnackbar("已经是最新版本") }
                        }
                    },
                    onFailure = { error ->
                        updateState = null
                        scope.launch { snackbarHostState.showSnackbar(error.message ?: "检查更新失败，请稍后重试") }
                    },
                )
            }
        }

        fun checkForUpdates(resumeResourceTransfer: Boolean = true) {
            // Keep an in-progress resource transfer accessible, but stale available
            // content must never hide an application upgrade that supplies engine fixes.
            val resourceStage = io.github.huanmen.timetable.update.ResourceUpdateSession.state.value.stage
            if (resumeResourceTransfer && resourceStage in setOf("downloading", "paused", "pausing", "clearing", "applying")) {
                resourceUpdateVisible = true
            } else {
                resourceUpdateVisible = false
                checkApkForUpdates(showResourcesIfCurrent = true)
            }
        }

        fun openAnnouncementUpdate(item: io.github.huanmen.timetable.announcement.Announcement) {
            val target = item.update ?: return
            if (!item.hasUpdate(BuildConfig.VERSION_CODE) || updateDownloadJob?.isActive == true) return
            resourceUpdateVisible = false
            updateDialogVisible = false
            updateState = AppUpdateState.Checking
            scope.launch {
                AppUpdateClient.check(BuildConfig.VERSION_CODE).fold(
                    onSuccess = { manifest ->
                        if (manifest != null && manifest.latestVersionCode == target.versionCode && manifest.sha256 == target.sha256) {
                            updateState = AppUpdateState.Available(manifest)
                            updateDialogVisible = true
                        } else {
                            updateState = null
                            snackbarHostState.showSnackbar("此公告对应的更新已完成或已撤回，请刷新公告")
                        }
                    },
                    onFailure = { error ->
                        updateState = null
                        snackbarHostState.showSnackbar(error.message ?: "暂时无法检查此更新")
                    },
                )
            }
        }

        LaunchedEffect(launchRequestId, openUpdateOnStart) { if (openUpdateOnStart && hostServer != null) checkForUpdates() }

        io.github.huanmen.timetable.update.ResourceUpdateHost(
            visible = resourceUpdateVisible,
            onDismiss = { resourceUpdateVisible = false },
            onNoUpdate = { resourceUpdateVisible = false; checkApkForUpdates() },
        )
        val deckAllowed = secondaryPage == SecondaryPage.NONE && current != null && !resourceUpdateVisible && !updateDialogVisible
        LaunchedEffect(announcementRevision, deckAllowed) {
            if (deckAllowed && announcementDeck == null) announcementStore.homeDeck().takeIf { it.isNotEmpty() }?.let { announcementDeck = it }
        }
        val deck = announcementDeck
        if (deck != null && deckAllowed) {
            fun closeDeck() { announcementStore.markShown(deck); announcementDeck = null }
            AnnouncementDeck(deck,
                onRead = announcementStore::markRead,
                onClose = ::closeDeck,
                onOpenAll = { closeDeck(); secondaryPage = SecondaryPage.ANNOUNCEMENTS },
                onUpdate = { item -> closeDeck(); openAnnouncementUpdate(item) })
        }

        fun startUpdateDownload(manifest: AppUpdateClient.Manifest) {
            if (updateDownloadJob?.isActive == true) return
            val control = AppUpdateClient.DownloadControl()
            updateDownloadControl = control
            updateState = AppUpdateState.Available(manifest, downloading = true)
            updateDownloadJob = scope.launch {
                AppUpdateClient.download(context, manifest, control) { copied, _ ->
                    scope.launch {
                        val active = updateState as? AppUpdateState.Available
                        if (updateDownloadControl === control && active?.downloading == true && !active.clearing) {
                            updateState = active.copy(downloadedBytes = copied)
                        }
                    }
                }.fold(
                    onSuccess = { file ->
                        updateState = AppUpdateState.Available(manifest, downloadedBytes = manifest.sizeBytes, file = file)
                    },
                    onFailure = { error ->
                        updateState = AppUpdateState.Message("下载更新失败", error.message ?: "请稍后重试")
                        updateDialogVisible = true
                    },
                )
            }
        }

        fun clearUpdateDownload() {
            val active = updateState as? AppUpdateState.Available ?: return
            if (active.clearing) return
            updateState = active.copy(clearing = true)
            val job = updateDownloadJob
            val control = updateDownloadControl
            job?.cancel()
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { control?.cancel() }
                    job?.cancelAndJoin()
                    AppUpdateClient.clearDownloads(context)
                    updateDownloadJob = null
                    updateDownloadControl = null
                    updateState = null
                    updateDialogVisible = false
                    snackbarHostState.showSnackbar("已退出更新，下载文件已清除")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    updateState = AppUpdateState.Message("清除失败", error.message ?: "请重试")
                    updateDialogVisible = true
                }
            }
        }

        fun testReminderMode(mode: ReminderDisplayMode, saveMode: Boolean = false) {
            reminderTestJob?.cancel()
            reminderTestState = ReminderTestState(running = true, message = "正在发送并检查测试提醒…")
            reminderTestJob = scope.launch {
                try {
                    if (saveMode) preferencesStore.setReminderDisplayMode(mode)
                    val result = TimetableNotifications.testCourseReminder(context, mode)
                    notificationAllowed = TimetableNotifications.canPost(context)
                    reminderTestState = ReminderTestState(
                        message = result.issue ?: if (mode == ReminderDisplayMode.SCREEN_POPUP)
                            "已发送，请看顶部弹窗" else "已发送，请看通知栏",
                        needsSystemSettings = result.issue != null,
                        needsConfirmation = result.posted,
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    reminderTestState = ReminderTestState(message = "未能完成通知测试，请检查系统通知设置。", needsSystemSettings = true)
                }
            }
        }

        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            credentialRevision += 1
            reminderDay = LocalDate.now()
            scope.launch { announcementStore.refresh() }
            notificationAllowed = TimetableNotifications.canPost(context)
            if (retestReminderOnResume) {
                retestReminderOnResume = false
                testReminderMode(preferences.reminderDisplayMode)
            }
        }

        fun refreshSnapshots() {
            snapshots = snapshotStore.records()
        }

        fun refreshBackgrounds() {
            importedBackgrounds = backgroundImageStore.listImportedImages().mapIndexed { index, path ->
                ImportedBackground(path = path, label = "背景 ${index + 1}")
            }
        }

        fun defaultPeriodScheme(semesterId: String) = PeriodSchemeFactory.forSemester(semesterId, school.periods)

        suspend fun refreshSchedule(semesterId: String) {
            val semester = checkNotNull(timetableRepository.semester(semesterId))
            val periodScheme = timetableRepository.periodScheme(semester.id)
                ?: defaultPeriodScheme(semester.id)
            val savedDays = timetableRepository.academicDays(semester.id)
            val savedActivities = timetableRepository.activities(semester.id, includeHidden = true)
            val defaults = io.github.huanmen.timetable.feature.settings.CalendarScheduleDefaults.cached(context, semester, savedDays, savedActivities)
            if (defaults.days.isNotEmpty() || defaults.removedDayIds.isNotEmpty()) timetableRepository.replaceAcademicDays(semester.id, savedDays.filterNot { saved -> saved.id in defaults.removedDayIds || defaults.days.any { it.date == saved.date } } + defaults.days)
            defaults.activities.forEach { timetableRepository.upsertActivity(it) }
            val imported = timetableRepository.importedSchedule(semester, school.periods)
            // Keep settings and the loaded timetable on the same semester list.
            // The list used to be refreshed only during startup/import, so a
            // valid loaded timetable could still make Course Arrangement fall
            // back to the empty-state screen.
            importedSemesters = timetableRepository.semestersWithinImportWindow()
            demoScheduleState.loadImported(imported)
            activeSemesterId = semester.id
            activeSemester = semester
            activePeriodScheme = periodScheme
            refreshSyncState(semester.id)
            TodayWidgetProvider.requestUpdate(context)
        }

        LaunchedEffect(activeSemesterId) {
            val id = activeSemesterId ?: return@LaunchedEffect
            val semester = timetableRepository.semester(id) ?: return@LaunchedEffect
            io.github.huanmen.timetable.feature.settings.CalendarScheduleDefaults.refreshPublicCache(context, semester, school.calendar)
            if (activeSemesterId == id) refreshSchedule(id)
        }

        suspend fun ensureCalendarSemester(
            detected: io.github.huanmen.timetable.core.domain.calendar.DetectedSchoolSemester,
        ): Semester {
            val startYear = detected.schoolYear.substringBefore('-').toIntOrNull()
                ?: detected.startDate.year
            val semesterYear = if (detected.term == io.github.huanmen.timetable.core.domain.model.Term.SPRING) {
                startYear + 1
            } else {
                startYear
            }
            val id = schoolSemesters.id(semesterYear, detected.term)
            val existing = timetableRepository.semester(id)
            val hasCourses = existing?.let { timetableRepository.state(it.id).courses.isNotEmpty() } == true
            val endDate = detected.endDate ?: detected.startDate.plusWeeks(19).plusDays(6)
            val totalWeeks = ((java.time.temporal.ChronoUnit.DAYS.between(detected.startDate, endDate) + 7) / 7)
                .toInt()
                .coerceIn(1, 30)
            val target = when {
                existing == null -> Semester(
                    id = id,
                    name = "$semesterYear ${if (detected.term == io.github.huanmen.timetable.core.domain.model.Term.SPRING) "春" else "秋"}",
                    schoolYear = semesterYear,
                    term = detected.term,
                    startDate = detected.startDate,
                    totalWeeks = totalWeeks,
                )
                hasCourses -> existing
                else -> existing.copy(startDate = detected.startDate, totalWeeks = totalWeeks)
            }
            timetableRepository.upsertSemester(target)
            if (timetableRepository.periodScheme(target.id) == null) {
                timetableRepository.upsertPeriodScheme(defaultPeriodScheme(target.id))
            }
            importedSemesters = timetableRepository.semestersWithinImportWindow()
            return target
        }

        LaunchedEffect(timetableRepository) {
            try {
            val settings = timetableRepository.settings()
            val available = timetableRepository.semestersWithinImportWindow()
            importedSemesters = available
            val semester = available.firstOrNull { it.id == settings.activeSemesterId }
                ?: available.firstOrNull()
            if (semester != null) {
                refreshSchedule(semester.id)
                if (settings.activeSemesterId != semester.id) {
                    timetableRepository.updateSettings(settings.copy(activeSemesterId = semester.id))
                }
            }
            } finally {
                localScheduleLoaded = true
            }
        }

        // Course Arrangement can be opened before the first database restore
        // finishes. Resolve the first persisted semester with actual courses at
        // the entry point instead of treating the transient empty state as a
        // request to import again.
        LaunchedEffect(secondaryPage) {
            if (secondaryPage != SecondaryPage.SEMESTER_SCHEDULE) return@LaunchedEffect
            if (activeSemester != null && demoScheduleState.importedSchedule != null) return@LaunchedEffect

            val persisted = withContext(Dispatchers.IO) {
                timetableRepository.semesters()
                    .firstOrNull { timetableRepository.state(it.id).courses.isNotEmpty() }
            }
            val loaded = demoScheduleState.importedSchedule?.semester ?: persisted
            if (loaded != null) {
                refreshSchedule(loaded.id)
            }
        }

        LaunchedEffect(context) {
            TimetableNotifications.ensureChannels(context)
        }
        LaunchedEffect(savedCredentials?.username) {
            val name = savedCredentials?.username.orEmpty().trim()
            val account = java.security.MessageDigest.getInstance("SHA-256").digest(name.toByteArray()).joinToString("") { "%02x".format(it) }
            io.github.huanmen.timetable.education.HomeworkReminderScheduler.activate(context, account)
        }

        LaunchedEffect(preferences.dailyAgenda, loadedPreferences != null, academicPluginInstalled) {
            if (loadedPreferences != null) io.github.huanmen.timetable.reminder.DailyAgendaScheduler.reschedule(context, preferences.dailyAgenda)
        }

        LaunchedEffect(
            preferences.remindersEnabled,
            preferences.reminderMinutes,
            preferences.reminderDisplayMode,
            preferences.courseReminderOverrides,
            preferences.courseReminderMessages,
            preferences.remindOnHolidays,
            demoScheduleState.importedSchedule,
            currentTermSchedule?.state,
            reminderDay,
        ) {
            val reminderSemester = Semester.forReminders(timetableRepository.semesters(), LocalDate.now())
            val reminderSchedule = reminderSemester?.let { timetableRepository.importedSchedule(it, school.periods) }
            currentTermSchedule = reminderSchedule
            CourseReminderScheduler.reschedule(
                context = context,
                schedule = reminderSchedule,
                enabled = preferences.remindersEnabled,
                minutesBefore = preferences.reminderMinutes,
                displayMode = preferences.reminderDisplayMode,
                courseOverrides = preferences.courseReminderOverrides,
                courseMessages = preferences.courseReminderMessages,
                remindOnHolidays = preferences.remindOnHolidays,
            )
        }

        LaunchedEffect(launchRequestId, loadedPreferences, openTodayOnStart) {
            val loaded = loadedPreferences
            if (openTodayOnStart && loaded != null && !todayLaunchHandled) {
                todayLaunchHandled = true; current = TopDestination.Today; secondaryPage = SecondaryPage.NONE
            }
            else if (current == null && loaded != null) current = loaded.startDestination()
        }
        var pluginLaunchHandled by remember(launchRequestId) { mutableStateOf(false) }
        LaunchedEffect(launchRequestId, openPluginOnStart, loadedPreferences) {
            if (openPluginOnStart != null && loadedPreferences != null && !pluginLaunchHandled &&
                PluginRegistry.plugins.any { it.descriptor.id == openPluginOnStart && it.installedVersion(context) > 0 }) {
                pluginLaunchHandled = true
                current = TopDestination.Mine
                openPluginId = openPluginOnStart
                secondaryPage = SecondaryPage.PLUGIN
            }
        }
        LaunchedEffect(launchRequestId,openCalendarOnStart, loadedPreferences) {
            if (openCalendarOnStart != null && loadedPreferences != null && !calendarLaunchHandled && runCatching {LocalDate.parse(openCalendarOnStart)}.isSuccess) {
                calendarLaunchHandled = true
                calendarOpenDate = openCalendarOnStart
                current = TopDestination.Calendar; secondaryPage = SecondaryPage.NONE
            }
        }

        LaunchedEffect(current) {
            when (current) {
                TopDestination.Today -> preferencesStore.setLastDestination(HomeView.TODAY)
                TopDestination.Week -> preferencesStore.setLastDestination(HomeView.WEEK)
                TopDestination.Calendar -> preferencesStore.setLastDestination(HomeView.CALENDAR)
                else -> Unit
            }
        }

        LaunchedEffect(visualTransitionToken) {
            if (visualTransitionToken == 0) return@LaunchedEffect
            val token = visualTransitionToken
            delay(260)
            if (visualTransitionToken == token) suspendVisualEffects = false
        }

        val pauseVisualEffects = {
            suspendVisualEffects = true
            visualTransitionToken += 1
        }

        val saveCourseEdit: (DemoOccurrence, CourseEditDraft) -> Unit = { occurrence, draft ->
            scope.launch {
                runCatching {
                    val semesterId = activeSemesterId ?: occurrence.course.semesterId
                    val state = timetableRepository.state(semesterId)
                    val course = state.courses.firstOrNull { it.id == occurrence.course.id }
                        ?: error("这门课程不在本地课表中")
                    val previousMeeting = state.meetings.firstOrNull { it.id == occurrence.meetingId }
                        ?: state.meetings.firstOrNull {
                            it.courseId == occurrence.course.id &&
                                it.weekday == occurrence.weekday &&
                                it.periodStart == occurrence.periodStart &&
                                it.periodEnd == occurrence.periodEnd
                        }
                    val slots = draft.weeklySlots.ifEmpty { listOf(io.github.huanmen.timetable.feature.timetable.WeeklySlotDraft(draft.weekday, draft.periodStart, draft.periodEnd)) }
                    val meetings = slots.map { slot ->
                        val source = state.meetings.firstOrNull { it.id == slot.sourceMeetingId }
                        CourseMeeting(
                            id = CourseMeeting.stableId(course.id, slot.weekday, slot.periodStart, slot.periodEnd),
                            courseId = course.id,
                            weekday = slot.weekday,
                            periodStart = slot.periodStart,
                            periodEnd = slot.periodEnd,
                            weekRule = WeekRule.of(slot.weeks.ifEmpty { draft.weeks }, "自定义周次"),
                            teacher = if (source != null && draft.teacher == occurrence.teacher) source.teacher else draft.teacher.trim().ifEmpty { null },
                            room = if (source != null && draft.room == occurrence.room) source.room else draft.room.trim().ifEmpty { null },
                            sourceType = previousMeeting?.sourceType ?: SourceType.MANUAL,
                            overrideMask = (previousMeeting?.overrideMask ?: emptySet()) + setOf(MeetingField.TEACHER, MeetingField.ROOM, MeetingField.WEEKS),
                        )
                    }
                    timetableRepository.replaceCourseMeetings(course.copy(name = draft.name.trim(), color = draft.color), meetings,
                        location = draft.location.takeIf { it != occurrence.location },
                        overwriteConflicts = draft.overwriteConflicts,
                        locations = if (draft.location == occurrence.location) {
                            val bindings = timetableRepository.placeBindings(semesterId)
                            slots.mapNotNull { slot ->
                                bindings[slot.sourceMeetingId]?.let { binding ->
                                    CourseMeeting.stableId(course.id, slot.weekday, slot.periodStart, slot.periodEnd) to binding
                                }
                            }.toMap()
                        } else emptyMap())
                    refreshSchedule(semesterId)
                    snackbarHostState.showSnackbar("课程已保存")
                }.onFailure { error ->
                    snackbarHostState.showSnackbar(error.message ?: "课程保存失败")
                }
            }
        }

        LaunchedEffect(backgroundImageStore) {
            refreshBackgrounds()
        }

        val deleteCourse: (DemoOccurrence) -> Unit = { occurrence ->
            scope.launch {
                runCatching {
                    timetableRepository.deleteCourse(occurrence.course.id)
                    activeSemesterId?.let { refreshSchedule(it) }
                    snackbarHostState.showSnackbar("课程已删除")
                }.onFailure { error ->
                    snackbarHostState.showSnackbar(error.message ?: "课程删除失败")
                }
            }
        }

        val addCourse: (CourseEditDraft) -> Unit = { draft ->
            scope.launch {
                runCatching {
                    val semesterId = activeSemesterId ?: error("请先导入课表后再添加课程")
                    val courseId = "manual:$semesterId:${UUID.randomUUID()}"
                    val course = Course(
                        id = courseId,
                        semesterId = semesterId,
                        sourceType = SourceType.MANUAL,
                        sourceKey = courseId,
                        name = draft.name.trim(),
                        color = draft.color,
                    )
                    val meetings = (draft.weeklySlots.ifEmpty { listOf(io.github.huanmen.timetable.feature.timetable.WeeklySlotDraft(draft.weekday, draft.periodStart, draft.periodEnd)) }).map { slot ->
                        CourseMeeting(
                            id = CourseMeeting.stableId(courseId, slot.weekday, slot.periodStart, slot.periodEnd), courseId = courseId,
                            weekday = slot.weekday, periodStart = slot.periodStart, periodEnd = slot.periodEnd,
                            weekRule = WeekRule.of(slot.weeks.ifEmpty { draft.weeks }, "自定义周次"), teacher = draft.teacher.trim().ifEmpty { null }, room = draft.room.trim().ifEmpty { null },
                            sourceType = SourceType.MANUAL, overrideMask = setOf(MeetingField.TEACHER, MeetingField.ROOM, MeetingField.WEEKS),
                        )
                    }
                    timetableRepository.replaceCourseMeetings(course, meetings, draft.location, overwriteConflicts = draft.overwriteConflicts)
                    refreshSchedule(semesterId)
                    snackbarHostState.showSnackbar("课程已添加")
                }.onFailure { error ->
                    snackbarHostState.showSnackbar(error.message ?: "课程添加失败")
                }
            }
        }

        val saveActivity: (ActivityEditDraft, List<String>) -> Unit = { draft, removeMeetingIds ->
            scope.launch {
                runCatching {
                    val semesterId = if (draft.memoTime != null) "calendar" else activeSemesterId ?: "calendar"
                    val activity = ScheduleActivity(
                        id = draft.id?.takeIf { it.isNotBlank() } ?: "activity:$semesterId:${UUID.randomUUID()}",
                        semesterId = semesterId,
                        name = draft.name.trim(),
                        note = draft.note.trim(),
                        timeText = "",
                        kind = draft.kind,
                        color = draft.color,
                        weekday = draft.weekday.takeIf { draft.kind == ActivityKind.PERIOD },
                        periodStart = draft.periodStart.takeIf { draft.kind == ActivityKind.PERIOD },
                        periodEnd = draft.periodEnd.takeIf { draft.kind == ActivityKind.PERIOD },
                        weeks = if (draft.kind == ActivityKind.PERIOD) draft.weeks else emptyList(),
                        startDate = draft.startDate.takeIf { draft.kind == ActivityKind.DAY },
                        endDate = draft.endDate.takeIf { draft.kind == ActivityKind.DAY },
                        sessions = draft.sessions,
                        memoTime = draft.memoTime,
                        calendarTimetable = false,
                    )
                    timetableRepository.saveActivityWithCoverage(activity, removeMeetingIds)
                    calendarMemos = timetableRepository.activities("calendar")
                    activeSemesterId?.let { refreshSchedule(it) }
                    snackbarHostState.showSnackbar(
                        if (removeMeetingIds.isEmpty()) "活动已保存" else "活动已保存，冲突课次已暂时隐藏",
                    )
                }.onFailure { error ->
                    snackbarHostState.showSnackbar(error.message ?: "活动保存失败")
                }
            }
        }

        val deleteActivity: (String, Boolean) -> Unit = { activityId, restore ->
            scope.launch {
                runCatching {
                    if (activityId.startsWith("calendar-event:")) {
                        val semesterId = activeSemesterId ?: error("当前学期不可用")
                        val eventId = activityId.removePrefix("calendar-event:$semesterId:")
                        context.getSharedPreferences("calendar-inclusion", Context.MODE_PRIVATE)
                            .edit().putBoolean("event:$eventId", false).apply()
                    }
                    timetableRepository.deleteActivity(activityId, restore)
                    calendarMemos = timetableRepository.activities("calendar")
                    activeSemesterId?.let { refreshSchedule(it) }
                    snackbarHostState.showSnackbar(if (activityId.startsWith("calendar-event:")) "校历安排已从课表隐藏" else "活动已删除")
                }.onFailure { error ->
                    snackbarHostState.showSnackbar(error.message ?: "活动删除失败")
                }
            }
        }

        val destination = current ?: loadedPreferences?.startDestination() ?: TopDestination.Today
        val showingSecondaryPage = secondaryPage != SecondaryPage.NONE
        val glassSettings = LocalGlassSettings.current

        fun navigate(page: SecondaryPage, plugin: String? = null) {
            // 插件之间也会互相跳转，返回时要回到原来那个插件。
            val from = if (secondaryPage == SecondaryPage.PLUGIN) "${secondaryPage.name}:$openPluginId" else secondaryPage.name
            val to = if (page == SecondaryPage.PLUGIN) "${page.name}:$plugin" else page.name
            if (secondaryPage != SecondaryPage.NONE && from != to) secondaryParents = secondaryParents + from
            if (destination == TopDestination.Mine && secondaryPage == SecondaryPage.NONE) {
                savedSettingsItemIndex = settingsListState.firstVisibleItemIndex
                savedSettingsItemOffset = settingsListState.firstVisibleItemScrollOffset
            }
            if (page == SecondaryPage.PLUGIN) openPluginId = plugin
            secondaryPage = page
        }
        val openSecondaryPage: (SecondaryPage) -> Unit = { navigate(it) }
        val closeSecondaryPage = {
            if (destination == TopDestination.Mine) settingsRestorePending = true
            val parent = secondaryParents.lastOrNull()
            if (parent != null && ':' in parent) openPluginId = parent.substringAfter(':')
            secondaryPage = parent?.let { SecondaryPage.valueOf(it.substringBefore(':')) } ?: SecondaryPage.NONE
            secondaryParents = secondaryParents.dropLast(1)
        }
        val requireEducationAccount = io.github.huanmen.timetable.education.rememberEducationAccountGate(
            configured = savedCredentials?.configured == true,
            onConfigure = {
                openSecondaryPage(SecondaryPage.EDUCATION_ACCOUNT)
            },
        )
        fun openAppPage(page: AppPage) { when (page) {
            AppPage.GRADES, AppPage.CREDITS -> {
                val tab = if (page == AppPage.GRADES) StudyTab.GRADES else StudyTab.CREDITS
                if (tab in school.studyTabs) requireEducationAccount { studyInitialTab = tab; navigate(SecondaryPage.STUDY) }
            }
            AppPage.HOMEWORK -> if (school.homework != null) requireEducationAccount { navigate(SecondaryPage.HOMEWORK) }
            AppPage.CALENDAR -> navigate(SecondaryPage.ACADEMIC_CALENDAR)
            AppPage.PUBLIC_EVENTS -> navigate(SecondaryPage.ACADEMIC_HUB)
            AppPage.ACTIVITIES -> navigate(SecondaryPage.ACTIVITY_MANAGEMENT)
            AppPage.CAMPUS_MAP -> if (school.map != null) navigate(SecondaryPage.CAMPUS_MAP)
            AppPage.SCHOOL_ACCOUNT -> navigate(SecondaryPage.EDUCATION_ACCOUNT)
        } }
        val openPlugin: (io.github.huanmen.timetable.plugin.PluginController) -> Unit = { plugin ->
            when (val entry = plugin.entry) {
                is PluginEntry.Screen -> navigate(SecondaryPage.PLUGIN, plugin.descriptor.id)
                is PluginEntry.HostPage -> openAppPage(entry.page)
            }
        }
        val pluginHost = object : PluginHost {
            override val schedule get() = demoScheduleState.importedSchedule
            override fun close() = closeSecondaryPage()
            override fun open(page: AppPage) = openAppPage(page)
            override suspend fun saveActivity(activity: ScheduleActivity) {
                timetableRepository.saveActivityWithCoverage(activity, emptyList())
                calendarMemos = timetableRepository.activities("calendar")
            }
            override suspend fun deleteActivity(id: String) {
                timetableRepository.deleteActivity(id, restoreCourses = true)
                calendarMemos = timetableRepository.activities("calendar")
            }
        }
        val schoolChecks = remember(context) { AndroidSchoolChecks(context) }
        val schoolCheckSettings by schoolChecks.settings.collectAsStateWithLifecycle(SchoolCheckSettings())
        val campusAccess = remember(context) { CampusNetwork(context) }
        val campusSummary by remember(context) { context.campus?.summary ?: flowOf("") }.collectAsStateWithLifecycle("")
        val campusHost = CampusHost(
            access = campusAccess,
            openSettings = { upcomingChangesDialog = false; openSecondaryPage(SecondaryPage.CAMPUS_NETWORK) },
        )
        fun showCurrentChanges(alreadyChecked: Boolean) {
            scope.launch {
                val term = Semester.forReminders(timetableRepository.semesters(), LocalDate.now())
                if (term == null) snackbarHostState.showSnackbar("请先导入当前学期课表")
                else {
                    currentTermSchedule = timetableRepository.importedSchedule(term, school.periods)
                    upcomingChangesAlreadyChecked = alreadyChecked; upcomingChangesDialog = true
                }
            }
        }
        val openCurrentChanges = { showCurrentChanges(alreadyChecked = false) }
        // 从通知进来：检查已经做完，直接显示本机记录，不再接入校园网。
        var changesLaunchHandled by remember(launchRequestId) { mutableStateOf(false) }
        LaunchedEffect(launchRequestId, openChangesOnStart) {
            if (openChangesOnStart && !changesLaunchHandled) {
                changesLaunchHandled = true
                showCurrentChanges(alreadyChecked = true)
            }
        }
        LaunchedEffect(secondaryPage, savedCredentials, upcomingChangesDialog) {
            if (savedCredentials?.configured != true && (secondaryPage in setOf(SecondaryPage.STUDY, SecondaryPage.HOMEWORK) || upcomingChangesDialog && !upcomingChangesAlreadyChecked)) {
                upcomingChangesDialog = false
                if (secondaryPage in setOf(SecondaryPage.STUDY, SecondaryPage.HOMEWORK)) closeSecondaryPage()
                requireEducationAccount { }
            }
        }
        LaunchedEffect(destination, secondaryPage, settingsRestorePending) {
            if (destination == TopDestination.Mine && secondaryPage == SecondaryPage.NONE && settingsRestorePending) {
                withFrameNanos { }
                settingsListState.scrollToItem(savedSettingsItemIndex, savedSettingsItemOffset)
                settingsRestorePending = false
            }
        }

        LaunchedEffect(firstFrameReported) {
            if (!firstFrameReported || permissionHistory.getBoolean("requested",false)) return@LaunchedEffect
            val missing = buildList {
                if (school.map != null && context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationAllowed) add(Manifest.permission.POST_NOTIFICATIONS)
            }
            permissionHistory.edit().putBoolean("requested",true).apply()
            if (missing.isNotEmpty()) startupPermissions.launch(missing.toTypedArray())
        }

        BackHandler(enabled = showingSecondaryPage && secondaryPage != SecondaryPage.SCHOOL_IMPORT) {
            when (secondaryPage) {
                SecondaryPage.SEMESTER_SCHEDULE -> closeSecondaryPage()
                SecondaryPage.COURSE_COLORS -> secondaryPage = SecondaryPage.PERSONALIZATION
                SecondaryPage.BACKGROUND_CROP -> cropImagePath?.let { path ->
                    backgroundImageStore.discardCandidate(path)
                    cropImagePath = null
                    secondaryPage = SecondaryPage.PERSONALIZATION
                } ?: run { secondaryPage = SecondaryPage.PERSONALIZATION }
                else -> closeSecondaryPage()
            }
        }
        BackHandler(enabled = !showingSecondaryPage && transientParentDestination != null) {
            current = transientParentDestination
            transientParentDestination = null
        }

        var backdropColor by remember { mutableStateOf<Color?>(null) }
        val initialPageNeedsWebFrame = (destination == TopDestination.Calendar && !showingSecondaryPage) ||
            secondaryPage == SecondaryPage.ACADEMIC_CALENDAR
        LaunchedEffect(localScheduleLoaded, calendarMemosLoaded, backdropColor, initialPageNeedsWebFrame, calendarContentReady) {
            if (!firstFrameReported && localScheduleLoaded && calendarMemosLoaded && backdropColor != null &&
                (!initialPageNeedsWebFrame || calendarContentReady)) {
                firstFrameReported = true
                onReadyToDraw()
            }
        }
        GlassBackdropHost(
            backdropColor = backdropColor,
            background = {
                PageBackground(
                    preferences = loadedPreferences,
                    preparedImage = preparedAppearance?.background,
                    darkTheme = darkTheme,
                    reduceMotion = glassSettings.reduceMotion,
                    // Scroll and page-change flags flip constantly; reading them here
                    // would recompose this whole host on every scroll start and stop.
                    motionPaused = { showingSecondaryPage || suspendVisualEffects || scrollingVisualEffects },
                    importedImagePaths = importedBackgrounds.map { it.path },
                    onBackdropColor = { backdropColor = it },
                )
            },
            // Avoid backdrop capture competing with lists and page transitions.
            effectsSuspended = { showingSecondaryPage || destination == TopDestination.Mine || suspendVisualEffects || scrollingVisualEffects },
            content = {
            Scaffold(
                modifier = Modifier.nestedScroll(visualScrollObserver),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0),
                snackbarHost = { TimetableSnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!showingSecondaryPage && !coverBottomBar && !imeVisible) {
                        GlassDock(destination, openPlugin) { dest ->
                            if (dest == destination && secondaryPage == SecondaryPage.NONE) return@GlassDock
                            pauseVisualEffects()
                            transientParentDestination = null
                            if (dest == TopDestination.Week) weekResetRequest += 1
                            if (dest == TopDestination.Today) {
                                demoScheduleState.selectedDay = demoScheduleState.todayWeekday
                            }
                            current = dest
                            secondaryPage = SecondaryPage.NONE
                            secondaryParents = emptyList()
                        }
                    }
                },
            ) { padding ->
                Box(
                    Modifier
                        .fillMaxSize()
                        // Let the background host remain visible behind pages;
                        // an opaque fill here hides the selected image/scene.
                        .background(Color.Transparent)
                        .padding(padding),
                ) {
                    if (loadedPreferences != null) {
                    val requestedPage = PageKey(destination, if (showingSecondaryPage) secondaryPage else if (destination == TopDestination.Calendar) SecondaryPage.ACADEMIC_CALENDAR else SecondaryPage.NONE,
                        openPluginId.takeIf { secondaryPage == SecondaryPage.PLUGIN })
                    // Every calendar entrance reuses the same loaded WebView and navigation state.
                    val pageKey = if (requestedPage.secondary == SecondaryPage.ACADEMIC_CALENDAR)
                        PageKey(TopDestination.Calendar, SecondaryPage.ACADEMIC_CALENDAR) else requestedPage
                    lateinit var pageContent: @Composable (PageKey) -> Unit
                    val hostedPage: @Composable (PageKey) -> Unit = { page ->
                        CompositionLocalProvider(
                            LocalCampusHost provides campusHost,
                            LocalPeriods provides (demoScheduleState.importedSchedule?.periods ?: school.periods),
                            LocalCampusMap provides school.map,
                        ) { pageContent(page) }
                    }
                    pageContent = { page ->
                        if (page.secondary != SecondaryPage.NONE) {
                            when (page.secondary) {
                            SecondaryPage.COURSE_TOOLS -> io.github.huanmen.timetable.education.CourseImportToolsScreen(
                                onBack = { closeSecondaryPage() },
                                onImport = { importReturnPage = ImportReturnPage.COURSE_TOOLS; secondaryPage = SecondaryPage.SCHOOL_IMPORT },
                                onCheckChanges = { requireEducationAccount { openCurrentChanges() } },
                                canCheckChanges = activeSemester != null,
                            )
                            SecondaryPage.COURSE_COLORS -> CourseColorSettingsScreen(
                                presetColors = preferences.coursePresetColors,
                                onColorsChange = { values ->
                                    scope.launch { preferencesStore.setCoursePresetColors(values) }
                                },
                                courses = demoScheduleState.importedSchedule?.state?.courses.orEmpty().sortedBy { it.name },
                                onCourseColorChange = { courseId, value ->
                                    scope.launch {
                                        runCatching {
                                            val semesterId = activeSemesterId ?: error("请先选择学期")
                                            val course = timetableRepository.state(semesterId).courses.first { it.id == courseId }
                                            timetableRepository.updateCourseAndMeeting(course.copy(color = value), null, null)
                                            refreshSchedule(semesterId)
                                        }.onFailure { error -> snackbarHostState.showSnackbar(error.message ?: "课程颜色保存失败") }
                                    }
                                },
                                onBack = { secondaryPage = SecondaryPage.PERSONALIZATION },
                            )

                            SecondaryPage.DAY_DETAIL -> DayScheduleScreen(
                                reminderState = courseReminderState,
                                onSaveReminder = saveReminder,
                                scheduleState = demoScheduleState,
                                week = dayDetailWeek,
                                day = dayDetailDay,
                                coursePresetColors = preferences.coursePresetColors,
                                onOpenCalendar = { date ->
                                    calendarOpenDate = date.toString()
                                    openSecondaryPage(SecondaryPage.ACADEMIC_CALENDAR)
                                },
                                onBack = { closeSecondaryPage() },
                            )

                            SecondaryPage.CAMPUS_NETWORK -> checkNotNull(context.campus).Settings { closeSecondaryPage() }
                            SecondaryPage.SCHOOL_CHECKS -> SchoolChecksScreen(schoolChecks, school.campusProbe != null, onBack = { closeSecondaryPage() })
                            SecondaryPage.REMINDER_SETTINGS -> ReminderSettingsScreen(
                                pluginSources = PluginRegistry.plugins.filter {
                                    it.installedVersion(context) > 0 && it.descriptor.reminderKinds.isNotEmpty()
                                }.map { io.github.huanmen.timetable.feature.settings.ReminderPluginSource(it.descriptor.id, it.descriptor.name, it.descriptor.reminderKinds) },
                                homeworkOptions = { io.github.huanmen.timetable.education.HomeworkReminderSettings() },
                                onPreviewPluginReminder = { id, options ->
                                    val name = PluginRegistry.plugins.first { it.descriptor.id == id }.descriptor.name
                                    TimetableNotifications.notifyDailyAgenda(context, "其他事项提醒预览", "$name · 安排与资料更新", options.displayMode)
                                },
                                onPluginMarket = { openSecondaryPage(SecondaryPage.PLUGIN_MARKET) },
                                dailyAgenda = preferences.dailyAgenda,
                                onDailyAgendaChange = { settings ->
                                    if (settings.enabled && !TimetableNotifications.canPost(context) && Build.VERSION.SDK_INT >= 33) {
                                        pendingReminderAction = ReminderPermissionAction(dailyAgenda = settings)
                                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else scope.launch { preferencesStore.setDailyAgenda(settings) }
                                },
                                onPreviewDailyAgenda = {
                                    scope.launch {
                                        val sent = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            io.github.huanmen.timetable.reminder.DailyAgendaScheduler.preview(context, preferences.dailyAgenda)
                                        }
                                        snackbarHostState.showSnackbar(if (sent) "其他事项通知已发送" else "请先允许通知权限")
                                    }
                                },
                                state = courseReminderState,
                                courses = currentTermSchedule?.state?.courses.orEmpty(),
                                semesterLabel = currentTermSchedule?.semester?.name ?: "尚未导入当前学期课表",
                                onBack = { closeSecondaryPage() },
                                onSaveCourseReminder = saveReminder,
                                testState = reminderTestState,
                                onTestReminder = { testReminderMode(preferences.reminderDisplayMode) },
                                onSystemReminderSettings = {
                                    retestReminderOnResume = true
                                    runCatching { context.startActivity(TimetableNotifications.reminderSettingsIntent(context, preferences.reminderDisplayMode)) }
                                        .onFailure {
                                            retestReminderOnResume = false
                                            scope.launch { snackbarHostState.showSnackbar("无法打开系统设置，请在手机设置中开启课程表通知") }
                                        }
                                },
                                onReminderDisplayModeChange = { mode -> testReminderMode(mode, saveMode = true) },
                                onRemindOnHolidaysChange = { value -> scope.launch { preferencesStore.setRemindOnHolidays(value) } },
                                onRemindersEnabledChange = { value ->
                                    if (value && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !TimetableNotifications.canPost(context)) {
                                        if (pendingReminderAction == null) {
                                            pendingReminderAction = ReminderPermissionAction()
                                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    } else {
                                        scope.launch { preferencesStore.setRemindersEnabled(value) }
                                    }
                                },
                                onReminderMinutesChange = { minutes ->
                                    scope.launch { preferencesStore.setReminderMinutes(minutes) }
                                },
                            )

                            SecondaryPage.PRIVACY_ABOUT -> PrivacyAboutScreen(
                                repository = HOST_REPOSITORY,
                                sections = hostPrivacy,
                                onBack = { closeSecondaryPage() },
                            )

                            SecondaryPage.PLUGIN -> androidx.compose.runtime.key(page.plugin) {
                                // 更新 App 后恢复的页面，可能属于已经取消的插件。
                                val plugin = PluginRegistry.plugins.find { it.descriptor.id == page.plugin }
                                if (plugin != null) (plugin.entry as PluginEntry.Screen).content(pluginHost)
                                else LaunchedEffect(Unit) { closeSecondaryPage() }
                            }

                            SecondaryPage.PLUGIN_MARKET -> PluginMarketScreen(
                                onBack = { closeSecondaryPage() },
                                onOpen = openPlugin,
                            )
                            SecondaryPage.STUDY -> StudyScreen(
                                initialTab = studyInitialTab,
                                school = school,
                                account = savedCredentials,
                                onBack = { closeSecondaryPage() },
                                onConfigureAccount = { openSecondaryPage(SecondaryPage.EDUCATION_ACCOUNT) },
                            )
                            SecondaryPage.HOMEWORK -> io.github.huanmen.timetable.education.HomeworkScreen(
                                reader = checkNotNull(school.homework),
                                account = savedCredentials,
                                onBack = { closeSecondaryPage() },
                                onConfigureAccount = { openSecondaryPage(SecondaryPage.EDUCATION_ACCOUNT) },
                            )
                            SecondaryPage.ACADEMIC_HUB, SecondaryPage.ACADEMIC_CALENDAR -> io.github.huanmen.timetable.education.AcademicHubScreen(
                                onPluginMarket = { openSecondaryPage(SecondaryPage.PLUGIN_MARKET) },
                                initialTab = if (page.secondary == SecondaryPage.ACADEMIC_CALENDAR) "calendar" else "competitions",
                                academicDays = demoScheduleState.importedSchedule?.academicDays.orEmpty(),
                                initialCalendarDate = calendarOpenDate.takeIf { page.secondary == SecondaryPage.ACADEMIC_CALENDAR },
                                onCalendarDateConsumed = { calendarOpenDate = null },
                                rootPage = destination == TopDestination.Calendar && secondaryPage == SecondaryPage.NONE,
                                active = pageKey == page,
                                onContentReady = { if (page.secondary == SecondaryPage.ACADEMIC_CALENDAR) calendarContentReady = true },
                                semesterLabel = activeSemester?.name ?: "尚未导入课表",
                                onSchoolCalendar = { openSecondaryPage(SecondaryPage.SEMESTER_SCHEDULE) },
                                onActivityManagement = { openSecondaryPage(SecondaryPage.ACTIVITY_MANAGEMENT) },
                                activities = (demoScheduleState.activities() + calendarMemos).distinctBy { it.id },
                                semester = activeSemester,
                                periods = demoScheduleState.importedSchedule?.periods ?: school.periods,
                                activityPresetColors = preferences.coursePresetColors,
                                onCoverBottomBar = { coverBottomBar = it },
                                onSaveActivity = { draft ->
                                    saveActivity(draft, emptyList())
                                },
                                onDeleteActivity = { id -> deleteActivity(id, true) },
                                onBack = { closeSecondaryPage() },
                                onEvents = { entries ->
                                    // User-confirmed events are calendar-only, including old opt-ins.
                                    if (academicPluginInstalled) timetableRepository.semesters().forEach { semester ->
                                        timetableRepository.activities(semester.id).filter { it.id.startsWith("academic:${semester.id}:") }
                                            .forEach { timetableRepository.deleteActivity(it.id, restoreCourses = true) }
                                    }
                                    activeSemesterId?.let { refreshSchedule(it) }
                                },
                            )
                            SecondaryPage.ANNOUNCEMENTS -> AnnouncementScreen(
                                store = announcementStore,
                                onBack = { closeSecondaryPage() },
                                onUpdate = { openAnnouncementUpdate(it) },
                            )

                            SecondaryPage.PERSONALIZATION -> PersonalizationScreen(
                                themeMode = preferences.themeMode,
                                palette = preferences.palette,
                                onPaletteChange = { palette -> scope.launch { preferencesStore.setPalette(palette) } },
                                backgroundCarouselEnabled = preferences.backgroundCarouselEnabled,
                                backgroundCarouselIntervalSeconds = preferences.backgroundCarouselIntervalSeconds,
                                personalizationScrollState = personalizationScrollState,
                                onThemeModeChange = { mode ->
                                    scope.launch { preferencesStore.setThemeMode(mode) }
                                },
                                glassQuality = preferences.glassQuality,
                                onGlassQualityChange = { quality ->
                                    scope.launch { preferencesStore.setGlassQuality(quality) }
                                },
                                functionalAlpha = preferences.functionalAlpha,
                                functionalBlur = preferences.functionalBlur,
                                contentAlpha = preferences.contentAlpha,
                                contentBlur = preferences.contentBlur,
                                widgetBackgroundAlpha = preferences.widgetBackgroundAlpha,
                                glassWidgetBackgroundAlpha = preferences.glassWidgetBackgroundAlpha,
                                onWidgetBackgroundAlphaChange = { value, glass ->
                                    scope.launch {
                                        preferencesStore.setWidgetBackgroundAlpha(value, glass)
                                        TodayWidgetProvider.requestUpdate(context)
                                    }
                                },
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
                                onResetFunctionalGlassParameters = {
                                    scope.launch { preferencesStore.resetFunctionalGlassParameters() }
                                },
                                onResetContentGlassParameters = {
                                    scope.launch { preferencesStore.resetContentGlassParameters() }
                                },
                                backgroundSource = preferences.backgroundSource,
                                backgroundMotion = preferences.backgroundMotion,
                                importedBackgrounds = importedBackgrounds,
                                selectedBackgroundPath = preferences.backgroundImagePath,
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
                                onBackgroundCarouselEnabledChange = { enabled ->
                                    scope.launch { preferencesStore.setBackgroundCarouselEnabled(enabled) }
                                },
                                onBackgroundCarouselIntervalSecondsChange = { seconds ->
                                    scope.launch { preferencesStore.setBackgroundCarouselIntervalSeconds(seconds) }
                                },
                                onBackgroundImageSelect = { path ->
                                    scope.launch {
                                        preferencesStore.setBackgroundImage(
                                            path,
                                            preferences.backgroundPositionX,
                                            preferences.backgroundPositionY,
                                        )
                                    }
                                },
                                onBackgroundImageDelete = { path ->
                                    scope.launch {
                                        runCatching {
                                            withContext(Dispatchers.IO) {
                                                backgroundImageStore.deleteImportedImage(path)
                                            }
                                            preferencesStore.clearBackgroundImage(path)
                                        }.onSuccess {
                                            refreshBackgrounds()
                                            snackbarHostState.showSnackbar("背景图片已删除")
                                        }.onFailure { error ->
                                            snackbarHostState.showSnackbar(error.message ?: "无法删除背景图片")
                                        }
                                    }
                                },
                                onChooseBackgroundImage = {
                                    photoPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                                },
                                presetColors = preferences.coursePresetColors,
                                textPrimaryColor = preferences.textPrimaryColor,
                                textSecondaryColor = preferences.textSecondaryColor,
                                textTertiaryColor = preferences.textTertiaryColor,
                                onTextPrimaryColorChange = { color -> scope.launch { preferencesStore.setTextPrimaryColor(color) } },
                                onTextSecondaryColorChange = { color -> scope.launch { preferencesStore.setTextSecondaryColor(color) } },
                                onTextTertiaryColorChange = { color -> scope.launch { preferencesStore.setTextTertiaryColor(color) } },
                                onPresetColorsChange = { values ->
                                    scope.launch { preferencesStore.setCoursePresetColors(values) }
                                },
                                onEditCurrentCourseColors = { secondaryPage = SecondaryPage.COURSE_COLORS },
                                onBack = { closeSecondaryPage() },
                            )

                            SecondaryPage.ACTIVITY_MANAGEMENT -> {
                                val term = activeSemester ?: demoScheduleState.importedSchedule?.semester ?: importedSemesters.firstOrNull()
                                val managedActivities = (demoScheduleState.activities() + calendarMemos).distinctBy { it.id }
                                var editingId by remember { mutableStateOf<String?>(null) }
                                var addingDate by remember { mutableStateOf<LocalDate?>(null) }
                                val editorVisible = pageKey == page && (editingId != null || addingDate != null)
                                DisposableEffect(editorVisible) {
                                    coverBottomBar = editorVisible
                                    onDispose { coverBottomBar = false }
                                }
                                io.github.huanmen.timetable.feature.settings.ActivityManagementScreen(
                                    activities = managedActivities, semester = term, semesterOptions = importedSemesters,
                                    academicDays = demoScheduleState.importedSchedule?.academicDays.orEmpty(),
                                    onBack = { closeSecondaryPage() }, onEdit = { editingId = it }, onAdd = { addingDate = it },
                                    onDelete = { ids -> ids.forEach {deleteActivity(it,true)} },
                                    presetColors = preferences.coursePresetColors,
                                    onColor = { id,color -> managedActivities.firstOrNull {it.id==id}?.let { selected ->
                                        saveActivity(selected.toEditDraft(LocalDate.now().dayOfWeek.value,selected.startDate?:LocalDate.now(),term?.totalWeeks?:20).copy(color=color),emptyList())
                                    } },
                                    activityColor = { Color(android.graphics.Color.parseColor(io.github.huanmen.timetable.feature.timetable.activityColorCss(it))) })
                                val activity = editingId?.let { id -> managedActivities.firstOrNull { it.id == id } }
                                    ?: addingDate?.let { date -> io.github.huanmen.timetable.core.domain.model.ScheduleActivity(
                                        id = "", semesterId = "calendar", name = "", kind = io.github.huanmen.timetable.core.domain.model.ActivityKind.DAY,
                                        startDate = date, endDate = date, color = preferences.coursePresetColors.firstOrNull()) }
                                activity?.let { selected ->
                                    io.github.huanmen.timetable.feature.timetable.ActivityMemoEditor(
                                        title = if (editingId == null) "添加活动" else "编辑活动", editorKey = selected.id.ifBlank { "management-add-$addingDate" },
                                        initial = selected.toEditDraft(LocalDate.now().dayOfWeek.value, selected.startDate ?: LocalDate.now(), term?.totalWeeks ?: 20),
                                        presetColors = preferences.coursePresetColors,
                                        semester = term,
                                        onPreviewReminder={popup,title,detail ->io.github.huanmen.timetable.reminder.activityReminderPreview(context,popup,title,detail)},
                                        onSystemReminderSettings={popup ->io.github.huanmen.timetable.reminder.openActivityReminderSettings(context,popup)},
                                        onBack = { editingId = null; addingDate = null },
                                        onSave = { draft -> saveActivity(draft, emptyList()); editingId = null; addingDate = null },
                                        onDelete = editingId?.let { id -> ({ deleteActivity(id, true); editingId = null }) })
                                }
                            }
                            SecondaryPage.SEMESTER_SCHEDULE -> {
                                // A loaded timetable is authoritative even if
                                // the surrounding settings state has not
                                // finished its first recomposition yet.
                                val semester = activeSemester
                                    ?: activeSemesterId?.let { id -> importedSemesters.firstOrNull { it.id == id } }
                                    ?: demoScheduleState.importedSchedule?.semester
                                    ?: importedSemesters.firstOrNull()
                                val periodScheme = activePeriodScheme
                                    ?: semester?.let { defaultPeriodScheme(it.id) }
                                if (semester != null && periodScheme != null) {
                                    SemesterScheduleSettingsScreen(
                                        schoolCalendar = school.calendar,
                                        semester = semester,
                                        showSemesterTools = activeSemesterId != null,
                                        onViewScheduleChanges = { requireEducationAccount { openCurrentChanges() } },
                                        periodScheme = periodScheme,
                                        academicDays = demoScheduleState.importedSchedule?.academicDays.orEmpty(),
                                        onBack = { closeSecondaryPage() },
                                        calendarMode = true,
                                        onAcademicDaysChange = { updatedSemester, days ->
                                                run {
                                                    timetableRepository.saveCalendar(updatedSemester, days)
                                                    importedSemesters = timetableRepository.semestersWithinImportWindow()
                                                    refreshSchedule(updatedSemester.id)
                                                }
                                        },
                                        onCalendarEventsChange = { events ->
                                            for (target in timetableRepository.semesters()) {
                                                val matching=events.filter { event ->
                                                    val first=event.schoolYear.substringBefore('-').toIntOrNull()
                                                    val spring=event.semesterLabel=="第二学期"
                                                    val eventYear=first?.plus(if(spring)1 else 0)
                                                    eventYear==target.startDate.year && (if(spring) io.github.huanmen.timetable.core.domain.model.Term.SPRING else io.github.huanmen.timetable.core.domain.model.Term.AUTUMN)==target.term
                                                }
                                                io.github.huanmen.timetable.feature.settings.calendarImportEvents(matching).forEach { event ->
                                                    timetableRepository.upsertActivity(event.toCalendarActivity(target.id))
                                                }
                                            }
                                            refreshSchedule(activeSemesterId ?: semester.id)
                                        },
                                        onCalendarEventRemove = { event ->
                                            context.getSharedPreferences("calendar-inclusion", Context.MODE_PRIVATE)
                                                .edit().putBoolean("event:${event.id}", false).apply()
                                            for(target in timetableRepository.semesters())
                                                timetableRepository.hideCalendarActivity("calendar-event:${target.id}:${event.id}")
                                            refreshSchedule(activeSemesterId ?: semester.id)
                                        },
                                        onTimelineDaysChange = { original, replacement ->
                                            fun key(day: io.github.huanmen.timetable.core.domain.calendar.AcademicDay)="${day.date}:${day.kind}"
                                            val oldKeys=original.map(::key).toSet()
                                            for(target in timetableRepository.semesters()) {
                                                val first=io.github.huanmen.timetable.core.domain.calendar.SemesterCalendar.dateOf(target,1,1)
                                                val last=io.github.huanmen.timetable.core.domain.calendar.SemesterCalendar.dateOf(target,target.totalWeeks,7)
                                                if((original+replacement).none { it.date in first..last })continue
                                                val previous=timetableRepository.academicDays(target.id)
                                                if(original.isNotEmpty() && previous.none { key(it) in oldKeys }) continue
                                                val next=previous.filterNot { key(it) in oldKeys } +
                                                    replacement.filter { it.date in first..last }.map { it.copy(semesterId=target.id,id=io.github.huanmen.timetable.core.domain.calendar.AcademicDay.idFor(target.id,it.date)) }
                                                timetableRepository.replaceAcademicDays(target.id,io.github.huanmen.timetable.core.domain.calendar.AcademicDayRanges.normalize(next))
                                            }
                                            refreshSchedule(activeSemesterId ?: semester.id)
                                        },
                                        onCalendarSemesterDetected = { detected, activate ->
                                            val target = ensureCalendarSemester(detected)
                                            if (activate && activeSemesterId != target.id) {
                                                refreshSchedule(target.id)
                                                val settings = timetableRepository.settings()
                                                timetableRepository.updateSettings(settings.copy(activeSemesterId = target.id))
                                            }
                                        },
                                        enrollmentYear = io.github.huanmen.timetable.feature.settings.CourseArrangementProfile.year(context),
                                        onImport = {
                                            importReturnPage = ImportReturnPage.COURSE_ARRANGEMENT
                                            secondaryPage = SecondaryPage.SCHOOL_IMPORT
                                        },
                                        semesterOptions = importedSemesters,
                                        activities = (demoScheduleState.activities() + calendarMemos).distinctBy { it.id },
                                        onOpenCalendar = { date ->
                                            calendarOpenDate = date.toString()
                                            openSecondaryPage(SecondaryPage.ACADEMIC_CALENDAR)
                                        },
                                        importedCourseCount = demoScheduleState.importedSchedule?.state?.courses?.size ?: 0,
                                        importedTeachingWeeks = demoScheduleState.importedSchedule
                                            ?.takeIf { it.semester.id == semester.id }?.state?.importedTeachingWeeks,
                                        onSelectSemester = { selected ->
                                            scope.launch {
                                                runCatching {
                                                    refreshSchedule(selected.id)
                                                    val settings = timetableRepository.settings()
                                                    timetableRepository.updateSettings(settings.copy(activeSemesterId = selected.id))
                                                }.onFailure { snackbarHostState.showSnackbar(it.message ?: "切换学期失败") }
                                            }
                                        },
                                        onSave = { updatedSemester, updatedScheme, days ->
                                            scope.launch {
                                                runCatching {
                                                    timetableRepository.upsertSemester(updatedSemester)
                                                    timetableRepository.upsertPeriodScheme(updatedScheme)
                                                    timetableRepository.replaceAcademicDays(updatedSemester.id, days)
                                                    importedSemesters = timetableRepository.semestersWithinImportWindow()
                                                    refreshSchedule(updatedSemester.id)
                                                    closeSecondaryPage()
                                                    snackbarHostState.showSnackbar("学期与校历已保存")
                                                }.onFailure { error ->
                                                    snackbarHostState.showSnackbar(error.message ?: "学期与校历保存失败")
                                                }
                                            }
                                        },
                                    )
                                } else {
                                    io.github.huanmen.timetable.feature.settings.CourseArrangementWelcome(
                                        onBack = { closeSecondaryPage() },
                                        onImport = { importReturnPage = ImportReturnPage.COURSE_ARRANGEMENT; secondaryPage = SecondaryPage.SCHOOL_IMPORT },
                                    )
                                }
                            }

                            SecondaryPage.STORAGE -> io.github.huanmen.timetable.storage.StorageSettingsScreen(
                                activeBackground = preferences.backgroundImagePath,
                                onBack = { closeSecondaryPage() },
                                onFilesChanged = { refreshSnapshots(); refreshBackgrounds() },
                                snapshots = snapshots,
                                onShareSnapshot = { record -> snapshotStore.share(record) },
                                onSaveSnapshot = { record ->
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { snapshotStore.saveToGallery(record) }
                                        snackbarHostState.showSnackbar(
                                            if (result.isSuccess) "已保存到相册" else result.exceptionOrNull()?.message ?: "保存到相册失败",
                                        )
                                    }
                                },
                                onDeleteSnapshot = { record -> snapshotStore.remove(record); refreshSnapshots() },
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
                                            runCatching {
                                                val stablePath = backgroundImageStore.finalizeCandidate(path)
                                                preferencesStore.setBackgroundImage(stablePath, position.x, position.y)
                                            }.onSuccess {
                                                refreshBackgrounds()
                                                cropImagePath = null
                                                secondaryPage = SecondaryPage.PERSONALIZATION
                                            }.onFailure { error ->
                                                snackbarHostState.showSnackbar(error.message ?: "无法保存背景图片")
                                            }
                                        }
                                    },
                                )
                            }

                            SecondaryPage.SNAPSHOTS -> SnapshotGalleryScreen(
                                records = snapshots,
                                syncRuns = syncRuns,
                                onBack = { closeSecondaryPage() },
                                onShare = { record -> snapshotStore.share(record) },
                                onSave = { record ->
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { snapshotStore.saveToGallery(record) }
                                        snackbarHostState.showSnackbar(
                                            if (result.isSuccess) "已保存到相册" else result.exceptionOrNull()?.message ?: "保存到相册失败",
                                        )
                                    }
                                },
                                onDelete = { record ->
                                    snapshotStore.remove(record)
                                    refreshSnapshots()
                                },
                                hasSchedule = demoScheduleState.importedSchedule != null,
                                onExportJson = {
                                    demoScheduleState.importedSchedule?.let { schedule ->
                                        scope.launch {
                                            runCatching {
                                                withContext(Dispatchers.IO) { exportStore.writeJson(schedule) }
                                            }.onSuccess { file ->
                                                exportStore.share(file, "application/json")
                                            }.onFailure { error ->
                                                snackbarHostState.showSnackbar(error.message ?: "导出 JSON 失败")
                                            }
                                        }
                                    }
                                },
                                onExportIcs = {
                                    demoScheduleState.importedSchedule?.let { schedule ->
                                        scope.launch {
                                            runCatching {
                                                withContext(Dispatchers.IO) { exportStore.writeIcs(schedule) }
                                            }.onSuccess { file ->
                                                exportStore.share(file, "text/calendar")
                                            }.onFailure { error ->
                                                snackbarHostState.showSnackbar(error.message ?: "导出 ICS 失败")
                                            }
                                        }
                                    }
                                },
                            )

                            SecondaryPage.EDUCATION_ACCOUNT -> io.github.huanmen.timetable.education.EducationAccountScreen(
                                savedCredentials, onBack = { closeSecondaryPage() }, onSave = {
                                    school.accounts.save(it); credentialRevision += 1; closeSecondaryPage()
                                },
                            )
                            SecondaryPage.SCHOOL_IMPORT -> {
                                val checkingChanges = importReturnPage == ImportReturnPage.CHANGES
                                fun leaveImport() {
                                    when (importReturnPage) {
                                        ImportReturnPage.COURSE_ARRANGEMENT -> secondaryPage = SecondaryPage.SEMESTER_SCHEDULE
                                        ImportReturnPage.COURSE_TOOLS -> secondaryPage = SecondaryPage.COURSE_TOOLS
                                        ImportReturnPage.CHANGES, ImportReturnPage.NONE, ImportReturnPage.DIRECT -> closeSecondaryPage()
                                    }
                                    importReturnPage = ImportReturnPage.NONE
                                }
                                suspend fun receiveChanges(candidate: ImportedTimetable) {
                                    runCatching {
                                        val target = requireNotNull(timetableRepository.semesters().filter { timetableRepository.state(it.id).courses.isNotEmpty() }
                                            .maxWithOrNull(compareBy({ it.schoolYear }, { it.term.ordinal })))
                                        val hint = candidate.semesterHint
                                        require(!candidate.hasErrors && hint?.year == target.schoolYear && hint.term == target.term)
                                        val next = io.github.huanmen.timetable.core.domain.schedule.UpcomingScheduleChanges.merge(
                                            target, timetableRepository.state(target.id), candidate.state,
                                            timetableRepository.periodScheme(target.id)?.periods.orEmpty(), java.time.LocalDateTime.now())
                                        io.github.huanmen.timetable.sync.ScheduleChangeInbox(context, target.id).receive(next.exceptions)
                                        leaveImport()
                                        upcomingChangesAlreadyChecked = true
                                        upcomingChangesDialog = true
                                    }.onFailure { snackbarHostState.showSnackbar("未读到当前学期完整的停调课记录，原课表已保留") }
                                }
                                suspend fun receiveTimetable(candidate: ImportedTimetable) {
                                    runCatching {
                                        val inferred = schoolSemesters.from(candidate)
                                        val existing = timetableRepository.semester(inferred.id)
                                        val calendar = io.github.huanmen.timetable.feature.settings.SchoolCalendarStore.cached(context,
                                            io.github.huanmen.timetable.feature.settings.CourseArrangementProfile.schoolYear(), inferred.id)
                                        val current = calendar?.semesterFor(LocalDate.now())
                                        val start = if (current?.term == inferred.term && inferred.schoolYear == LocalDate.now().year)
                                            calendar?.let { io.github.huanmen.timetable.feature.settings.CourseArrangementProfile.teachingStart(it,
                                                io.github.huanmen.timetable.feature.settings.CourseArrangementProfile.year(context)) } else null
                                        val semester = inferred.copy(startDate = existing?.startDate ?: start ?: inferred.startDate)
                                        timetableRepository.upsertSemester(semester)
                                        val outcome = timetableRepository.synchronizeSchoolImport(semester, candidate)
                                        if (outcome is ImportOutcome.Pending) {
                                            TimetableNotifications.notifyScheduleChange(
                                                context,
                                                outcome.diff.addedCount + outcome.diff.changedCount + outcome.diff.removedCount,
                                                outcome.changeSetId.hashCode(),
                                            )
                                        }
                                        if (outcome !is ImportOutcome.Failed) {
                                            val savedDays = timetableRepository.academicDays(semester.id)
        val savedActivities = timetableRepository.activities(semester.id)
        val defaults = io.github.huanmen.timetable.feature.settings.CalendarScheduleDefaults.cached(context, semester, savedDays, savedActivities)
        if (defaults.days.isNotEmpty() || defaults.removedDayIds.isNotEmpty()) timetableRepository.replaceAcademicDays(semester.id, savedDays.filterNot { saved -> saved.id in defaults.removedDayIds || defaults.days.any { it.date == saved.date } } + defaults.days)
        defaults.activities.forEach { timetableRepository.upsertActivity(it) }
        val imported = timetableRepository.importedSchedule(semester, school.periods)
                                            if (imported.state.courses.isNotEmpty()) {
                                                activeSemesterId = semester.id
                                                demoScheduleState.loadImported(imported)
                                                activeSemester = semester
                                                activePeriodScheme = timetableRepository.periodScheme(semester.id)
                                                    ?: defaultPeriodScheme(semester.id)
                                                importedSemesters = timetableRepository.semestersWithinImportWindow()
                                                val settings = timetableRepository.settings()
                                                timetableRepository.updateSettings(
                                                    settings.copy(activeSemesterId = semester.id),
                                                )
                                                refreshSyncState(semester.id)
                                            }
                                        }
                                        leaveImport()
                                        val message = when (outcome) {
                                            is ImportOutcome.Applied -> "已导入 ${candidate.state.courses.size} 门课程"
                                            is ImportOutcome.NoChange -> "课表没有变化"
                                            is ImportOutcome.Pending -> "发现课表变化，原课表已保留"
                                            is ImportOutcome.Failed -> "课表解析失败，原课表未改变"
                                        }
                                        val detailWarning=candidate.diagnostics.filter { it.code in setOf("COURSE_DETAILS_INCOMPLETE","CANCEL_SCOPE_UNCONFIRMED") }.map { it.message }.distinct().joinToString("；").takeIf { it.isNotBlank() }
                                        snackbarHostState.showSnackbar(listOfNotNull(message,detailWarning).joinToString("；"))
                                    }.onFailure { error ->
                                        snackbarHostState.showSnackbar(error.message ?: "课表导入失败，原课表未改变")
                                    }
                                }
                                school.timetable.Page(
                                    kind = if (checkingChanges) ImportKind.CHANGES else ImportKind.TIMETABLE,
                                    account = savedCredentials,
                                    events = object : ImportEvents {
                                        override fun back() = leaveImport()

                                        override fun imported(timetable: ImportedTimetable) {
                                            scope.launch { if (checkingChanges) receiveChanges(timetable) else receiveTimetable(timetable) }
                                        }

                                        override fun failed(failure: SchoolFailure) {
                                            scope.launch { snackbarHostState.showSnackbar(failure.message.orEmpty()) }
                                        }

                                        override fun accountChanged(account: SchoolAccount?) {
                                            val message = try {
                                                if (account == null) {
                                                    school.accounts.clear()
                                                    StudyCache.grades(context, school.id).clear()
                                                    StudyCache.credits(context, school.id).clear()
                                                    "已清除保存的教务账号"
                                                } else {
                                                    school.accounts.save(account)
                                                    "教务账号已加密保存"
                                                }
                                            } catch (_: java.security.GeneralSecurityException) {
                                                "教务账号保存失败"
                                            }
                                            credentialRevision += 1
                                            scope.launch { snackbarHostState.showSnackbar(message) }
                                        }

                                        override suspend fun pageCaptured(image: android.graphics.Bitmap) {
                                            withContext(Dispatchers.IO) { snapshotStore.saveWebPage(image) }
                                            refreshSnapshots()
                                        }
                                    },
                                )
                            }

                            SecondaryPage.CAMPUS_MAP -> CampusRouteScreen(
                                rawDestination = "",
                                onBack = { closeSecondaryPage() },
                                onCoverBottomBar = { coverBottomBar = it },
                            )

                            SecondaryPage.NONE -> Unit
                            }
                        } else {
                            when (page.destination) {
                            TopDestination.Today -> TodayScreen(
                                active = pageKey == page,
                                scheduleState = demoScheduleState,
                                coursePresetColors = preferences.coursePresetColors,
                                reminderState = courseReminderState,
                                onSaveReminder = saveReminder,
                                onSaveCourseEdit = saveCourseEdit,
                                onDeleteCourse = deleteCourse,
                                onOpenCalendar = { date ->
                                    calendarOpenDate = date.toString()
                                    openSecondaryPage(SecondaryPage.ACADEMIC_CALENDAR)
                                },
                                onCoverBottomBar = { coverBottomBar = it },
                                onImportSchedule = {
                                    importReturnPage = ImportReturnPage.DIRECT
                                    openSecondaryPage(SecondaryPage.SCHOOL_IMPORT)
                                },
                                campusOnly = school.campusProbe != null,
                            )
                            TopDestination.Week -> WeekScreen(
                                active = pageKey == page,
                                reminderState = courseReminderState,
                                onSaveReminder = saveReminder,
                                scheduleState = demoScheduleState,
                                coursePresetColors = preferences.coursePresetColors,
                                onSaveCourseEdit = saveCourseEdit,
                                onDeleteCourse = deleteCourse,
                                onAddCourse = addCourse,
                                onOpenCalendar = { date ->
                                    calendarOpenDate = date.toString()
                                    openSecondaryPage(SecondaryPage.ACADEMIC_CALENDAR)
                                },
                                resetToCurrentWeekRequest = weekResetRequest,
                                initialWeek = demoScheduleState.currentWeek,
                                weekendDisplayMode = preferences.weekendDisplayMode,
                                fontSizeMode = preferences.fontSizeMode,
                                fontScale = preferences.fontScale,
                                onVisualTransition = pauseVisualEffects,
                                onCoverBottomBar = { coverBottomBar = it },
                                onOpenDay = { selectedWeek, day ->
                                    if (
                                        demoScheduleState.isCurrentDateInImportedSemester &&
                                        selectedWeek == demoScheduleState.currentWeek &&
                                        day == demoScheduleState.todayWeekday
                                    ) {
                                        demoScheduleState.selectedDay = day
                                        transientParentDestination = TopDestination.Week
                                        current = TopDestination.Today
                                    } else {
                                        dayDetailWeek = selectedWeek
                                        dayDetailDay = day
                                        secondaryPage = SecondaryPage.DAY_DETAIL
                                    }
                                },
                            )
                            TopDestination.Calendar -> Unit // Calendar uses the shared academic page above.
                            TopDestination.Mine -> MineScreen(
                                active = pageKey == page,
                                listState = settingsListState,
                                state = MineUiState(
                                    homePreference = preferences.homePreference,
                                    themeMode = preferences.themeMode,
                                    schoolChecksLabel = if (schoolCheckSettings.enabled) "已开启" else "已关闭",
                                    campusNetworkLabel = campusSummary,
                                    remindersEnabled = preferences.remindersEnabled && notificationAllowed,
                                    reminderMinutes = preferences.reminderMinutes,
                                    reminderDisplayMode = preferences.reminderDisplayMode,
                                    fontSizeMode = preferences.fontSizeMode,
                                    fontScale = preferences.fontScale,
                                    weekendDisplayMode = preferences.weekendDisplayMode,
                                    pendingChanges = changeSets.count { it.status == ChangeSetStatus.PENDING },
                                    backgroundLabel = when {
                                        preferences.backgroundMotion == BackgroundMotion.OFF -> "已关闭"
                                        preferences.backgroundSource == BackgroundSource.IMAGE -> "自定义图片"
                                        else -> "内置场景"
                                    },
                                    eduAccountConfigured = savedCredentials != null,
                                    activeSemesterId = activeSemesterId,
                                    activeSemesterLabel = importedSemesters
                                        .firstOrNull { it.id == activeSemesterId }?.name ?: "尚未导入",
                                    activeSemesterStartDateLabel = importedSemesters
                                        .firstOrNull { it.id == activeSemesterId }
                                        ?.startDate
                                        ?.let { "${it.year}年${it.monthValue}月${it.dayOfMonth}日" }
                                        ?: "未设置",
                                    activeSemester = activeSemester,
                                    periodScheme = activePeriodScheme,
                                    teachingWeeks = demoScheduleState.importedSchedule?.state?.importedTeachingWeeks,
                                    semesters = importedSemesters.map { MineSemesterOption(it.id, it.name) },
                                    currentVersionName = BuildConfig.VERSION_NAME,
                                    updateLabel = when (val state = updateState) {
                                        AppUpdateState.Checking -> "正在检查"
                                        is AppUpdateState.Available -> when {
                                            state.clearing -> "正在清除更新文件"
                                            state.downloading -> "下载中 ${state.downloadedBytes * 100 / state.manifest.sizeBytes.coerceAtLeast(1)}%"
                                            state.file != null -> "已下载，点击安装"
                                            else -> "发现 ${state.manifest.latestVersionName}"
                                        }
                                        is AppUpdateState.Message -> state.title
                                        null -> "检查最新版本"
                                    },
                                ),
                                onHomePreferenceChange = { value ->
                                    scope.launch { preferencesStore.setHomePreference(value) }
                                },
                                onWeekendDisplayModeChange = { value ->
                                    scope.launch { preferencesStore.setWeekendDisplayMode(value) }
                                },
                                onPersonalizationClick = {
                                    openSecondaryPage(SecondaryPage.PERSONALIZATION)
                                },
                                onSchoolChecksClick = { openSecondaryPage(SecondaryPage.SCHOOL_CHECKS) }.takeIf { school.background != null },
                                onReminderSettingsClick = { openSecondaryPage(SecondaryPage.REMINDER_SETTINGS) },
                                onFontSizeModeChange = { mode ->
                                    scope.launch { preferencesStore.setFontSizeMode(mode) }
                                },
                                onFontScaleChange = { scale ->
                                    scope.launch { preferencesStore.setFontScale(scale) }
                                },
                                onEduImportClick = {
                                    importReturnPage = ImportReturnPage.DIRECT
                                    openSecondaryPage(SecondaryPage.SCHOOL_IMPORT)
                                },
                                onStudyClick = { requireEducationAccount { studyInitialTab = StudyTab.GRADES; openSecondaryPage(SecondaryPage.STUDY) } }
                                    .takeIf { school.studyTabs.isNotEmpty() },
                                onCheckChangesClick = { requireEducationAccount { openCurrentChanges() } }.takeIf { school.changes != null },
                                onSettingsVisibilityChange = { coverBottomBar = it },
                                onCalendarClick = { openSecondaryPage(SecondaryPage.ACADEMIC_CALENDAR) },
                                pinnedPlugins = PluginRegistry.plugins.filter {
                                    it.installedVersion(context) > 0 && io.github.huanmen.timetable.plugin.PluginPins.contains(context, it.descriptor.id)
                                }.map { plugin ->
                                    io.github.huanmen.timetable.feature.settings.MinePinnedPlugin(plugin.descriptor.name, plugin.icon.icon, plugin.icon.hue) { openPlugin(plugin) }
                                },
                                onCampusMapClick = { openSecondaryPage(SecondaryPage.CAMPUS_MAP) }.takeIf { school.map != null },
                                onHomeworkClick = { requireEducationAccount { openSecondaryPage(SecondaryPage.HOMEWORK) } }.takeIf { school.homework != null },
                                onCampusNetworkClick = { openSecondaryPage(SecondaryPage.CAMPUS_NETWORK) }.takeIf { context.campus != null },
                                onStartDateClick = {
                                    openSecondaryPage(SecondaryPage.ACTIVITY_MANAGEMENT)
                                },
                                onSchoolCalendarClick = { openSecondaryPage(SecondaryPage.SEMESTER_SCHEDULE) },
                                onSemesterSelect = { semesterId ->
                                    scope.launch {
                                        runCatching {
                                            val semester = checkNotNull(timetableRepository.semester(semesterId))
                                            refreshSchedule(semester.id)
                                            val settings = timetableRepository.settings()
                                            timetableRepository.updateSettings(
                                                settings.copy(activeSemesterId = semester.id),
                                            )
                                            snackbarHostState.showSnackbar("已切换到 ${semester.name}")
                                        }.onFailure { error ->
                                            snackbarHostState.showSnackbar(error.message ?: "切换学期失败")
                                        }
                                    }
                                },
                                onDataClick = {
                                    refreshSnapshots()
                                    openSecondaryPage(SecondaryPage.SNAPSHOTS)
                                },
                                onStorageClick = { refreshSnapshots(); openSecondaryPage(SecondaryPage.STORAGE) },
                                onPluginMarketClick = { openSecondaryPage(SecondaryPage.PLUGIN_MARKET) },
                                onAnnouncementsClick = { openSecondaryPage(SecondaryPage.ANNOUNCEMENTS) }.takeIf { hostServer != null },
                                unreadAnnouncements = unreadAnnouncementCount,
                                onPrivacyAboutClick = {
                                    openSecondaryPage(SecondaryPage.PRIVACY_ABOUT)
                                },
                                onCheckUpdateClick = { checkForUpdates() }.takeIf { hostServer != null },
                            )
                            }
                        }
                    }
                    // A page fade exposes the wallpaper through the material and
                    // composes both screens at once. Replace pages at full opacity.
                    val calendarKey = PageKey(TopDestination.Calendar, SecondaryPage.ACADEMIC_CALENDAR)
                    val timetableRoot = pageKey.secondary == SecondaryPage.NONE &&
                        pageKey.destination in listOf(TopDestination.Today, TopDestination.Week, TopDestination.Mine)
                    val mountedTimetables = if (timetableRoot) (retainedTimetablePages + pageKey.destination).distinct() else retainedTimetablePages.toList()
                    androidx.compose.runtime.SideEffect {
                        if (pageKey == calendarKey) calendarVisited = true
                        if (timetableRoot && pageKey.destination !in retainedTimetablePages) retainedTimetablePages.add(pageKey.destination)
                    }
                    if (calendarVisited) {
                        val calendarActive = pageKey == calendarKey
                        io.github.huanmen.timetable.feature.study.RetainedTab(calendarActive) {
                            pageStates.SaveableStateProvider(calendarKey.stateKey) { hostedPage(calendarKey) }
                        }
                    }
                    mountedTimetables.forEach { destinationKey ->
                        val retainedKey = PageKey(destinationKey, SecondaryPage.NONE)
                        androidx.compose.runtime.key(destinationKey) {
                            io.github.huanmen.timetable.feature.study.RetainedTab(pageKey == retainedKey) {
                                pageStates.SaveableStateProvider(retainedKey.stateKey) { hostedPage(retainedKey) }
                            }
                        }
                    }
                    if (pageKey != calendarKey && !timetableRoot) pageStates.SaveableStateProvider(pageKey.stateKey) { hostedPage(pageKey) }
                    }
                }
            }
        }
        )
        context.campus?.Overlay()
        if (upcomingChangesDialog) {
            val semester = currentTermSchedule?.semester
            val changes = school.changes
            if (semester != null && changes != null) {
                CompositionLocalProvider(LocalCampusHost provides campusHost) {
                    UpcomingChangesDialog(
                        reader = changes,
                        semester = semester,
                        account = savedCredentials,
                        repository = timetableRepository,
                        checkOnOpen = !upcomingChangesAlreadyChecked,
                        onDismiss = { upcomingChangesDialog = false; upcomingChangesAlreadyChecked = false },
                        onLogin = {
                            upcomingChangesDialog = false
                            importReturnPage = ImportReturnPage.CHANGES
                            secondaryPage = SecondaryPage.SCHOOL_IMPORT
                        },
                        onApplied = {
                            if (activeSemesterId == semester.id) refreshSchedule(semester.id)
                            currentTermSchedule = timetableRepository.importedSchedule(semester, school.periods)
                        },
                    )
                }
            }
        }
        updateState?.takeIf { updateDialogVisible }?.let { state ->
            when (state) {
                AppUpdateState.Checking -> TimetableAlertDialog(
                    onDismissRequest = {},
                    title = { Text("检查更新") },
                    text = { Text("正在检查最新版本…") },
                    confirmButton = {},
                )
                is AppUpdateState.Message -> TimetableAlertDialog(
                    onDismissRequest = { updateState = null },
                    title = { Text(state.title) },
                    text = { Text(state.detail) },
                    confirmButton = {
                        TimetableButton(onClick = { updateState = null }, tone = TimetableButtonTone.Primary) { Text("知道了") }
                    },
                )
                is AppUpdateState.Available -> AppUpdateDialog(
                    manifest = state.manifest, currentVersion = BuildConfig.VERSION_NAME,
                    downloading = state.downloading, downloadedBytes = state.downloadedBytes,
                    ready = state.file != null, clearing = state.clearing,
                    onHide = { updateDialogVisible = false },
                    onDownload = { startUpdateDownload(state.manifest) },
                    onClear = { clearUpdateDownload() },
                    onInstall = {
                        state.file?.let { file ->
                            runCatching { AppUpdateClient.install(context, file) }
                                .onSuccess { updateDialogVisible = false }
                                .onFailure { error -> updateState = AppUpdateState.Message("无法打开安装器", error.message ?: "请稍后重试") }
                        }
                    },
                )
            }
        }
    }
}

private enum class SecondaryPage {
    EDUCATION_ACCOUNT,
    COURSE_TOOLS,
    ACADEMIC_HUB,
    ACADEMIC_CALENDAR,
    ACTIVITY_MANAGEMENT,
    REMINDER_SETTINGS,
    SCHOOL_CHECKS,
    CAMPUS_NETWORK,
    STORAGE,
    PLUGIN,
    PLUGIN_MARKET,
    STUDY,
    HOMEWORK,
    ANNOUNCEMENTS,
    NONE,
    COURSE_COLORS,
    DAY_DETAIL,
    PRIVACY_ABOUT,
    PERSONALIZATION,
    BACKGROUND_CROP,
    SNAPSHOTS,
    SCHOOL_IMPORT,
    CAMPUS_MAP,
    SEMESTER_SCHEDULE,
}

private enum class ImportReturnPage {
    DIRECT,
    COURSE_TOOLS,
    COURSE_ARRANGEMENT,
    NONE,
    /** 从停调课页过来登录，回来只更新停调课。 */
    CHANGES,
}

private suspend fun TimetableRepository.importedSchedule(semester: Semester, defaultPeriods: List<Period>): ImportedSchedule =
    ImportedSchedule(
        semester = semester,
        periods = periodScheme(semester.id)?.periods ?: defaultPeriods,
        state = state(semester.id),
        activities = activities(semester.id),
        academicDays = academicDays(semester.id),
        placeBindings = placeBindings(semester.id),
    )

private suspend fun TimetableRepository.semestersWithinImportWindow(): List<Semester> {
    val currentYear = LocalDate.now().year
    return semesters()
        .filter { it.schoolYear in (currentYear - 5)..(currentYear + 1) && state(it.id).courses.isNotEmpty() }
}

private data class PageKey(
    val destination: TopDestination,
    val secondary: SecondaryPage,
    val plugin: String? = null,
) {
    val stateKey get() = listOfNotNull(destination, secondary, plugin).joinToString(":")
}

@Composable
private fun GlassDock(selected: TopDestination, onPlugin: (io.github.huanmen.timetable.plugin.PluginController) -> Unit, onSelect: (TopDestination) -> Unit) {
    val colors = LocalTimetableColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val extra = PluginRegistry.plugins.firstOrNull { it is io.github.huanmen.timetable.plugin.DockProvider && it.inDock(context) }
    GlassSurface(
        role = GlassRole.FUNCTIONAL,
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        pressGlint = false,
    ) {
        val foreground = io.github.huanmen.timetable.core.ui.glass.LocalGlassForeground.current ?: colors.ink
        val entries = TopDestination.entries
        val middle = entries.size / 2
        val selectedIndex = selected.ordinal + if (extra != null && selected.ordinal >= middle) 1 else 0
        val edges = io.github.huanmen.timetable.core.ui.theme.rememberLiquidEdges(selectedIndex, entries.size + if (extra != null) 1 else 0)
        val pill = colors.dockSelected
        val pillBorder = colors.dockSelectedBorder
        Row(
            Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(5.dp)
                // The droplet is drawn in its own layer so its spring never re-blurs the dock.
                .graphicsLayer()
                .drawBehind {
                    val left = size.width * edges.start
                    val right = size.width * edges.end
                    val inset = 3.dp.toPx()
                    val corner = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                    val topLeft = androidx.compose.ui.geometry.Offset(left + inset, 0f)
                    val dropSize = androidx.compose.ui.geometry.Size((right - left - inset * 2).coerceAtLeast(0f), size.height)
                    drawRoundRect(pill, topLeft, dropSize, corner)
                    drawRoundRect(pillBorder, topLeft, dropSize, corner, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                },
        ) {
            entries.forEach { destination ->
                if (extra != null && destination.ordinal == middle) {
                    Column(Modifier.weight(1f).fillMaxSize().clickable { onPlugin(extra) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        val label = (extra as io.github.huanmen.timetable.plugin.DockProvider).dockLabel
                        Icon(extra.icon.icon, label, tint = foreground, modifier = Modifier.size(22.dp))
                        Text(label, style = TimetableTypography.meta, color = foreground)
                    }
                }
                val active = destination == selected
                val tint = if (active) colors.dockSelectedInk else foreground.copy(alpha = .72f)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(destination) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(destination.icon, contentDescription = destination.label, tint = tint, modifier = Modifier.size(22.dp))
                    Text(destination.label, style = TimetableTypography.meta.copy(fontWeight = if (active) androidx.compose.ui.text.font.FontWeight(700)
                        else androidx.compose.ui.text.font.FontWeight(550)), color = tint)
                }
            }
        }
    }
}
