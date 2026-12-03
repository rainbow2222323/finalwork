package com.example.finalwork.feature.task

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.finalwork.core.AppContainer
import com.example.finalwork.core.data.DateUtils
import com.example.finalwork.core.data.entity.TaskEntity
import com.example.finalwork.core.data.repo.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 添加任务对话框中正在编辑的时间段字段。 */
enum class TaskTimeField { START, END }

/**
 * 任务页 UI 状态。
 *
 * @property tasks 今日（epochDay 匹配）的任务列表，按数据库 Flow 实时推送
 * @property showAddDialog 是否显示"添加任务"对话框
 * @property input 对话框中当前输入的任务名称（未校验原文）
 * @property descriptionInput 任务描述草稿
 * @property startMinuteOfDay 计划开始时间（当天第几分钟）
 * @property endMinuteOfDay 计划结束时间（当天第几分钟）
 * @property durationInput 持续时间草稿（分钟，保留用户原始数字）
 * @property showTimePickerFor 正在选择的时间字段，null 表示未打开时间选择器
 */
data class TaskUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val showAddDialog: Boolean = false,
    val input: String = "",
    val descriptionInput: String = "",
    val startMinuteOfDay: Int? = null,
    val endMinuteOfDay: Int? = null,
    val durationInput: String = "",
    val showTimePickerFor: TaskTimeField? = null
) {
    /** 持续时间：空白表示不填；非 1..720 视为非法。 */
    val parsedDurationMinutes: Int?
        get() = durationInput.trim().toIntOrNull()?.takeIf { it in 1..720 }

    /** 时间段校验提示，null 表示通过。 */
    val timeRangeMessage: String?
        get() = when {
            (startMinuteOfDay == null) != (endMinuteOfDay == null) ->
                "开始和结束时间需同时填写"
            startMinuteOfDay != null && endMinuteOfDay != null &&
                endMinuteOfDay <= startMinuteOfDay ->
                "结束时间需晚于开始时间"
            else -> null
        }

    /** 持续时间填了但不在 1..720。 */
    val durationError: Boolean
        get() = durationInput.isNotBlank() && parsedDurationMinutes == null

    /** 名称为必填，且时间段/持续时间校验全部通过。 */
    val canSubmit: Boolean
        get() = input.isNotBlank() && timeRangeMessage == null && !durationError
}

/**
 * 任务页逻辑：今日任务的增删改查。
 *
 * 架构说明：
 * - 通过 [TaskRepository]（Room）读写数据，ViewModel 不直接接触数据库；
 * - init 块中订阅 `repository.observeToday(...)`，数据库任何变更自动刷新 UI 状态；
 * - 所有写操作（增/删/改）均在 [viewModelScope] 中异步执行；
 * - UI 通过 [uiState]（StateFlow）单向数据流观察状态，事件经各 onXxx 方法回传。
 *
 * 成员 B（犹锐）维护。
 */
class TaskViewModel(
    private val userId: Long,
    private val repository: TaskRepository
) : ViewModel() {

    /** 内部可变状态，仅本类可写。 */
    private val _uiState = MutableStateFlow(TaskUiState())

    /** 对外只读的 UI 状态流，页面用 collectAsStateWithLifecycle 订阅。 */
    val uiState: StateFlow<TaskUiState> = _uiState.asStateFlow()

    init {
        // 订阅"今日任务"数据流：DateUtils.todayEpochDay() 只取当天，跨天后需重进页面刷新
        viewModelScope.launch {
            repository.observeToday(userId, DateUtils.todayEpochDay()).collect { tasks ->
                _uiState.update { it.copy(tasks = tasks) }
            }
        }
    }

    /** 对话框输入变化时同步到状态（保持原文，校验在 addTask 中做）。 */
    fun onInputChange(value: String) {
        _uiState.update { it.copy(input = value) }
    }

    fun onDescriptionChange(value: String) {
        _uiState.update { it.copy(descriptionInput = value) }
    }

    /** 持续时间只保留数字，范围校验交给 [TaskUiState.canSubmit]。 */
    fun onDurationChange(value: String) {
        _uiState.update { it.copy(durationInput = value.filter { char -> char.isDigit() }) }
    }

    fun showTimePicker(field: TaskTimeField) {
        _uiState.update { it.copy(showTimePickerFor = field) }
    }

    fun dismissTimePicker() {
        _uiState.update { it.copy(showTimePickerFor = null) }
    }

    /** 应用时间选择器的结果，写入当前正在编辑的开始或结束时间。 */
    fun applyTime(hour: Int, minute: Int) {
        val field = _uiState.value.showTimePickerFor ?: return
        val minuteOfDay = hour * 60 + minute
        _uiState.update {
            when (field) {
                TaskTimeField.START -> it.copy(
                    startMinuteOfDay = minuteOfDay,
                    showTimePickerFor = null
                )
                TaskTimeField.END -> it.copy(
                    endMinuteOfDay = minuteOfDay,
                    showTimePickerFor = null
                )
            }
        }
    }

    fun clearTimeRange() {
        _uiState.update { it.copy(startMinuteOfDay = null, endMinuteOfDay = null) }
    }

    /** 打开"添加任务"对话框，并清空上次残留的输入。 */
    fun showAddDialog() {
        _uiState.update {
            it.copy(
                showAddDialog = true,
                input = "",
                descriptionInput = "",
                startMinuteOfDay = null,
                endMinuteOfDay = null,
                durationInput = "",
                showTimePickerFor = null
            )
        }
    }

    /** 关闭对话框（用户点取消/点外部）。 */
    fun dismissAddDialog() {
        _uiState.update { it.copy(showAddDialog = false, showTimePickerFor = null) }
    }

    /**
     * 提交新任务：校验通过才入库，写库成功后自动关对话框并清空名称。
     * 名称空白或时间/时长非法时直接忽略，按钮本身也是禁用态。
     */
    fun addTask() {
        val state = _uiState.value
        if (!state.canSubmit) return
        viewModelScope.launch {
            repository.add(
                userId = userId,
                title = state.input.trim(),
                epochDay = DateUtils.todayEpochDay(),
                description = state.descriptionInput.trim(),
                startMinuteOfDay = state.startMinuteOfDay,
                endMinuteOfDay = state.endMinuteOfDay,
                durationMinutes = state.parsedDurationMinutes
            )
            _uiState.update { it.copy(showAddDialog = false, input = "") }
        }
    }

    /** 切换任务完成状态（勾选框），完成后列表会经 Flow 自动刷新。 */
    fun toggleDone(task: TaskEntity) {
        viewModelScope.launch { repository.setDone(task, !task.done) }
    }

    /** 删除指定任务。 */
    fun delete(task: TaskEntity) {
        viewModelScope.launch { repository.delete(task) }
    }
}

/**
 * 任务页 ViewModel 工厂（由页面调用）。
 *
 * 通过 [AppContainer] 拿到单例的 [TaskRepository] 注入 ViewModel，
 * 避免在 Composable 中直接构造依赖。
 */
fun taskViewModelFactory(
    container: AppContainer,
    userId: Long
): ViewModelProvider.Factory = viewModelFactory {
    initializer { TaskViewModel(userId, container.taskRepository) }
}
