# 计时页（feature/timer）

负责人：张恩鸣（2024110546）

## 功能

- 环形倒计时动画（Canvas 绘制轨道弧 + 渐变进度弧，`animateFloatAsState` 平滑过渡）
- 时长：15 / 25 / 45 / 60 分钟预设，另支持「自定义」（直接输入秒数，便于调试）
- 开始 / 暂停 / 继续 / 放弃（放弃需二次确认）
- 完成后写入一条专注记录并“种下一棵树”，弹出完成提示
- 可选择“自由专注”或今日任务；从任务页携带 `taskId` 进入时自动选中该任务

## 文件

| 文件 | 说明 |
| --- | --- |
| `TimerViewModel.kt` | UI 状态 `TimerUiState`、倒计时引擎、完成时写记录/种树、`timerViewModelFactory` |
| `TimerScreen.kt` | 页面组装：任务选择 + 环形倒计时 + 预设 + 控制按钮 |
| `TimerRing.kt` | 环形倒计时组件 |
| `TimerTaskSelector.kt` | 任务选择 Chips |
| `TimerDialogs.kt` | 放弃确认对话框、完成种树对话框 |
| `TimerFormat.kt` | 时间格式化工具 |

## 关键状态

```kotlin
data class TimerUiState(
    val presetMinutes: Int, val totalSeconds: Int, val remainingSeconds: Int,
    val isRunning: Boolean, val isFinished: Boolean,
    val selectedTaskId: Long?, val selectedTaskTitle: String?,
    val todayTasks: List<TaskEntity>,
    val showAbandonDialog: Boolean, val showFinishDialog: Boolean
)
```

## 导航

- 路由：`timer` 或 `timer?taskId={taskId}`（见 `core/nav/Destinations.kt`）
- 从任务页跳转：`navController.navigate(Destinations.timerRoute(taskId))`
