package cn.qztc.timetable.core.ui.glass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

internal val LocalGlassHazeState = staticCompositionLocalOf<HazeState?> { null }

/** A single source layer keeps backdrop capture bounded regardless of the number of glass controls. */
@Composable
fun GlassBackdropHost(content: @Composable () -> Unit) {
    val colors = LocalQztcColors.current
    val hazeState = remember { HazeState() }
    CompositionLocalProvider(LocalGlassHazeState provides hazeState) {
        Box(Modifier.fillMaxSize()) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState),
            ) {
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(
                            colors.appBg,
                            colors.accent.copy(alpha = if (colors.isDark) .20f else .12f),
                            colors.appBg,
                            if (colors.isDark) Color(0xFF20344A) else Color(0xFFD7E7F1),
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                )
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, colors.glassHighlight.copy(alpha = .11f), Color.Transparent),
                        start = Offset(-size.width * .2f, size.height * .15f),
                        end = Offset(size.width * 1.15f, size.height * .55f),
                    ),
                )
            }
            content()
        }
    }
}
