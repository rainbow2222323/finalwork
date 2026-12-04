package com.example.finalwork.feature.timer

import com.example.finalwork.core.data.entity.TaskEntity
import com.example.finalwork.core.data.repo.FocusRepository
import com.example.finalwork.core.data.repo.TaskRepository
import com.example.finalwork.testing.FakeRecordDao
import com.example.finalwork.testing.FakeTaskDao
import com.example.finalwork.testing.FakeTreeDao
import com.example.finalwork.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val taskDao = FakeTaskDao()
    private val recordDao = FakeRecordDao()
    private val treeDao = FakeTreeDao()
    private var now = 1_000_000L
    private var day = 200L

    private fun newVm() = TimerViewModel(
        userId = 1L,
        taskRepository = TaskRepository(taskDao),
        focusRepository = FocusRepository(recordDao, treeDao),
        nowMillis = { now },
        todayEpochDay = { day }
    )

    private fun runCurrent() = mainDispatcherRule.dispatcher.scheduler.runCurrent()
    private fun advance(ms: Long) {
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(ms)
        mainDispatcherRule.dispatcher.scheduler.runCurrent()
    }

    private fun task(id: Long, title: String, duration: Int? = null) =
        TaskEntity(id = id, ownerId = 1L, title = title, date = day, durationMinutes = duration)

    @Test
    fun selectingTaskWithPresetDurationSetsCountdown() {
        taskDao.emit(listOf(task(1L, "数学", 45)))
        val vm = newVm(); runCurrent()

        vm.selectTask(1L)

        assertEquals(45 * 60, vm.uiState.value.totalSeconds)
        assertEquals(45 * 60, vm.uiState.value.remainingSeconds)
        assertEquals(45, vm.uiState.value.presetMinutes)
    }

    @Test
    fun selectingTaskWithNonPresetDurationUsesCustomPreset() {
        taskDao.emit(listOf(task(1L, "阅读", 30)))
        val vm = newVm(); runCurrent()

        vm.selectTask(1L)

        assertEquals(30 * 60, vm.uiState.value.totalSeconds)
        assertEquals(TimerUiState.CUSTOM_PRESET, vm.uiState.value.presetMinutes)
    }

    @Test
    fun selectingTaskWithoutDurationKeepsCurrentLength() {
        taskDao.emit(listOf(task(1L, "数学", 45), task(2L, "自由任务", null)))
        val vm = newVm(); runCurrent()
        vm.applyCustomSeconds(600)

        vm.selectTask(2L)

        assertEquals(600, vm.uiState.value.totalSeconds)
        assertEquals(2L, vm.uiState.value.selectedTaskId)
    }

    @Test
    fun flowRefreshDoesNotResetManualDuration() {
        taskDao.emit(listOf(task(1L, "数学", 45)))
        val vm = newVm(); runCurrent()
        vm.selectTask(1L)
        vm.applyCustomSeconds(600)

        taskDao.emit(listOf(task(1L, "数学", 45).copy(done = true)))
        runCurrent()

        assertEquals(600, vm.uiState.value.totalSeconds)
        assertEquals("数学", vm.uiState.value.selectedTaskTitle)
    }

    @Test
    fun cannotSwitchTaskOrLengthAfterProgress() {
        taskDao.emit(listOf(task(1L, "数学", 45), task(2L, "英语", 25)))
        val vm = newVm(); runCurrent()
        vm.selectTask(1L)
        vm.start()
        advance(1_500)

        vm.selectTask(2L)
        vm.selectPreset(15)
        vm.applyCustomSeconds(300)

        assertEquals(1L, vm.uiState.value.selectedTaskId)
        assertEquals(45 * 60, vm.uiState.value.totalSeconds)
        assertEquals(45, vm.uiState.value.presetMinutes)

        vm.pause()
        vm.selectTask(2L)
        vm.selectPreset(15)
        assertEquals(1L, vm.uiState.value.selectedTaskId)
        assertEquals(45 * 60, vm.uiState.value.totalSeconds)
    }

    @Test
    fun abandonIsAvailableWhilePaused() {
        val vm = newVm(); runCurrent()
        vm.start()
        advance(1_500)
        vm.pause()

        vm.requestAbandon()

        assertTrue(vm.uiState.value.showAbandonDialog)
        vm.confirmAbandon()
        assertFalse(vm.uiState.value.showAbandonDialog)
        assertEquals(vm.uiState.value.totalSeconds, vm.uiState.value.remainingSeconds)
    }

    @Test
    fun restoreTaskAppliesDurationOnceTasksLoad() {
        taskDao.emit(listOf(task(7L, "数学", 45)))
        val vm = newVm()
        vm.restoreTask(7L)

        runCurrent()

        assertEquals(7L, vm.uiState.value.selectedTaskId)
        assertEquals(45 * 60, vm.uiState.value.totalSeconds)
        assertEquals(45, vm.uiState.value.presetMinutes)
    }

    @Test
    fun restoreTaskIgnoredWhileSessionHasProgress() {
        taskDao.emit(listOf(task(1L, "英语", 25), task(2L, "数学", 45)))
        val vm = newVm(); runCurrent()
        vm.selectTask(1L)
        vm.start()
        advance(1_500)
        vm.pause()

        vm.restoreTask(2L)

        assertEquals(1L, vm.uiState.value.selectedTaskId)
        assertEquals(25 * 60, vm.uiState.value.totalSeconds)
        assertTrue(vm.uiState.value.hasProgress)
    }

    @Test
    fun noRecordBeforeFullMinute() {
        val vm = newVm(); runCurrent()
        vm.start()
        advance(59_500)
        assertTrue(recordDao.records.isEmpty())
    }

    @Test
    fun firstFullMinuteInsertsThenSecondUpdatesSameRow() {
        val vm = newVm(); runCurrent()
        vm.start()
        advance(59_500)
        assertTrue(recordDao.records.isEmpty())

        advance(1_000) // 60s
        assertEquals(1, recordDao.records.size)
        assertEquals(1, recordDao.records.single().durationMinutes)
        assertFalse(recordDao.records.single().completed)

        advance(60_000) // 120s
        assertEquals(1, recordDao.records.size)
        assertEquals(2, recordDao.records.single().durationMinutes)
    }

    @Test
    fun pauseKeepsMinutesAndResumeContinuesSameRow() {
        val vm = newVm(); runCurrent()
        vm.start()
        advance(60_500)

        vm.pause()
        advance(120_000)
        assertEquals(1, recordDao.records.size)
        assertEquals(1, recordDao.records.single().durationMinutes)

        vm.resume()
        advance(60_500)
        assertEquals(1, recordDao.records.size)
        assertEquals(2, recordDao.records.single().durationMinutes)
    }

    @Test
    fun abandonKeepsUncompletedRecord() {
        val vm = newVm(); runCurrent()
        vm.start()
        advance(60_500)

        vm.requestAbandon()
        vm.confirmAbandon()

        assertEquals(1, recordDao.records.size)
        assertEquals(1, recordDao.records.single().durationMinutes)
        assertFalse(recordDao.records.single().completed)
        assertTrue(treeDao.trees.isEmpty())
        assertEquals(vm.uiState.value.totalSeconds, vm.uiState.value.remainingSeconds)
    }

    @Test
    fun finishMarksCompletedAndPlantsExactlyOneTree() {
        val vm = newVm(); runCurrent()
        vm.applyCustomSeconds(60)
        vm.start()
        advance(60_500)

        assertEquals(1, recordDao.records.size)
        assertTrue(recordDao.records.single().completed)
        assertEquals(1, recordDao.records.single().durationMinutes)
        assertEquals(1, treeDao.trees.size)
        assertTrue(vm.uiState.value.showFinishDialog)

        advance(120_000)
        assertEquals(1, treeDao.trees.size)
    }

    @Test
    fun finishUnderOneMinuteCountsOneMinute() {
        val vm = newVm(); runCurrent()
        vm.applyCustomSeconds(5)
        vm.start()
        advance(5_500)

        assertEquals(1, recordDao.records.single().durationMinutes)
        assertTrue(recordDao.records.single().completed)
        assertEquals(1, treeDao.trees.size)
    }

    @Test
    fun sessionStaysOnStartDayAcrossMidnight() {
        val vm = newVm(); runCurrent()
        vm.start()
        advance(60_500)

        day = 201L
        now += 60_000
        advance(60_500)

        assertEquals(1, recordDao.records.size)
        assertEquals(200L, recordDao.records.single().date)
        assertEquals(2, recordDao.records.single().durationMinutes)
    }
}
