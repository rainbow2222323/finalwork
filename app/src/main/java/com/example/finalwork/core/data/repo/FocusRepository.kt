package com.example.finalwork.core.data.repo

import com.example.finalwork.core.data.dao.FocusRecordDao
import com.example.finalwork.core.data.dao.TreeDao
import com.example.finalwork.core.data.entity.FocusRecordEntity
import com.example.finalwork.core.data.entity.TreeEntity
import kotlinx.coroutines.flow.Flow

/**
 * 专注记录与“种树”数据仓库。所有查询按账号（userId）隔离。
 */
class FocusRepository(
    private val recordDao: FocusRecordDao,
    private val treeDao: TreeDao
) {

    fun observeRecords(userId: Long): Flow<List<FocusRecordEntity>> = recordDao.observeAll(userId)

    fun observeTodayRecords(userId: Long, epochDay: Long): Flow<List<FocusRecordEntity>> =
        recordDao.observeByDate(userId, epochDay)

    fun observeRecordsBetween(userId: Long, from: Long, to: Long): Flow<List<FocusRecordEntity>> =
        recordDao.observeBetween(userId, from, to)

    fun observeTrees(userId: Long): Flow<List<TreeEntity>> = treeDao.observeAll(userId)

    fun observeTreeCount(userId: Long): Flow<Int> = treeDao.observeCount(userId)

    fun observeTotalMinutes(userId: Long): Flow<Int> = recordDao.observeTotalMinutes(userId)

    /** 写入一条专注记录，返回主键。 */
    suspend fun recordFocus(
        userId: Long,
        taskId: Long?,
        taskTitle: String?,
        durationMinutes: Int,
        startMillis: Long,
        epochDay: Long,
        completed: Boolean = false
    ): Long = recordDao.insert(
        FocusRecordEntity(
            ownerId = userId,
            taskId = taskId,
            taskTitle = taskTitle,
            startTimeMillis = startMillis,
            durationMinutes = durationMinutes,
            date = epochDay,
            completed = completed
        )
    )

    /** 更新进行中专注的累计分钟数（同一个计时会话复用同一条记录）。 */
    suspend fun updateFocusProgress(
        userId: Long,
        recordId: Long,
        durationMinutes: Int,
        completed: Boolean
    ) = recordDao.updateProgress(userId, recordId, durationMinutes, completed)

    /** 种下一棵树，返回主键。 */
    suspend fun plantTree(
        userId: Long,
        taskTitle: String?,
        durationMinutes: Int,
        epochDay: Long
    ): Long = treeDao.insert(
        TreeEntity(
            ownerId = userId,
            plantedAt = System.currentTimeMillis(),
            durationMinutes = durationMinutes,
            taskTitle = taskTitle,
            date = epochDay
        )
    )

    suspend fun claimLegacy(userId: Long) {
        recordDao.claimLegacy(userId)
        treeDao.claimLegacy(userId)
    }
}
