package cn.qztc.timetable

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cn.qztc.timetable.core.domain.model.HomePreference
import cn.qztc.timetable.core.domain.model.HomeView
import cn.qztc.timetable.core.domain.model.WeekendDisplayMode
import cn.qztc.timetable.core.ui.theme.QztcThemeMode
import cn.qztc.timetable.core.ui.background.BackgroundMotion
import cn.qztc.timetable.core.ui.background.BackgroundSource
import cn.qztc.timetable.core.ui.glass.GlassQuality
import cn.qztc.timetable.core.ui.glass.GlassSettings
import cn.qztc.timetable.core.ui.theme.CoursePalette
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private const val DEFAULT_LAST_DESTINATION = "today"

val Context.qztcDataStore: DataStore<Preferences> by preferencesDataStore(name = "qztc_preferences")

data class AppPreferences(
    val homePreference: HomePreference = HomePreference.TODAY,
    val lastDestination: HomeView = HomeView.TODAY,
    val themeMode: QztcThemeMode = QztcThemeMode.SYSTEM,
    val syncEnabled: Boolean = false,
    val syncIntervalHours: Int = 2,
    val remindersEnabled: Boolean = false,
    val reminderMinutes: Int = 15,
    /** Per-course override in minutes; zero means this course does not notify. */
    val courseReminderOverrides: Map<String, Int> = emptyMap(),
    val backgroundSource: BackgroundSource = BackgroundSource.SCENE,
    val backgroundMotion: BackgroundMotion = BackgroundMotion.DYNAMIC,
    val backgroundImagePath: String? = null,
    val backgroundPositionX: Float = .5f,
    val backgroundPositionY: Float = .5f,
    val glassQuality: GlassQuality = GlassQuality.FULL_LENS,
    val functionalAlpha: Float = .45f,
    val functionalBlur: Float = 13f,
    val contentAlpha: Float = .50f,
    val contentBlur: Float = 14f,
    val weekendDisplayMode: WeekendDisplayMode = WeekendDisplayMode.HIDE_EMPTY,
    /** Built-in palette indexes (0..7) or custom opaque ARGB colors. */
    val coursePresetColors: List<Int> = CoursePalette.indices.toList(),
) {
    fun startDestination(): TopDestination = when (homePreference) {
        HomePreference.TODAY -> TopDestination.Today
        HomePreference.WEEK -> TopDestination.Week
        HomePreference.LAST -> when (lastDestination) {
            HomeView.WEEK -> TopDestination.Week
            else -> TopDestination.Today
        }
    }

    fun glassSettings(apiLevel: Int, lowMemory: Boolean): GlassSettings = GlassSettings(
        quality = glassQuality,
        functionalAlpha = functionalAlpha.coerceIn(.15f, .80f),
        functionalBlur = functionalBlur.coerceIn(0f, 30f).dp,
        contentAlpha = contentAlpha.coerceIn(.20f, .95f),
        contentBlur = contentBlur.coerceIn(0f, 30f).dp,
        apiLevel = apiLevel,
        lowMemory = lowMemory,
    )
}

class AppPreferencesStore(private val dataStore: DataStore<Preferences>) {
    private object Keys {
        val homePreference = stringPreferencesKey("home_preference")
        val lastDestination = stringPreferencesKey("last_destination")
        val themeMode = stringPreferencesKey("theme_mode")
        val syncEnabled = booleanPreferencesKey("sync_enabled")
        val syncIntervalHours = intPreferencesKey("sync_interval_hours")
        val remindersEnabled = booleanPreferencesKey("reminders_enabled")
        val reminderMinutes = intPreferencesKey("reminder_minutes")
        val courseReminderOverrides = stringPreferencesKey("course_reminder_overrides")
        val backgroundSource = stringPreferencesKey("background_source")
        val backgroundMotion = stringPreferencesKey("background_motion")
        val backgroundImagePath = stringPreferencesKey("background_image_path")
        val backgroundPositionX = floatPreferencesKey("background_position_x")
        val backgroundPositionY = floatPreferencesKey("background_position_y")
        val glassQuality = stringPreferencesKey("glass_quality")
        val functionalAlpha = floatPreferencesKey("glass_functional_alpha")
        val functionalBlur = floatPreferencesKey("glass_functional_blur")
        val contentAlpha = floatPreferencesKey("glass_content_alpha")
        val contentBlur = floatPreferencesKey("glass_content_blur")
        val weekendDisplayMode = stringPreferencesKey("weekend_display_mode")
        val coursePresetColors = stringPreferencesKey("course_preset_colors")
    }

    val preferences: Flow<AppPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { values ->
            AppPreferences(
                homePreference = values[Keys.homePreference].toHomePreference(),
                lastDestination = values[Keys.lastDestination].toHomeView(),
                themeMode = values[Keys.themeMode].toThemeMode(),
                syncEnabled = values[Keys.syncEnabled] ?: false,
                syncIntervalHours = (values[Keys.syncIntervalHours] ?: 2).coerceIn(1, 24),
                remindersEnabled = values[Keys.remindersEnabled] ?: false,
                reminderMinutes = (values[Keys.reminderMinutes] ?: 15).coerceIn(0, 60),
                courseReminderOverrides = values[Keys.courseReminderOverrides].toCourseReminderOverrides(),
                backgroundSource = values[Keys.backgroundSource].toBackgroundSource(),
                backgroundMotion = values[Keys.backgroundMotion].toBackgroundMotion(),
                backgroundImagePath = values[Keys.backgroundImagePath],
                backgroundPositionX = values[Keys.backgroundPositionX]?.coerceIn(0f, 1f) ?: .5f,
                backgroundPositionY = values[Keys.backgroundPositionY]?.coerceIn(0f, 1f) ?: .5f,
                glassQuality = values[Keys.glassQuality].toGlassQuality(),
                functionalAlpha = values[Keys.functionalAlpha]?.coerceIn(.15f, .80f) ?: .45f,
                functionalBlur = values[Keys.functionalBlur]?.coerceIn(0f, 30f) ?: 13f,
                contentAlpha = values[Keys.contentAlpha]?.coerceIn(.20f, .95f) ?: .50f,
                contentBlur = values[Keys.contentBlur]?.coerceIn(0f, 30f) ?: 14f,
                weekendDisplayMode = values[Keys.weekendDisplayMode].toWeekendDisplayMode(),
                coursePresetColors = values[Keys.coursePresetColors].toCoursePresetColors(),
            )
        }

    suspend fun setHomePreference(value: HomePreference) {
        dataStore.edit { it[Keys.homePreference] = value.name.lowercase() }
    }

    suspend fun setLastDestination(value: HomeView) {
        if (value == HomeView.MINE) return
        dataStore.edit { it[Keys.lastDestination] = value.name.lowercase() }
    }

    suspend fun setThemeMode(value: QztcThemeMode) {
        dataStore.edit { it[Keys.themeMode] = value.name.lowercase() }
    }

    suspend fun setSyncEnabled(value: Boolean) {
        dataStore.edit { it[Keys.syncEnabled] = value }
    }

    suspend fun setSyncIntervalHours(value: Int) {
        dataStore.edit { it[Keys.syncIntervalHours] = value.coerceIn(1, 24) }
    }

    suspend fun setRemindersEnabled(value: Boolean) {
        dataStore.edit { it[Keys.remindersEnabled] = value }
    }

    suspend fun setReminderMinutes(value: Int) {
        dataStore.edit { it[Keys.reminderMinutes] = value.coerceIn(0, 60) }
    }

    suspend fun setCourseReminderOverride(courseId: String, minutes: Int?) {
        if (courseId.isBlank()) return
        dataStore.edit { values ->
            val overrides = values[Keys.courseReminderOverrides].toCourseReminderOverrides().toMutableMap()
            if (minutes == null) overrides.remove(courseId) else overrides[courseId] = minutes.coerceIn(0, 60)
            values[Keys.courseReminderOverrides] = overrides.toCourseReminderOverrideText()
        }
    }

    suspend fun setBackgroundSource(value: BackgroundSource) {
        dataStore.edit { it[Keys.backgroundSource] = value.name.lowercase() }
    }

    suspend fun setBackgroundMotion(value: BackgroundMotion) {
        dataStore.edit { it[Keys.backgroundMotion] = value.name.lowercase() }
    }

    suspend fun setBackgroundImage(path: String, positionX: Float, positionY: Float) {
        dataStore.edit {
            it[Keys.backgroundImagePath] = path
            it[Keys.backgroundPositionX] = positionX.coerceIn(0f, 1f)
            it[Keys.backgroundPositionY] = positionY.coerceIn(0f, 1f)
            it[Keys.backgroundSource] = BackgroundSource.IMAGE.name.lowercase()
            if (it[Keys.backgroundMotion] == BackgroundMotion.OFF.name.lowercase()) {
                it[Keys.backgroundMotion] = BackgroundMotion.STATIC.name.lowercase()
            }
        }
    }

    suspend fun setGlassQuality(value: GlassQuality) {
        dataStore.edit { it[Keys.glassQuality] = value.name.lowercase() }
    }

    suspend fun setFunctionalAlpha(value: Float) {
        dataStore.edit { it[Keys.functionalAlpha] = value.coerceIn(.15f, .80f) }
    }

    suspend fun setFunctionalBlur(value: Float) {
        dataStore.edit { it[Keys.functionalBlur] = value.coerceIn(0f, 30f) }
    }

    suspend fun setContentAlpha(value: Float) {
        dataStore.edit { it[Keys.contentAlpha] = value.coerceIn(.20f, .95f) }
    }

    suspend fun setContentBlur(value: Float) {
        dataStore.edit { it[Keys.contentBlur] = value.coerceIn(0f, 30f) }
    }

    suspend fun setWeekendDisplayMode(value: WeekendDisplayMode) {
        dataStore.edit { it[Keys.weekendDisplayMode] = value.name.lowercase() }
    }

    suspend fun setCoursePresetColors(value: List<Int>) {
        dataStore.edit { it[Keys.coursePresetColors] = value.distinct().joinToString(",") }
    }

    suspend fun resetGlassParameters() {
        resetFunctionalGlassParameters()
        resetContentGlassParameters()
    }

    suspend fun resetFunctionalGlassParameters() {
        dataStore.edit {
            it[Keys.functionalAlpha] = .45f
            it[Keys.functionalBlur] = 13f
        }
    }

    suspend fun resetContentGlassParameters() {
        dataStore.edit {
            it[Keys.contentAlpha] = .50f
            it[Keys.contentBlur] = 14f
        }
    }
}

private fun String?.toHomePreference(): HomePreference = when (this) {
    "week" -> HomePreference.WEEK
    "last" -> HomePreference.LAST
    else -> HomePreference.TODAY
}

private fun String?.toHomeView(): HomeView = when (this ?: DEFAULT_LAST_DESTINATION) {
    "week" -> HomeView.WEEK
    else -> HomeView.TODAY
}

private fun String?.toThemeMode(): QztcThemeMode = when (this) {
    "light" -> QztcThemeMode.LIGHT
    "dark" -> QztcThemeMode.DARK
    else -> QztcThemeMode.SYSTEM
}

private fun String?.toBackgroundSource(): BackgroundSource = when (this) {
    "image" -> BackgroundSource.IMAGE
    else -> BackgroundSource.SCENE
}

private fun String?.toBackgroundMotion(): BackgroundMotion = when (this) {
    "static" -> BackgroundMotion.STATIC
    "off" -> BackgroundMotion.OFF
    else -> BackgroundMotion.DYNAMIC
}

private fun String?.toGlassQuality(): GlassQuality = when (this) {
    "blur_tint" -> GlassQuality.BLUR_TINT
    "solid_surface" -> GlassQuality.SOLID_SURFACE
    else -> GlassQuality.FULL_LENS
}

internal fun String?.toWeekendDisplayMode(): WeekendDisplayMode = when (this) {
    "show_all" -> WeekendDisplayMode.SHOW_ALL
    "fold_empty" -> WeekendDisplayMode.FOLD_EMPTY
    "hide_empty" -> WeekendDisplayMode.HIDE_EMPTY
    else -> WeekendDisplayMode.HIDE_EMPTY
}

private fun String?.toCoursePresetColors(): List<Int> =
    if (this == null) {
        CoursePalette.indices.toList()
    } else if (this.isBlank()) {
        emptyList()
    } else {
        this.split(',').mapNotNull { it.trim().toIntOrNull() }.distinct()
    }

private fun String?.toCourseReminderOverrides(): Map<String, Int> =
    this.orEmpty()
        .lineSequence()
        .mapNotNull { line ->
            val divider = line.lastIndexOf('\t')
            if (divider <= 0) return@mapNotNull null
            val courseId = line.take(divider)
            val minutes = line.drop(divider + 1).toIntOrNull()?.takeIf { it in 0..60 } ?: return@mapNotNull null
            courseId to minutes
        }
        .toMap()

private fun Map<String, Int>.toCourseReminderOverrideText(): String =
    entries
        .filter { (courseId, minutes) -> courseId.isNotBlank() && minutes in 0..60 && '\t' !in courseId && '\n' !in courseId }
        .sortedBy { it.key }
        .joinToString("\n") { "${it.key}\t${it.value}" }
