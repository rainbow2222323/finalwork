package com.example.finalwork.core.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.finalwork.core.data.entity.FocusRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusRecordDao {

    @Insert
    suspend fun insert(record: FocusRecordEntity): Long

    /** 更新一次进行中专注的已累计分钟数与完成标记。 */
    @Query("UPDATE focus_records SET durationMinutes = :durationMinutes, completed = :completed WHERE id = :id AND ownerId = :ownerId")
    suspend fun updateProgress(ownerId: Long, id: Long, durationMinutes: Int, completed: Boolean)

    @Query("SELECT * FROM focus_records WHERE ownerId = :ownerId ORDER BY startTimeMillis DESC")
    fun observeAll(ownerId: Long): Flow<List<FocusRecordEntity>>

    @Query("SELECT * FROM focus_records WHERE ownerId = :ownerId AND date = :epochDay ORDER BY startTimeMillis DESC")
    fun observeByDate(ownerId: Long, epochDay: Long): Flow<List<FocusRecordEntity>>

    @Query("SELECT * FROM focus_records WHERE ownerId = :ownerId AND date BETWEEN :from AND :to")
    fun observeBetween(ownerId: Long, from: Long, to: Long): Flow<List<FocusRecordEntity>>

    @Query("SELECT COUNT(*) FROM focus_records WHERE ownerId = :ownerId")
    fun observeCount(ownerId: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(durationMinutes), 0) FROM focus_records WHERE ownerId = :ownerId")
    fun observeTotalMinutes(ownerId: Long): Flow<Int>

    /** 把迁移前无归属（ownerId = 0）的旧记录认领给首次登录的账号。 */
    @Query("UPDATE focus_records SET ownerId = :userId WHERE ownerId = 0")
    suspend fun claimLegacy(userId: Long): Int
}
