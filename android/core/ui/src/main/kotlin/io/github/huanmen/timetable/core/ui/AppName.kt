package io.github.huanmen.timetable.core.ui

import android.content.Context

/** 桌面图标下面的名字。 */
val Context.appName: String get() = applicationInfo.loadLabel(packageManager).toString()
