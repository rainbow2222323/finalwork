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

/**
 * 任务页 UI 状态。
 *
 * @property tasks 今日（epochDay 匹配）的任务列表，按数据库 Flow 实时推送
 * @property showAddDialog 是否显示"添加任务"对话框
 * @property input 对话框中当前输入的任务名称（未校验原文）
 */
data class TaskUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val showAddDialog: Boolean = false,
    val input: String = ""
)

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

    /** 打开"添加任务"对话框，并清空上次残留的输入。 */
    fun showAddDialog() {
        _uiState.update { it.copy(showAddDialog = true, input = "") }
    }

    /** 关闭对话框（用户点取消/点外部）。 */
    fun dismissAddDialog() {
        _uiState.update { it.copy(showAddDialog = false) }
    }

    /**
     * 提交新任务：trim 后非空才入库，写库成功后自动关对话框并清空输入。
     * 空输入直接忽略，不弹错误提示。
     */
    fun addTask() {
        val title = _uiState.value.input.trim()
        if (title.isEmpty()) return
        viewModelScope.launch {
            repository.add(userId, title, DateUtils.todayEpochDay())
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
