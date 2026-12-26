package io.github.huanmen.timetable.core.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.huanmen.timetable.core.ui.glass.GlassQuality
import io.github.huanmen.timetable.core.ui.glass.LocalBackdropColor
import io.github.huanmen.timetable.core.ui.glass.LocalGlassSettings

/**
 * How far the current backdrop is from the theme's paper tone: 0 when a light
 * photo sits behind the light theme, 1 when a black photo does.
 */
@Composable
@ReadOnlyComposable
private fun backdropMismatch(): Float {
    val colors = LocalTimetableColors.current
    val backdrop = LocalBackdropColor.current ?: return 0f
    val l = backdrop.luminance()
    return if (colors.isDark) ((l - .04f) / .5f).coerceIn(0f, 1f) else ((.8f - l) / .7f).coerceIn(0f, 1f)
}

/**
 * Page veil laid over the shared background on settings, editors and tool pages.
 * Its strength follows the backdrop so that page text keeps contrast on any photo.
 */
@Composable
@ReadOnlyComposable
fun timetableVeil(): Color {
    val colors = LocalTimetableColors.current
    if (LocalGlassSettings.current.effectiveQuality == GlassQuality.SOLID_SURFACE) return colors.solid2
    val alpha = if (colors.isDark) .58f + .34f * backdropMismatch() else .5f + .4f * backdropMismatch()
    return colors.solid2.copy(alpha = alpha)
}

@Composable
@ReadOnlyComposable
internal fun timetableCardFill(): Color {
    val colors = LocalTimetableColors.current
    val settings = LocalGlassSettings.current
    if (settings.effectiveQuality == GlassQuality.SOLID_SURFACE) return colors.solid
    val base = .84f + .11f * backdropMismatch() + (.5f - settings.contentAlpha.coerceIn(.2f, .95f)) * -.1f
    return colors.solid.copy(alpha = base.coerceIn(.8f, .97f))
}

enum class TimetableCardTone { Default, Accent, Warn, Danger, Ok }

@Composable
@ReadOnlyComposable
private fun toneTint(tone: TimetableCardTone): Color? {
    val colors = LocalTimetableColors.current
    return when (tone) {
        TimetableCardTone.Default -> null
        TimetableCardTone.Accent -> colors.accentSoft
        TimetableCardTone.Warn -> colors.warnSoft.copy(alpha = if (colors.isDark) colors.warnSoft.alpha else .7f)
        TimetableCardTone.Danger -> colors.dangerSoft.copy(alpha = if (colors.isDark) colors.dangerSoft.alpha else .7f)
        TimetableCardTone.Ok -> colors.okSoft.copy(alpha = if (colors.isDark) colors.okSoft.alpha else .7f)
    }
}

/**
 * Glass card for page content. It never samples the backdrop (that stays reserved
 * for the top bar and dock); the liquid look comes from the rim and highlight.
 */
fun Modifier.timetableGlass(
    fill: Color,
    tint: Color?,
    shape: Shape,
    dark: Boolean,
    rim: Boolean = true,
): Modifier {
    val base = this.clip(shape).background(fill).let { if (tint != null) it.background(tint) else it }
    val highlight = base.background(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (dark) .06f else .38f),
            .32f to Color.White.copy(alpha = 0f),
        ),
    )
    if (!rim) return highlight
    return highlight.border(
        1.dp,
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (dark) .16f else .95f),
                Color.White.copy(alpha = if (dark) .05f else .45f),
                (if (dark) Color.White else Color(0xFF22423B)).copy(alpha = if (dark) .04f else .07f),
            ),
        ),
        shape,
    )
}

@Composable
fun Modifier.timetableGlassCard(
    tone: TimetableCardTone = TimetableCardTone.Default,
    shape: Shape = RoundedCornerShape(TimetableCorners.content),
): Modifier = timetableGlass(timetableCardFill(), toneTint(tone), shape, LocalTimetableColors.current.isDark)

@Composable
fun TimetableCard(
    modifier: Modifier = Modifier,
    tone: TimetableCardTone = TimetableCardTone.Default,
    shape: Shape = RoundedCornerShape(TimetableCorners.content),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(TimetableSpacing.lg),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(10.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .timetableGlassCard(tone, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

/** Card title row: optional icon, bold title, trailing slot (link, value…). */
@Composable
fun TimetableCardHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = LocalTimetableColors.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = colors.accentDeep)
        Column(Modifier.weight(1f)) {
            Text(title, style = TimetableTypography.courseTitle.copy(fontWeight = FontWeight(700)), color = colors.ink)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = TimetableTypography.meta, color = colors.mut)
        }
        trailing()
    }
}

/** Group label above a card. Uses ink, not mut: it sits on the veil, not on a card. */
@Composable
fun TimetableSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalTimetableColors.current
    Row(modifier.fillMaxWidth().padding(start = 6.dp, end = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = TimetableTypography.meta.copy(fontSize = 13.sp, fontWeight = FontWeight(700)),
            color = colors.ink.copy(alpha = .78f))
        if (actionLabel != null && onAction != null) {
            Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(actionLabel, style = TimetableTypography.meta, color = colors.accentDeep)
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(16.dp), tint = colors.accentDeep)
            }
        }
    }
}

/** Icon badge colours; each is a two-stop gradient that reads on light and dark cards. */
@Immutable
enum class TimetableHue(val top: Color, val bottom: Color) {
    Accent(Color.Unspecified, Color.Unspecified),
    Teal(Color(0xFF34C3A9), Color(0xFF12907F)),
    Blue(Color(0xFF5AA9F0), Color(0xFF2F74C8)),
    Indigo(Color(0xFF8C8CF2), Color(0xFF5A5BD0)),
    Violet(Color(0xFFB98AF0), Color(0xFF8457CC)),
    Rose(Color(0xFFF58AA2), Color(0xFFD9506F)),
    Amber(Color(0xFFF7C35C), Color(0xFFE08A1E)),
    Green(Color(0xFF8BD06A), Color(0xFF4E9E3A)),
    Slate(Color(0xFF9DB0BA), Color(0xFF677D88)),
}

@Composable
fun TimetableIconBadge(icon: ImageVector, hue: TimetableHue = TimetableHue.Accent, size: Dp = 34.dp, enabled: Boolean = true) {
    val colors = LocalTimetableColors.current
    val fill = if (hue == TimetableHue.Accent) colors.accent else hue.bottom
    val ink = if (hue == TimetableHue.Accent) colors.onAccent else Color.White
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * .32f)).background(fill.copy(alpha = if (enabled) 1f else .45f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * .56f), tint = ink)
    }
}

/**
 * Settings/list row: [badge] title / subtitle … value ›. Put rows inside a
 * [TimetableCard] with zero padding; pass [divider] for every row but the last.
 */
@Composable
fun TimetableListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    hue: TimetableHue = TimetableHue.Accent,
    value: String? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    divider: Boolean = false,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = LocalTimetableColors.current
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp)
                .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
                .padding(horizontal = TimetableSpacing.lg, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                TimetableIconBadge(icon, if (danger) TimetableHue.Rose else hue, enabled = enabled)
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = TimetableTypography.courseTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight(600)),
                    color = when { !enabled -> colors.faint; danger -> colors.danger; else -> colors.ink },
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank()) Text(subtitle, style = TimetableTypography.meta.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                    color = if (enabled) colors.mut else colors.faint, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            when {
                trailing != null -> Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
                else -> {
                    if (value != null) Text(value, Modifier.widthIn(max = 140.dp), style = TimetableTypography.meta, color = colors.mut,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (showChevron && onClick != null && !danger) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
                        Modifier.size(20.dp), tint = colors.faint)
                }
            }
        }
        if (divider) TimetableDivider(Modifier.padding(start = if (icon != null) 64.dp else TimetableSpacing.lg))
    }
}

@Composable
fun TimetableDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(LocalTimetableColors.current.line))
}

/** Dismissible hint card for features that are easy to miss. */
@Composable
fun TimetableTipCard(
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector = Icons.Outlined.Lightbulb,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    val colors = LocalTimetableColors.current
    Row(
        modifier.fillMaxWidth().timetableGlassCard(TimetableCardTone.Accent).padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        TimetableIconBadge(icon, size = 30.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(top = 1.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (title != null) Text(title, style = TimetableTypography.courseTitle.copy(fontSize = 14.sp, fontWeight = FontWeight(700)), color = colors.ink)
            Text(text, style = TimetableTypography.meta.copy(fontSize = 12.5.sp, lineHeight = 18.sp), color = colors.ink.copy(alpha = .82f))
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                TimetableButton(onClick = onAction, tone = TimetableButtonTone.Tonal, small = true) { Text(actionLabel) }
            }
        }
        if (onDismiss != null) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Outlined.Close, "不再提示", Modifier.size(16.dp), tint = colors.mut)
            }
        }
    }
}

/** Empty or first-use state: badge, title, explanation and up to two actions. */
@Composable
fun TimetableEmptyState(
    title: String,
    message: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    pose: TimetableMascotPose? = null,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    steps: List<String> = emptyList(),
) {
    val colors = LocalTimetableColors.current
    Column(
        modifier.fillMaxWidth().timetableGlassCard(shape = RoundedCornerShape(26.dp)).padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            pose != null -> TimetableMascot(pose, size = if (pose.scene) 150.dp else 84.dp)
            icon != null -> TimetableIconBadge(icon, size = 56.dp)
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = TimetableTypography.pageTitle.copy(fontSize = 19.sp, lineHeight = 25.sp), color = colors.ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(message, style = TimetableTypography.body.copy(lineHeight = 21.sp), color = colors.mut, textAlign = TextAlign.Center)
        if (steps.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                steps.forEachIndexed { index, step -> TimetableStep(index + 1, step) }
            }
        }
        if (primaryLabel != null && onPrimary != null) {
            Spacer(Modifier.height(18.dp))
            TimetableButton(onClick = onPrimary, modifier = Modifier.fillMaxWidth()) { Text(primaryLabel) }
        }
        if (secondaryLabel != null && onSecondary != null) {
            Spacer(Modifier.height(8.dp))
            TimetableButton(onClick = onSecondary, modifier = Modifier.fillMaxWidth(), tone = TimetableButtonTone.Quiet) { Text(secondaryLabel) }
        }
    }
}

@Composable
fun TimetableStep(number: Int, text: String, done: Boolean = false) {
    val colors = LocalTimetableColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(if (done) colors.accent else colors.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (done) "✓" else "$number", style = TimetableTypography.meta.copy(fontWeight = FontWeight(800)),
                color = if (done) colors.onAccent else colors.accentDeep)
        }
        Text(text, Modifier.weight(1f), style = TimetableTypography.body, color = if (done) colors.mut else colors.ink)
    }
}

/** Whole-row single choice used in choice sheets. */
@Composable
fun TimetableChoiceRow(label: String, selected: Boolean, modifier: Modifier = Modifier, subtitle: String? = null, onClick: () -> Unit) {
    val colors = LocalTimetableColors.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.fillMaxWidth().heightIn(min = 54.dp).clip(shape)
            .background(if (selected) colors.accentSoft else Color.Transparent)
            .border(if (selected) 1.5.dp else 0.dp, if (selected) colors.accent.copy(alpha = .55f) else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = TimetableTypography.body.copy(fontSize = 15.sp, fontWeight = if (selected) FontWeight(650) else FontWeight(450)),
                color = if (selected) colors.accentDeep else colors.ink)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = TimetableTypography.meta, color = colors.mut)
        }
        TimetableRadioButton(selected, null)
    }
}

/** Small status capsule: 未读, 重要, 已同步… */
@Composable
fun TimetablePill(text: String, modifier: Modifier = Modifier, tone: TimetableCardTone = TimetableCardTone.Accent) {
    val colors = LocalTimetableColors.current
    val (bg, fg) = when (tone) {
        TimetableCardTone.Default -> colors.ink.copy(alpha = .07f) to colors.mut
        TimetableCardTone.Accent -> colors.accentSoft to colors.accentDeep
        TimetableCardTone.Warn -> colors.warnSoft to colors.warn
        TimetableCardTone.Danger -> colors.dangerSoft to colors.danger
        TimetableCardTone.Ok -> colors.okSoft to colors.okInk
    }
    Text(text, modifier.clip(RoundedCornerShape(TimetableCorners.pill)).background(bg).padding(horizontal = 8.dp, vertical = 2.dp),
        style = TimetableTypography.compact, color = fg, maxLines = 1)
}

/** Snackbar host drawn as an inverted glass capsule that stays legible on any page. */
@Composable
fun TimetableSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val colors = LocalTimetableColors.current
    SnackbarHost(hostState, modifier) { data ->
        val surface = if (colors.isDark) Color(0xFFE9F2EF) else Color(0xFF17262B)
        val ink = if (colors.isDark) Color(0xFF10201C) else Color(0xFFF2F7F5)
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(surface.copy(alpha = .94f))
                .border(1.dp, Color.White.copy(alpha = if (colors.isDark) .5f else .12f), RoundedCornerShape(18.dp))
                .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                .heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(data.visuals.message, Modifier.weight(1f).padding(vertical = 6.dp), style = TimetableTypography.body, color = ink)
            val action = data.visuals.actionLabel
            if (action != null) {
                TextButton(onClick = { data.performAction() }) {
                    Text(action, style = TimetableTypography.body.copy(fontWeight = FontWeight(700)),
                        color = if (colors.isDark) Color(0xFF0B6D61) else Color(0xFF6FE0CC))
                }
            }
        }
    }
}
