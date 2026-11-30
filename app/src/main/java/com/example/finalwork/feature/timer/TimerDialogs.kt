package com.example.finalwork.feature.timer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 计时页的对话框：放弃确认、完成种树、自定义时长。
 * 成员 A（张恩鸣）维护。
 */
@Composable
fun TimerAbandonDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("放弃本次专注？") },
        text = { Text("放弃后本次计时不会写入专注记录，也不会种树。") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("放弃") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("继续专注") }
        }
    )
}

@Composable
fun TimerFinishDialog(
    elapsedSeconds: Int,
    taskTitle: String?,
    onDismiss: () -> Unit
) {
    val durationText = if (elapsedSeconds < 60) "${elapsedSeconds} 秒" else "${elapsedSeconds / 60} 分钟"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🌳 种下一棵树") },
        text = {
            Text(
                "本次专注 $durationText" +
                    (taskTitle?.let { " · $it" } ?: "") +
                    "，专注记录已保存，森林里多了一棵树。"
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("太好了") }
        }
    )
}

/**
 * 自定义时长：直接输入秒数，方便调试（60 秒 = 1 分钟）。
 */
@Composable
fun TimerCustomDialog(
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    val seconds = text.trim().toIntOrNull()
    val valid = seconds != null &&
        seconds in TimerUiState.MIN_SECONDS..TimerUiState.MAX_SECONDS

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义时长") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { value -> text = value.filter { it.isDigit() } },
                    singleLine = true,
                    label = { Text("时长（秒）") },
                    placeholder = { Text("例如 10 表示 10 秒") },
                    isError = text.isNotEmpty() && !valid
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "范围 ${TimerUiState.MIN_SECONDS} ~ ${TimerUiState.MAX_SECONDS} 秒" +
                        "（60 秒 = 1 分钟）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (valid && seconds != null) onConfirm(seconds) },
                enabled = valid
            ) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
