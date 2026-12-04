package com.example.finalwork.feature.stats

import com.example.finalwork.core.data.DateUtils
import com.example.finalwork.core.data.entity.FocusRecordEntity
import com.example.finalwork.core.data.repo.FocusRepository
import com.example.finalwork.testing.FakeRecordDao
import com.example.finalwork.testing.FakeTreeDao
import com.example.finalwork.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class StatsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun partialRecordsCountTowardTotalsAndWeek() {
        val today = DateUtils.todayEpochDay()
        val dao = FakeRecordDao(
            listOf(
                FocusRecordEntity(ownerId = 1L, startTimeMillis = 0, durationMinutes = 10, date = today, completed = true),
                FocusRecordEntity(ownerId = 1L, startTimeMillis = 0, durationMinutes = 5, date = today, completed = false)
            )
        )
        val vm = StatsViewModel(1L, FocusRepository(dao, FakeTreeDao(count = 2)))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        assertEquals(15, vm.uiState.value.totalMinutes)
        assertEquals(15, vm.uiState.value.week.first { it.date == LocalDate.now() }.minutes)
        assertEquals(2, vm.uiState.value.totalTrees)
    }
}
