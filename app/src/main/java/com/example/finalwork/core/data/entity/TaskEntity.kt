package com.example.finalwork.core.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 今日专注任务。
 *
 * @param date 任务归属的日期（[java.time.LocalDate.toEpochDay]），用于筛选“今日任务”。
 */
@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val date: Long,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
