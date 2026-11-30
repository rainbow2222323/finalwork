package com.example.finalwork.feature.profile

import android.Manifest
import android.app.Application
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.finalwork.core.rememberAppContainer
import com.example.finalwork.reminder.NotificationHelper

/**
 * 我的页：每日目标、提醒设置、专注统计。
 * 成员 C（李逸凡）维护。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen() {

    val context = LocalContext.current
    val container = rememberAppContainer()
    val vm: ProfileViewModel = viewModel(
        factory = profileViewModelFactory(context.applicationContext as Application, container)
    )
    val state by vm.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.setReminderEnabled(true)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("我的") },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GoalCard(state = state, onGoalChange = vm::setDailyGoal)

            ReminderCard(
                state = state,
                onToggle = { enabled ->
                    if (enabled) {
                        val granted = NotificationHelper.hasNotificationPermission(context)
                        if (granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            vm.setReminderEnabled(true)
                        } else {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    } else {
                        vm.setReminderEnabled(false)
                    }
                },
                onPickTime = vm::showTimePicker
            )

            ProfileStatsCard(state)
        }
    }

    if (state.showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = state.reminderHour,
            initialMinute = state.reminderMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = vm::dismissTimePicker,
            title = { Text("选择提醒时间") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = { vm.applyReminderTime(timeState.hour, timeState.minute) }) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = vm::dismissTimePicker) { Text("取消") }
            }
        )
    }
}
