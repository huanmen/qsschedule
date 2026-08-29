package cn.qztc.timetable.core.ui.glass

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

internal val LocalGlassHazeState = staticCompositionLocalOf<HazeState?> { null }

/** A single source layer keeps backdrop capture bounded regardless of the number of glass controls. */
@Composable
fun GlassBackdropHost(
    background: @Composable BoxScope.() -> Unit,
    content: @Composable () -> Unit,
) {
    val hazeState = remember { HazeState() }
    CompositionLocalProvider(LocalGlassHazeState provides hazeState) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState),
                content = background,
            )
            content()
        }
    }
}
