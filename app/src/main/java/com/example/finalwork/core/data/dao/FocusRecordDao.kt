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

    @Query("SELECT * FROM focus_records ORDER BY startTimeMillis DESC")
    fun observeAll(): Flow<List<FocusRecordEntity>>

    @Query("SELECT * FROM focus_records WHERE date = :epochDay ORDER BY startTimeMillis DESC")
    fun observeByDate(epochDay: Long): Flow<List<FocusRecordEntity>>

    @Query("SELECT * FROM focus_records WHERE date BETWEEN :from AND :to")
    fun observeBetween(from: Long, to: Long): Flow<List<FocusRecordEntity>>

    @Query("SELECT COUNT(*) FROM focus_records")
    fun observeCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(durationMinutes), 0) FROM focus_records")
    fun observeTotalMinutes(): Flow<Int>
}
