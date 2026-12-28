package io.github.huanmen.timetable

import android.app.Application
import android.webkit.WebView
import io.github.huanmen.timetable.core.school.School
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TimetableApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var renderResources: AppRenderResources
        private set
    val school: School by lazy { createSchool(this, applicationScope) }
    internal val campus by lazy { createCampus(this) }

    override fun onCreate() {
        super.onCreate()
        startHost(this)
        renderResources = AppRenderResources(timetableDataStore, applicationScope)
        io.github.huanmen.timetable.widget.WidgetClock.register(this)
        WebView.enableSlowWholeDocumentDraw()
        applicationScope.launch { io.github.huanmen.timetable.checks.AndroidSchoolChecks(this@TimetableApplication).migrate() }
        applicationScope.launch {
            io.github.huanmen.timetable.education.HomeworkReminderScheduler.reschedule(this@TimetableApplication)
            io.github.huanmen.timetable.reminder.ActivityReminderScheduler.reschedule(this@TimetableApplication)
        }
    }
}
