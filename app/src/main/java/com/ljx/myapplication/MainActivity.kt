package com.ljx.myapplication
import android.util.Log
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import android.content.Context
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {
    private val updateHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val updateRunnable = object : Runnable {
        override fun run() {
            // 强制刷新列表，触发 CourseAdapter 重新计算倒计时
            val recyclerView = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recyclerView)
            recyclerView.adapter?.notifyDataSetChanged()

            // 同时也刷新一下锁屏通知
            refreshSchedule()

            // 60秒后再跑一次 (就像 C++ 的 recursive timer)
            updateHandler.postDelayed(this, 60000)
        }
    }

    // 这是一个“文件拾取器”的登记簿
    private val filePickerLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        // 当用户选完文件回来后，会执行这里的逻辑
        uri?.let {
            processSelectedDocx(it)
        }
    }

    // 这是一个装填闹钟的发射器
    private fun scheduleNextUpdate(currentCourseEndNode: Int, nextCourse: Course?) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager

        // 拿到当前这节课的【下课时间】
        val endTimeStr = TimeUtils.getTimeRange(currentCourseEndNode).second
        val endTime = java.time.LocalTime.parse(endTimeStr)

        val calendar = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, endTime.hour)
            set(java.util.Calendar.MINUTE, endTime.minute)
            set(java.util.Calendar.SECOND, 0)
        }

        // 防御性编程：如果当前时间已经过了下课时间，就不设闹钟了
        if (calendar.timeInMillis <= System.currentTimeMillis()) return

        // 把下一节课的信息提前写在纸条（Intent）上
        val intent = android.content.Intent(this, CourseNotificationReceiver::class.java).apply {
            if (nextCourse != null) {
                putExtra("COURSE_NAME", nextCourse.name)
                val nextStart = TimeUtils.getTimeRange(nextCourse.startNode).first
                putExtra("COURSE_INFO", "开课时间: $nextStart @ ${nextCourse.locationAndTeacher}")
            } else {
                putExtra("COURSE_NAME", "今天没课啦！")
                putExtra("COURSE_INFO", "好好休息吧~")
            }
        }

        val pendingIntent = android.app.PendingIntent.getBroadcast(
            this, 0, intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )

        // 设定极其精确的系统闹钟，哪怕手机在兜里锁着屏也会准时触发！
        alarmManager.setExactAndAllowWhileIdle(
            android.app.AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            pendingIntent
        )
    }
    private fun processSelectedDocx(uri: android.net.Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // A. 创建一个临时文件
                val destinationFile = File(cacheDir, "user_schedule.docx")

                // B. 通过内容解析器（ContentResolver）读取文件流并拷贝
                contentResolver.openInputStream(uri)?.use { input ->
                    destinationFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                // C. 调用你之前的解析器逻辑
                val newCourses = DocxParser.parseSchedule(destinationFile)

                // D. 更新数据库：先清空旧课表，再存入新课表
                val db = AppDatabase.getDatabase(applicationContext)
                val dao = db.courseDao()
                dao.deleteAll() // 必须先删掉前一个人的，否则会混在一起
                dao.insertAll(newCourses)

                // E. 提示成功并刷新
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(this@MainActivity, "课表导入成功！", android.widget.Toast.LENGTH_SHORT).show()
                    refreshSchedule()

                    val intent = android.content.Intent(this@MainActivity, CourseWidget::class.java).apply {
                        action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    }
                    val ids = android.appwidget.AppWidgetManager.getInstance(application)
                        .getAppWidgetIds(android.content.ComponentName(application, CourseWidget::class.java))
                    intent.putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    sendBroadcast(intent)

                }
            } catch (e: Exception) {
                Log.e("CourseApp", "解析失败: ${e.message}")
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(this@MainActivity, "文件解析失败，请检查格式", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        refreshSchedule()

        findViewById<Button>(R.id.btnImport).setOnClickListener {
            filePickerLauncher.launch("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
        }
        // 修改按钮功能：点击后弹出一个输入框让你填“现在是第几周”
        findViewById<Button>(R.id.btnSetDate).setOnClickListener {
            showWeekInputDialog()
        }
    }

    override fun onResume() {
        super.onResume()
        // 当用户回到 App 时，启动定时器
        updateHandler.post(updateRunnable)
    }

    override fun onPause() {
        super.onPause()
        // 当用户离开 App 时，停止定时器，省电
        updateHandler.removeCallbacks(updateRunnable)
    }
    private fun showWeekInputDialog() {
        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_NUMBER // 只能输数字
        input.hint = "例如：3"

        AlertDialog.Builder(this)
            .setTitle("现在是第几周？")
            .setView(input)
            .setPositiveButton("确定") { _, _ ->
                val weekStr = input.text.toString()
                if (weekStr.isNotEmpty()) {
                    val currentWeek = weekStr.toInt()
                    calculateAndSaveStartDate(currentWeek)
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }
    private fun calculateAndSaveStartDate(currentWeek: Int) {
        val today = LocalDate.now()
        // 找到本周周一的日期
        // 逻辑：今天 - (今天周几 - 1)
        // 例如：今天是周三(3)，3 - (3-1) = 1 (周一)
        val thisMonday = today.minusDays((today.dayOfWeek.value - 1).toLong())

        // 反推第一周周一：本周周一 - (当前周次 - 1) * 7天
        val startMonday = thisMonday.minusWeeks((currentWeek - 1).toLong())

        // 保存这个日期到本地（格式化为字符串）
        val startDateStr = startMonday.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        saveStartDateToPrefs(startDateStr)

        // 立即刷新界面
        refreshSchedule()
    }
    private fun refreshSchedule() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val db = AppDatabase.Companion.getDatabase(applicationContext)
                val dao = db.courseDao()

                // 1. 数据初始化检查
                if (dao.getAllCourses().isEmpty()) {
                    withContext(Dispatchers.Main) {
                        findViewById<TextView>(R.id.mainTitle).text = "请先导入课表"
                        findViewById<RecyclerView>(R.id.recyclerView).adapter = CourseAdapter(emptyList())
                    }
                    return@launch // 直接结束
                }

                // 2. 核心计算：获取保存的开学日期
                val startDateStr = getStartDateFromPrefs()
                val currentWeek = TimeUtils.getCurrentWeek(startDateStr)
                val currentDay = TimeUtils.getCurrentDayOfWeek()

                // 3. 过滤逻辑：拿到今天这周要上的所有课
                val filteredCourses = dao.getCoursesByDay(currentDay).filter {
                    it.weeks.contains(currentWeek)
                }

                withContext(Dispatchers.Main) {
                    // 4. UI 渲染：直接修改界面
                    val mainTitle = findViewById<TextView>(R.id.mainTitle)
                    mainTitle.text = "第 $currentWeek 周 - 星期${dayToChinese(currentDay)}"

                    val recyclerView = findViewById<RecyclerView>(R.id.recyclerView)
                    recyclerView.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this@MainActivity)
                    recyclerView.adapter = CourseAdapter(filteredCourses)

                    // --- 5. 核心调度：预判与暗哨系统 ---

                    // 寻找队伍里第一个【还没彻底下课】的课程的索引 (Index)
                    val activeIndex = filteredCourses.indexOfFirst { !TimeUtils.isCourseTotalFinished(it.endNode) }

                    if (activeIndex != -1) {
                        // 拿到了今天正在上，或者即将上的第一节课
                        val activeCourse = filteredCourses[activeIndex]
                        val timeStart = TimeUtils.getTimeRange(activeCourse.startNode).first

                        // 马上更新当前的锁屏通知
                        showLockScreenNotification(
                            activeCourse.name,
                            "开课时间: $timeStart @ ${activeCourse.locationAndTeacher}"
                        )

                        // 核心预判：看看数组后面还有没有下一节课？
                        val nextCourse = if (activeIndex + 1 < filteredCourses.size) {
                            filteredCourses[activeIndex + 1]
                        } else {
                            null // 后面没课了
                        }

                        // 埋下暗哨：把当前课的【下课时间】和【下一节课的信息】交给系统闹钟
                        scheduleNextUpdate(activeCourse.endNode, nextCourse)

                    } else {
                        // 今天所有的课都已经彻底上完了（或者今天本来就没课），撤销通知
                        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
                        notificationManager.cancel(1)
                    }
                    // ---------------------------------------------------------
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun showDatePicker() {
        // --- 逻辑改进：回显已保存的日期 ---
        // 类似于 C++ 里的数据反序列化
        val savedDate = getStartDateFromPrefs()
        val localDate = LocalDate.parse(savedDate)

        // DatePickerDialog 的月份是从 0 开始的 (0-11)，所以减 1
        val datePicker = DatePickerDialog(this, { _, year, month, day ->
            val selectedDate = String.format("%04d-%02d-%02d", year, month + 1, day)
            saveStartDateToPrefs(selectedDate)
            refreshSchedule() // 立即重新计算并更新 TextView
        }, localDate.year, localDate.monthValue - 1, localDate.dayOfMonth)

        datePicker.show()
    }

    private fun saveStartDateToPrefs(date: String) {
        // SharedPreferences 就像一个 persistent std::map<string, string>
        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        prefs.edit().putString("semester_start_date", date).apply()
    }

    private fun getStartDateFromPrefs(): String {
        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        // 默认值设置为 2026-02-23（符合你课表的春季学期常规开学日）
        return prefs.getString("semester_start_date", "2026-02-23") ?: "2026-02-23"
    }

    private fun dayToChinese(day: Int): String {
        val days = listOf("一", "二", "三", "四", "五", "六", "日")
        return if (day in 1..7) days[day - 1] else "未知"
    }

    private fun copyAssetToCache(fileName: String): File {
        val inputStream = assets.open(fileName)
        val tempFile = File(cacheDir, "temp_$fileName")
        val outputStream = FileOutputStream(tempFile)
        inputStream.copyTo(outputStream)
        inputStream.close()
        outputStream.close()
        return tempFile
    }
    private fun showLockScreenNotification(courseName: String, timeLoc: String) {
        val channelId = "course_reminder_channel"
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(channelId, "课表提醒", android.app.NotificationManager.IMPORTANCE_LOW)
            notificationManager.createNotificationChannel(channel)
        }

        val builder = androidx.core.app.NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("下一节课：$courseName")
            .setContentText(timeLoc)
            .setOngoing(true) // 划不掉，常驻
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
            .setVisibility(androidx.core.app.NotificationCompat.VISIBILITY_PUBLIC) // 锁屏可见

        notificationManager.notify(1, builder.build())
    }
}