package io.github.huanmen.timetable.plugin

import android.content.Context
import io.github.huanmen.timetable.BuildConfig
import io.github.huanmen.timetable.hostPlugins

/** 一个 App 带哪些插件。 */
class PluginLineup(
    val all: List<PluginController>,
    /** 还没做完：发布版隐藏，已有数据不动；测试版照常能打开。 */
    private val unfinished: Set<String> = emptySet(),
    /** 不再提供，标识仍然保留，外部目录不能占用。 */
    private val retired: Set<String> = emptySet(),
) {
    val reservedIds: Set<String> = all.map { it.descriptor.id }.toSet() + retired

    fun isVisible(id: String, debug: Boolean = BuildConfig.DEBUG): Boolean = id !in retired && (debug || id !in unfinished)
}

object PluginRegistry {
    val reservedIds: Set<String> = hostPlugins.reservedIds
    val plugins: List<PluginController> = hostPlugins.all.filter { hostPlugins.isVisible(it.descriptor.id) }

    val rulePacks: RulePackProvider? = plugins.firstNotNullOfOrNull { it as? RulePackProvider }
    val publicEvents: PublicEventsProvider? = plugins.firstNotNullOfOrNull { it as? PublicEventsProvider }

    /** 已安装且提供 [T] 这种能力的插件。 */
    inline fun <reified T : Any> installed(context: Context): List<T> =
        plugins.mapNotNull { if (it is T && it.installedVersion(context) > 0) it else null }
}
