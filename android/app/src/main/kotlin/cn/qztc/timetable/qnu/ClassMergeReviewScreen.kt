package cn.qztc.timetable.qnu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.domain.imports.PersonalClassMerger
import cn.qztc.timetable.core.domain.schedule.TimetableState
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcPageTopBar
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography

@Composable
fun ClassMergeReviewScreen(
    result: PersonalClassMerger.Result,
    onConfirm: (TimetableState) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQztcColors.current
    val selected = remember(result) {
        mutableStateMapOf<String, Boolean>().apply {
            result.extras.forEach { extra -> put(extra.meeting.id, true) }
        }
    }
    val extraNames = remember(result) { mutableStateMapOf<String, String>() }
    val extraTeachers = remember(result) { mutableStateMapOf<String, String>() }
    val extraRooms = remember(result) { mutableStateMapOf<String, String>() }
    val teachers = remember(result) {
        mutableStateMapOf<String, String>().apply {
            result.teacherConflicts.forEach { conflict ->
                put(
                    PersonalClassMerger.teacherChoiceKey(
                        conflict.courseName,
                        conflict.weekday,
                        conflict.periodStart,
                        conflict.periodEnd,
                    ),
                    conflict.personalTeacher.orEmpty(),
                )
            }
        }
    }

    Column(modifier.fillMaxSize().background(colors.solid2)) {
        QztcPageTopBar(
            title = "合并课表",
            subtitle = "相同课程保留个人课表，班级多出的课程请勾选或编辑",
            onBack = onBack,
        )
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = QztcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
        ) {
            if (result.teacherConflicts.isNotEmpty()) {
                item { Text("教师差异", style = QztcTypography.section, color = colors.mut) }
                items(result.teacherConflicts, key = { "${it.courseName}-${it.weekday}-${it.periodStart}" }) { conflict ->
                    val key = PersonalClassMerger.teacherChoiceKey(
                        conflict.courseName,
                        conflict.weekday,
                        conflict.periodStart,
                        conflict.periodEnd,
                    )
                    Column(Modifier.fillMaxWidth().background(colors.solid).padding(QztcSpacing.md)) {
                        Text(conflict.courseName, style = QztcTypography.courseTitle, color = colors.ink)
                        Text(
                            "个人：${conflict.personalTeacher ?: "无"} · 班级还写了 ${conflict.extraTeachers.joinToString("、")}",
                            style = QztcTypography.meta,
                            color = colors.mut,
                        )
                        OutlinedTextField(
                            value = teachers[key].orEmpty(),
                            onValueChange = { teachers[key] = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("采用的教师名") },
                            singleLine = true,
                        )
                    }
                }
            }
            if (result.extras.isNotEmpty()) {
                item { Text("班级多出的课程", style = QztcTypography.section, color = colors.mut) }
                items(result.extras, key = { it.meeting.id }) { extra ->
                    val extraKey = extra.meeting.id
                    Column(
                        Modifier.fillMaxWidth().background(colors.solid).padding(QztcSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = selected[extraKey] == true,
                                onCheckedChange = { selected[extraKey] = it },
                            )
                            Text("加入个人课表", style = QztcTypography.meta, color = colors.mut)
                        }
                        OutlinedTextField(
                            value = extraNames[extraKey] ?: extra.course.name,
                            onValueChange = { extraNames[extraKey] = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("课程名") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = extraTeachers[extraKey] ?: extra.meeting.teacher.orEmpty(),
                            onValueChange = { extraTeachers[extraKey] = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("教师") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = extraRooms[extraKey] ?: extra.meeting.room.orEmpty(),
                            onValueChange = { extraRooms[extraKey] = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("地点") },
                            singleLine = true,
                        )
                        Text(
                            "周${extra.meeting.weekday} 第${extra.meeting.periodStart}-${extra.meeting.periodEnd}节",
                            style = QztcTypography.meta,
                            color = colors.mut,
                        )
                    }
                }
            }
            if (result.extras.isEmpty() && result.teacherConflicts.isEmpty()) {
                item { Text("两份课表没有需要确认的差异，将按个人课表导入。", style = QztcTypography.body, color = colors.ink) }
            }
        }
        Button(
            onClick = {
                val extras = result.extras.filter { selected[it.meeting.id] == true }.map { extra ->
                    val key = extra.meeting.id
                    PersonalClassMerger.ExtraSlot(
                        course = extra.course.copy(name = extraNames[key] ?: extra.course.name),
                        meeting = extra.meeting.copy(
                            teacher = extraTeachers[key] ?: extra.meeting.teacher,
                            room = extraRooms[key] ?: extra.meeting.room,
                        ),
                    )
                }
                val teacherByMeeting = buildMap {
                    result.preferred.meetings.forEach { meeting ->
                        val courseName = result.preferred.courses.firstOrNull { it.id == meeting.courseId }?.name.orEmpty()
                        val key = PersonalClassMerger.teacherChoiceKey(
                            courseName,
                            meeting.weekday,
                            meeting.periodStart,
                            meeting.periodEnd,
                        )
                        teachers[key]?.takeIf { it.isNotBlank() }?.let { put(meeting.id, it) }
                    }
                }
                onConfirm(PersonalClassMerger.apply(result.preferred, extras, teacherByMeeting))
            },
            modifier = Modifier.fillMaxWidth().padding(QztcSpacing.lg),
        ) {
            Text("确认导入")
        }
    }
}
