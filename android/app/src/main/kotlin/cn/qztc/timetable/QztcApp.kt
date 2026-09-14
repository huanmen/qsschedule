package cn.qztc.timetable

import android.app.ActivityManager
import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.qztc.timetable.core.domain.model.ActivityKind
import cn.qztc.timetable.core.domain.model.Course
import cn.qztc.timetable.core.domain.model.CourseMeeting
import cn.qztc.timetable.core.domain.model.HomeView
import cn.qztc.timetable.core.domain.model.MeetingField
import cn.qztc.timetable.core.domain.model.PeriodScheme
import cn.qztc.timetable.core.domain.model.PeriodSchemeFactory
import cn.qztc.timetable.core.domain.model.QnuPeriodDefaults
import cn.qztc.timetable.core.domain.model.ScheduleActivity
import cn.qztc.timetable.core.domain.model.Semester
import cn.qztc.timetable.core.domain.model.SourceType
import cn.qztc.timetable.core.domain.model.WeekRule
import cn.qztc.timetable.core.data.db.TimetableDatabase
import cn.qztc.timetable.core.data.db.SyncRunEntity
import cn.qztc.timetable.core.data.repository.ChangeSetRecord
import cn.qztc.timetable.core.data.repository.ChangeSetStatus
import cn.qztc.timetable.core.data.repository.ImportOutcome
import cn.qztc.timetable.core.data.repository.TimetableRepository
import cn.qztc.timetable.background.BackgroundCropScreen
import cn.qztc.timetable.background.BackgroundImageStore
import cn.qztc.timetable.background.CropPosition
import cn.qztc.timetable.background.PageBackground
import cn.qztc.timetable.export.ScheduleExportStore
import cn.qztc.timetable.core.ui.background.BackgroundMotion
import cn.qztc.timetable.core.ui.background.BackgroundSource
import cn.qztc.timetable.core.ui.glass.GlassBackdropHost
import cn.qztc.timetable.core.ui.glass.GlassQuality
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.glass.LocalGlassSettings
import cn.qztc.timetable.core.ui.motion.MotionSpec
import cn.qztc.timetable.core.ui.theme.QztcThemeMode
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcTheme
import cn.qztc.timetable.core.ui.theme.QztcTypography
import cn.qztc.timetable.feature.settings.MineScreen
import cn.qztc.timetable.feature.settings.MineSemesterOption
import cn.qztc.timetable.feature.settings.MineUiState
import cn.qztc.timetable.feature.settings.ImportedBackground
import cn.qztc.timetable.feature.settings.CourseColorSettingsScreen
import cn.qztc.timetable.feature.settings.PersonalizationScreen
import cn.qztc.timetable.feature.settings.SemesterScheduleSettingsScreen
import cn.qztc.timetable.feature.settings.PrivacyAboutScreen
import cn.qztc.timetable.feature.timetable.DemoScheduleState
import cn.qztc.timetable.feature.timetable.CourseEditDraft
import cn.qztc.timetable.feature.timetable.ActivityEditDraft
import cn.qztc.timetable.feature.timetable.DemoOccurrence
import cn.qztc.timetable.feature.timetable.ImportedSchedule
import cn.qztc.timetable.feature.timetable.ChangeCenterScreen
import cn.qztc.timetable.feature.timetable.SyncCenterScreen
import cn.qztc.timetable.feature.timetable.TodayScreen
import cn.qztc.timetable.feature.timetable.WeekScreen
import cn.qztc.timetable.feature.timetable.DayScheduleScreen
import cn.qztc.timetable.feature.timetable.CampusAliasSettingsScreen
import cn.qztc.timetable.feature.timetable.CampusRouteScreen
import cn.qztc.timetable.qnu.QnuCredentialStore
import cn.qztc.timetable.qnu.QnuImportScreen
import cn.qztc.timetable.qnu.QnuSemesterFactory
import cn.qztc.timetable.reminder.CourseReminderScheduler
import cn.qztc.timetable.notifications.QztcNotifications
import cn.qztc.timetable.snapshot.SnapshotGalleryScreen
import cn.qztc.timetable.snapshot.SnapshotRecord
import cn.qztc.timetable.snapshot.SnapshotStore
import cn.qztc.timetable.sync.QnuSyncScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

private data class ReminderPermissionAction(val minutes: Int? = null)

/** 一级目的地。启动首页可配置为今日/周课表/记住上次（T2），“我的”不可为首页。 */
enum class TopDestination(val label: String, val icon: ImageVector) {
    Today("今日", Icons.Outlined.Schedule),
    Week("周课表", Icons.Outlined.CalendarMonth),
    Mine("我的", Icons.Outlined.Person),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QztcApp() {
    val context = LocalContext.current
    val preferencesStore = remember { AppPreferencesStore(context.qztcDataStore) }
    val credentialStore = remember(context) { QnuCredentialStore(context) }
    val timetableDatabase = remember(context) { TimetableDatabase.build(context) }
    val timetableRepository = remember(timetableDatabase) { TimetableRepository(timetableDatabase) }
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
        var transientParentDestination by rememberSaveable { mutableStateOf<TopDestination?>(null) }
        var suspendVisualEffects by remember { mutableStateOf(false) }
        var visualTransitionToken by remember { mutableIntStateOf(0) }
        var weekResetRequest by rememberSaveable { mutableIntStateOf(0) }
        var lastViewedWeeks by rememberSaveable { mutableStateOf(hashMapOf<String,Int>()) }
        var secondaryPage by rememberSaveable { mutableStateOf(SecondaryPage.NONE) }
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
        var coverBottomBar by remember { mutableStateOf(false) }
        val imeVisible = WindowInsets.isImeVisible
        val savedCredentials = remember(credentialStore, credentialRevision) { credentialStore.load() }
        val backgroundImageStore = remember(context) { BackgroundImageStore(context) }
        val snapshotStore = remember(context) { SnapshotStore(context) }
        val exportStore = remember(context) { ScheduleExportStore(context) }
        var pendingReminderAction by remember { mutableStateOf<ReminderPermissionAction?>(null) }
        var notificationAllowed by remember { mutableStateOf(QztcNotifications.canPost(context)) }
        var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
        val notificationPermission = rememberLauncherForActivityResult(RequestPermission()) { granted ->
            notificationAllowed = granted
            val action = pendingReminderAction
            pendingReminderAction = null
            scope.launch {
                if (action != null) {
                    if (granted) {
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

        fun refreshSnapshots() {
            snapshots = snapshotStore.records()
        }

        fun refreshBackgrounds() {
            importedBackgrounds = backgroundImageStore.listImportedImages().mapIndexed { index, path ->
                ImportedBackground(path = path, label = "背景 ${index + 1}")
            }
        }

        suspend fun refreshSchedule(semesterId: String) {
            val semester = checkNotNull(timetableRepository.semester(semesterId))
            val periodScheme = timetableRepository.periodScheme(semester.id)
                ?: PeriodSchemeFactory.forSemester(semester.id)
            val imported = timetableRepository.importedSchedule(semester)
            demoScheduleState.loadImported(imported)
            activeSemesterId = semester.id
            activeSemester = semester
            activePeriodScheme = periodScheme
            refreshSyncState(semester.id)
        }

        LaunchedEffect(timetableRepository) {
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
        }

        LaunchedEffect(preferences.syncEnabled, preferences.syncIntervalHours) {
            if (preferences.syncEnabled) {
                QnuSyncScheduler.schedule(context, preferences.syncIntervalHours)
            } else {
                QnuSyncScheduler.cancel(context)
            }
        }

        LaunchedEffect(context) {
            QztcNotifications.ensureChannels(context)
        }

        LaunchedEffect(
            preferences.remindersEnabled,
            preferences.reminderMinutes,
            preferences.courseReminderOverrides,
            demoScheduleState.importedSchedule,
        ) {
            val reminderSemester = Semester.forReminders(timetableRepository.semesters(), LocalDate.now())
            val reminderSchedule = reminderSemester?.let { timetableRepository.importedSchedule(it) }
            CourseReminderScheduler.reschedule(
                context = context,
                schedule = reminderSchedule,
                enabled = preferences.remindersEnabled,
                minutesBefore = preferences.reminderMinutes,
                courseOverrides = preferences.courseReminderOverrides,
            )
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
                    val updatedMeeting = previousMeeting?.copy(
                        id = CourseMeeting.stableId(
                            courseId = course.id,
                            weekday = draft.weekday,
                            periodStart = draft.periodStart,
                            periodEnd = draft.periodEnd,
                        ),
                        weekday = draft.weekday,
                        periodStart = draft.periodStart,
                        periodEnd = draft.periodEnd,
                        weekRule = WeekRule.of(draft.weeks, "自定义周次"),
                        teacher = draft.teacher.trim().ifEmpty { null },
                        room = draft.room.trim().ifEmpty { null },
                        overrideMask = previousMeeting.overrideMask + setOf(
                            MeetingField.TEACHER,
                            MeetingField.ROOM,
                            MeetingField.WEEKS,
                        ),
                    )
                    timetableRepository.updateCourseAndMeeting(
                        course = course.copy(name = draft.name.trim(), color = draft.color),
                        previousMeeting = previousMeeting,
                        meeting = updatedMeeting,
                        location = draft.location,
                    )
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
                    val meeting = CourseMeeting(
                        id = CourseMeeting.stableId(courseId, draft.weekday, draft.periodStart, draft.periodEnd),
                        courseId = courseId,
                        weekday = draft.weekday,
                        periodStart = draft.periodStart,
                        periodEnd = draft.periodEnd,
                        weekRule = WeekRule.of(draft.weeks, "自定义周次"),
                        teacher = draft.teacher.trim().ifEmpty { null },
                        room = draft.room.trim().ifEmpty { null },
                        sourceType = SourceType.MANUAL,
                        overrideMask = setOf(MeetingField.TEACHER, MeetingField.ROOM, MeetingField.WEEKS),
                    )
                    timetableRepository.updateCourseAndMeeting(course, null, meeting, draft.location)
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
                    val semesterId = activeSemesterId ?: error("请先导入课表后再添加活动")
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
                    )
                    timetableRepository.saveActivityWithCoverage(activity, removeMeetingIds)
                    refreshSchedule(semesterId)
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
                    timetableRepository.deleteActivity(activityId, restore)
                    activeSemesterId?.let { refreshSchedule(it) }
                    snackbarHostState.showSnackbar("活动已删除")
                }.onFailure { error ->
                    snackbarHostState.showSnackbar(error.message ?: "活动删除失败")
                }
            }
        }

        val destination = current ?: TopDestination.Today
        val showingSecondaryPage = secondaryPage != SecondaryPage.NONE
        val glassSettings = LocalGlassSettings.current
        LaunchedEffect(destination, notificationAllowed) {
            if (
                destination == TopDestination.Mine &&
                !askedNotificationPermission &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !notificationAllowed
            ) {
                askedNotificationPermission = true
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        BackHandler(enabled = showingSecondaryPage && secondaryPage != SecondaryPage.QNU_IMPORT) {
            when (secondaryPage) {
                SecondaryPage.BACKGROUND_CROP -> cropImagePath?.let { path ->
                    backgroundImageStore.discardCandidate(path)
                    cropImagePath = null
                    secondaryPage = SecondaryPage.PERSONALIZATION
                } ?: run { secondaryPage = SecondaryPage.PERSONALIZATION }
                else -> secondaryPage = SecondaryPage.NONE
            }
        }
        BackHandler(enabled = !showingSecondaryPage && transientParentDestination != null) {
            current = transientParentDestination
            transientParentDestination = null
        }

        GlassBackdropHost(
            background = {
                AnimatedContent(
                    targetState = secondaryPage != SecondaryPage.NONE || destination != TopDestination.Mine,
                    transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(120)) },
                    label = "page-background-transition",
                    modifier = Modifier.fillMaxSize(),
                ) { showPageBackground ->
                    if (showPageBackground) PageBackground(
                        preferences = preferences,
                        darkTheme = darkTheme,
                        reduceMotion = glassSettings.reduceMotion || suspendVisualEffects,
                    ) else Box(Modifier.fillMaxSize().background(colors.solid2))
                }
            },
            suspendEffects = suspendVisualEffects || (destination == TopDestination.Mine && secondaryPage == SecondaryPage.NONE),
            content = {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!showingSecondaryPage && !coverBottomBar && !imeVisible) {
                        GlassDock(destination) { dest ->
                            if (dest == destination && secondaryPage == SecondaryPage.NONE) return@GlassDock
                            transientParentDestination = null
                            if (dest == TopDestination.Today) {
                                demoScheduleState.selectedDay = demoScheduleState.todayWeekday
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
                        .background(Color.Transparent)
                        .padding(padding),
                ) {
                    AnimatedContent(
                        targetState = PageKey(
                            destination = destination,
                            secondary = if (showingSecondaryPage) secondaryPage else SecondaryPage.NONE,
                        ),
                        transitionSpec = {
                            fadeIn(tween(120)) togetherWith fadeOut(tween(80))
                        },
                        label = "page-content-transition",
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        if (page.secondary != SecondaryPage.NONE) {
                            when (page.secondary) {
                            SecondaryPage.COURSE_COLORS -> CourseColorSettingsScreen(
                                presetColors = preferences.coursePresetColors,
                                onColorsChange = { values ->
                                    scope.launch { preferencesStore.setCoursePresetColors(values) }
                                },
                                onBack = { secondaryPage = SecondaryPage.NONE },
                            )

                            SecondaryPage.DAY_DETAIL -> DayScheduleScreen(
                                scheduleState = demoScheduleState,
                                week = dayDetailWeek,
                                day = dayDetailDay,
                                coursePresetColors = preferences.coursePresetColors,
                                onSaveActivity = saveActivity,
                                onDeleteActivity = deleteActivity,
                                onBack = { secondaryPage = SecondaryPage.NONE },
                            )

                            SecondaryPage.PRIVACY_ABOUT -> PrivacyAboutScreen(
                                onBack = { secondaryPage = SecondaryPage.NONE },
                            )

                            SecondaryPage.PERSONALIZATION -> PersonalizationScreen(
                                themeMode = preferences.themeMode,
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
                                onBackgroundImageSelect = { path ->
                                    scope.launch {
                                        preferencesStore.setBackgroundImage(
                                            path,
                                            preferences.backgroundPositionX,
                                            preferences.backgroundPositionY,
                                        )
                                    }
                                },
                                onChooseBackgroundImage = {
                                    photoPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                                },
                                presetColors = preferences.coursePresetColors,
                                onPresetColorsChange = { values ->
                                    scope.launch { preferencesStore.setCoursePresetColors(values) }
                                },
                                onBack = { secondaryPage = SecondaryPage.NONE },
                            )

                            SecondaryPage.SEMESTER_SCHEDULE -> {
                                val semester = activeSemester
                                val periodScheme = activePeriodScheme
                                if (semester != null && periodScheme != null) {
                                    SemesterScheduleSettingsScreen(
                                        semester = semester,
                                        periodScheme = periodScheme,
                                        academicDays = demoScheduleState.importedSchedule?.academicDays.orEmpty(),
                                        onBack = { secondaryPage = SecondaryPage.NONE },
                                        onSave = { updatedSemester, updatedScheme, days ->
                                            scope.launch {
                                                runCatching {
                                                    timetableRepository.upsertSemester(updatedSemester)
                                                    timetableRepository.upsertPeriodScheme(updatedScheme)
                                                    timetableRepository.replaceAcademicDays(updatedSemester.id, days)
                                                    importedSemesters = timetableRepository.semestersWithinImportWindow()
                                                    refreshSchedule(updatedSemester.id)
                                                    secondaryPage = SecondaryPage.NONE
                                                    snackbarHostState.showSnackbar("学期与校历已保存")
                                                }.onFailure { error ->
                                                    snackbarHostState.showSnackbar(error.message ?: "学期与校历保存失败")
                                                }
                                            }
                                        },
                                    )
                                }
                            }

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

                            SecondaryPage.CHANGE_CENTER -> ChangeCenterScreen(
                                changeSets = changeSets,
                                onBack = { secondaryPage = SecondaryPage.SYNC_CENTER },
                                onApply = { id ->
                                    scope.launch {
                                        try {
                                            timetableRepository.applyChangeSet(id)
                                            snapshotStore.markChangeResolved(id)
                                            refreshSnapshots()
                                            activeSemesterId?.let { refreshSchedule(it) }
                                            snackbarHostState.showSnackbar("已应用课表变化")
                                        } catch (error: Exception) {
                                            snackbarHostState.showSnackbar(error.message ?: "应用变化失败")
                                        }
                                    }
                                },
                                onIgnore = { id ->
                                    scope.launch {
                                        try {
                                            timetableRepository.ignoreChangeSet(id)
                                            snapshotStore.markChangeResolved(id)
                                            refreshSnapshots()
                                            refreshSyncState()
                                            snackbarHostState.showSnackbar("已忽略这次变化")
                                        } catch (error: Exception) {
                                            snackbarHostState.showSnackbar(error.message ?: "忽略变化失败")
                                        }
                                    }
                                },
                                onRevert = { id ->
                                    scope.launch {
                                        try {
                                            timetableRepository.revertChangeSet(id)
                                            refreshSnapshots()
                                            activeSemesterId?.let { refreshSchedule(it) }
                                            snackbarHostState.showSnackbar("已恢复到变更前课表")
                                        } catch (error: Exception) {
                                            snackbarHostState.showSnackbar(error.message ?: "恢复变化失败")
                                        }
                                    }
                                },
                            )

                            SecondaryPage.SNAPSHOTS -> SnapshotGalleryScreen(
                                records = snapshots,
                                syncRuns = syncRuns,
                                onBack = { secondaryPage = SecondaryPage.NONE },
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

                            SecondaryPage.SYNC_CENTER -> SyncCenterScreen(
                                syncEnabled = preferences.syncEnabled,
                                syncIntervalHours = preferences.syncIntervalHours,
                                pendingCount = changeSets.count { it.status == ChangeSetStatus.PENDING },
                                syncRuns = syncRuns,
                                onBack = { secondaryPage = SecondaryPage.NONE },
                                onSyncEnabledChange = { value ->
                                    scope.launch { preferencesStore.setSyncEnabled(value) }
                                },
                                onSyncIntervalChange = { hours ->
                                    scope.launch { preferencesStore.setSyncIntervalHours(hours) }
                                },
                                onOpenChangeCenter = {
                                    scope.launch {
                                        refreshSyncState()
                                        secondaryPage = SecondaryPage.CHANGE_CENTER
                                    }
                                },
                                onOpenForegroundCheck = {
                                    importReturnPage = ImportReturnPage.SYNC_CENTER
                                    secondaryPage = SecondaryPage.QNU_IMPORT
                                },
                                onRunBackgroundCheck = {
                                    QnuSyncScheduler.runNow(context)
                                    scope.launch { snackbarHostState.showSnackbar("已安排后台检查，完成后可重新打开此页查看记录") }
                                },
                            )

                            SecondaryPage.QNU_IMPORT -> QnuImportScreen(
                                savedCredentials = savedCredentials,
                                onSaveCredentials = { credentials ->
                                    runCatching { credentialStore.save(credentials) }
                                        .onSuccess {
                                            credentialRevision += 1
                                            scope.launch { snackbarHostState.showSnackbar("教务账号已加密保存，仅用于本页自动填充") }
                                        }
                                        .onFailure { error ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(error.message ?: "教务账号保存失败")
                                            }
                                        }
                                },
                                onClearCredentials = {
                                    credentialStore.clear()
                                    credentialRevision += 1
                                    scope.launch { snackbarHostState.showSnackbar("已清除保存的教务账号") }
                                },
                                onBack = {
                                    secondaryPage = when (importReturnPage) {
                                        ImportReturnPage.SYNC_CENTER -> SecondaryPage.SYNC_CENTER
                                        ImportReturnPage.NONE -> SecondaryPage.NONE
                                    }
                                    importReturnPage = ImportReturnPage.NONE
                                },
                                onSnapshotSaved = { refreshSnapshots() },
                                onImported = { candidate ->
                                    scope.launch {
                                        runCatching {
                                            val semester = QnuSemesterFactory.from(candidate)
                                            timetableRepository.upsertSemester(semester)
                                            val outcome = timetableRepository.importCandidate(semester, candidate)
                                            if (outcome is ImportOutcome.Pending) {
                                                withContext(Dispatchers.IO) {
                                                    snapshotStore.saveChangePreview(outcome.changeSetId, outcome.diff)
                                                }
                                                QztcNotifications.notifyScheduleChange(
                                                    context,
                                                    outcome.diff.addedCount + outcome.diff.changedCount + outcome.diff.removedCount,
                                                    outcome.changeSetId.hashCode(),
                                                )
                                                refreshSnapshots()
                                            }
                                            if (outcome !is ImportOutcome.Failed) {
                                                val imported = timetableRepository.importedSchedule(semester)
                                                if (imported.state.courses.isNotEmpty()) {
                                                    activeSemesterId = semester.id
                                                    demoScheduleState.loadImported(imported)
                                                    importedSemesters = timetableRepository.semestersWithinImportWindow()
                                                    val settings = timetableRepository.settings()
                                                    timetableRepository.updateSettings(
                                                        settings.copy(activeSemesterId = semester.id),
                                                    )
                                                    refreshSyncState(semester.id)
                                                }
                                            }
                                            secondaryPage = when (importReturnPage) {
                                                ImportReturnPage.SYNC_CENTER -> SecondaryPage.SYNC_CENTER
                                                ImportReturnPage.NONE -> SecondaryPage.NONE
                                            }
                                            importReturnPage = ImportReturnPage.NONE
                                            val message = when (outcome) {
                                                is ImportOutcome.Applied -> "已导入 ${candidate.state.courses.size} 门课程"
                                                is ImportOutcome.NoChange -> "课表没有变化"
                                                is ImportOutcome.Pending -> "发现课表变化，请确认后应用"
                                                is ImportOutcome.Failed -> "课表解析失败，原课表未改变"
                                            }
                                            snackbarHostState.showSnackbar(message)
                                        }.onFailure { error ->
                                            snackbarHostState.showSnackbar(error.message ?: "课表导入失败，原课表未改变")
                                        }
                                    }
                                },
                            )

                            SecondaryPage.CAMPUS_ALIASES -> CampusRouteScreen(
                                rawDestination = "",
                                initialMode = "edit",
                                onBack = { secondaryPage = SecondaryPage.NONE },
                                onCoverBottomBar = { coverBottomBar = it },
                            )
                            SecondaryPage.CAMPUS_MAP -> CampusRouteScreen(
                                rawDestination = "",
                                onBack = { secondaryPage = SecondaryPage.NONE },
                                onCoverBottomBar = { coverBottomBar = it },
                            )

                            SecondaryPage.NONE -> Unit
                            }
                        } else {
                            when (page.destination) {
                            TopDestination.Today -> TodayScreen(
                                scheduleState = demoScheduleState,
                                coursePresetColors = preferences.coursePresetColors,
                                onSaveCourseEdit = saveCourseEdit,
                                onDeleteCourse = deleteCourse,
                                onSaveActivity = saveActivity,
                                onDeleteActivity = deleteActivity,
                                reminderMinutes = preferences.reminderMinutes,
                                reminderOverrideFor = { courseId -> preferences.courseReminderOverrides[courseId] },
                                onReminderOverrideChange = { courseId, minutes ->
                                    scope.launch { preferencesStore.setCourseReminderOverride(courseId, minutes) }
                                },
                                onCoverBottomBar = { coverBottomBar = it },
                            )
                            TopDestination.Week -> WeekScreen(
                                scheduleState = demoScheduleState,
                                coursePresetColors = preferences.coursePresetColors,
                                onSaveCourseEdit = saveCourseEdit,
                                onDeleteCourse = deleteCourse,
                                onAddCourse = addCourse,
                                onSaveActivity = saveActivity,
                                onDeleteActivity = deleteActivity,
                                resetToCurrentWeekRequest = weekResetRequest,
                                initialWeek = lastViewedWeeks[demoScheduleState.importedSchedule?.semester?.id ?: "demo"] ?: demoScheduleState.currentWeek,
                                onWeekChanged = { value -> lastViewedWeeks = HashMap(lastViewedWeeks).apply { put(demoScheduleState.importedSchedule?.semester?.id ?: "demo",value) } },
                                weekendDisplayMode = preferences.weekendDisplayMode,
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
                            TopDestination.Mine -> MineScreen(
                                state = MineUiState(
                                    homePreference = preferences.homePreference,
                                    themeMode = preferences.themeMode,
                                    syncEnabled = preferences.syncEnabled,
                                    syncIntervalHours = preferences.syncIntervalHours,
                                    remindersEnabled = preferences.remindersEnabled && notificationAllowed,
                                    reminderMinutes = preferences.reminderMinutes,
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
                                    semesters = importedSemesters.map { MineSemesterOption(it.id, it.name) },
                                ),
                                onHomePreferenceChange = { value ->
                                    scope.launch { preferencesStore.setHomePreference(value) }
                                },
                                onWeekendDisplayModeChange = { value ->
                                    scope.launch { preferencesStore.setWeekendDisplayMode(value) }
                                },
                                onPersonalizationClick = {
                                    secondaryPage = SecondaryPage.PERSONALIZATION
                                },
                                onSyncCenterClick = {
                                    scope.launch {
                                        refreshSyncState()
                                        secondaryPage = SecondaryPage.SYNC_CENTER
                                    }
                                },
                                onReminderSettingsClick = { },
                                onRemindersEnabledChange = { value ->
                                    if (value && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !QztcNotifications.canPost(context)) {
                                        if (pendingReminderAction == null) {
                                            pendingReminderAction = ReminderPermissionAction()
                                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    } else {
                                        scope.launch { preferencesStore.setRemindersEnabled(value) }
                                    }
                                },
                                onReminderMinutesChange = { minutes ->
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !QztcNotifications.canPost(context)) {
                                        if (pendingReminderAction == null) {
                                            pendingReminderAction = ReminderPermissionAction(minutes)
                                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    } else {
                                        scope.launch { preferencesStore.setReminderMinutes(minutes) }
                                    }
                                },
                                onEduImportClick = {
                                    importReturnPage = ImportReturnPage.NONE
                                    secondaryPage = SecondaryPage.QNU_IMPORT
                                },
                                onCampusAliasClick = {
                                    secondaryPage = SecondaryPage.CAMPUS_ALIASES
                                },
                                onCampusMapClick = { secondaryPage = SecondaryPage.CAMPUS_MAP },
                                onStartDateClick = {
                                    if (activeSemester != null && activePeriodScheme != null) {
                                        secondaryPage = SecondaryPage.SEMESTER_SCHEDULE
                                    } else {
                                        importReturnPage = ImportReturnPage.NONE
                                        secondaryPage = SecondaryPage.QNU_IMPORT
                                    }
                                },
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
                                    secondaryPage = SecondaryPage.SNAPSHOTS
                                },
                                onPrivacyAboutClick = {
                                    secondaryPage = SecondaryPage.PRIVACY_ABOUT
                                },
                            )
                            }
                        }
                    }
                }
            }
        }
        )
    }
}

private enum class SecondaryPage {
    NONE,
    COURSE_COLORS,
    DAY_DETAIL,
    PRIVACY_ABOUT,
    PERSONALIZATION,
    BACKGROUND_CROP,
    CHANGE_CENTER,
    SYNC_CENTER,
    SNAPSHOTS,
    QNU_IMPORT,
    CAMPUS_ALIASES,
    CAMPUS_MAP,
    SEMESTER_SCHEDULE,
}

private enum class ImportReturnPage {
    NONE,
    SYNC_CENTER,
}

private suspend fun TimetableRepository.importedSchedule(semester: Semester): ImportedSchedule =
    ImportedSchedule(
        semester = semester,
        periods = periodScheme(semester.id)?.periods ?: QnuPeriodDefaults.periods(),
        state = state(semester.id),
        activities = activities(semester.id),
        academicDays = academicDays(semester.id),
        placeBindings = placeBindings(semester.id),
    )

private suspend fun TimetableRepository.semestersWithinImportWindow(): List<Semester> {
    val currentYear = LocalDate.now().year
    return semesters()
        .filter { it.schoolYear in (currentYear - 5)..currentYear }
        .filter { state(it.id).courses.isNotEmpty() }
}

private data class PageKey(
    val destination: TopDestination,
    val secondary: SecondaryPage,
)

@Composable
private fun GlassDock(selected: TopDestination, onSelect: (TopDestination) -> Unit) {
    val colors = LocalQztcColors.current
    GlassSurface(
        role = GlassRole.FUNCTIONAL,
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        pressGlint = false,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .height(52.dp),
        ) {
            val itemWidth = maxWidth / TopDestination.entries.size
            val selectedPosition by animateFloatAsState(
                targetValue = selected.ordinal.toFloat(),
                animationSpec = tween(120, easing = MotionSpec.DockPill),
                label = "dock-pill",
            )
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            x = (itemWidth * selectedPosition + 6.dp).roundToPx(),
                            y = 4.dp.roundToPx(),
                        )
                    }
                    .size(itemWidth - 12.dp, 44.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.accentSoft)
                    .border(1.dp, colors.accentSoftBorder, RoundedCornerShape(16.dp)),
            )
            Row(Modifier.fillMaxSize()) {
                TopDestination.entries.forEach { destination ->
                    val interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelect(destination) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            destination.icon,
                            contentDescription = destination.label,
                            tint = if (destination == selected) colors.accentDeep else colors.mut,
                            modifier = Modifier.size(22.dp),
                        )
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
