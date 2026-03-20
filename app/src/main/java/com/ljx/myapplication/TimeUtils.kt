package com.ljx.myapplication

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object TimeUtils {
    fun isCurrentlyInClass(startNode: Int, endNode: Int): Boolean {
        val startTime = java.time.LocalTime.parse(getTimeRange(startNode).first)
        val endTime = java.time.LocalTime.parse(getTimeRange(endNode).second) // 注意这里取的是 endNode 的结束时间
        val now = java.time.LocalTime.now()

        // C++ 逻辑：return now >= startTime && now <= endTime
        return !now.isBefore(startTime) && !now.isAfter(endTime)
    }

    fun isCourseTotalFinished(endNode: Int): Boolean {
        val endTime = java.time.LocalTime.parse(getTimeRange(endNode).second)
        return java.time.LocalTime.now().isAfter(endTime)
    }


    // 1. 获取今天周几 (1=周一, 2=周二... 7=周日)
    fun getCurrentDayOfWeek(): Int {
        return LocalDate.now().dayOfWeek.value
    }

    // 2. 根据开学日期字符串（如 "2026-02-23"）计算当前是第几周
    fun getCurrentWeek(startDateStr: String): Int {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val startDate = LocalDate.parse(startDateStr, formatter)
        val today = LocalDate.now()

        // 计算从开学那天到今天一共过了多少天
        val daysDiff = ChronoUnit.DAYS.between(startDate, today)

        // 如果是负数（还没开学），返回 1
        if (daysDiff < 0) return 1

        // 这里的除法就是 C++ 的整数除法，自带向下取整
        return (daysDiff / 7).toInt() + 1
    }
    fun getTimeRange(node: Int): Pair<String, String> {
        return when (node) {
            1 -> "09:30" to "10:15"
            2 -> "10:20" to "11:05"
            3 -> "11:25" to "12:10"
            4 -> "12:15" to "13:00"

            // 下午课程
            5 -> "13:05" to "13:50"
            6 -> "16:00" to "16:45"
            7 -> "16:50" to "17:35"
            8 -> "17:55" to "18:40"

            // 晚上课程 (晚修等)
            9 -> "18:45" to "19:30"
            10 -> "20:30" to "21:15"
            11 -> "21:20" to "22:05"
            12 -> "22:10" to "22:55"
            // 兜底防御，防止闪退
            else -> "23:59" to "23:59"
        }
    }

    fun isFinished(startNode: Int): Boolean {
        val startTimeStr = getTimeRange(startNode).first
        // 如果这里报错，检查是否导入了 java.time.LocalTime
        val startTime = java.time.LocalTime.parse(startTimeStr)
        return java.time.LocalTime.now().isAfter(startTime)
    }

    // --- 在 TimeUtils 对象内部添加 ---

    /**
     * 计算距离某节课开课还有多少分钟
     * 返回值：正数表示还有多少分钟开课，负数表示已经开课多久了
     */
    fun getMinutesUntil(startNode: Int): Long {
        val startTimeStr = getTimeRange(startNode).first // 拿到 "09:30"
        val startTime = java.time.LocalTime.parse(startTimeStr)
        val now = java.time.LocalTime.now()

        // 计算秒数差并转为分钟 (C++ duration_cast<minutes> 的类比)
        return java.time.Duration.between(now, startTime).toMinutes()
    }

    /**
     * 格式化输出倒计时文字
     */
    fun getCountdownText(startNode: Int): String {
        val minutes = getMinutesUntil(startNode)
        return when {
            minutes > 60 -> "${minutes / 60}小时${minutes % 60}分后上课"
            minutes in 1..60 -> "${minutes}分钟后上课"
            minutes <= 0 && minutes > -45 -> "正在上课中" // 假设一节课45分钟
            else -> "课程已结束"
        }
    }
}