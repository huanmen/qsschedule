package io.github.huanmen.timetable.feature.study

import io.github.huanmen.timetable.core.school.*
import kotlinx.coroutines.NonCancellable
import io.github.huanmen.timetable.core.domain.study.CreditCourse
import io.github.huanmen.timetable.core.domain.study.CreditGroup
import io.github.huanmen.timetable.core.domain.study.GradeRecord
import io.github.huanmen.timetable.core.domain.study.StudyProgress
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.huanmen.timetable.core.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

fun StudyProgress.snapshot() = GradeSnapshot((groups + listOfNotNull(total)).map { g ->
    GradeRecord(null, g.name, null, null, g.earned?.toString(), null, null, null,
        officialFields = buildMap {
            put("教学计划", g.plan); put("课组标识", g.id)
            g.required?.let { put("学分要求", it.toString()) }; g.requiredCount?.let { put("门数要求", it.toString()) }
            g.passedCount?.let { put("已通过门数", it.toString()) }; g.qualified?.let { put("是否合格", it.toString()) }
            put("课程明细", JSONArray().apply { g.courses.forEach { c -> put(JSONObject().apply {
                put("name", c.name); put("code", c.code); put("credits", c.credits); put("status", c.status)
            }) } }.toString())
            if (g === total) put("汇总", "true")
        })
}, System.currentTimeMillis())
private fun GradeSnapshot.progress(): StudyProgress {
    fun group(r: GradeRecord) = CreditGroup(r.courseName, r.officialFields["学分要求"]?.toDoubleOrNull(),
        r.credits?.toDoubleOrNull(), r.officialFields["门数要求"]?.toIntOrNull(),
        r.officialFields["已通过门数"]?.toIntOrNull(), r.officialFields["是否合格"]?.toBooleanStrictOrNull(),
        runCatching { JSONArray(r.officialFields["课程明细"] ?: "[]").let { rows -> (0 until rows.length()).map { i ->
            val c = rows.getJSONObject(i)
            CreditCourse(c.optString("code").takeUnless { it.isBlank() || it == "null" }, c.getString("name"),
                c.optString("credits").toDoubleOrNull(), c.optString("status").takeUnless { it.isBlank() || it == "null" })
        } } }.getOrDefault(emptyList()), r.officialFields["教学计划"].orEmpty(), r.officialFields["课组标识"].orEmpty())
    return StudyProgress(records.filter { it.officialFields["汇总"] != "true" }.map(::group), records.firstOrNull { it.officialFields["汇总"] == "true" }?.let(::group))
}

/** Read-only view of the last cached official progress. */
fun cachedCreditProgress(context: Context, schoolId: String, account: String): Pair<StudyProgress, Long>? =
    StudyCache.credits(context, schoolId).load(account)?.let { it.progress() to it.updatedAt }

@Composable
fun CreditProgressPanel(school: School, account: SchoolAccount?, onConfigureAccount: () -> Unit, initialSnapshot: GradeSnapshot? = null, active: Boolean = true) {
    val context = LocalContext.current
    val colors = LocalTimetableColors.current
    var snapshot by remember(account) { mutableStateOf(initialSnapshot) }
    var running by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    var adviceOpen by remember { mutableStateOf(false) }
    var expandedGroups by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var toastMessage by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf<StudyProgress?>(null) }
    val adviceLines = remember(progress) { progress?.let { school.creditAdvice?.summary(it) }.orEmpty() }
    LaunchedEffect(snapshot) { progress = withContext(Dispatchers.Default) { snapshot?.progress() } }
    LaunchedEffect(status, running) {
        if (status.isNotBlank()) { toastMessage = status; delay(3500); toastMessage = "" }
    }
    LaunchedEffect(account) {
        if (account != null) snapshot = withContext(Dispatchers.IO) { StudyCache.credits(context, school.id).load(account.username) }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(TimetableSpacing.md)) {
            item {
                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(colors.accentSoft, colors.solid)), RoundedCornerShape(TimetableCorners.content))
                    .border(1.dp, colors.accentSoftBorder, RoundedCornerShape(TimetableCorners.content)).height(304.dp).padding(TimetableSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("学分进度", Modifier.weight(1f), style = TimetableTypography.pageTitle, color = colors.ink)
                        IconButton(onClick = { running = true; attempt++ }, enabled = account != null && !running) {
                            if (running) CircularProgressIndicator(Modifier.size(21.dp), strokeWidth = 2.dp, color = colors.accentDeep)
                            else Icon(Icons.Outlined.Refresh, "刷新学分", tint = colors.accentDeep)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        val total = progress?.total
                        val required = total?.required
                        val earned = total?.earned
                        val ratio = if (required != null && required > 0 && earned != null) (earned / required).coerceIn(0.0, 1.0) else null
                            Box(Modifier.size(86.dp).padding(3.dp).drawBehind {
                                drawArc(colors.line, -90f, 360f, false, style = Stroke(5.dp.toPx()))
                                ratio?.let { drawArc(colors.accentDeep, -90f, (it * 360).toFloat(), false, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round)) }
                            }, contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(creditNumber(earned), style = TimetableTypography.pageTitle, color = colors.ink)
                                    Text("已获学分", style = TimetableTypography.compact, color = colors.mut)
                                }
                            }
                        Column(Modifier.weight(1f)) {
                            val pending = progress?.groups?.filter { it.qualified == false }
                            Text(if (progress == null) "尚未获取修读进程" else if (progress?.groups?.any { it.qualified == null } == true) "课组状态待更新" else "${pending?.size} 个课组待完成", style = TimetableTypography.courseTitle, color = colors.ink)
                            pending.orEmpty().take(2).forEach { g ->
                                val creditGap = g.required?.let { r -> g.earned?.let { (r - it).coerceAtLeast(0.0) } }
                                val countGap = g.requiredCount?.let { r -> g.passedCount?.let { (r - it).coerceAtLeast(0) } }
                                val gap = if (creditGap != null && creditGap > 0) "尚差 ${creditNumber(creditGap)} 学分" else if (countGap != null && countGap > 0) "尚差 $countGap 门" else "待完成"
                                Text("${g.name} $gap", style = TimetableTypography.compact, color = colors.mut)
                            }
                            adviceLines.forEachIndexed { index, line ->
                                Text(line, Modifier.padding(top = if (index == 0) 8.dp else 0.dp),
                                    style = if (index == 0) TimetableTypography.meta else TimetableTypography.compact,
                                    color = if (index == 0) colors.accentDeep else colors.mut)
                            }
                        }
                    }
                    if (adviceLines.isNotEmpty()) {
                        Text("学分解读 ›", style = TimetableTypography.meta, color = colors.accentDeep,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp).clickable { adviceOpen = true }.padding(vertical = 6.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val total = progress?.total
                        val remaining = total?.required?.let { r -> total.earned?.let { (r - it).coerceAtLeast(0.0) } }
                        val ratio = total?.required?.takeIf { it > 0 }?.let { r -> total.earned?.let { it / r * 100 } }
                        listOf("尚差总学分" to creditNumber(remaining), "已达标课组" to (progress?.let { "${it.groups.count { g -> g.qualified == true }} / ${it.groups.size}" } ?: "—"),
                            "总学分进度" to (ratio?.let { "%.1f%%".format(it) } ?: "—")).forEach { (label, value) ->
                            Column(Modifier.weight(1f).heightIn(min = 76.dp).background(colors.solid.copy(alpha = .65f), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 14.dp), verticalArrangement = Arrangement.Center) {
                                Text(value, style = TimetableTypography.section, color = colors.accentDeep, maxLines = 1)
                                Text(label, style = TimetableTypography.compact, color = colors.mut)
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (account == null) TextButton(onClick = onConfigureAccount) { Text("设置教务账号") }
                }
            }
            progress?.groups.orEmpty().forEachIndexed { index, group ->
                val groupKey = "credit:$index:${group.id}"
                val expanded = groupKey in expandedGroups
                item(key = groupKey, contentType = "credit-group") {
                val shape = if (expanded && group.courses.isNotEmpty()) RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp) else RoundedCornerShape(8.dp)
                Column(Modifier.fillMaxWidth().padding(top = 10.dp).background(colors.solid, shape).clickable(remember { MutableInteractionSource() }, indication = null) {
                    expandedGroups = if (expanded) expandedGroups - groupKey else expandedGroups + groupKey
                }.padding(14.dp)) {
                    Row {
                        Text(group.name, Modifier.weight(1f), style = TimetableTypography.courseTitle, color = colors.ink)
                        Text(when (group.qualified) { true -> "已达标"; false -> "未达标"; null -> "状态未提供" }, style = TimetableTypography.compact, color = colors.mut)
                        Icon(if (expanded) Icons.Outlined.ExpandMore else Icons.Outlined.ChevronRight,
                            if (expanded) "收起课组课程" else "展开课组课程", Modifier.size(18.dp), tint = colors.faint)
                    }
                    if (group.plan.isNotBlank()) Text(group.plan, style = TimetableTypography.compact, color = colors.mut)
                    val required = group.required
                    val earned = group.earned
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${creditNumber(earned)} / ${creditNumber(required)} 学分", style = TimetableTypography.meta, color = colors.accentDeep)
                        Text("${group.passedCount ?: "—"} / ${group.requiredCount ?: "—"} 门", style = TimetableTypography.meta, color = colors.mut)
                    }
                    group.progressRatio?.let { ratio -> LinearProgressIndicator(progress = { ratio },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp), color = colors.accentDeep, trackColor = colors.line,
                        drawStopIndicator = {}) }
                    if (expanded) {
                        if (group.courses.isEmpty()) Text("课程明细尚未获取，请刷新学分", style = TimetableTypography.meta, color = colors.mut)
                    }
                }
                }
                if (expanded) itemsIndexed(group.courses, key = { courseIndex, _ -> "$groupKey:course:$courseIndex" }, contentType = { _, _ -> "credit-course" }) { courseIndex, course ->
                    val shape = if (courseIndex == group.courses.lastIndex) RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp) else RoundedCornerShape(0.dp)
                    Column(Modifier.fillMaxWidth().background(colors.solid, shape).padding(horizontal = 14.dp)) {
                            HorizontalDivider(color = colors.line)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(course.name, Modifier.weight(1f).padding(vertical = 10.dp), style = TimetableTypography.body, color = colors.ink)
                                Text("${creditNumber(course.credits)} 学分", style = TimetableTypography.compact, color = colors.mut)
                                Text(creditCourseStatus(course.status), style = TimetableTypography.compact, color = colors.accentDeep)
                            }
                            }
                }
            }
        }
        if (active && toastMessage.isNotBlank()) Snackbar(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)) {
            Text(toastMessage)
        }
        if (active && adviceOpen) progress?.let { school.creditAdvice?.Sheet(it) { adviceOpen = false } }
        if (running && account != null) key(attempt) {
            val events = remember {
                object : ReadEvents<StudyProgress> {
                    override fun status(text: String) { status = text }
                    override suspend fun partial(value: StudyProgress) {
                        val saved = store(value)
                        status = "课组概况已保存 · 已获取 ${saved.groups.sumOf { it.courses.size }} 条课程明细"
                    }
                    override suspend fun completed(value: StudyProgress) = withContext(NonCancellable) {
                        val saved = store(value)
                        val missing = saved.groups.count { it.courses.isEmpty() }
                        status = "修读进程已更新 · ${saved.groups.sumOf { it.courses.size }} 条课程明细" +
                            if (missing > 0) " · $missing 个课组未提供明细" else ""
                        running = false
                    }
                    override fun failed(failure: SchoolFailure) { running = false; status = failure.message.orEmpty() }

                    private suspend fun store(value: StudyProgress): StudyProgress {
                        val merged = value.keepingDetailsOf(progress)
                        val next = merged.snapshot()
                        withContext(Dispatchers.IO) { StudyCache.credits(context, school.id).save(account.username, next) }
                        snapshot = next
                        return merged
                    }
                }
            }
            school.credits!!.Read(remember(account) { SchoolQuery(account) }, events)
        }
    }
}

/** 这次没读到的合计和课程明细沿用上次的，免得一次网络波动就把明细清空。 */
internal fun StudyProgress.keepingDetailsOf(previous: StudyProgress?) = copy(
    total = total ?: previous?.total,
    groups = groups.map { group ->
        val cached = previous?.groups?.singleOrNull { it.id.isNotBlank() && it.id == group.id }
            ?: previous?.groups?.singleOrNull { it.name == group.name && it.plan == group.plan }
                ?.takeIf { groups.count { g -> g.name == group.name && g.plan == group.plan } == 1 }
        if (group.courses.isEmpty()) group.copy(courses = cached?.courses.orEmpty()) else group
    },
)

private fun creditNumber(value: Double?): String = value?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "—"

fun creditCourseStatus(status: String?): String = when (status) {
    "最高成绩已及格", "最高成绩已及格再次选课", "及格", "通过" -> "已及格"
    "已选课成绩未知", "已选课", "修读中" -> "已选课程成绩未知"
    "未选课", "未修读" -> "未选课"
    else -> status?.replace("最高成绩", "") ?: "状态未提供"
}
