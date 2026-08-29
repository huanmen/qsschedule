package cn.qztc.timetable.feature.timetable

internal data class CourseMenuState(
    val selectedId: String? = null,
    val expandedId: String? = null,
    val anchorFraction: Float = .5f,
) {
    fun tap(courseId: String, tapFraction: Float): CourseMenuState {
        val anchor = tapFraction.coerceIn(.12f, .88f)
        return when {
            selectedId != courseId -> copy(
                selectedId = courseId,
                expandedId = null,
                anchorFraction = anchor,
            )

            expandedId == courseId -> copy(expandedId = null, anchorFraction = anchor)
            else -> copy(expandedId = courseId, anchorFraction = anchor)
        }
    }

    fun open(courseId: String, tapFraction: Float = .5f): CourseMenuState = copy(
        selectedId = courseId,
        expandedId = courseId,
        anchorFraction = tapFraction.coerceIn(.12f, .88f),
    )

    fun dismissMenu(): CourseMenuState = copy(expandedId = null)
}
