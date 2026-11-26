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

/** 某一天的专注统计。 */
data class DayStat(
    val date: LocalDate,
    val minutes: Int
)

/** 记录页 UI 状态。 */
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
 * 成员 B（犹锐）维护。
 */
class StatsViewModel(private val repository: FocusRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(repository.observeRecords(), repository.observeTreeCount()) { records, trees ->
                compute(records, trees)
            }.collect { computed ->
                _uiState.update { computed }
            }
        }
    }

    private fun compute(records: List<FocusRecordEntity>, treeCount: Int): StatsUiState {
        val completed = records.filter { it.completed }
        val minutesByDay: Map<Long, Int> = completed
            .groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }

        fun minutesOf(epochDay: Long): Int = minutesByDay[epochDay] ?: 0

        val week = DateUtils.currentWeek().map { date ->
            DayStat(date, minutesOf(date.toEpochDay()))
        }
        val heatmap = DateUtils.recentWeeks(HEATMAP_WEEKS).map { weekDates ->
            weekDates.map { date -> DayStat(date, minutesOf(date.toEpochDay())) }
        }

        val totalMinutes = completed.sumOf { it.durationMinutes }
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
        var cursor = LocalDate.now().toEpochDay()
        if (!daysWithRecord.contains(cursor)) cursor--
        var streak = 0
        while (daysWithRecord.contains(cursor)) {
            streak++
            cursor--
        }
        return streak
    }

    companion object {
        const val HEATMAP_WEEKS = 12
    }
}

/** 记录页 ViewModel 工厂（由页面调用）。 */
fun statsViewModelFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer { StatsViewModel(container.focusRepository) }
}
