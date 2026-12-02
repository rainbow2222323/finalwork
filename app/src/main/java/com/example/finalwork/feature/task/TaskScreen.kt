package com.example.finalwork.feature.task

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.finalwork.core.rememberAppContainer
import com.example.finalwork.core.ui.components.ScreenTopBar

/**
 * 任务页：添加今日专注任务，选任务后可开始计时。
 *
 * 页面结构（Scaffold）：
 * - TopAppBar：标题"今日任务"，使用统一 [ScreenTopBar] 样式；
 * - 内容区：任务列表为空时显示🌱空态引导，否则用 LazyColumn 渲染
 *   [TaskRow] 列表（以 task.id 为 key，保证增删时复用正确）；
 * - FAB：右下角 + 按钮，打开添加对话框；
 * - AlertDialog：输入任务名，确认按钮在输入空白时禁用。
 *
 * 数据流：[viewModel] 工厂从 [rememberAppContainer] 取依赖构造 TaskViewModel，
 * uiState 经 collectAsStateWithLifecycle 订阅，生命周期安全。
 *
 * @param onStartTimer 点击任务行的播放按钮时回调，参数为任务 id；
 *   由 core/nav/FocusNavHost.kt 注入，用于跳转计时页。
 *
 * 成员 B（犹锐）维护。
 */
@Composable
fun TaskScreen(userId: Long, onStartTimer: (Long) -> Unit = {}) {

    val container = rememberAppContainer()
    val vm: TaskViewModel = viewModel(factory = taskViewModelFactory(container, userId))
    val state by vm.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { ScreenTopBar("今日任务") },
        floatingActionButton = {
            FloatingActionButton(
                onClick = vm::showAddDialog,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = MaterialTheme.shapes.large
            ) {
                Icon(Icons.Filled.Add, contentDescription = "添加任务")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            if (state.tasks.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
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
                        Text("🌱", fontSize = 22.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("今天还没有任务", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "点击右下角 + 添加第一个专注任务",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.tasks, key = { it.id }) { task ->
                        TaskRow(
                            task = task,
                            onToggle = { vm.toggleDone(task) },
                            onDelete = { vm.delete(task) },
                            onStart = { onStartTimer(task.id) }
                        )
                    }
                }
            }
        }
    }

    if (state.showAddDialog) {
        AlertDialog(
            onDismissRequest = vm::dismissAddDialog,
            title = { Text("添加专注任务") },
            text = {
                OutlinedTextField(
                    value = state.input,
                    onValueChange = vm::onInputChange,
                    singleLine = true,
                    label = { Text("任务名称") },
                    placeholder = { Text("例如：复习高等数学") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = vm::addTask,
                    enabled = state.input.isNotBlank()
                ) { Text("添加") }
            },
            dismissButton = {
                TextButton(onClick = vm::dismissAddDialog) { Text("取消") }
            }
        )
    }
}
