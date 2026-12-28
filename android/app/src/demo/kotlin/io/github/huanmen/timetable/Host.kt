package io.github.huanmen.timetable

import android.app.Application
import android.content.Context
import io.github.huanmen.timetable.campus.BuiltInCampus
import io.github.huanmen.timetable.core.school.School
import io.github.huanmen.timetable.distribution.AppServer
import io.github.huanmen.timetable.plugin.PluginLineup
import io.github.huanmen.timetable.plugin.WeekLoadPlugin
import io.github.huanmen.timetable.school.DemoSchool
import kotlinx.coroutines.CoroutineScope

// 这个 App 由哪所学校、哪些插件和哪台服务器组成，全部写在这里。换学校就换这个文件。

internal fun createSchool(context: Context, scope: CoroutineScope): School = DemoSchool

/** 学校系统只有校园网能打开时，在这里提供校外的连接方式。 */
internal fun createCampus(context: Context): BuiltInCampus? = null

/** 源码、隐私政策和问题反馈所在的 GitHub 仓库。 */
internal const val HOST_REPOSITORY = "huanmen/qsschedule"

/** “隐私与关于”里的说明。收集什么、发给谁每个 App 都不同，要照实写。 */
internal val hostPrivacy = listOf(
    "关于应用" to "通用课程表框架的示例版，课表、成绩和作业都是编出来的。",
    "数据与存储" to "数据只保存在本机，不会上传。",
)

/** 没有服务器就留空，检查更新、公告和在线插件目录不会出现。 */
internal val hostServer: AppServer? = null

internal val hostPlugins = PluginLineup(all = listOf(WeekLoadPlugin))

/** 进程一启动就要做的事。 */
internal fun startHost(app: Application) = Unit
