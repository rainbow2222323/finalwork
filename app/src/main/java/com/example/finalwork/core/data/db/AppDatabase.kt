package com.example.finalwork.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao
    abstract fun focusRecordDao(): FocusRecordDao
    abstract fun treeDao(): TreeDao

    companion object {
        private const val DB_NAME = "focus_planet.db"

        /** v1 → v2：三张业务表增加账号归属 ownerId，旧数据默认 0（待首次登录认领）。 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN ownerId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE focus_records ADD COLUMN ownerId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trees ADD COLUMN ownerId INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v2 → v3：任务表增加描述、计划时间段与持续时间，旧数据取默认值。 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN description TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tasks ADD COLUMN startMinuteOfDay INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN endMinuteOfDay INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN durationMinutes INTEGER")
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
