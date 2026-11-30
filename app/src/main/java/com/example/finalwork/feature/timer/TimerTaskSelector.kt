package com.example.finalwork.feature.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.finalwork.core.data.entity.TaskEntity

/**
 * 计时页顶部的任务选择：自由专注 + 今日任务。
 * 成员 A（张恩鸣）维护。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerTaskSelector(
    tasks: List<TaskEntity>,
    selectedTaskId: Long?,
    onSelect: (Long?) -> Unit
) {
    if (tasks.isEmpty()) {
        Text(
            text = "今日还没有任务，可去「任务」页添加，或选择自由专注",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FilterChip(
                selected = selectedTaskId == null,
                onClick = { onSelect(null) },
                label = { Text("自由专注") }
            )
        }
        items(tasks, key = { it.id }) { task ->
            FilterChip(
                selected = selectedTaskId == task.id,
                onClick = { onSelect(task.id) },
                label = { Text(task.title) },
                leadingIcon = if (task.done) {
                    { Icon(Icons.Filled.CheckCircle, contentDescription = null) }
                } else null
            )
        }
    }
}
