package io.github.huanmen.timetable.announcement

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.huanmen.timetable.core.ui.theme.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AnnouncementScreen(store: AnnouncementStore, onBack: () -> Unit, onUpdate: (Announcement) -> Unit) {
    val revision by store.revision.collectAsStateWithLifecycle()
    val items = remember(revision) { store.items() }
    val colors = LocalTimetableColors.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<Announcement?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(revision) {
        selected = selected?.let { chosen -> items.firstOrNull { it.id == chosen.id } }
    }
    val date = remember { DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm").withZone(ZoneId.systemDefault()) }
    fun refresh() { scope.launch {
        refreshing = true
        message = store.refresh(true).exceptionOrNull()?.message
        refreshing = false
    } }
    LaunchedEffect(Unit) { refreshing = true; message = store.refresh().exceptionOrNull()?.message; refreshing = false }
    BackHandler(selected != null) { selected = null }
    Column(Modifier.fillMaxSize().background(timetableVeil())) {
        TimetablePageTopBar("公告", onBack = { if (selected != null) selected = null else onBack() }, actions = {
            if (selected == null) IconButton(onClick = ::refresh, enabled = !refreshing) {
                if (refreshing) CircularProgressIndicator(Modifier.size(20.dp), color = colors.accentDeep, strokeWidth = 2.dp)
                else Icon(Icons.Outlined.Refresh, "刷新公告", tint = colors.mut)
            }
        })
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(18.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // A refresh can withdraw or replace the currently open notice.
            val item = selected?.let { chosen -> items.firstOrNull { it.id == chosen.id } }
            if (item != null) {
                Surface(color = colors.solid, shape = RoundedCornerShape(TimetableCorners.functional)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        AnnouncementTags(item, unread = false)
                        Text(item.title, style = AnnouncementTitleStyle, color = colors.ink)
                        Text(date.format(Instant.parse(item.publishedAt)), style = TimetableTypography.meta, color = colors.mut)
                        HorizontalDivider(color = colors.line)
                        AnnouncementBody(item.body.removePrefix(item.title + "\n"))
                        if (item.isUpdateNotice) {
                            val available = item.hasUpdate(io.github.huanmen.timetable.BuildConfig.VERSION_CODE)
                            TimetableButton(onClick = { onUpdate(item) }, enabled = available, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                                Text(if (available) "更新下载" else "已更新")
                            }
                        }
                    }
                }
            } else {
                message?.let { Text(it, color = colors.mut, style = TimetableTypography.meta) }
                if (items.isEmpty() && !refreshing) TimetableEmptyHint("暂无公告", Modifier.padding(vertical = 28.dp), pose = TimetableMascotPose.Happy)
                items.forEach { announcement ->
                    val unread = !store.read(announcement)
                    Surface(color = colors.solid, shape = RoundedCornerShape(TimetableCorners.functional)) {
                        Row(Modifier.fillMaxWidth().clickable { store.markRead(announcement); selected = announcement }.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(40.dp).background(if (unread) colors.accentSoft else colors.ink.copy(alpha = .05f), RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center) {
                                Icon(if (announcement.isUpdateNotice) Icons.Outlined.SystemUpdate else Icons.Outlined.Campaign, null,
                                    tint = if (unread) colors.accentDeep else colors.mut, modifier = Modifier.size(21.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(announcement.title, Modifier.weight(1f), style = TimetableTypography.courseTitle, color = colors.ink,
                                        maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    if (unread) Box(Modifier.size(8.dp).background(colors.accent, CircleShape))
                                }
                                AnnouncementTags(announcement, unread, date.format(Instant.parse(announcement.publishedAt)))
                                Text(announcement.body.removePrefix(announcement.title + "\n"), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    style = TimetableTypography.body.copy(fontSize = 13.sp, lineHeight = 19.sp), color = colors.mut)
                            }
                        }
                    }
                }
            }
        }
    }
}

internal val AnnouncementTitleStyle = TimetableTypography.courseTitle.copy(fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight(750))

@Composable
private fun AnnouncementTag(label: String, container: Color, ink: Color) {
    Text(label, Modifier.background(container, RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
        style = TimetableTypography.compact.copy(fontSize = 11.sp, lineHeight = 15.sp), color = ink)
}

@Composable
internal fun AnnouncementTags(item: Announcement, unread: Boolean, date: String? = null) {
    val colors = LocalTimetableColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (unread) AnnouncementTag("未读", colors.accentSoft, colors.accentDeep)
        if (item.important) AnnouncementTag("重要", colors.warnSoft, colors.warn)
        if (item.isUpdateNotice) AnnouncementTag("版本更新", colors.okSoft, colors.okInk)
        if (date != null) Text(date, style = TimetableTypography.meta, color = colors.mut)
    }
}

@Composable
internal fun AnnouncementBody(body: String) {
    val colors = LocalTimetableColors.current
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        body.lines().forEach { line ->
            val paragraph = announcementParagraph(line)
            val url = Regex("https://[^\\s]+").find(line)?.value
            Text(paragraph.text, modifier = Modifier.fillMaxWidth().then(if (url != null) Modifier.clickable { uri.openUri(url) } else Modifier),
                style = TimetableTypography.body.copy(lineHeight = 23.sp, textIndent = TextIndent(firstLine = if (paragraph.indent) 2.em else 0.em),
                    textDecoration = if (url != null) TextDecoration.Underline else null),
                color = if (url == null) colors.ink else colors.accentDeep,
                textAlign = if (line.trimStart().startsWith("——")) TextAlign.End else TextAlign.Start)
        }
    }
}
