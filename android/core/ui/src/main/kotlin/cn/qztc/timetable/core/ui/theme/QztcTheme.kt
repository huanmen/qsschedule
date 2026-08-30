package cn.qztc.timetable.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import cn.qztc.timetable.core.ui.glass.GlassSettings
import cn.qztc.timetable.core.ui.glass.LocalGlassSettings

@Immutable
enum class QztcThemeMode { SYSTEM, LIGHT, DARK }

private val QztcMaterialTypography = Typography(
    headlineSmall = QztcTypography.pageTitle,
    titleLarge = QztcTypography.pageTitle,
    titleMedium = QztcTypography.courseTitle,
    bodyLarge = QztcTypography.body,
    bodyMedium = QztcTypography.body,
    bodySmall = QztcTypography.meta,
    labelLarge = QztcTypography.courseTitle,
    labelMedium = QztcTypography.meta,
    labelSmall = QztcTypography.compact,
)

@Composable
fun QztcTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    glassSettings: GlassSettings = GlassSettings(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) QztcDarkColors else QztcLightColors
    val materialScheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.appBg,
            onBackground = colors.ink,
            surface = colors.solid,
            onSurface = colors.ink,
            error = colors.danger,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.appBg,
            onBackground = colors.ink,
            surface = colors.solid,
            onSurface = colors.ink,
            error = colors.danger,
        )
    }
    CompositionLocalProvider(
        LocalQztcColors provides colors,
        LocalGlassSettings provides glassSettings,
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = QztcMaterialTypography,
            content = content,
        )
    }
}
