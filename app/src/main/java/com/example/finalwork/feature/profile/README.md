# 我的页（feature/profile）

负责人：李逸凡（2024110518）

## 功能

- 每日目标：进度条 + 滑块（15~240 分钟，步进 15）+ 快捷档位，持久化到 DataStore
- 今日目标进度：今日已专注 / 目标时长
- 每日提醒：开关 + 提醒时间选择（`TimePicker`），开关联动 WorkManager 调度
- 通知权限：Android 13+ 在开启开关时申请 `POST_NOTIFICATIONS`
- 我的专注：累计专注、种树、连续打卡

## 文件

| 文件 | 说明 |
| --- | --- |
| `ProfileViewModel.kt` | `ProfileUiState`、读取 DataStore、统计聚合、提醒联动、`profileViewModelFactory` |
| `ProfileScreen.kt` | 页面组装 + 权限申请 + 时间选择对话框 |
| `GoalCard.kt` | 每日目标卡片 |
| `ReminderCard.kt` | 提醒设置卡片 |
| `ProfileStatsCard.kt` | 统计卡片 |

## 数据来源

- 偏好：`core/data/settings/UserPreferencesRepository`
- 统计：`core/data/repo/FocusRepository`
- 调度：`reminder/ReminderScheduler`

## 页面签名

```kotlin
@Composable
fun ProfileScreen()
```
