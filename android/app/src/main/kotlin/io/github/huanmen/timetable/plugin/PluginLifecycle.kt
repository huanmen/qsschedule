package io.github.huanmen.timetable.plugin

import android.content.Context
import io.github.huanmen.timetable.notifications.TimetableNotifications
import io.github.huanmen.timetable.reminder.DailyAgendaScheduler
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 安装和卸载的唯一入口：插件清理自己的数据，这里清理本体替它存的数据。 */
object PluginLifecycle {
    private val changes = Mutex()

    suspend fun install(context: Context, plugin: PluginController): Result<Unit> = changes.withLock {
        val firstInstall = plugin.installedVersion(context) == 0
        plugin.install(context).onSuccess {
            if (firstInstall) PluginPins.set(context, plugin.descriptor.id, true)
        }
    }

    suspend fun uninstall(context: Context, plugin: PluginController) {
        changes.withLock {
            withContext(NonCancellable + Dispatchers.IO) {
                val id = plugin.descriptor.id
                plugin.uninstall(context)
                DailyAgendaScheduler.removePlugin(context, id)
                TimetableNotifications.cancelPlugin(context, id)
                PluginPins.set(context, id, false)
                PluginAccessStore(context).revoke(id)
                context.deletePluginPreferences("plugin-sdk:$id")
            }
        }
    }
}

internal fun Context.deletePluginPreferences(name: String) {
    // 先等此前的 apply 落盘，否则排队中的写入会在删除后重新创建文件。
    if (!getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit() || !deleteSharedPreferences(name)) {
        throw IOException("插件设置删除失败")
    }
}
