package com.example.finalwork.core.data.repo

import com.example.finalwork.core.data.dao.FocusRecordDao
import com.example.finalwork.core.data.dao.TreeDao
import com.example.finalwork.core.data.entity.FocusRecordEntity
import com.example.finalwork.core.data.entity.TreeEntity
import kotlinx.coroutines.flow.Flow

/**
 * 专注记录与“种树”数据仓库。
 * 成员 A（张恩鸣）在计时页写记录/种树；成员 B（犹锐）在记录页、成员 C（李逸凡）在我的页读取统计。
 */
class FocusRepository(
    private val recordDao: FocusRecordDao,
    private val treeDao: TreeDao
) {

    fun observeRecords(): Flow<List<FocusRecordEntity>> = recordDao.observeAll()

    fun observeTodayRecords(epochDay: Long): Flow<List<FocusRecordEntity>> =
        recordDao.observeByDate(epochDay)

    fun observeRecordsBetween(from: Long, to: Long): Flow<List<FocusRecordEntity>> =
        recordDao.observeBetween(from, to)

    fun observeTrees(): Flow<List<TreeEntity>> = treeDao.observeAll()

    fun observeTreeCount(): Flow<Int> = treeDao.observeCount()

    fun observeTotalMinutes(): Flow<Int> = recordDao.observeTotalMinutes()

    /** 写入一条专注记录，返回主键。 */
    suspend fun recordFocus(
        taskId: Long?,
        taskTitle: String?,
        durationMinutes: Int,
        startMillis: Long,
        epochDay: Long
    ): Long = recordDao.insert(
        FocusRecordEntity(
            taskId = taskId,
            taskTitle = taskTitle,
            startTimeMillis = startMillis,
            durationMinutes = durationMinutes,
            date = epochDay,
            completed = true
        )
    )

    /** 种下一棵树，返回主键。 */
    suspend fun plantTree(
        taskTitle: String?,
        durationMinutes: Int,
        epochDay: Long
    ): Long = treeDao.insert(
        TreeEntity(
            plantedAt = System.currentTimeMillis(),
            durationMinutes = durationMinutes,
            taskTitle = taskTitle,
            date = epochDay
        )
    )
}
