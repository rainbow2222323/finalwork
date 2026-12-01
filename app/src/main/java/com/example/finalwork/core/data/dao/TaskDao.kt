package com.example.finalwork.core.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.finalwork.core.data.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks WHERE ownerId = :ownerId AND date = :epochDay ORDER BY done ASC, id ASC")
    fun observeByDate(ownerId: Long, epochDay: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE ownerId = :ownerId ORDER BY id DESC")
    fun observeAll(ownerId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE ownerId = :ownerId AND id = :id")
    suspend fun findById(ownerId: Long, id: Long): TaskEntity?

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)

    /** 把迁移前无归属（ownerId = 0）的旧任务认领给首次登录的账号。 */
    @Query("UPDATE tasks SET ownerId = :userId WHERE ownerId = 0")
    suspend fun claimLegacy(userId: Long): Int
}
