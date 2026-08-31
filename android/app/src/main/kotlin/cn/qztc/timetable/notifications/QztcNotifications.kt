package cn.qztc.timetable.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import cn.qztc.timetable.MainActivity
import cn.qztc.timetable.qnu.EasyConnectBridge
import cn.qztc.timetable.R

/** System notifications stay optional: a denied permission never blocks timetable data flows. */
object QztcNotifications {
    private const val REMINDER_CHANNEL = "course_reminders"
    private const val CHANGE_CHANNEL = "schedule_changes"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(REMINDER_CHANNEL, "上课提醒", NotificationManager.IMPORTANCE_DEFAULT),
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANGE_CHANNEL, "课表变化", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun notifyCourseReminder(context: Context, title: String, detail: String, notificationId: Int) {
        ensureChannels(context)
        post(context, notificationId,
            builder(context, REMINDER_CHANNEL)
                .setContentTitle("即将上课：$title")
                .setContentText(detail)
                .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
                .build(),
        )
    }

    fun notifyScheduleChange(context: Context, count: Int, notificationId: Int) {
        ensureChannels(context)
        val text = "检测到 $count 项课表变化，原课表已保留，请打开 App 查看并决定是否采用。"
        post(context, notificationId,
            builder(context, CHANGE_CHANNEL)
                .setContentTitle("发现课表变化")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .build(),
        )
    }

    fun notifySchoolVpnRequired(context: Context, notificationId: Int) {
        val text = "学校内网不可达，点击后打开 EasyConnect，连接成功后返回 App。"
        val intent = if (EasyConnectBridge.isInstalled(context)) {
            EasyConnectBridge.connectionIntent(context)
        } else {
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        post(context, notificationId,
            builder(context, CHANGE_CHANNEL, intent)
                .setContentTitle("需要连接学校 VPN")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .build(),
        )
    }

    /** Permission can be revoked between the check and notify; keep notifications optional. */
    private fun post(context: Context, notificationId: Int, notification: android.app.Notification) {
        if (!canPost(context)) return
        try {
            NotificationManagerCompat.from(context).notify(
                notificationId,
                notification,
            )
        } catch (_: SecurityException) {
            // A permission change can race this call. The in-app state remains authoritative.
        }
    }

    private fun builder(
        context: Context,
        channelId: String,
        contentIntent: Intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
    ): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    0,
                    contentIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
}
