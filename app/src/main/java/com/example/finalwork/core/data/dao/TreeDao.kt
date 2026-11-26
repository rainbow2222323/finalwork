package com.example.finalwork.core.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.finalwork.core.data.entity.TreeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TreeDao {

    @Insert
    suspend fun insert(tree: TreeEntity): Long

    @Query("SELECT * FROM trees ORDER BY plantedAt DESC")
    fun observeAll(): Flow<List<TreeEntity>>

    @Query("SELECT COUNT(*) FROM trees")
    fun observeCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(durationMinutes), 0) FROM trees")
    fun observeTotalMinutes(): Flow<Int>
}
