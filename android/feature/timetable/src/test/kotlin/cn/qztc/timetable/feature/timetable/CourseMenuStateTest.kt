package cn.qztc.timetable.feature.timetable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CourseMenuStateTest {
    @Test
    fun `first tap selects and second tap expands`() {
        val selected = CourseMenuState().tap("os", .04f)
        assertEquals("os", selected.selectedId)
        assertNull(selected.expandedId)
        assertEquals(.12f, selected.anchorFraction)

        val expanded = selected.tap("os", .91f)
        assertEquals("os", expanded.expandedId)
        assertEquals(.88f, expanded.anchorFraction)
    }

    @Test
    fun `tapping another row replaces selection and closes old menu`() {
        val open = CourseMenuState().open("os")
        val switched = open.tap("hm", .4f)
        assertEquals("hm", switched.selectedId)
        assertNull(switched.expandedId)
    }

    @Test
    fun `dismiss keeps the selected edge`() {
        val dismissed = CourseMenuState().open("os").dismissMenu()
        assertEquals("os", dismissed.selectedId)
        assertNull(dismissed.expandedId)
    }
}
