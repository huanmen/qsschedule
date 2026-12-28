package io.github.huanmen.timetable.plugin

import io.github.huanmen.timetable.core.ui.theme.TimetableCheckbox
import io.github.huanmen.timetable.core.ui.theme.TimetableTextField
import io.github.huanmen.timetable.core.ui.theme.TimetableAlertDialog
import io.github.huanmen.timetable.core.ui.theme.TimetableButton
import io.github.huanmen.timetable.core.ui.theme.TimetableButtonTone
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.huanmen.timetable.core.ui.plugin.PluginCard
import io.github.huanmen.timetable.core.ui.plugin.PluginPage
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography
import java.io.IOException
import kotlinx.coroutines.launch

@Composable
private fun DownloadSizeLabel(url: String?) {
    var bytes by remember(url) { mutableStateOf<Long?>(if (url == null) 0L else null) }
    var loading by remember(url) { mutableStateOf(url != null) }
    LaunchedEffect(url) {
        if (url != null) bytes = PluginDownloadSize.bytes(url)
        loading = false
    }
    Text(bytes?.let(PluginDownloadSize::label) ?: if (loading) "… MB" else "体积未知",
        style = TimetableTypography.meta.copy(fontSize = 10.sp), color = LocalTimetableColors.current.mut,
        modifier = Modifier.padding(start = 4.dp), maxLines = 1)
}

@Composable
fun PluginMarketScreen(onBack: () -> Unit, onOpen: (PluginController) -> Unit) {
    val context = LocalContext.current
    val colors = LocalTimetableColors.current
    val scope = rememberCoroutineScope()
    val latest = remember { mutableStateMapOf<String, Int>() }
    var revision by remember { mutableIntStateOf(0) }
    val versions = remember(revision) { PluginRegistry.plugins.associate { it.descriptor.id to it.installedVersion(context) } }
    var busyId by remember { mutableStateOf<String?>(null) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var addSource by remember { mutableStateOf(false) }
    var sourceUrl by remember { mutableStateOf("") }
    var sourceBusy by remember { mutableStateOf(false) }
    var sourceRevision by remember { mutableIntStateOf(0) }
    val sources = remember(sourceRevision) { ExternalPluginFeeds.sources(context) }
    var deleteExternal by remember { mutableStateOf<String?>(null) }
    var permissionId by remember { mutableStateOf<String?>(null) }
    var installAfterPermission by remember { mutableStateOf(false) }
    var official by remember { mutableStateOf(OfficialPluginCatalog.cached(context)) }
    var marketLoading by remember { mutableStateOf(false) }
    var downloadCounts by remember { mutableStateOf<Map<String, Long>?>(null) }
    suspend fun refreshMarket() {
        marketLoading = true
        try {
            official = OfficialPluginCatalog.refresh(context)
            // The catalog already has remote versions; avoid serial requests that keep every download button disabled.
            PluginRegistry.plugins.forEach { plugin ->
                latest[plugin.descriptor.id] = official?.plugins?.firstOrNull { it.id == plugin.descriptor.id }?.version ?: plugin.descriptor.version
            }
        } finally { marketLoading = false }
    }

    LaunchedEffect(Unit) {
        refreshMarket()
    }
    LaunchedEffect(Unit) { downloadCounts = PluginDownloadCounts.fetch() }
    PluginPage("插件市场", onBack, actions = {
        IconButton(enabled = !marketLoading, onClick = { scope.launch { refreshMarket() } }) {
            Icon(Icons.Outlined.Refresh, "刷新插件市场", tint = colors.ink)
        }
        if (PluginRegistry.rulePacks != null) IconButton(onClick = { addSource = true }) { Icon(Icons.Outlined.Add, "添加插件来源", tint = colors.ink) }
    }) {
        PluginRegistry.plugins.forEach { plugin ->
            val id = plugin.descriptor.id
            val missing = plugin.missing()
            val installed = versions.getValue(id)
            val remote = official?.plugins?.firstOrNull { it.id == id }
            val listed = official == null || remote != null || plugin.descriptor.bundled
            val compatible = remote == null || remote.minAppVersion <= io.github.huanmen.timetable.BuildConfig.VERSION_CODE
            if (!listed && installed == 0) return@forEach
            val update = listed && compatible && installed > 0 && installed < (remote?.version ?: latest[id] ?: plugin.descriptor.version)
            PluginCard {
                Column(Modifier.fillMaxWidth().clickable(enabled = installed > 0) { onOpen(plugin) }.padding(start=14.dp,end=4.dp,top=10.dp,bottom=4.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val badge = plugin.icon
                    io.github.huanmen.timetable.core.ui.theme.TimetableIconBadge(badge.icon, badge.hue, size = 40.dp)
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(remote?.name ?: plugin.descriptor.name, style = TimetableTypography.courseTitle, color = colors.ink)
                        Text(remote?.summary ?: plugin.descriptor.summary,
                            style = TimetableTypography.meta, color = colors.mut, maxLines=1, overflow=TextOverflow.Ellipsis)
                        if (!listed) Text("已下架 · 保留已安装版本", style = TimetableTypography.meta, color = colors.mut)
                        if (!compatible) Text("需要更新 App", style = TimetableTypography.meta, color = colors.mut)
                        if (missing.isNotEmpty()) Text(missing.joinToString(" · ") { "需$it" },
                            style = TimetableTypography.meta, color = colors.mut)
                        if (installed > 0) {
                            if (plugin.descriptor.capabilities.isNotEmpty()) Text("接口权限",Modifier.clickable {
                                installAfterPermission = false; permissionId = id
                            }.padding(vertical=4.dp),style=TimetableTypography.meta,color=colors.accentDeep)
                        }
                    }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (plugin.descriptor.bundled) "本地启用" else downloadCounts?.get(id)?.let { "$it 次下载" } ?: "下载数 —",
                        Modifier.weight(1f), style = TimetableTypography.meta.copy(fontSize = 10.sp), color = colors.mut)
                    DownloadSizeLabel(plugin.downloadUrl(remote?.version ?: latest[id] ?: plugin.descriptor.version))
                    if (installed > 0) {
                        val pinned = remember(revision) { PluginPins.contains(context, id) }
                        IconButton(onClick = { PluginPins.set(context, id, !pinned); revision++ }) {
                            Icon(Icons.Outlined.PushPin, if (pinned) "从个人页取消置顶" else "显示到个人页",
                                modifier = Modifier.rotate(if (pinned) 0f else 45f),
                                tint = if (pinned) colors.accentDeep else colors.mut)
                        }
                    }
                    TextButton(enabled = busyId == null && !marketLoading && (installed > 0 || (listed && compatible)), onClick = {
                        if (installed > 0 && !update) deleteId = id
                        else if (plugin.descriptor.capabilities.isNotEmpty()) {
                            installAfterPermission = true; permissionId = id
                        }
                        else scope.launch {
                            busyId = id
                            error = PluginLifecycle.install(context, plugin).exceptionOrNull()?.message
                            revision++
                            busyId = null
                        }
                    }) {
                        if (busyId == id) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        // bundled plugins ship inside the app: nothing is downloaded or deleted, they are switched on and off
                        else Text(when { installed == 0 -> if (plugin.descriptor.bundled) "启用" else "下载"; update -> "更新"
                            else -> if (plugin.descriptor.bundled) "停用" else "删除" })
                    }
                    }
                }
            }
        }
        val officialSource = official?.let { catalog -> PluginSource(checkNotNull(OfficialPluginCatalog.rulesUrl),
            catalog.rules.filter { entry -> sources.none { source -> source.plugins.any { it.id == entry.id } } }) }
        (listOfNotNull(officialSource) + sources.filterNot { it.url == OfficialPluginCatalog.rulesUrl }).forEach { source ->
            val isOfficial = source.url == OfficialPluginCatalog.rulesUrl
            if (!isOfficial) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(source.url.substringAfter("://").substringBefore('/'), Modifier.weight(1f),
                    style = TimetableTypography.meta, color = colors.mut)
                IconButton(onClick = {
                    scope.launch {
                        sourceBusy = true
                        runCatching {
                            ExternalPluginFeeds.save(context, ExternalPluginFeeds.fetch(source.url))
                        }.onSuccess { sourceRevision++ }
                            .onFailure { error = it.message ?: "更新来源失败" }
                        sourceBusy = false
                    }
                }, enabled = !sourceBusy) {
                    Icon(Icons.Outlined.Refresh, "更新插件来源", tint = colors.mut)
                }
                IconButton(onClick = {
                    ExternalPluginFeeds.removeSource(context, source.url)
                    sourceRevision++
                }, enabled = source.plugins.none { ExternalPluginFeeds.installedVersion(context, it.id) > 0 }) {
                    Icon(Icons.Outlined.DeleteOutline, "移除插件来源", tint = colors.mut)
                }
            }
            source.plugins.forEach { entry ->
                val installed = ExternalPluginFeeds.installedVersion(context, entry.id)
                val listed = !isOfficial || entry.id in official!!.activeRules
                if (!listed && installed == 0) return@forEach
                PluginCard {
                    Column(Modifier.fillMaxWidth().padding(start=14.dp,end=4.dp,top=10.dp,bottom=4.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        val badge = PluginIcon.RulePack
                        io.github.huanmen.timetable.core.ui.theme.TimetableIconBadge(badge.icon, badge.hue, size = 40.dp)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(entry.name, style = TimetableTypography.courseTitle, color = colors.ink)
                            Text(entry.summary, style = TimetableTypography.meta, color = colors.mut,maxLines=1,overflow=TextOverflow.Ellipsis)
                            if (!listed) Text("已下架 · 保留已安装版本", style = TimetableTypography.meta, color = colors.mut)
                        }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isOfficial) downloadCounts?.get(entry.id)?.let { "$it 次下载" } ?: "下载数 —" else "第三方来源",
                            Modifier.weight(1f), style = TimetableTypography.meta.copy(fontSize = 10.sp), color = colors.mut)
                        DownloadSizeLabel(entry.rulesUrl)
                        TextButton(enabled = busyId == null, onClick = {
                            if (installed > 0 && (!listed || installed >= entry.version)) deleteExternal = entry.id
                            else scope.launch {
                                busyId = entry.id
                                error = ExternalPluginFeeds.install(context, entry).exceptionOrNull()?.message
                                sourceRevision++
                                revision++
                                busyId = null
                            }
                        }) {
                            if (busyId == entry.id) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Text(when { installed == 0 -> "下载"; !listed -> "删除"; installed < entry.version -> "更新"; else -> "删除" })
                        }
                        }
                    }
                }
            }
        }
        error?.let { Text(it, style = TimetableTypography.meta, color = colors.mut) }
    }
    val deleting: PluginController? = PluginRegistry.plugins.firstOrNull { it.descriptor.id == deleteId }
    if (deleting != null) TimetableAlertDialog(onDismissRequest = { deleteId = null },
        title = { Text((if (deleting.descriptor.bundled) "停用" else "删除") + "${deleting.descriptor.name}？") },
        text = { Text("插件数据会清除，课表不受影响。" + if (deleting.descriptor.bundled) "可随时重新启用。" else "") },
        confirmButton = { TimetableButton(onClick = {
            deleteId = null
            scope.launch {
                busyId = deleting.descriptor.id
                error = try {
                    PluginLifecycle.uninstall(context, deleting)
                    null
                } catch (_: IOException) {
                    "没有清理干净，请再试一次"
                }
                revision++
                busyId = null
            }
        }, tone = TimetableButtonTone.Danger) { Text(if (deleting.descriptor.bundled) "停用" else "删除") } },
        dismissButton = { TimetableButton(onClick = { deleteId = null }, tone = TimetableButtonTone.Quiet) { Text("取消") } })
    PluginRegistry.plugins.firstOrNull { it.descriptor.id == permissionId }?.let { plugin ->
        val access = remember(context) { PluginAccessStore(context) }
        var selected by remember(plugin.descriptor.id) { mutableStateOf(access.grants(plugin.descriptor.id)) }
        TimetableAlertDialog(onDismissRequest = { permissionId = null }, title = { Text("${plugin.descriptor.name} · 接口权限") },
            text = { Column { plugin.descriptor.capabilities.forEach { capability ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TimetableCheckbox(capability in selected, { checked -> selected = if (checked) selected + capability else selected - capability })
                    Text(capability.label)
                }
            } } },
            confirmButton = { TimetableButton(onClick = {
                if (installAfterPermission) scope.launch {
                    busyId = plugin.descriptor.id
                    val result = PluginLifecycle.install(context, plugin)
                    error = result.exceptionOrNull()?.message
                    if (result.isSuccess) access.set(plugin.descriptor.id, selected)
                    revision++; busyId = null
                } else access.set(plugin.descriptor.id, selected)
                permissionId = null
            }, tone = TimetableButtonTone.Primary) { Text(if (installAfterPermission) "安装" else "保存") } },
            dismissButton = { TimetableButton(onClick = { permissionId = null }, tone = TimetableButtonTone.Quiet) { Text("取消") } })
    }
    if (deleteExternal != null) TimetableAlertDialog(onDismissRequest = { deleteExternal = null },
        title = { Text("删除规则插件？") },
        text = { Text("只移除这个来源的规则。") },
        confirmButton = { TimetableButton(onClick = {
            ExternalPluginFeeds.uninstall(context, deleteExternal!!)
            sourceRevision++
            revision++
            deleteExternal = null
        }, tone = TimetableButtonTone.Danger) { Text("删除") } },
        dismissButton = { TimetableButton(onClick = { deleteExternal = null }, tone = TimetableButtonTone.Quiet) { Text("取消") } })
    if (addSource) TimetableAlertDialog(onDismissRequest = { if (!sourceBusy) addSource = false },
        title = { Text("添加插件来源") },
        text = {
            Column {
                TimetableTextField(sourceUrl, { sourceUrl = it }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true, enabled = !sourceBusy, label = { Text("HTTPS 目录地址") })
                error?.let { Text(it, style = TimetableTypography.meta, color = colors.mut) }
            }
        },
        confirmButton = { TimetableButton(enabled = !sourceBusy && sourceUrl.isNotBlank(), onClick = {
            scope.launch {
                sourceBusy = true
                val result = runCatching {
                    val source: PluginSource = ExternalPluginFeeds.fetch(sourceUrl)
                    ExternalPluginFeeds.save(context, source)
                }
                result.onSuccess {
                    sourceRevision++
                    addSource = false
                    error = null
                }.onFailure { error = it.message ?: "插件来源不可用" }
                sourceBusy = false
            }
        }, tone = TimetableButtonTone.Primary) { Text(if (sourceBusy) "获取中…" else "添加") } },
        dismissButton = { TimetableButton(enabled = !sourceBusy, onClick = { addSource = false }, tone = TimetableButtonTone.Quiet) { Text("取消") } })
}
