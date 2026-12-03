package com.example.finalwork.testing

import com.example.finalwork.core.data.dao.TaskDao
import com.example.finalwork.core.data.entity.TaskEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeTaskDao : TaskDao {
    val today = MutableStateFlow<List<TaskEntity>>(emptyList())
    val inserted = mutableListOf<TaskEntity>()

    fun emit(tasks: List<TaskEntity>) { today.value = tasks }

    override fun observeByDate(ownerId: Long, epochDay: Long): Flow<List<TaskEntity>> = today
    override fun observeAll(ownerId: Long): Flow<List<TaskEntity>> = today
    override suspend fun findById(ownerId: Long, id: Long): TaskEntity? =
        today.value.firstOrNull { it.id == id }

    override suspend fun insert(task: TaskEntity): Long {
        val id = (inserted.maxOfOrNull { it.id } ?: 0L) + 1
        inserted += task.copy(id = id)
        emit(today.value + task.copy(id = id))
        return id
    }

    override suspend fun update(task: TaskEntity) {
        emit(today.value.map { if (it.id == task.id) task else it })
    }

    override suspend fun delete(task: TaskEntity) {
        emit(today.value.filterNot { it.id == task.id })
    }

    override suspend fun claimLegacy(userId: Long): Int = 0
}
