package cn.qztc.timetable

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cn.qztc.timetable.core.domain.model.HomePreference
import cn.qztc.timetable.core.domain.model.HomeView
import cn.qztc.timetable.core.ui.theme.QztcThemeMode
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
) {
    fun startDestination(): TopDestination = when (homePreference) {
        HomePreference.TODAY -> TopDestination.Today
        HomePreference.WEEK -> TopDestination.Week
        HomePreference.LAST -> when (lastDestination) {
            HomeView.WEEK -> TopDestination.Week
            else -> TopDestination.Today
        }
    }
}

class AppPreferencesStore(private val dataStore: DataStore<Preferences>) {
    private object Keys {
        val homePreference = stringPreferencesKey("home_preference")
        val lastDestination = stringPreferencesKey("last_destination")
        val themeMode = stringPreferencesKey("theme_mode")
        val syncEnabled = booleanPreferencesKey("sync_enabled")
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
