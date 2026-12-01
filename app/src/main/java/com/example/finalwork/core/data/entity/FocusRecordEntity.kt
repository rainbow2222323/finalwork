package com.example.finalwork.core.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 一次专注记录。
 *
 * @param ownerId 数据所属账号 id；迁移前的旧数据为 0，首次登录时认领。
 * @param taskId 关联的任务 id，自由专注时为 null。
 * @param taskTitle 冗余保存的任务名，便于统计页直接展示。
 * @param durationMinutes 实际专注时长（分钟）。
 * @param date 专注日期（[java.time.LocalDate.toEpochDay]）。
 */
@Entity(tableName = "focus_records")
data class FocusRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(defaultValue = "0") val ownerId: Long = 0L,
    val taskId: Long? = null,
    val taskTitle: String? = null,
    val startTimeMillis: Long,
    val durationMinutes: Int,
    val date: Long,
    val completed: Boolean = true
)
