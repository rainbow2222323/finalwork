package com.example.finalwork.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.finalwork.core.AppContainer
import com.example.finalwork.core.data.DateUtils
import com.example.finalwork.core.data.entity.FocusRecordEntity
import com.example.finalwork.core.data.repo.FocusRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 某一天的专注统计。
 *
 * @property date  日期（LocalDate，用于周图 X 轴与热力图定位）
 * @property minutes 该日累计专注分钟数（含暂停/放弃留下的部分专注）
 */
data class DayStat(
    val date: LocalDate,
    val minutes: Int
)

/**
 * 记录页 UI 状态。
 *
 * @property week      本周 7 天的统计（周柱状图数据源）
 * @property heatmap   最近 [StatsViewModel.HEATMAP_WEEKS] 周的按周分组数据（热力图数据源）
 * @property totalMinutes 全部有分钟数记录的累计分钟数
 * @property totalTrees   累计种树数（完成一次专注 = 一棵树，仍只随完成增加）
 * @property bestDay      单日专注时长最长的一天，无记录时为 null
 * @property streak       连续打卡天数（见 [StatsViewModel.computeStreak]）
 */
data class StatsUiState(
    val week: List<DayStat> = emptyList(),
    val heatmap: List<List<DayStat>> = emptyList(),
    val totalMinutes: Int = 0,
    val totalTrees: Int = 0,
    val bestDay: DayStat? = null,
    val streak: Int = 0
)

/**
 * 记录页逻辑：聚合专注记录，生成周柱状图与日历热力图数据。
 *
 * 架构说明：
 * - init 中 combine(observeRecords, observeTreeCount)：专注记录或种树数任一变化
 *   都触发重新计算，避免多处订阅导致状态不一致；
 * - [compute] 是纯函数：输入 (records, treeCount)，输出完整 [StatsUiState]；
 * - 分钟聚合统计全部有分钟数的记录（含暂停/放弃留下的部分专注）；
 *   种树数仍只随完成增加。
 *
 * 成员 B（犹锐）维护。
 */
class StatsViewModel(
    private val userId: Long,
    private val repository: FocusRepository
) : ViewModel() {

    /** 内部可变状态，仅本类可写。 */
    private val _uiState = MutableStateFlow(StatsUiState())

    /** 对外只读的 UI 状态流。 */
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        // 任一数据源变化即重算全部统计量，保证 week/heatmap/汇总卡片一致性
        viewModelScope.launch {
            combine(
                repository.observeRecords(userId),
                repository.observeTreeCount(userId)
            ) { records, trees ->
                compute(records, trees)
            }.collect { computed ->
                _uiState.update { computed }
            }
        }
    }

    /**
     * 核心计算：把专注记录聚合为按天分钟数 Map，再派生周列表、热力图、
     * 累计值、最佳日与连续打卡天数。
     */
    private fun compute(records: List<FocusRecordEntity>, treeCount: Int): StatsUiState {
        val counted = records.filter { it.durationMinutes > 0 }
        val minutesByDay: Map<Long, Int> = counted
            .groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }

        fun minutesOf(epochDay: Long): Int = minutesByDay[epochDay] ?: 0

        val week = DateUtils.currentWeek().map { date ->
            DayStat(date, minutesOf(date.toEpochDay()))
        }
        val heatmap = DateUtils.recentWeeks(HEATMAP_WEEKS).map { weekDates ->
            weekDates.map { date -> DayStat(date, minutesOf(date.toEpochDay())) }
        }

        val totalMinutes = counted.sumOf { it.durationMinutes }
        val bestDay = minutesByDay.maxByOrNull { it.value }?.let { (day, minutes) ->
            DayStat(LocalDate.ofEpochDay(day), minutes)
        }

        return StatsUiState(
            week = week,
            heatmap = heatmap,
            totalMinutes = totalMinutes,
            totalTrees = treeCount,
            bestDay = bestDay,
            streak = computeStreak(minutesByDay.keys)
        )
    }

    /** 连续打卡天数：以今天为终点，今天没记录则从昨天往前数。 */
    private fun computeStreak(daysWithRecord: Set<Long>): Int {
        // cursor 从今天开始；今天还没有专注不算断签，改为从昨天起算
        var cursor = LocalDate.now().toEpochDay()
        if (!daysWithRecord.contains(cursor)) cursor--
        var streak = 0
        // 逐日回溯，遇到第一个没有记录的日期即停止
        while (daysWithRecord.contains(cursor)) {
            streak++
            cursor--
        }
        return streak
    }

    companion object {
        /** 热力图展示的周数（约一个学期量级）。 */
        const val HEATMAP_WEEKS = 12
    }
}

/**
 * 记录页 ViewModel 工厂（由页面调用）。
 *
 * 通过 [AppContainer] 注入单例 [FocusRepository]。
 */
fun statsViewModelFactory(
    container: AppContainer,
    userId: Long
): ViewModelProvider.Factory = viewModelFactory {
    initializer { StatsViewModel(userId, container.focusRepository) }
}
