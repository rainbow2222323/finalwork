# 每日提醒（reminder）

负责人：李逸凡（2024110518）

## 功能

每天在用户设定的时间，通过 WorkManager 触发一条通知，提醒开始专注。

## 文件

| 文件 | 说明 |
| --- | --- |
| `NotificationHelper.kt` | 通知渠道创建、通知发送、`POST_NOTIFICATIONS` 权限检查 |
| `ReminderWorker.kt` | `CoroutineWorker`，后台发送提醒通知 |
| `ReminderScheduler.kt` | `PeriodicWorkRequest` 定时调度（对齐到下一个目标时间），支持开启/取消 |

## 工作原理

1. 用户在“我的”页打开提醒开关并选择时间；
2. `ReminderScheduler.schedule()` 计算到下一个目标时间的初始延迟，提交一个 24 小时周期的唯一任务（`ExistingPeriodicWorkPolicy.UPDATE`）；
3. 到达时间后 `ReminderWorker` 发送通知；
4. 用户关闭开关时 `ReminderScheduler.cancel()` 取消任务。

## 注意

- Android 13（API 33）及以上需要运行时申请 `POST_NOTIFICATIONS`；
- 通知渠道为 `focus_planet_reminder`；
- WorkManager 使用默认初始化（`androidx.startup`），无需自定义 Configuration。
