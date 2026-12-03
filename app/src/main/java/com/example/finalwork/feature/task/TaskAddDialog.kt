package com.example.finalwork.feature.task

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.finalwork.core.data.DateUtils

/**
 * 添加任务对话框：名称、描述、计划时间段与持续时间。
 *
 * 校验状态由 [TaskUiState] 提供，「添加」按钮仅在 [TaskUiState.canSubmit] 时可用。
 * 时间选择器以内层 AlertDialog 打开，字段由 [TaskUiState.showTimePickerFor] 驱动。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskAddDialog(
    state: TaskUiState,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPickTime: (TaskTimeField) -> Unit,
    onClearTimeRange: () -> Unit,
    onDurationChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onApplyTime: (hour: Int, minute: Int) -> Unit,
    onDismissTimePicker: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加专注任务") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = state.input,
                    onValueChange = onTitleChange,
                    singleLine = true,
                    label = { Text("任务名称") },
                    placeholder = { Text("例如：复习高等数学") },
                    supportingText = { Text("必填") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = state.descriptionInput,
                    onValueChange = onDescriptionChange,
                    label = { Text("任务描述（可选）") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onPickTime(TaskTimeField.START) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = state.startMinuteOfDay
                                ?.let(DateUtils::formatMinuteOfDay)
                                ?: "选择开始时间",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onPickTime(TaskTimeField.END) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = state.endMinuteOfDay
                                ?.let(DateUtils::formatMinuteOfDay)
                                ?: "选择结束时间",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                state.timeRangeMessage?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (state.startMinuteOfDay != null || state.endMinuteOfDay != null) {
                    TextButton(onClick = onClearTimeRange) { Text("清除时间段") }
                }

                OutlinedTextField(
                    value = state.durationInput,
                    onValueChange = onDurationChange,
                    singleLine = true,
                    label = { Text("持续时间（分钟，可选）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = state.durationError,
                    supportingText = {
                        Text(
                            if (state.durationError) "持续时间为 1–720 分钟"
                            else "可选，1–720 分钟"
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = state.canSubmit) { Text("添加") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )

    state.showTimePickerFor?.let { field ->
        key(field) {
            val current = when (field) {
                TaskTimeField.START -> state.startMinuteOfDay
                TaskTimeField.END -> state.endMinuteOfDay
            }
            val pickerState = rememberTimePickerState(
                initialHour = current?.div(60) ?: 8,
                initialMinute = current?.rem(60) ?: 0,
                is24Hour = true
            )
            AlertDialog(
                onDismissRequest = onDismissTimePicker,
                title = {
                    Text(
                        when (field) {
                            TaskTimeField.START -> "选择开始时间"
                            TaskTimeField.END -> "选择结束时间"
                        }
                    )
                },
                text = { TimePicker(state = pickerState) },
                confirmButton = {
                    TextButton(
                        onClick = { onApplyTime(pickerState.hour, pickerState.minute) }
                    ) { Text("确定") }
                },
                dismissButton = {
                    TextButton(onClick = onDismissTimePicker) { Text("取消") }
                }
            )
        }
    }
}
