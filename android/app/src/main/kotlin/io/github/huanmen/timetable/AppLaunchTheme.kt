package io.github.huanmen.timetable

import io.github.huanmen.timetable.core.ui.theme.TimetablePalette
import io.github.huanmen.timetable.core.ui.theme.TimetableThemeMode

/** Stable resource names let Android retain the correct starting window across process death. */
internal fun appLaunchTheme(mode: TimetableThemeMode, palette: TimetablePalette): Int = when (palette) {
    TimetablePalette.ORIGINAL -> when (mode) {
        TimetableThemeMode.SYSTEM -> R.style.Theme_TimetableLaunch_Original_System
        TimetableThemeMode.LIGHT -> R.style.Theme_TimetableLaunch_Original_Light
        TimetableThemeMode.DARK -> R.style.Theme_TimetableLaunch_Original_Dark
    }
    TimetablePalette.SODA -> when (mode) {
        TimetableThemeMode.SYSTEM -> R.style.Theme_TimetableLaunch_Soda_System
        TimetableThemeMode.LIGHT -> R.style.Theme_TimetableLaunch_Soda_Light
        TimetableThemeMode.DARK -> R.style.Theme_TimetableLaunch_Soda_Dark
    }
    TimetablePalette.CITRUS -> when (mode) {
        TimetableThemeMode.SYSTEM -> R.style.Theme_TimetableLaunch_Citrus_System
        TimetableThemeMode.LIGHT -> R.style.Theme_TimetableLaunch_Citrus_Light
        TimetableThemeMode.DARK -> R.style.Theme_TimetableLaunch_Citrus_Dark
    }
}
