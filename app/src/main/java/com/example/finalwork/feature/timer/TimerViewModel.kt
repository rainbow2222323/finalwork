package com.example.finalwork.feature.timer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.finalwork.core.AppContainer
import com.example.finalwork.core.data.DateUtils
import com.example.finalwork.core.data.entity.TaskEntity
import com.example.finalwork.core.data.repo.FocusRepository
import com.example.finalwork.core.data.repo.TaskRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 计时页 UI 状态。 */
data class TimerUiState(
    val presetMinutes: Int = DEFAULT_PRESET_MINUTES,
    val totalSeconds: Int = DEFAULT_PRESET_MINUTES * 60,
    val remainingSeconds: Int = DEFAULT_PRESET_MINUTES * 60,
    val isRunning: Boolean = false,
    val isFinished: Boolean = false,
    val selectedTaskId: Long? = null,
    val selectedTaskTitle: String? = null,
    val todayTasks: List<TaskEntity> = emptyList(),
    val showAbandonDialog: Boolean = false,
    val showFinishDialog: Boolean = false
) {
    /** 剩余进度（0f..1f），环形进度直接使用。 */
    val progress: Float
        get() = if (totalSeconds == 0) 0f else remainingSeconds.toFloat() / totalSeconds

    /** 本次已专注秒数。 */
    val elapsedSeconds: Int
        get() = totalSeconds - remainingSeconds

    /** 本次已专注分钟数（向下取整）。 */
    val elapsedMinutes: Int
        get() = elapsedSeconds / 60

    companion object {
        /** 可选预设时长（分钟）。 */
        val PRESETS = listOf(15, 25, 45, 60)

        /** 进入页面时的默认预设时长。 */
        const val DEFAULT_PRESET_MINUTES = 25

        /** presetMinutes 取该值时表示当前是“自定义时长”。 */
        const val CUSTOM_PRESET = -1

        /** 自定义时长允许的下限与上限（秒）。 */
        const val MIN_SECONDS = 5
        const val MAX_SECONDS = 12 * 60 * 60
    }
}

/**
 * 计时页逻辑：倒计时引擎、开始/暂停/放弃、完成时写入专注记录并种树。
 * 成员 A（张恩鸣）维护。
 */
class TimerViewModel(
    private val taskRepository: TaskRepository,
    private val focusRepository: FocusRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimerUiState())

    /** 页面观察的唯一状态源，UI = f(uiState)。 */
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    private var tickJob: Job? = null

    /** 从任务页带过来的 taskId，等今日任务加载完成后自动选中。 */
    private var pendingTaskId: Long? = null

    init {
        viewModelScope.launch {
            val today = DateUtils.todayEpochDay()
            taskRepository.observeToday(today).collect { tasks ->
                _uiState.update { state ->
                    val selected = state.selectedTaskId
                        ?.let { id -> tasks.firstOrNull { it.id == id } }
                        ?: pendingTaskId?.let { id -> tasks.firstOrNull { it.id == id } }
                    if (selected != null) pendingTaskId = null
                    state.copy(
                        todayTasks = tasks,
                        selectedTaskId = selected?.id,
                        selectedTaskTitle = selected?.title
                    )
                }
            }
        }
    }

    /** 导航参数带入的任务 id。 */
    fun restoreTask(taskId: Long?) {
        if (taskId == null || taskId <= 0L) return
        pendingTaskId = taskId
        val cached = _uiState.value.todayTasks.firstOrNull { it.id == taskId }
        if (cached != null) {
            pendingTaskId = null
            _uiState.update {
                it.copy(selectedTaskId = cached.id, selectedTaskTitle = cached.title)
            }
        }
    }

    /** 选择预设时长并重置计时；运行中忽略。 */
    fun selectPreset(minutes: Int) {
        val state = _uiState.value
        if (state.isRunning) return
        _uiState.update {
            it.copy(
                presetMinutes = minutes,
                totalSeconds = minutes * 60,
                remainingSeconds = minutes * 60,
                isFinished = false
            )
        }
    }

    /** 选择本次专注要关联的任务；运行中忽略。 */
    fun selectTask(taskId: Long?) {
        if (_uiState.value.isRunning) return
        _uiState.update { state ->
            val task = taskId?.let { id -> state.todayTasks.firstOrNull { it.id == id } }
            state.copy(selectedTaskId = task?.id, selectedTaskTitle = task?.title)
        }
    }

    /** 应用自定义时长（秒）。 */
    fun applyCustomSeconds(seconds: Int) {
        if (_uiState.value.isRunning) return
        val target = seconds.coerceIn(TimerUiState.MIN_SECONDS, TimerUiState.MAX_SECONDS)
        _uiState.update {
            it.copy(
                presetMinutes = TimerUiState.CUSTOM_PRESET,
                totalSeconds = target,
                remainingSeconds = target,
                isFinished = false
            )
        }
    }

    /** 开始倒计时；已在运行或没有剩余时间时忽略。 */
    fun start() {
        val state = _uiState.value
        if (state.isRunning || state.remainingSeconds <= 0) return
        _uiState.update { it.copy(isRunning = true, isFinished = false) }
        startTicking()
    }

    /** 暂停倒计时，保留剩余秒数。 */
    fun pause() {
        tickJob?.cancel()
        tickJob = null
        _uiState.update { it.copy(isRunning = false) }
    }

    /** 从暂停处恢复，等价于再次 start。 */
    fun resume() = start()

    /** 请求放弃本次专注：弹出确认对话框。 */
    fun requestAbandon() {
        if (_uiState.value.isRunning) _uiState.update { it.copy(showAbandonDialog = true) }
    }

    /** 取消放弃，回到计时中。 */
    fun dismissAbandon() {
        _uiState.update { it.copy(showAbandonDialog = false) }
    }

    /** 确认放弃：清空本次计时。 */
    fun confirmAbandon() = reset()

    /** 关闭完成对话框并重置，回到可再次开始的初始状态。 */
    fun dismissFinish() = reset()

    private fun reset() {
        tickJob?.cancel()
        tickJob = null
        _uiState.update {
            it.copy(
                remainingSeconds = it.totalSeconds,
                isRunning = false,
                isFinished = false,
                showAbandonDialog = false,
                showFinishDialog = false
            )
        }
    }

    private fun startTicking() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (true) {
                delay(1_000)
                val remaining = _uiState.value.remainingSeconds - 1
                if (remaining <= 0) {
                    _uiState.update {
                        it.copy(remainingSeconds = 0, isRunning = false, isFinished = true)
                    }
                    onCountdownFinished()
                    break
                }
                _uiState.update { it.copy(remainingSeconds = remaining) }
            }
        }
    }

    /** 倒计时结束：写入专注记录并种下一棵树。 */
    private fun onCountdownFinished() {
        val state = _uiState.value
        val elapsed = state.totalSeconds - state.remainingSeconds
        if (elapsed <= 0) return
        // 数据库以“分钟”为单位，不足 1 分钟按 1 分钟计
        val durationMinutes = maxOf(1, (elapsed + 59) / 60)
        val epochDay = DateUtils.todayEpochDay()
        val startMillis = System.currentTimeMillis() - state.totalSeconds * 1000L
        viewModelScope.launch {
            focusRepository.recordFocus(
                taskId = state.selectedTaskId,
                taskTitle = state.selectedTaskTitle,
                durationMinutes = durationMinutes,
                startMillis = startMillis,
                epochDay = epochDay
            )
            focusRepository.plantTree(
                taskTitle = state.selectedTaskTitle,
                durationMinutes = durationMinutes,
                epochDay = epochDay
            )
            _uiState.update { it.copy(showFinishDialog = true) }
        }
    }
}

/** 计时页 ViewModel 工厂（由页面调用）。 */
fun timerViewModelFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        TimerViewModel(
            taskRepository = container.taskRepository,
            focusRepository = container.focusRepository
        )
    }
}
