package io.github.huanmen.timetable.announcement

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PriorityHigh
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.huanmen.timetable.core.ui.glass.LocalGlassSettings
import io.github.huanmen.timetable.core.ui.theme.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue

/** Home-page notices: swipe between them; each card counts as read once it settles on screen. */
@Composable
fun AnnouncementDeck(
    items: List<Announcement>,
    onRead: (Announcement) -> Unit,
    onClose: () -> Unit,
    onOpenAll: () -> Unit,
    onUpdate: (Announcement) -> Unit,
) {
    val colors = LocalTimetableColors.current
    val reduceMotion = LocalGlassSettings.current.reduceMotion
    val pager = rememberPagerState { items.size }
    val scope = rememberCoroutineScope()
    val viewed = remember { mutableStateListOf<Int>() }
    LaunchedEffect(pager.settledPage) {
        val index = pager.settledPage
        if (index !in viewed) { viewed += index; onRead(items[index]) }
    }
    fun next() {
        val target = pager.currentPage + 1
        if (target >= items.size) onClose()
        else scope.launch { if (reduceMotion) pager.scrollToPage(target) else pager.animateScrollToPage(target) }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth(.9f).widthIn(max = 440.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            HorizontalPager(pager, pageSpacing = 14.dp, verticalAlignment = Alignment.Top) { page ->
                val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                AnnouncementCard(
                    item = items[page],
                    last = page == items.lastIndex,
                    modifier = Modifier.graphicsLayer {
                        val scale = 1f - .06f * offset
                        scaleX = scale; scaleY = scale; alpha = 1f - .35f * offset
                    },
                    onClose = onClose,
                    onDone = ::next,
                    onOpenAll = onOpenAll,
                    onUpdate = { onUpdate(items[page]) },
                )
            }
            if (items.size > 1) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items.indices.forEach { index ->
                        val current = index == pager.currentPage
                        val width by animateDpAsState(if (current) 20.dp else 7.dp, label = "deck-dot")
                        val fill by animateColorAsState(when {
                            current -> colors.accent
                            index in viewed -> colors.accent.copy(alpha = .45f)
                            else -> Color.White.copy(alpha = .55f)
                        }, label = "deck-dot-color")
                        Box(Modifier.height(7.dp).width(width).clip(CircleShape).background(fill))
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementCard(
    item: Announcement,
    last: Boolean,
    modifier: Modifier,
    onClose: () -> Unit,
    onDone: () -> Unit,
    onOpenAll: () -> Unit,
    onUpdate: () -> Unit,
) {
    val colors = LocalTimetableColors.current
    val date = remember(item.publishedAt) {
        DateTimeFormatter.ofPattern("yyyy.MM.dd").withZone(ZoneId.systemDefault()).format(Instant.parse(item.publishedAt))
    }
    val (icon, hue, kind) = when {
        item.isUpdateNotice -> Triple(Icons.Outlined.SystemUpdate, TimetableHue.Green, "版本更新")
        item.important -> Triple(Icons.Outlined.PriorityHigh, TimetableHue.Amber, "重要公告")
        else -> Triple(Icons.Outlined.Campaign, TimetableHue.Accent, "公告")
    }
    val tone = if (hue == TimetableHue.Accent) colors.accent else hue.top
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = colors.solid, contentColor = colors.ink, shadowElevation = 18.dp) {
        Column {
            Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(tone.copy(alpha = if (colors.isDark) .30f else .22f), tone.copy(alpha = 0f))))) {
                Icon(icon, null, Modifier.size(120.dp).align(Alignment.TopEnd).offset(x = 22.dp, y = (-14).dp),
                    tint = tone.copy(alpha = if (colors.isDark) .14f else .12f))
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimetableIconBadge(icon, hue, size = 42.dp)
                    Column(Modifier.weight(1f)) {
                        Text(kind, style = TimetableTypography.meta.copy(fontWeight = FontWeight(700)), color = colors.ink)
                        Text(date, style = TimetableTypography.meta, color = colors.mut)
                    }
                    IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "关闭公告", tint = colors.mut) }
                }
            }
            Text(item.title, Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp), style = AnnouncementTitleStyle, color = colors.ink)
            Column(Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)) {
                AnnouncementBody(item.body.removePrefix(item.title + "\n"))
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.isUpdateNotice) {
                    TimetableButton(onClick = onDone, tone = TimetableButtonTone.Quiet, modifier = Modifier.weight(1f)) { Text(if (last) "稍后" else "下一条") }
                    TimetableButton(onClick = onUpdate, tone = TimetableButtonTone.Primary, modifier = Modifier.weight(1f)) { Text("更新下载") }
                } else {
                    TimetableButton(onClick = onOpenAll, tone = TimetableButtonTone.Quiet, modifier = Modifier.weight(1f)) { Text("全部公告") }
                    TimetableButton(onClick = onDone, tone = TimetableButtonTone.Primary, modifier = Modifier.weight(1f)) { Text(if (last) "完成" else "标记完成") }
                }
            }
        }
    }
}
