package io.github.huanmen.timetable.core.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Immutable
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.huanmen.timetable.core.ui.glass.LocalGlassSettings
import kotlinx.coroutines.launch

@Composable
@ReadOnlyComposable
internal fun accentGradient(): Brush {
    val colors = LocalTimetableColors.current
    return Brush.linearGradient(listOf(colors.controlStart(), colors.controlEnd()))
}

private const val LIGHT_CONTROL_WASH = .28f

/** Light theme controls use a lifted accent so on-states read as airy glass, not a heavy fill. */
fun TimetableColors.controlStart(): Color = if (isDark) gradientStart else lerp(gradientStart, Color.White, LIGHT_CONTROL_WASH)
fun TimetableColors.controlEnd(): Color = if (isDark) gradientEnd else lerp(gradientEnd, Color.White, LIGHT_CONTROL_WASH)

/** Two independently sprung edges: the leading edge runs ahead and the trailing one catches up, like a drop. */
@Stable
class LiquidEdges internal constructor(
    internal val left: Animatable<Float, AnimationVector1D>,
    internal val right: Animatable<Float, AnimationVector1D>,
) {
    /** Fractions of the track width; read them in the draw phase. */
    val start: Float get() = left.value
    val end: Float get() = right.value
}

@Composable
fun rememberLiquidEdges(index: Int, count: Int): LiquidEdges {
    val reduceMotion = LocalGlassSettings.current.reduceMotion
    val n = count.coerceAtLeast(1).toFloat()
    val edges = remember { LiquidEdges(Animatable(index / n), Animatable((index + 1) / n)) }
    LaunchedEffect(index, count, reduceMotion) {
        val l = index / n
        val r = (index + 1) / n
        if (reduceMotion) {
            edges.left.snapTo(l); edges.right.snapTo(r); return@LaunchedEffect
        }
        val movingRight = l > edges.left.value
        val lead = spring<Float>(dampingRatio = .8f, stiffness = 1100f)
        val trail = spring<Float>(dampingRatio = .74f, stiffness = 360f)
        launch { edges.left.animateTo(l, if (movingRight) trail else lead) }
        launch { edges.right.animateTo(r, if (movingRight) lead else trail) }
    }
    return edges
}

@Composable
fun TimetableSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
) {
    Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled,
        interactionSource = interactionSource)
}

@Composable
fun TimetableCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
) {
    val colors = LocalTimetableColors.current
    val progress by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = .7f, stiffness = 700f), label = "checkbox")
    val brush = accentGradient()
    val border = colors.ink.copy(alpha = .3f)
    val toggle = if (onCheckedChange != null) Modifier.toggleable(checked, interactionSource, null, enabled, Role.Checkbox, onCheckedChange) else Modifier
    Box(modifier.minimumInteractiveComponentSize().then(toggle), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(22.dp).alpha(if (enabled) 1f else .45f)) {
            val corner = CornerRadius(7.dp.toPx())
            if (progress < 1f) drawRoundRect(border, cornerRadius = corner, style = Stroke(1.6.dp.toPx()))
            if (progress > 0f) {
                drawRoundRect(brush, alpha = progress, cornerRadius = corner)
                val path = Path().apply {
                    moveTo(size.width * .27f, size.height * .52f)
                    lineTo(size.width * .44f, size.height * .69f)
                    lineTo(size.width * .75f, size.height * .34f)
                }
                drawPath(path, colors.onGradient.copy(alpha = progress), style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
fun TimetableRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
) {
    val colors = LocalTimetableColors.current
    val progress by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = .6f, stiffness = 600f), label = "radio")
    val brush = accentGradient()
    val border = colors.ink.copy(alpha = .3f)
    val select = if (onClick != null) Modifier.selectable(selected, interactionSource, null, enabled, Role.RadioButton, onClick) else Modifier
    Box(modifier.minimumInteractiveComponentSize().then(select), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(22.dp).alpha(if (enabled) 1f else .45f)) {
            val r = size.minDimension / 2
            drawCircle(border, r - .8.dp.toPx(), style = Stroke(1.6.dp.toPx()))
            if (progress > 0f) {
                drawCircle(brush, r * (.6f + .4f * progress), alpha = progress)
                drawCircle(Color.White, r * .36f * progress)
            }
        }
    }
}

@Composable
fun TimetableSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    Slider(value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled,
        valueRange = valueRange, steps = steps, onValueChangeFinished = onValueChangeFinished)
}

/** Selectable capsule replacing FilterChip. */
@Composable
fun TimetableFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = LocalTimetableColors.current
    val shape = RoundedCornerShape(12.dp)
    val ink = when { !enabled -> colors.faint; selected -> colors.accentDeep; else -> colors.ink }
    val fill by animateColorAsState(if (selected) colors.accentSoft else colors.ink.copy(alpha = if (colors.isDark) .09f else .055f), label = "chip")
    Row(
        modifier.heightIn(min = 36.dp).clip(shape).background(fill)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.accent.copy(alpha = .7f) else colors.line, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            when {
                leadingIcon != null -> Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) { leadingIcon() }
                selected -> Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = ink)
            }
            ProvideTextStyle(TimetableTypography.meta.copy(fontSize = 13.sp, fontWeight = if (selected) FontWeight(650) else FontWeight(500), color = ink)) { label() }
            if (trailingIcon != null) Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) { trailingIcon() }
        }
    }
}

@Composable
fun <T> TimetableSegmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalTimetableColors.current
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(TimetableSpacing.md)).background(colors.solid2).padding(3.dp)
            .alpha(if (enabled) 1f else .5f),
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            val fill by animateColorAsState(if (active) colors.accent else colors.solid2, label = "segment")
            Text(
                label,
                style = TimetableTypography.meta,
                color = if (active) colors.onAccent else colors.mut,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(TimetableSpacing.sm)).background(fill)
                    .selectable(active, enabled = enabled, role = Role.Tab) { onSelect(value) }
                    .padding(vertical = TimetableSpacing.sm),
            )
        }
    }
}

private val FieldShape = RoundedCornerShape(14.dp)

@Composable
private fun fieldColors(): TextFieldColors {
    val colors = LocalTimetableColors.current
    val rest = colors.ink.copy(alpha = if (colors.isDark) .08f else .045f)
    return TextFieldDefaults.colors(
        focusedTextColor = colors.ink, unfocusedTextColor = colors.ink, disabledTextColor = colors.faint, errorTextColor = colors.ink,
        focusedContainerColor = colors.solid, unfocusedContainerColor = rest,
        disabledContainerColor = rest.copy(alpha = rest.alpha * .6f), errorContainerColor = colors.solid,
        cursorColor = colors.accent, errorCursorColor = colors.danger,
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent, errorIndicatorColor = Color.Transparent,
        focusedLabelColor = colors.accentDeep, unfocusedLabelColor = colors.mut, disabledLabelColor = colors.faint, errorLabelColor = colors.danger,
        focusedPlaceholderColor = colors.faint, unfocusedPlaceholderColor = colors.faint, disabledPlaceholderColor = colors.faint,
        focusedLeadingIconColor = colors.accentDeep, unfocusedLeadingIconColor = colors.mut,
        focusedTrailingIconColor = colors.accentDeep, unfocusedTrailingIconColor = colors.mut,
        focusedSuffixColor = colors.mut, unfocusedSuffixColor = colors.mut, focusedPrefixColor = colors.mut, unfocusedPrefixColor = colors.mut,
    )
}

@Composable
private fun Modifier.fieldFrame(source: MutableInteractionSource, isError: Boolean): Modifier {
    val colors = LocalTimetableColors.current
    val focused by source.collectIsFocusedAsState()
    val border by animateColorAsState(
        when { isError -> colors.danger; focused -> colors.accent; else -> colors.line2 }, label = "field-border")
    return this.border(if (focused || isError) 1.5.dp else 1.dp, border, FieldShape)
}

@Composable
private fun FieldSupport(text: (@Composable () -> Unit)?, isError: Boolean) {
    if (text == null) return
    val colors = LocalTimetableColors.current
    Box(Modifier.padding(start = 14.dp, top = 4.dp, end = 8.dp)) {
        CompositionLocalProvider(LocalContentColor provides if (isError) colors.danger else colors.mut) {
            ProvideTextStyle(TimetableTypography.meta) { text() }
        }
    }
}

/** Frosted, borderless-feeling text field that replaces OutlinedTextField. */
@Composable
fun TimetableTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    // Without supporting text the caller's modifier (test tags, weight) lands on the field itself.
    val fieldModifier = if (supportingText == null) modifier.fieldFrame(source, isError) else Modifier.fillMaxWidth().fieldFrame(source, isError)
    val field = @Composable {
        TextField(
            value, onValueChange, fieldModifier, enabled, readOnly, textStyle,
            label, placeholder, leadingIcon, trailingIcon, prefix, suffix, null, isError, visualTransformation,
            keyboardOptions, keyboardActions, singleLine, maxLines, minLines, source, FieldShape, fieldColors(),
        )
    }
    if (supportingText == null) field() else Column(modifier) { field(); FieldSupport(supportingText, isError) }
}

@Composable
fun TimetableTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    // Without supporting text the caller's modifier (test tags, weight) lands on the field itself.
    val fieldModifier = if (supportingText == null) modifier.fieldFrame(source, isError) else Modifier.fillMaxWidth().fieldFrame(source, isError)
    val field = @Composable {
        TextField(
            value, onValueChange, fieldModifier, enabled, readOnly, textStyle,
            label, placeholder, leadingIcon, trailingIcon, prefix, suffix, null, isError, visualTransformation,
            keyboardOptions, keyboardActions, singleLine, maxLines, minLines, source, FieldShape, fieldColors(),
        )
    }
    if (supportingText == null) field() else Column(modifier) { field(); FieldSupport(supportingText, isError) }
}
