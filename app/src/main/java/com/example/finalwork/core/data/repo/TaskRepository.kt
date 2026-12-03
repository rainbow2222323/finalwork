package com.example.finalwork.core.data.repo

import com.example.finalwork.core.data.dao.TaskDao
import com.example.finalwork.core.data.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

/**
 * 任务数据仓库。所有查询按账号（userId）隔离。
 */
class TaskRepository(private val dao: TaskDao) {

    fun observeToday(userId: Long, epochDay: Long): Flow<List<TaskEntity>> =
        dao.observeByDate(userId, epochDay)

    fun observeAll(userId: Long): Flow<List<TaskEntity>> = dao.observeAll(userId)

    suspend fun add(
        userId: Long,
        title: String,
        epochDay: Long,
        description: String = "",
        startMinuteOfDay: Int? = null,
        endMinuteOfDay: Int? = null,
        durationMinutes: Int? = null
    ): Long = dao.insert(
        TaskEntity(
            ownerId = userId,
            title = title.trim(),
            date = epochDay,
            description = description.trim(),
            startMinuteOfDay = startMinuteOfDay,
            endMinuteOfDay = endMinuteOfDay,
            durationMinutes = durationMinutes
        )
    )

    suspend fun setDone(task: TaskEntity, done: Boolean) = dao.update(task.copy(done = done))

    suspend fun delete(task: TaskEntity) = dao.delete(task)

    suspend fun findById(userId: Long, id: Long): TaskEntity? = dao.findById(userId, id)

    suspend fun claimLegacy(userId: Long) = dao.claimLegacy(userId)
}
