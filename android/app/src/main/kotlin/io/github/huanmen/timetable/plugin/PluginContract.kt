package io.github.huanmen.timetable.plugin

import android.content.Context
import androidx.compose.runtime.Composable
import io.github.huanmen.timetable.core.campus.CampusAccess
import io.github.huanmen.timetable.core.domain.model.ScheduleActivity
import io.github.huanmen.timetable.feature.timetable.ImportedSchedule
import org.json.JSONArray

data class PluginDescriptor(
    val id: String,
    val name: String,
    val summary: String,
    val version: Int,
    val capabilities: Set<PluginCapability> = emptySet(),
    val reminderKinds: Map<String, String> = emptyMap(),
    /** Shipped inside the APK and installed locally; listed even when the server catalog omits it. */
    val bundled: Boolean = false,
)

/** 从插件市场或个人页点开插件时去哪里。 */
sealed interface PluginEntry {
    /** 插件自带页面，本体不需要认识它。 */
    class Screen(val content: @Composable (PluginHost) -> Unit) : PluginEntry

    /** 插件给本体已有的页面补内容，点开就去那一页。 */
    class HostPage(val page: AppPage) : PluginEntry
}

/** 插件可以请本体打开的页面。 */
enum class AppPage { GRADES, CREDITS, HOMEWORK, CALENDAR, PUBLIC_EVENTS, ACTIVITIES, CAMPUS_MAP }

/** 插件页面能向本体要的东西。 */
interface PluginHost {
    /** 当前学期的课表，没导入时为空。 */
    val schedule: ImportedSchedule?
    fun close()
    fun open(page: AppPage)
    suspend fun saveActivity(activity: ScheduleActivity)
    suspend fun deleteActivity(id: String)
}

/**
 * 一个官方插件。实现它，再加进各学校版本 Host.kt 的插件列表，插件就接好了；市场、个人页和页面跳转都由这里的内容驱动。
 *
 * 想给本体或其他插件提供能力时，另外实现下面的扩展接口，例如 [CampusAccessProvider]。
 * 使用方用 [PluginRegistry.installed] 按接口查找，不认插件 id。
 *
 * [install] 和 [uninstall] 只管插件自己的数据；本体替插件存的数据由 [PluginLifecycle] 处理，界面一律调用后者。
 */
interface PluginController {
    val descriptor: PluginDescriptor
    val icon: PluginIcon
    val entry: PluginEntry
    fun installedVersion(context: Context): Int
    suspend fun availableVersion(): Int = descriptor.version
    suspend fun install(context: Context): Result<Unit>
    suspend fun uninstall(context: Context)

    /** 要下载的文件，市场据此显示大小。随 App 自带的插件不用下载。 */
    fun downloadUrl(version: Int): String? = null

    /** 装好后还缺什么才能用，例如“无障碍服务”。 */
    @Composable fun missing(): List<String> = emptyList()
}

/** 扩展点：在校外也能连上学校网站。 */
interface CampusAccessProvider {
    fun campusAccess(context: Context): CampusAccess
}

/** 扩展点：盖在整个 App 上的界面，例如任何页面都可能需要的短信验证码输入框。 */
interface OverlayProvider {
    @Composable fun Overlay()
}

/** 扩展点：底栏正中多一个入口，点开就是插件自己的页面。 */
interface DockProvider {
    val dockLabel: String
    fun inDock(context: Context): Boolean
}

/** 扩展点：安装别人发布的规则包。 */
interface RulePackProvider {
    /** 目录里写的规则包类型。 */
    val ruleKind: String
    val adapterVersion: Int

    /** 下载并装好规则包，返回装上的规则 id；[previous] 是这个包上一版装的规则。 */
    suspend fun installRules(context: Context, url: String, previous: List<String>): List<String>
    fun removeRules(context: Context, ids: List<String>)
}

/** 扩展点：给日历页补充赛事、考证这类公开日程。插件 id 固定用 `PUBLIC_EVENTS_PLUGIN`。 */
interface PublicEventsProvider {
    /** 日历网页可以联网读取的地址。 */
    val sources: Set<String>

    /** 可以在 App 里直接预览 PDF 附件的网站。 */
    val pdfHosts: Set<String>

    /** 资料每变一次就变大，没装时为 0。 */
    @Composable fun revision(): Long

    /** 日历网页要加载的资料脚本。 */
    fun script(context: Context): ByteArray?
    fun follow(context: Context, names: JSONArray)

    /** 关注的项目里有更新、还没提醒过的。 */
    fun updates(context: Context): Set<String>
    fun consumeUpdates(context: Context, names: Set<String>)
}
