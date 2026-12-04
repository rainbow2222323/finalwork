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

    /** 本次会话是否已有进度（运行中或暂停过）。 */
    val hasProgress: Boolean
        get() = remainingSeconds < totalSeconds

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
    private val userId: Long,
    private val taskRepository: TaskRepository,
    private val focusRepository: FocusRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val todayEpochDay: () -> Long = DateUtils::todayEpochDay
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimerUiState())

    /** 页面观察的唯一状态源，UI = f(uiState)。 */
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    private var tickJob: Job? = null

    /** 从任务页带过来的 taskId，等今日任务加载完成后自动选中。 */
    private var pendingTaskId: Long? = null

    /** 本次计时会话的起始上下文，首次开始时捕获，暂停恢复不覆盖。 */
    private var currentRecordId: Long? = null
    private var recordedMinutes: Int = 0
    private var sessionStartMillis: Long? = null
    private var sessionEpochDay: Long? = null
    private var sessionTaskId: Long? = null
    private var sessionTaskTitle: String? = null

    init {
        viewModelScope.launch {
            val today = todayEpochDay()
            taskRepository.observeToday(userId, today).collect { tasks ->
                _uiState.update { state ->
                    val current = state.selectedTaskId
                        ?.let { id -> tasks.firstOrNull { it.id == id } }
                    if (current != null) {
                        state.copy(todayTasks = tasks, selectedTaskTitle = current.title)
                    } else {
                        val pending = pendingTaskId?.let { id -> tasks.firstOrNull { it.id == id } }
                        if (pending != null) {
                            pendingTaskId = null
                            applySelection(state, pending).copy(todayTasks = tasks)
                        } else {
                            state.copy(
                                todayTasks = tasks,
                                selectedTaskId = null,
                                selectedTaskTitle = null
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * 预选任务页点播放传来的任务。
     *
     * 已有计时进度（进行中或暂停）时忽略，避免从任务页再次播放时
     * 冲掉正在进行、尚未落库的会话。
     */
    fun restoreTask(taskId: Long?) {
        if (taskId == null || taskId <= 0L) return
        val state = _uiState.value
        if (state.isRunning || state.hasProgress) return
        pendingTaskId = taskId
        val cached = _uiState.value.todayTasks.firstOrNull { it.id == taskId }
        if (cached != null) {
            pendingTaskId = null
            clearSession()
            _uiState.update { applySelection(it, cached) }
        }
    }

    /** 选择预设时长并重置计时；运行中忽略。 */
    fun selectPreset(minutes: Int) {
        val state = _uiState.value
        if (state.isRunning || state.hasProgress) return
        clearSession()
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
        val state = _uiState.value
        if (state.isRunning || state.hasProgress) return
        pendingTaskId = null
        clearSession()
        _uiState.update { current ->
            val task = taskId?.let { id -> current.todayTasks.firstOrNull { it.id == id } }
            applySelection(current, task)
        }
    }

    /** 应用自定义时长（秒）。 */
    fun applyCustomSeconds(seconds: Int) {
        val state = _uiState.value
        if (state.isRunning || state.hasProgress) return
        clearSession()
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
        if (sessionStartMillis == null) {
            sessionStartMillis = nowMillis()
            sessionEpochDay = todayEpochDay()
            sessionTaskId = state.selectedTaskId
            sessionTaskTitle = state.selectedTaskTitle
        }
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
        val state = _uiState.value
        if (state.isRunning || state.hasProgress) {
            _uiState.update { it.copy(showAbandonDialog = true) }
        }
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
        clearSession()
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

    /** 选择任务后的统一状态：任务带持续时间时用它覆盖倒计时，否则只更新选择。 */
    private fun applySelection(state: TimerUiState, task: TaskEntity?): TimerUiState {
        val duration = task?.durationMinutes
        if (task != null && duration != null) {
            val seconds = duration * 60
            return state.copy(
                selectedTaskId = task.id,
                selectedTaskTitle = task.title,
                presetMinutes = if (duration in TimerUiState.PRESETS) duration
                else TimerUiState.CUSTOM_PRESET,
                totalSeconds = seconds,
                remainingSeconds = seconds,
                isFinished = false
            )
        }
        return state.copy(selectedTaskId = task?.id, selectedTaskTitle = task?.title)
    }

    private fun clearSession() {
        currentRecordId = null
        recordedMinutes = 0
        sessionStartMillis = null
        sessionEpochDay = null
        sessionTaskId = null
        sessionTaskTitle = null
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
                persistProgressIfNeeded()
            }
        }
    }

    /** 每满一分钟把累计时长写入同一条进行中的记录（在 tick 协程内串行执行）。 */
    private suspend fun persistProgressIfNeeded() {
        val state = _uiState.value
        val fullMinutes = state.elapsedSeconds / 60
        if (fullMinutes <= recordedMinutes) return
        val startMillis = sessionStartMillis ?: return
        val epochDay = sessionEpochDay ?: return
        val id = currentRecordId
        currentRecordId = if (id == null) {
            focusRepository.recordFocus(
                userId = userId,
                taskId = sessionTaskId,
                taskTitle = sessionTaskTitle,
                durationMinutes = fullMinutes,
                startMillis = startMillis,
                epochDay = epochDay,
                completed = false
            )
        } else {
            focusRepository.updateFocusProgress(userId, id, fullMinutes, false)
            id
        }
        recordedMinutes = fullMinutes
    }

    /** 倒计时结束：把记录标记完成并种下一棵树。 */
    private suspend fun onCountdownFinished() {
        val state = _uiState.value
        val elapsed = state.totalSeconds - state.remainingSeconds
        if (elapsed <= 0) return
        // 数据库以“分钟”为单位，不足 1 分钟按 1 分钟计
        val finalMinutes = maxOf(1, elapsed / 60)
        val startMillis = sessionStartMillis ?: (nowMillis() - state.totalSeconds * 1000L)
        val epochDay = sessionEpochDay ?: todayEpochDay()
        val id = currentRecordId
        if (id == null) {
            focusRepository.recordFocus(
                userId = userId,
                taskId = sessionTaskId ?: state.selectedTaskId,
                taskTitle = sessionTaskTitle ?: state.selectedTaskTitle,
                durationMinutes = finalMinutes,
                startMillis = startMillis,
                epochDay = epochDay,
                completed = true
            )
        } else {
            focusRepository.updateFocusProgress(userId, id, finalMinutes, true)
        }
        focusRepository.plantTree(
            userId = userId,
            taskTitle = sessionTaskTitle ?: state.selectedTaskTitle,
            durationMinutes = finalMinutes,
            epochDay = epochDay
        )
        clearSession()
        _uiState.update { it.copy(showFinishDialog = true) }
    }
}

/** 计时页 ViewModel 工厂（由页面调用）。 */
fun timerViewModelFactory(
    container: AppContainer,
    userId: Long
): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        TimerViewModel(
            userId = userId,
            taskRepository = container.taskRepository,
            focusRepository = container.focusRepository
        )
    }
}
