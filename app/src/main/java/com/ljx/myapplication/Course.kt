package com.ljx.myapplication

import androidx.room.Entity
import androidx.room.PrimaryKey

// tableName 指定了数据库中的表名
@Entity(tableName = "courses")
data class Course(
    // autoGenerate = true 相当于 MySQL 的 AUTO_INCREMENT
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val code: String,
    val weeks: List<Int>, // 这个需要 Converter 才能存入数据库
    val startNode: Int,
    val endNode: Int,
    val locationAndTeacher: String,
    val dayOfWeek: Int
)