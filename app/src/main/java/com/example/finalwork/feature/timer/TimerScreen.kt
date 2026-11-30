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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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

/**
 * 计时页：任务选择 + 环形倒计时 + 时长预设 + 开始/暂停/放弃 + 完成种树。
 * 成员 A（张恩鸣）维护。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen(taskId: Long? = null) {

    val container = rememberAppContainer()
    val vm: TimerViewModel = viewModel(factory = timerViewModelFactory(container))
    val state by vm.uiState.collectAsStateWithLifecycle()
    var showCustomDialog by remember { mutableStateOf(false) }

    LaunchedEffect(taskId) { vm.restoreTask(taskId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("专注星球 · 计时") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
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
                enabled = !state.isRunning,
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
                label = { Text("$minutes 分钟") }
            )
        }
        FilterChip(
            selected = customSelected,
            enabled = enabled,
            onClick = onCustom,
            label = { Text("自定义") }
        )
    }
}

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
            Button(onClick = onPause, modifier = Modifier.weight(1f)) {
                Text("暂停")
            }
            TextButton(onClick = onAbandon, modifier = Modifier.weight(1f)) {
                Text("放弃")
            }
        }
    } else {
        Button(
            onClick = { if (isPaused) onResume() else onStart() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text(if (isPaused) "继续专注" else "开始专注")
        }
    }
}
