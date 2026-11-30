package com.example.finalwork.feature.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.finalwork.core.data.DateUtils

/**
 * 提醒设置卡片：提醒开关 + 提醒时间入口。
 * 成员 C（李逸凡）维护。
 */
@Composable
fun ReminderCard(
    state: ProfileUiState,
    onToggle: (Boolean) -> Unit,
    onPickTime: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("每日提醒", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (state.reminderEnabled) {
                            "每天 ${DateUtils.formatTime(state.reminderHour, state.reminderMinute)} 提醒"
                        } else "未开启",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = state.reminderEnabled, onCheckedChange = onToggle)
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onPickTime) {
                Text("提醒时间：${DateUtils.formatTime(state.reminderHour, state.reminderMinute)}")
            }
        }
    }
}
