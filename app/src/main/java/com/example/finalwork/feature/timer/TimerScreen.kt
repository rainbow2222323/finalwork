package com.example.finalwork.feature.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.finalwork.core.rememberAppContainer
import com.example.finalwork.core.ui.components.ScreenTopBar

/**
 * 计时页：任务选择 + 环形倒计时 + 时长预设 + 开始/暂停/放弃 + 完成种树。
 *
 * 页面结构（自上而下）：TimerTaskSelector → TimerRing → PresetSelector →
 * ControlButtons。三个弹窗按状态驱动：放弃确认、完成种树由 TimerViewModel
 * 的 showAbandonDialog / showFinishDialog 控制，自定义时长弹窗由本页局部
 * 状态 showCustomDialog 控制。
 *
 * 从「任务」页带 taskId 跳转进来时，通过 LaunchedEffect 调用
 * TimerViewModel.restoreTask 预选该任务；从底部导航直接进入（自由专注）
 * 时 taskId 为 null，不做恢复。
 *
 * @param taskId 跳转携带的任务 id，null 表示自由专注
 *
 * 成员 A（张恩鸣）维护。
 */
@Composable
fun TimerScreen(userId: Long, taskId: Long? = null) {

    val container = rememberAppContainer()
    val vm: TimerViewModel = viewModel(factory = timerViewModelFactory(container, userId))
    val state by vm.uiState.collectAsStateWithLifecycle()
    var showCustomDialog by remember { mutableStateOf(false) }

    LaunchedEffect(taskId) { vm.restoreTask(taskId) }

    Scaffold(
        topBar = {
            ScreenTopBar("专注星球 · 计时")
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TimerTaskSelector(
                tasks = state.todayTasks,
                selectedTaskId = state.selectedTaskId,
                enabled = !state.isRunning && !state.hasProgress,
                onSelect = vm::selectTask
            )

            Spacer(Modifier.height(24.dp))

            TimerRing(
                progress = state.progress,
                remainingSeconds = state.remainingSeconds,
                taskTitle = state.selectedTaskTitle
            )

            Spacer(Modifier.height(24.dp))

            PresetSelector(
                selected = state.presetMinutes,
                enabled = !state.isRunning && !state.hasProgress,
                customSelected = state.presetMinutes == TimerUiState.CUSTOM_PRESET,
                onSelect = vm::selectPreset,
                onCustom = { showCustomDialog = true }
            )

            Spacer(Modifier.height(32.dp))

            ControlButtons(
                isRunning = state.isRunning,
                isPaused = state.remainingSeconds in 1 until state.totalSeconds,
                onStart = vm::start,
                onPause = vm::pause,
                onResume = vm::resume,
                onAbandon = vm::requestAbandon
            )
        }
    }

    if (state.showAbandonDialog) {
        TimerAbandonDialog(
            onConfirm = vm::confirmAbandon,
            onDismiss = vm::dismissAbandon
        )
    }

    if (state.showFinishDialog) {
        TimerFinishDialog(
            elapsedSeconds = state.elapsedSeconds,
            taskTitle = state.selectedTaskTitle,
            onDismiss = vm::dismissFinish
        )
    }

    if (showCustomDialog) {
        TimerCustomDialog(
            onConfirm = { seconds ->
                vm.applyCustomSeconds(seconds)
                showCustomDialog = false
            },
            onDismiss = { showCustomDialog = false }
        )
    }
}

/**
 * 时长预设：15/25/45/60 分钟快捷 chip + 自定义入口。
 *
 * 展示规则：
 * - 按 TimerUiState.PRESETS 依次渲染 FilterChip，末尾追加「自定义」chip，
 *   点击弹出 TimerCustomDialog 输入秒数；
 * - 选中态由 presetMinutes 与 chip 值比对得出；选中自定义时
 *   presetMinutes == TimerUiState.CUSTOM_PRESET；
 * - 本次计时已有进度（enabled = false）时整组禁用，避免中途改时长打乱倒计时。
 *
 * @param selected 当前选中的预设分钟数
 * @param enabled 是否允许切换（进行中或暂停有进度时为 false）
 * @param customSelected 「自定义」chip 是否处于选中态
 * @param onSelect 点击预设 chip 的回调，参数为分钟数
 * @param onCustom 点击「自定义」chip 的回调，打开自定义时长弹窗
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PresetSelector(
    selected: Int,
    enabled: Boolean,
    customSelected: Boolean,
    onSelect: (Int) -> Unit,
    onCustom: () -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TimerUiState.PRESETS.forEach { minutes ->
            FilterChip(
                selected = selected == minutes,
                enabled = enabled,
                onClick = { onSelect(minutes) },
                label = { Text("$minutes 分钟") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            )
        }
        FilterChip(
            selected = customSelected,
            enabled = enabled,
            onClick = onCustom,
            label = { Text("自定义") },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        )
    }
}

/**
 * 底部控制按钮：按计时状态在「开始/继续」与「暂停/放弃」间切换。
 *
 * 展示规则：
 * - 计时中显示并排的「暂停」Button 与「放弃」TextButton，各占一半宽度；
 * - 暂停中（已开始但未跑满）显示并排的「继续专注」Button 与「放弃」TextButton，
 *   暂停时也能结束本次计时；
 * - 全新计时显示全宽「开始专注」Button；
 * - isPaused 由 TimerScreen 以 remainingSeconds ∈ [1, totalSeconds) 判定，
 *   仅在未计时分支用于区分「继续」与「开始」。
 *
 * @param isRunning 计时是否进行中
 * @param isPaused 是否处于暂停状态（已开始但未跑满）
 * @param onStart 开始一次全新专注
 * @param onPause 暂停当前计时
 * @param onResume 继续暂停中的计时
 * @param onAbandon 请求放弃，弹出放弃确认弹窗
 */
@Composable
private fun ControlButtons(
    isRunning: Boolean,
    isPaused: Boolean,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onAbandon: () -> Unit
) {
    if (isRunning) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
        ) {
            Button(
                onClick = onPause,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Text("暂停")
            }
            TextButton(
                onClick = onAbandon,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Text("放弃", color = MaterialTheme.colorScheme.error)
            }
        }
    } else if (isPaused) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
        ) {
            Button(
                onClick = onResume,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("继续专注")
            }
            TextButton(
                onClick = onAbandon,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Text("放弃", color = MaterialTheme.colorScheme.error)
            }
        }
    } else {
        Button(
            onClick = onStart,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("开始专注")
        }
    }
}
