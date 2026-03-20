package com.ljx.myapplication

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CourseNotificationReceiver : BroadcastReceiver() {

    // 当闹钟（下课时间）一到，系统会强行拉起这个函数
    override fun onReceive(context: Context, intent: Intent) {
        // 1. 读取 MainActivity 提前塞进来的“纸条”
        val courseName = intent.getStringExtra("COURSE_NAME") ?: return
        val courseInfo = intent.getStringExtra("COURSE_INFO") ?: return

        val channelId = "course_reminder_channel"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        // 2. 判断是否还有课
        if (courseName == "今天没课啦！") {
            notificationManager.cancel(1) // 干净利落，撤销通知
        } else {
            // 否则，发一个新的通知覆盖掉旧的高数课
            val builder = androidx.core.app.NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("下一节课：$courseName")
                .setContentText(courseInfo)
                .setOngoing(true) // 划不掉
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
                .setVisibility(androidx.core.app.NotificationCompat.VISIBILITY_PUBLIC)

            notificationManager.notify(1, builder.build())
        }

        // 3. 顺手牵羊：给桌面小组件也发个广播，让桌面卡片也立刻切换！
        val widgetIntent = Intent(context, CourseWidget::class.java).apply {
            action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
        }
        val ids = android.appwidget.AppWidgetManager.getInstance(context)
            .getAppWidgetIds(android.content.ComponentName(context, CourseWidget::class.java))
        widgetIntent.putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        context.sendBroadcast(widgetIntent)
    }
}

