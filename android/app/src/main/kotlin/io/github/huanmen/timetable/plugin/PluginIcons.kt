package io.github.huanmen.timetable.plugin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.huanmen.timetable.core.ui.theme.TimetableHue

data class PluginIcon(val icon: ImageVector, val hue: TimetableHue) {
    companion object {
        /** 第三方规则包没有自己的图标。 */
        val RulePack = PluginIcon(Icons.Outlined.Extension, TimetableHue.Slate)
    }
}
