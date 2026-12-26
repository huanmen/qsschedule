package io.github.huanmen.timetable.checks

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.huanmen.timetable.education.HomeworkReminderScheduler
import io.github.huanmen.timetable.reminder.ActivityReminderReceiver
import io.github.huanmen.timetable.reminder.scheduleWakeup
import java.util.UUID

internal class SchoolCheckAlarm(private val context: Context) {
    private val manager = context.getSystemService(AlarmManager::class.java)
    private val intent = Intent(context, ActivityReminderReceiver::class.java).setAction(ACTION)

    // 撤销精确权限会杀进程并取消闹钟，但系统只在授予时发广播。用不同标识在下次启动时识别权限变化。
    private fun existing(code: Int) = PendingIntent.getBroadcast(
        context, code, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )

    fun schedule(id: UUID, at: Long, reset: Boolean) {
        val code = if (HomeworkReminderScheduler.exactAllowed(context)) EXACT else APPROXIMATE
        if (!reset && existing(code) != null) return
        cancel()
        val operation = PendingIntent.getBroadcast(
            context, code, Intent(intent).putExtra(PLAN, id.toString()), PendingIntent.FLAG_IMMUTABLE,
        )
        manager.scheduleWakeup(context, at, operation)
    }

    fun cancel() {
        for (code in listOf(EXACT, APPROXIMATE)) {
            existing(code)?.let {
                manager.cancel(it)
                it.cancel()
            }
        }
    }

    companion object {
        const val ACTION = "io.github.huanmen.timetable.SCHOOL_CHECK"
        const val PLAN = "plan"
        private const val EXACT = 1
        private const val APPROXIMATE = 2
    }
}
