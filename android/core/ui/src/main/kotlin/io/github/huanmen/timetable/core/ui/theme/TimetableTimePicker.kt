package io.github.huanmen.timetable.core.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.abs

private val WheelItemHeight = 40.dp
private const val WheelVisibleItems = 5

/** 滚轮拨到头后剩下的滑动不往外传，否则会把所在的弹层拖关。 */
private object KeepScrollInside : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available
}

@Composable
fun TimetableTimePicker(time: LocalTime, onDismiss: () -> Unit, onChoose: (LocalTime) -> Unit) {
    TimetableHourMinutePicker("选择时间", time.hour, time.minute, 23, onDismiss) { hour, minute ->
        onChoose(LocalTime.of(hour, minute))
    }
}

/** Shared wheel for clock times and reminder durations. Only the centered values are committed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableHourMinutePicker(title: String, hour: Int, minute: Int, maxHour: Int = 23,
                        onDismiss: () -> Unit, onChoose: (Int, Int) -> Unit) {
    val colors = LocalTimetableColors.current
    val hours = rememberLazyListState(hour.coerceIn(0, maxHour))
    val minutes = rememberLazyListState(minute.coerceIn(0, 59))
    val shownHour by remember { derivedStateOf { centeredValue(hours) } }
    val shownMinute by remember { derivedStateOf { centeredValue(minutes) } }
    TimetableBottomSheet(onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp).testTag("time-wheel")) {
            TimetableSheetTitle(title) {
                Text(
                    if (maxHour > 23) "${shownHour} 小时 ${shownMinute} 分钟"
                    else "${shownHour.toString().padStart(2, '0')}:${shownMinute.toString().padStart(2, '0')}",
                    style = TimetableTypography.courseTitle.copy(fontFeatureSettings = "tnum"), color = colors.accentDeep,
                )
            }
            WheelPair(hours, maxHour, minutes, Modifier.padding(top = 8.dp, bottom = 16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimetableButton(onClick = onDismiss, tone = TimetableButtonTone.Quiet, modifier = Modifier.weight(1f)) { Text("取消") }
                TimetableButton(onClick = { onChoose(centeredValue(hours), centeredValue(minutes)) },
                    enabled = !hours.isScrollInProgress && !minutes.isScrollInProgress,
                    modifier = Modifier.weight(2f)) { Text("确定") }
            }
        }
    }
}

private fun centeredValue(state: LazyListState): Int {
    val layout = state.layoutInfo
    val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
    return layout.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index
        ?: state.firstVisibleItemIndex
}

/** Same snapping wheels as course reminders, with disabled endpoint values. */
internal fun closestAllowedClockMinute(value:Int,isAllowed:(Int)->Boolean):Int? =
    (0..1439).filter(isAllowed).minByOrNull {abs(it-value)}

@Composable
fun TimetableClockWheels(minute:Int,onChange:(Int)->Unit,isAllowed:(Int)->Boolean={true},onScrolling:(Boolean)->Unit={}) {
    val hours=rememberLazyListState(minute/60)
    val minutes=rememberLazyListState(minute%60)
    val hour by remember {derivedStateOf {centeredValue(hours)}}
    val part by remember {derivedStateOf {centeredValue(minutes)}}
    LaunchedEffect(hours.isScrollInProgress,minutes.isScrollInProgress) {onScrolling(hours.isScrollInProgress||minutes.isScrollInProgress)}
    LaunchedEffect(hour,part,hours.isScrollInProgress,minutes.isScrollInProgress) {
        if(!hours.isScrollInProgress&&!minutes.isScrollInProgress) {
            closestAllowedClockMinute(hour*60+part,isAllowed)?.let {value ->
                onChange(value)
                // A clamped value can equal the existing model value. In that case
                // its effect will not restart, so align the visible wheels here too.
                if(hour!=value/60)hours.scrollToItem(value/60)
                if(part!=value%60)minutes.scrollToItem(value%60)
            }
        }
    }
    LaunchedEffect(minute) {
        if(!hours.isScrollInProgress&&!minutes.isScrollInProgress) {
            if(centeredValue(hours)!=minute/60)hours.scrollToItem(minute/60)
            if(centeredValue(minutes)!=minute%60)minutes.scrollToItem(minute%60)
        }
    }
    WheelPair(hours,23,minutes,Modifier.testTag("datetime-wheels"),
        hourAllowed={h ->(0..59).any {isAllowed(h*60+it)}},minuteAllowed={m ->isAllowed(hour*60+m)})
}

@Composable
private fun WheelPair(hours: LazyListState, maxHour: Int, minutes: LazyListState, modifier: Modifier = Modifier,
                      hourAllowed: (Int) -> Boolean = { true }, minuteAllowed: (Int) -> Boolean = { true }) {
    val colors = LocalTimetableColors.current
    Column(modifier.fillMaxWidth().nestedScroll(KeepScrollInside)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            Text("小时", Modifier.weight(1f), textAlign = TextAlign.Center, style = TimetableTypography.meta, color = colors.mut)
            Spacer(Modifier.width(20.dp))
            Text("分钟", Modifier.weight(1f), textAlign = TextAlign.Center, style = TimetableTypography.meta, color = colors.mut)
        }
        Box(Modifier.fillMaxWidth().height(WheelItemHeight * WheelVisibleItems)) {
            Box(Modifier.align(Alignment.Center).fillMaxWidth().height(WheelItemHeight)
                .background(colors.accentSoft, RoundedCornerShape(12.dp)))
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                TimeWheel(hours, maxHour, "小时", Modifier.weight(1f), hourAllowed)
                Text(":", Modifier.width(20.dp), textAlign = TextAlign.Center,
                    style = TimetableTypography.courseTitle.copy(fontSize = 20.sp), color = colors.accentDeep)
                TimeWheel(minutes, 59, "分钟", Modifier.weight(1f), minuteAllowed)
            }
        }
    }
}

@Composable
private fun TimeWheel(state: LazyListState, max: Int, label: String, modifier: Modifier, isAllowed: (Int) -> Boolean = { true }) {
    val colors = LocalTimetableColors.current
    val scope = rememberCoroutineScope()
    val selected by remember { derivedStateOf { centeredValue(state) } }
    LazyColumn(state = state, modifier = modifier.fillMaxHeight().testTag("time-wheel-$label")
        .semantics { contentDescription = "$label，滑动选择" },
        contentPadding = PaddingValues(vertical = WheelItemHeight * (WheelVisibleItems / 2)),
        flingBehavior = rememberSnapFlingBehavior(state)) {
        items((0..max).toList(), key = { it }) { value ->
            val allowed = isAllowed(value)
            Text(value.toString().padStart(2, '0'), Modifier.fillMaxWidth().height(WheelItemHeight)
                .graphicsLayer {
                    // Read during draw so scrolling only updates layers, not composition.
                    val layout = state.layoutInfo
                    val item = layout.visibleItemsInfo.firstOrNull { it.index == value }
                    val distance = if (item == null) 2f else {
                        val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                        abs(item.offset + item.size / 2f - center) / item.size.coerceAtLeast(1)
                    }
                    val scale = 1f - (distance * .08f).coerceAtMost(.18f)
                    scaleX = scale; scaleY = scale
                    alpha = (1f - distance * .32f).coerceIn(.18f, 1f)
                }
                .clickable(enabled = allowed) { scope.launch { state.animateScrollToItem(value) } }
                .testTag("wheel-$label-$value").wrapContentHeight(),
                textAlign = TextAlign.Center,
                style = TimetableTypography.courseTitle.copy(fontSize = 21.sp, lineHeight = 26.sp, fontFeatureSettings = "tnum",
                    fontWeight = if (value == selected) FontWeight(700) else FontWeight(500)),
                color = if (!allowed) colors.mut.copy(alpha = .3f) else if (value == selected) colors.accentDeep else colors.ink)
        }
    }
}
