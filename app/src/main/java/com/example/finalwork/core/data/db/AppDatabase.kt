package com.example.finalwork.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.finalwork.core.data.dao.FocusRecordDao
import com.example.finalwork.core.data.dao.TaskDao
import com.example.finalwork.core.data.dao.TreeDao
import com.example.finalwork.core.data.entity.FocusRecordEntity
import com.example.finalwork.core.data.entity.TaskEntity
import com.example.finalwork.core.data.entity.TreeEntity

/**
 * 应用本地数据库（Room）。
 * 成员 A（张恩鸣）负责维护，其他成员只读/调用 DAO 与 Repository，不修改本文件。
 */
@Database(
    entities = [TaskEntity::class, FocusRecordEntity::class, TreeEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao
    abstract fun focusRecordDao(): FocusRecordDao
    abstract fun treeDao(): TreeDao

    companion object {
        private const val DB_NAME = "focus_planet.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME).build()
    }
}
