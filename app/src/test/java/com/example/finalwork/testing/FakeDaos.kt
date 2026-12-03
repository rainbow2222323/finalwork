package com.example.finalwork.testing

import com.example.finalwork.core.data.dao.FocusRecordDao
import com.example.finalwork.core.data.dao.TaskDao
import com.example.finalwork.core.data.dao.TreeDao
import com.example.finalwork.core.data.entity.FocusRecordEntity
import com.example.finalwork.core.data.entity.TaskEntity
import com.example.finalwork.core.data.entity.TreeEntity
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

class FakeRecordDao(initial: List<FocusRecordEntity> = emptyList()) : FocusRecordDao {
    val records = initial.toMutableList()
    private val flow = MutableStateFlow(initial)

    fun emitAll() { flow.value = records.toList() }

    override suspend fun insert(record: FocusRecordEntity): Long {
        val id = (records.maxOfOrNull { it.id } ?: 0L) + 1
        records += record.copy(id = id)
        emitAll()
        return id
    }

    override fun observeAll(ownerId: Long): Flow<List<FocusRecordEntity>> = flow
    override fun observeByDate(ownerId: Long, epochDay: Long): Flow<List<FocusRecordEntity>> = flow
    override fun observeBetween(ownerId: Long, from: Long, to: Long): Flow<List<FocusRecordEntity>> = flow
    override fun observeCount(ownerId: Long): Flow<Int> = MutableStateFlow(records.size)
    override fun observeTotalMinutes(ownerId: Long): Flow<Int> =
        MutableStateFlow(records.sumOf { it.durationMinutes })
    override suspend fun claimLegacy(userId: Long): Int = 0

    override suspend fun updateProgress(
        ownerId: Long,
        id: Long,
        durationMinutes: Int,
        completed: Boolean
    ) {
        val index = records.indexOfFirst { it.id == id }
        if (index >= 0) {
            records[index] = records[index].copy(
                durationMinutes = durationMinutes,
                completed = completed
            )
            emitAll()
        }
    }
}

class FakeTreeDao(private val count: Int = 0) : TreeDao {
    val trees = mutableListOf<TreeEntity>()

    override suspend fun insert(tree: TreeEntity): Long {
        trees += tree
        return trees.size.toLong()
    }

    override fun observeAll(ownerId: Long): Flow<List<TreeEntity>> = MutableStateFlow(trees.toList())
    override fun observeCount(ownerId: Long): Flow<Int> = MutableStateFlow(count + trees.size)
    override fun observeTotalMinutes(ownerId: Long): Flow<Int> = MutableStateFlow(0)
    override suspend fun claimLegacy(userId: Long): Int = 0
}
