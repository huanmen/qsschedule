package io.github.huanmen.timetable.core.ui.glass

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors

internal val LocalGlassHazeState = staticCompositionLocalOf<HazeState?> { null }
// Suspension flips on every scroll and tab change. Glass surfaces read it
// through this function so only they recompose, never the page host.
internal val LocalGlassEffectsSuspended = compositionLocalOf<() -> Boolean> { { false } }

/** A single source layer keeps backdrop capture bounded regardless of the number of glass controls. */
@Composable
fun GlassBackdropHost(
    background: @Composable BoxScope.() -> Unit,
    content: @Composable () -> Unit,
    suspendEffects: Boolean = false,
    backdropColor: androidx.compose.ui.graphics.Color? = null,
) {
    val suspended = rememberUpdatedState(suspendEffects)
    GlassBackdropHost(background, content, effectsSuspended = { suspended.value }, backdropColor = backdropColor)
}

/** [effectsSuspended] is read by glass surfaces only; changing it never recomposes [content]. */
@Composable
fun GlassBackdropHost(
    background: @Composable BoxScope.() -> Unit,
    content: @Composable () -> Unit,
    effectsSuspended: () -> Boolean,
    backdropColor: androidx.compose.ui.graphics.Color? = null,
) {
    val hazeState = remember { HazeState() }
    val base = LocalTimetableColors.current.appBg
    CompositionLocalProvider(
        LocalGlassHazeState provides hazeState,
        LocalGlassEffectsSuspended provides effectsSuspended,
        LocalBackdropColor provides backdropColor,
    ) {
        Box(Modifier.fillMaxSize().background(base)) {
            // Keep the source attached so navigation never changes the material.
            // Only interaction animation is paused; the shared background is stable.
            val sourceModifier = Modifier.fillMaxSize().hazeSource(state = hazeState).background(base)
            Box(sourceModifier, content = background)
            content()
        }
    }
}
