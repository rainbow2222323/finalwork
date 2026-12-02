package com.example.finalwork.feature.profile

import android.Manifest
import android.app.Application
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.finalwork.core.data.auth.Session
import com.example.finalwork.core.rememberAppContainer
import com.example.finalwork.core.ui.components.FocusCard
import com.example.finalwork.core.ui.components.ScreenTopBar
import com.example.finalwork.reminder.NotificationHelper

/**
 * 我的页：每日目标、提醒设置、专注统计。
 * 成员 C（李逸凡）维护。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(userId: Long) {

    val context = LocalContext.current
    val container = rememberAppContainer()
    val vm: ProfileViewModel = viewModel(
        factory = profileViewModelFactory(
            context.applicationContext as Application,
            container,
            userId
        )
    )
    val state by vm.uiState.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.setReminderEnabled(true)
    }

    Scaffold(
        topBar = { ScreenTopBar("我的") }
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

            AccountCard(
                session = session,
                onLogout = { showLogoutDialog = true }
            )
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("退出登录") },
            text = { Text("退出后需要重新登录，确定退出吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        vm.logout()
                    }
                ) { Text("退出") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("取消") }
            }
        )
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

@Composable
private fun AccountCard(
    session: Session?,
    onLogout: () -> Unit
) {
    val username = session?.username.orEmpty()
    val nickname = session?.nickname

    FocusCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = username.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = username.ifEmpty { "账号" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!nickname.isNullOrBlank() && nickname != username) {
                    Text(
                        text = "昵称：$nickname",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            TextButton(onClick = onLogout) {
                Text("退出登录", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
