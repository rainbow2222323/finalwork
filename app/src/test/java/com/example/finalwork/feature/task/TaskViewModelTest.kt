package com.example.finalwork.feature.task

import com.example.finalwork.core.data.repo.TaskRepository
import com.example.finalwork.testing.FakeTaskDao
import com.example.finalwork.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TaskViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dao = FakeTaskDao()
    private val vm by lazy { TaskViewModel(userId = 1L, repository = TaskRepository(dao)) }

    private fun idle() = mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

    @Test
    fun addTaskPersistsAllFields() {
        vm.showAddDialog()
        vm.onInputChange("复习高等数学")
        vm.onDescriptionChange("第三章")
        vm.showTimePicker(TaskTimeField.START)
        vm.applyTime(9, 0)
        vm.showTimePicker(TaskTimeField.END)
        vm.applyTime(11, 0)
        vm.onDurationChange("45")

        vm.addTask()
        idle()

        val saved = dao.inserted.single()
        assertEquals("复习高等数学", saved.title)
        assertEquals("第三章", saved.description)
        assertEquals(540, saved.startMinuteOfDay)
        assertEquals(660, saved.endMinuteOfDay)
        assertEquals(45, saved.durationMinutes)
        assertFalse(vm.uiState.value.showAddDialog)
    }

    @Test
    fun addTaskWithOnlyTitleUsesDefaults() {
        vm.showAddDialog()
        vm.onInputChange("背单词")
        vm.addTask()
        idle()

        val saved = dao.inserted.single()
        assertEquals("", saved.description)
        assertNull(saved.startMinuteOfDay)
        assertNull(saved.endMinuteOfDay)
        assertNull(saved.durationMinutes)
    }

    @Test
    fun durationOutsideOneTo720BlocksSubmit() {
        vm.showAddDialog()
        vm.onInputChange("任务")
        vm.onDurationChange("0")
        assertFalse(vm.uiState.value.canSubmit)
        vm.onDurationChange("721")
        assertFalse(vm.uiState.value.canSubmit)
        vm.onDurationChange("45")
        assertTrue(vm.uiState.value.canSubmit)
    }

    @Test
    fun endNotAfterStartBlocksSubmit() {
        vm.showAddDialog()
        vm.onInputChange("任务")
        vm.showTimePicker(TaskTimeField.START)
        vm.applyTime(11, 0)
        vm.showTimePicker(TaskTimeField.END)
        vm.applyTime(11, 0)

        assertFalse(vm.uiState.value.canSubmit)
        assertEquals("结束时间需晚于开始时间", vm.uiState.value.timeRangeMessage)
    }

    @Test
    fun onlyOneTimeBoundaryBlocksSubmit() {
        vm.showAddDialog()
        vm.onInputChange("任务")
        vm.showTimePicker(TaskTimeField.START)
        vm.applyTime(9, 0)

        assertFalse(vm.uiState.value.canSubmit)
        assertEquals("开始和结束时间需同时填写", vm.uiState.value.timeRangeMessage)
    }

    @Test
    fun clearTimeRangeRemovesBothBoundaries() {
        vm.showAddDialog()
        vm.onInputChange("任务")
        vm.showTimePicker(TaskTimeField.START)
        vm.applyTime(9, 0)
        vm.showTimePicker(TaskTimeField.END)
        vm.applyTime(10, 0)

        vm.clearTimeRange()

        assertNull(vm.uiState.value.startMinuteOfDay)
        assertNull(vm.uiState.value.endMinuteOfDay)
    }

    @Test
    fun showAddDialogResetsDraft() {
        vm.showAddDialog()
        vm.onInputChange("旧任务")
        vm.onDescriptionChange("旧描述")
        vm.onDurationChange("30")
        vm.dismissAddDialog()

        vm.showAddDialog()

        assertEquals("", vm.uiState.value.input)
        assertEquals("", vm.uiState.value.descriptionInput)
        assertEquals("", vm.uiState.value.durationInput)
        assertNull(vm.uiState.value.startMinuteOfDay)
    }
}
