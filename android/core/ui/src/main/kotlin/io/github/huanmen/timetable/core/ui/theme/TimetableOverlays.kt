package io.github.huanmen.timetable.core.ui.theme

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogWindowProvider
import io.github.huanmen.timetable.core.ui.glass.GlassQuality
import io.github.huanmen.timetable.core.ui.glass.LocalGlassSettings
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

enum class TimetableButtonTone { Primary, Tonal, Quiet, Danger }

/** Buttons placed in a dialog action column stretch to its width. */
private val LocalTimetableButtonFill = compositionLocalOf { false }

@Composable
fun TimetableButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: TimetableButtonTone = TimetableButtonTone.Primary,
    enabled: Boolean = true,
    small: Boolean = false,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalTimetableColors.current
    val (container, ink) = when (tone) {
        TimetableButtonTone.Primary -> colors.accent to colors.onAccent
        TimetableButtonTone.Tonal -> colors.accentSoft to colors.accentDeep
        TimetableButtonTone.Quiet -> colors.ink.copy(alpha = if (colors.isDark) .10f else .07f) to colors.ink
        TimetableButtonTone.Danger -> colors.dangerSoft to colors.danger
    }
    val disabledContainer = if (tone == TimetableButtonTone.Primary) colors.line2 else container.copy(alpha = container.alpha * .55f)
    val shape = RoundedCornerShape(if (small) 12.dp else 15.dp)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .97f else 1f, spring(dampingRatio = .6f, stiffness = 900f), label = "button-press")
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .then(if (LocalTimetableButtonFill.current) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = if (small) 36.dp else 46.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = ink,
            disabledContainerColor = disabledContainer,
            disabledContentColor = colors.faint,
        ),
        elevation = null,
        interactionSource = source,
        contentPadding = contentPadding ?: PaddingValues(horizontal = if (small) 14.dp else 20.dp),
    ) {
        ProvideTextStyle(buttonTextStyle(small)) { content() }
    }
}

private fun buttonTextStyle(small: Boolean) = TimetableTypography.body.copy(
    fontSize = if (small) 12.5.sp else 14.sp,
    fontWeight = FontWeight(650),
)

/**
 * Themed replacement for Material's AlertDialog: centred card, start-aligned
 * content and full-width actions with the confirm action above dismiss.
 */
@Composable
fun TimetableAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    danger: Boolean = false,
    containerColor: Color = Color.Unspecified,
    properties: DialogProperties = DialogProperties(),
) {
    val colors = LocalTimetableColors.current
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
            securePolicy = properties.securePolicy,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = properties.decorFitsSystemWindows,
        ),
    ) {
        val blurred = rememberWindowBlur(radius = 28.dp)
        Surface(
            modifier = modifier.padding(horizontal = 24.dp, vertical = 32.dp).widthIn(max = 360.dp).fillMaxWidth()
                .border(1.dp, rimBrush(colors.isDark), RoundedCornerShape(26.dp)),
            shape = RoundedCornerShape(26.dp),
            color = if (containerColor != Color.Unspecified) containerColor else colors.solid.copy(alpha = if (blurred) .9f else 1f),
            contentColor = colors.ink,
            shadowElevation = 12.dp,
        ) {
            Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 18.dp)) {
                if (icon != null) {
                    Box(
                        Modifier.align(Alignment.CenterHorizontally).size(52.dp)
                            .background(if (danger) colors.dangerSoft else colors.accentSoft, RoundedCornerShape(18.dp))
                            .border(1.dp, if (danger) colors.danger.copy(alpha = .18f) else colors.accentSoftBorder, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides if (danger) colors.danger else colors.accentDeep) { icon() }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if (title != null) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = if (icon != null) Alignment.Center else Alignment.CenterStart) {
                        CompositionLocalProvider(LocalContentColor provides colors.ink) {
                            ProvideTextStyle(TimetableTypography.courseTitle.copy(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight(700),
                                textAlign = if (icon != null) TextAlign.Center else TextAlign.Start)) { title() }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (text != null) {
                    Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                        CompositionLocalProvider(LocalContentColor provides colors.mut) {
                            ProvideTextStyle(TimetableTypography.body.copy(lineHeight = 22.sp)) { text() }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                CompositionLocalProvider(LocalTimetableButtonFill provides true) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        confirmButton()
                        dismissButton?.invoke()
                    }
                }
            }
        }
    }
}

private val SheetShape: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

@Composable
fun TimetableSheetHandle() {
    Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(width = 38.dp, height = 5.dp)
        .background(LocalTimetableColors.current.line2, RoundedCornerShape(3.dp)))
}

/** ModalBottomSheet with the app's surface, corner radius, handle and scrim. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),   // half-open sheets hid their own buttons
    containerColor: Color = Color.Unspecified,
    dragHandle: (@Composable () -> Unit)? = { TimetableSheetHandle() },
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalTimetableColors.current
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = SheetShape,
        containerColor = if (containerColor == Color.Unspecified) colors.solid else containerColor,
        contentColor = colors.ink,
        tonalElevation = 0.dp,
        scrimColor = Color(0xFF0B1F26).copy(alpha = if (colors.isDark) .46f else .26f),
        dragHandle = dragHandle,
    ) {
        // The sheet itself stays opaque for text; the blur frosts what the scrim covers.
        rememberWindowBlur(radius = 18.dp)
        content()
    }
}

/** Title row used at the top of sheets: bold title with optional trailing content. */
@Composable
fun TimetableSheetTitle(title: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = TimetableTypography.courseTitle.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight(700)),
            color = LocalTimetableColors.current.ink)
        trailing()
    }
}

internal fun rimBrush(dark: Boolean): Brush = Brush.verticalGradient(
    listOf(
        Color.White.copy(alpha = if (dark) .18f else .9f),
        Color.White.copy(alpha = if (dark) .04f else .3f),
    ),
)

/**
 * Frosts whatever lies behind the current dialog window (API 31+). Returns
 * whether the system really applies it: battery saver, low-end devices and the
 * solid glass tier keep it off, and callers then stay opaque.
 */
@Composable
internal fun rememberWindowBlur(radius: Dp): Boolean {
    var active by remember { mutableStateOf(false) }
    val allowed = Build.VERSION.SDK_INT >= 31 &&
        LocalGlassSettings.current.effectiveQuality != GlassQuality.SOLID_SURFACE
    val view = LocalView.current
    val px = with(LocalDensity.current) { radius.roundToPx() }
    DisposableEffect(view, allowed, px) {
        var node: Any? = view
        var window: android.view.Window? = null
        while (node is android.view.View) {
            if (node is DialogWindowProvider) { window = node.window; break }
            node = node.parent
        }
        val wm = view.context.getSystemService(WindowManager::class.java)
        if (!allowed || window == null || wm == null || Build.VERSION.SDK_INT < 31) {
            active = false
            return@DisposableEffect onDispose { }
        }
        val target = window
        val listener = java.util.function.Consumer<Boolean> { enabled ->
            active = enabled
            if (enabled) {
                target.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                target.attributes = target.attributes.apply { blurBehindRadius = px }
            } else {
                target.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            }
        }
        wm.addCrossWindowBlurEnabledListener(listener)
        onDispose { wm.removeCrossWindowBlurEnabledListener(listener) }
    }
    return active
}
