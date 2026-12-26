package io.github.huanmen.timetable.feature.timetable

import androidx.compose.runtime.staticCompositionLocalOf
import io.github.huanmen.timetable.core.school.CampusMap

/** 学校没有地图时为空，导航和地图选点不显示。 */
val LocalCampusMap = staticCompositionLocalOf<CampusMap?> { null }
