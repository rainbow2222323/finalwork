package com.example.finalwork.core.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 一次完整专注结束后“种下”的树。
 *
 * @param ownerId 数据所属账号 id；迁移前的旧数据为 0，首次登录时认领。
 */
@Entity(tableName = "trees")
data class TreeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(defaultValue = "0") val ownerId: Long = 0L,
    val plantedAt: Long,
    val durationMinutes: Int,
    val taskTitle: String? = null,
    val date: Long
)
