package com.ljx.myapplication // 1. 确保包名与 MainActivity 严丝合缝

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

import com.ljx.myapplication.Course
import com.ljx.myapplication.TimeUtils

// 2. 注意这里：如果你是在同一个包下，通常不需要手动 import Course 或 TimeUtils
// 但如果 IDE 抽风，你可以手动加上：
// import com.ljx.myapplication.Course
// import com.ljx.myapplication.TimeUtils

class CourseWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    private fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // A. 获取数据库和配置
                val db = AppDatabase.getDatabase(context)
                val dao = db.courseDao()
                val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

                // B. 计算当前时间
                val startDateStr = prefs.getString("semester_start_date", "2026-02-23") ?: "2026-02-23"
                val currentWeek = TimeUtils.getCurrentWeek(startDateStr)
                val currentDay = TimeUtils.getCurrentDayOfWeek()

                // C. 查找下一节课
                val nextCourse = dao.getCoursesByDay(currentDay)
                    .filter { it.weeks.contains(currentWeek) && !TimeUtils.isFinished(it.startNode) }
                    .minByOrNull { it.startNode }

                // D. 准备远程视图
                // 注意：如果 R 报错，请检查本文件顶部是否有 import com.ljx.myapplication.R
                val views = RemoteViews(context.packageName, R.layout.widget_course)

                // 创建一个意图：告诉系统我们要去 MainActivity
                val intent = android.content.Intent(context, MainActivity::class.java)
// 把意图包装成 PendingIntent（延迟意图）
                val pendingIntent = android.app.PendingIntent.getActivity(
                    context,
                    0,
                    intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
// 绑定到整个小组件的布局上（或者某个特定的 TextView 上）
                views.setOnClickPendingIntent(R.id.widgetCourseName, pendingIntent)

                if (nextCourse != null) {
                    val countdown = TimeUtils.getCountdownText(nextCourse.startNode)
                    val timeStart = TimeUtils.getTimeRange(nextCourse.startNode).first

                    views.setTextViewText(R.id.widgetWeekInfo, "第 $currentWeek 周 · 倒计时")
                    views.setTextViewText(R.id.widgetCourseName, nextCourse.name)
                    // 修改这行，显示倒计时和地点
                    views.setTextViewText(R.id.widgetTimeLoc, "$countdown @ ${nextCourse.locationAndTeacher}")
                } else {
                    views.setTextViewText(R.id.widgetCourseName, "今天没课啦")
                    views.setTextViewText(R.id.widgetTimeLoc, "享受自由时光吧~")
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}