package com.ljx.myapplication

import androidx.room.TypeConverter

class Converters {
    // 将数据库里读取的 String (如 "1,2,3") 转换回 List<Int>
    @TypeConverter
    fun fromString(value: String): List<Int> {
        if (value.isEmpty()) return emptyList()
        return value.split(",").map { it.toInt() }
    }

    // 将内存里的 List<Int> 转换为 String (如 "1,2,3") 存入数据库
    @TypeConverter
    fun listToString(list: List<Int>): String {
        return list.joinToString(",")
    }
}