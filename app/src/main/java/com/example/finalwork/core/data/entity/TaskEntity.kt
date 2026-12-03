package com.example.finalwork.core.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 今日专注任务。
 *
 * @param ownerId 数据所属账号 id；迁移前的旧数据为 0，首次登录时认领。
 * @param date 任务归属的日期（[java.time.LocalDate.toEpochDay]），用于筛选“今日任务”。
 */
@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(defaultValue = "0") val ownerId: Long = 0L,
    val title: String,
    val date: Long,
    val done: Boolean = false,
    @ColumnInfo(defaultValue = "''") val description: String = "",
    val startMinuteOfDay: Int? = null,
    val endMinuteOfDay: Int? = null,
    val durationMinutes: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)
