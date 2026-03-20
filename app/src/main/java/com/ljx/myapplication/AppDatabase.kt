package com.ljx.myapplication

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.ljx.myapplication.Converters

// 声明包含哪些 Entity，数据库版本号
@Database(entities = [Course::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class) // 注册我们的类型转换器
abstract class AppDatabase : RoomDatabase() {

    // 暴露获取 DAO 的接口
    abstract fun courseDao(): CourseDao

    // 实现单例模式 (类似 C++ 的 static instance)
    companion object {
        @Volatile // 确保多线程环境下的可见性
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "course_database" // 数据库文件的名字
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}