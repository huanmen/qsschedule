package cn.qztc.timetable.core.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners

/**
 * 项目内唯一的玻璃表面入口。业务页面只声明角色与形状，
 * 不允许直接依赖第三方模糊/折射 modifier（可替换性约束，见调研结论）。
 *
 * 当前为脚手架实现：三档均以“基色 + 分层透明度 + 描边”呈现，
 * 真正的 backdrop 采样、折射与色散由任务 T5 在此文件内替换，
 * 调用方接口保持不变。
 */
@Composable
fun GlassSurface(
    role: GlassRole,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(
        if (role == GlassRole.FUNCTIONAL) QztcCorners.functional else QztcCorners.content,
    ),
    /** T5 使用的按压光扫接口，当前阶段只保留调用契约。 */
    pressGlint: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = LocalQztcColors.current
    val settings = LocalGlassSettings.current
    val quality = settings.effectiveQuality

    val base = when (role) {
        GlassRole.FUNCTIONAL -> colors.glassFunctionalBase
        GlassRole.CONTENT -> colors.glassContentBase
    }
    val alpha = when {
        quality == GlassQuality.SOLID_SURFACE -> 1f
        role == GlassRole.FUNCTIONAL -> settings.functionalAlpha + 0.17f
        else -> settings.contentAlpha
    }
    val surfaceColor = if (quality == GlassQuality.SOLID_SURFACE) {
        colors.solid
    } else {
        base.copy(alpha = alpha.coerceIn(0f, 1f))
    }
    val borderColor = if (quality == GlassQuality.SOLID_SURFACE) colors.line2 else colors.glassBorder

    Box(
        modifier = modifier
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, borderColor, shape),
    ) {
        // TODO(T5): FULL_LENS 接入 backdrop 采样 + AGSL 折射/色散/按压光扫；
        //           BLUR_TINT 接入 backdrop blur(functionalBlur/contentBlur)。
        content()
    }
}
