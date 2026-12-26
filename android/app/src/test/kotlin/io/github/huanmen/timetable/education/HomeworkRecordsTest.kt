package io.github.huanmen.timetable.education

import android.app.Application
import io.github.huanmen.timetable.core.domain.study.HomeworkAttachment
import io.github.huanmen.timetable.core.domain.study.HomeworkBatch
import io.github.huanmen.timetable.core.domain.study.HomeworkCourse
import io.github.huanmen.timetable.core.domain.study.HomeworkItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class HomeworkRecordsTest {
    private val item = HomeworkItem(
        "10:1:archive:200", "10", "1", "语文", "练习一", "教师", "pending", "2030-01-01 12:00", "", "", "", "100", "正文",
        listOf(HomeworkAttachment("附件", "https://example.invalid/a")), "", "教师批阅", "", "", null,
        "https://example.invalid/homework", true, "200", "", "", "2025 秋",
    )

    @Test fun `写进去再读出来完全一样`() {
        val records = HomeworkRecords(listOf(item, item.copy(id = "10:2", multiSubmit = false)), listOf(HomeworkCourse("10", "语文")), 42)
        assertEquals(records, HomeworkCodec.decode(HomeworkCodec.encode(records)))
    }

    @Test fun `旧版本存下的记录还能读`() {
        val saved = HomeworkCodec.decode("""{"kind":"done","listIncomplete":false,"errors":[],"savedAt":7,
            "courses":[{"id":"10","name":"语文","url":"https://example.invalid/","um":""}],
            "rows":[{"id":"10:1","courseId":"10","taskId":"1","title":"练习一","courseName":"语文","status":"pending",
                "grade":null,"multiSubmit":null,"attachments":[],"detailUrl":"https://example.invalid/homework","detailComplete":true}]}""")
        assertEquals(7, saved.savedAt)
        assertEquals(listOf("语文"), saved.courseNames)
        val old = saved.items.single()
        assertEquals("10:1", old.id)
        assertEquals("", old.grade)
        assertNull(old.multiSubmit)
        assertTrue(old.detailComplete)
    }

    @Test fun `重新查询只更新读到的作业并留住详情和课程`() {
        val before = HomeworkRecords(listOf(item, item.copy(id = "10:2")), listOf(HomeworkCourse("11", "没有作业的课程")), 1)
        val after = before.mergedWith(HomeworkBatch(
            listOf(item.copy(status = "submitted", content = "", detailComplete = false), item.copy(id = "10:3")),
            listOf(HomeworkCourse("10", "语文")),
        ), now = 2)
        assertEquals(listOf(item.id, "10:2", "10:3"), after.items.map { it.id })
        assertEquals("submitted", after.items.first().status)
        assertEquals("正文", after.items.first().content)
        assertEquals(listOf("没有作业的课程", "语文"), after.courseNames)
        assertEquals(2, after.savedAt)
    }
}
