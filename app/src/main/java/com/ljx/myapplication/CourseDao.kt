package com.ljx.myapplication

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CourseDao {
    // 删除了 suspend，删除了返回值。现在它就是一个最普通的、最纯粹的插入函数
    @Insert(onConflict = OnConflictStrategy.Companion.REPLACE)
    fun insertAll(courses: List<Course>)

    // 删除了 suspend
    @Query("SELECT * FROM courses WHERE dayOfWeek = :day ORDER BY startNode ASC")
    fun getCoursesByDay(day: Int): List<Course>

    // 删除了 suspend
    @Query("SELECT * FROM courses")
    fun getAllCourses(): List<Course>

    // 删除了 suspend，删除了返回值。干干净净的清空操作
    @Query("DELETE FROM courses")
    fun deleteAll()
}