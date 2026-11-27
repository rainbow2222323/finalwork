package com.example.finalwork.core.data.repo

import com.example.finalwork.core.data.dao.TaskDao
import com.example.finalwork.core.data.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

/**
 * 任务数据仓库。成员 B（犹锐）在任务页中调用，不修改本文件。
 */
class TaskRepository(private val dao: TaskDao) {

    fun observeToday(epochDay: Long): Flow<List<TaskEntity>> = dao.observeByDate(epochDay)

    fun observeAll(): Flow<List<TaskEntity>> = dao.observeAll()

    suspend fun add(title: String, epochDay: Long): Long =
        dao.insert(TaskEntity(title = title.trim(), date = epochDay))

    suspend fun setDone(task: TaskEntity, done: Boolean) = dao.update(task.copy(done = done))

    suspend fun delete(task: TaskEntity) = dao.delete(task)

    suspend fun findById(id: Long): TaskEntity? = dao.findById(id)
}
