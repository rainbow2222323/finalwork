package com.example.finalwork.core.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 一次完整专注结束后“种下”的树。
 */
@Entity(tableName = "trees")
data class TreeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val plantedAt: Long,
    val durationMinutes: Int,
    val taskTitle: String? = null,
    val date: Long
)
