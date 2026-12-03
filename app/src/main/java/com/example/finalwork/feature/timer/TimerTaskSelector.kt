package com.example.finalwork.feature.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.finalwork.core.data.entity.TaskEntity

/**
 * 计时页顶部的任务选择：自由专注 + 今日任务。
 *
 * 展示规则：
 * - 今日还没有任务时只显示引导文案，提示去「任务」页添加或选择自由专注；
 * - 有任务时用 LazyRow 横向排列 FilterChip，第一颗固定为「自由专注」
 *   （对应 selectedTaskId = null），其后按今日任务依次排列；
 * - 已完成的任务 chip 前带 CheckCircle 图标标识；
 * - key 取任务 id，选中态由 selectedTaskId 与 chip id 比对得出。
 *
 * @param tasks 今日任务列表，来自 TaskViewModel
 * @param selectedTaskId 当前选中的任务 id，null 表示自由专注
 * @param enabled 是否允许切换任务（本次计时已有进度时为 false）
 * @param onSelect 点击 chip 的回调，参数为新的选中任务 id（null = 切回自由专注）
 *
 * 成员 A（张恩鸣）维护。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerTaskSelector(
    tasks: List<TaskEntity>,
    selectedTaskId: Long?,
    enabled: Boolean = true,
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
                enabled = enabled,
                onClick = { onSelect(null) },
                label = { Text("自由专注") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            )
        }
        items(tasks, key = { it.id }) { task ->
            FilterChip(
                selected = selectedTaskId == task.id,
                enabled = enabled,
                onClick = { onSelect(task.id) },
                label = { Text(task.title) },
                leadingIcon = if (task.done) {
                    { Icon(Icons.Filled.CheckCircle, contentDescription = null) }
                } else null,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            )
        }
    }
}
