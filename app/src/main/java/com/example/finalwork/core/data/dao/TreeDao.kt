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

    @Query("SELECT * FROM trees WHERE ownerId = :ownerId ORDER BY plantedAt DESC")
    fun observeAll(ownerId: Long): Flow<List<TreeEntity>>

    @Query("SELECT COUNT(*) FROM trees WHERE ownerId = :ownerId")
    fun observeCount(ownerId: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(durationMinutes), 0) FROM trees WHERE ownerId = :ownerId")
    fun observeTotalMinutes(ownerId: Long): Flow<Int>

    /** 把迁移前无归属（ownerId = 0）的旧树认领给首次登录的账号。 */
    @Query("UPDATE trees SET ownerId = :userId WHERE ownerId = 0")
    suspend fun claimLegacy(userId: Long): Int
}
