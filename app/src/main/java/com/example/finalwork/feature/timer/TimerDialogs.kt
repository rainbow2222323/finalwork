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
 *
 * 本组件为放弃确认弹窗：中断计时前二次确认，放弃会结束本次计时并保留
 * 已专注的分钟数，但不种树，防止误触丢掉一整段专注。
 *
 * @param onConfirm 确认放弃，由 TimerScreen 终止计时并复位页面状态
 * @param onDismiss 取消放弃（继续专注），仅关闭弹窗
 *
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
        text = { Text("放弃后本次计时会结束，已专注的分钟数仍会计入统计，但不会种树。") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("放弃", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("继续专注") }
        }
    )
}

/**
 * 完成种树弹窗：一段专注正常结束后的正向反馈。
 *
 * 文案展示本次专注时长（不足 1 分钟按秒、否则按分钟显示），
 * 关联了任务则附带任务名，并提示专注记录已保存。
 *
 * @param elapsedSeconds 本次专注的秒数，由 TimerViewModel 提供
 * @param taskTitle 关联任务名，null 表示自由专注（文案中省略）
 * @param onDismiss 关闭弹窗
 */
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
 *
 * 输入校验规则：
 * - 仅允许数字，非数字字符在输入时直接被过滤；
 * - 合法范围为 [TimerUiState.MIN_SECONDS] ~ [TimerUiState.MAX_SECONDS]；
 * - 非空但非法时输入框标红（isError）且「确定」按钮禁用。
 *
 * @param onConfirm 校验通过后的回调，参数为输入的秒数
 * @param onDismiss 取消，仅关闭弹窗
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
