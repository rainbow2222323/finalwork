# core 模块（框架 / 数据 / 主题 / 导航）

负责人：张恩鸣（2024110546）

本目录是应用的公共基础设施，其他成员**只读引用**，不修改本目录文件。

## 结构

| 子目录 | 说明 |
| --- | --- |
| `FocusPlanetApp.kt` | `Application` 入口 + `AppContainer` 手工依赖注入容器；Compose 中用 `rememberAppContainer()` 获取 |
| `data/entity/` | Room 实体：`TaskEntity`（任务）、`FocusRecordEntity`（专注记录）、`TreeEntity`（树） |
| `data/dao/` | Room DAO：任务的增删改查、专注记录/树的 Flow 查询 |
| `data/db/AppDatabase.kt` | Room 数据库（`focus_planet.db`，version 1） |
| `data/repo/` | `TaskRepository`、`FocusRepository`（记录 + 树） |
| `data/settings/UserPreferencesRepository.kt` | DataStore 偏好：每日目标、提醒开关、提醒时间 |
| `data/DateUtils.kt` | 日期工具（epochDay、周对齐、时长格式化） |
| `ui/theme/` | Compose 主题：`Color.kt` / `Type.kt` / `Theme.kt` |
| `nav/` | `Destinations.kt`（路由）/ `FocusNavHost.kt`（底部导航） |

## 公开接口速查

```kotlin
// 任务
val todayTasks: Flow<List<TaskEntity>> = container.taskRepository.observeToday(epochDay)
suspend fun add(title: String, epochDay: Long): Long
suspend fun setDone(task: TaskEntity, done: Boolean)
suspend fun delete(task: TaskEntity)

// 专注记录 / 树
fun observeRecords(): Flow<List<FocusRecordEntity>>
fun observeTrees(): Flow<List<TreeEntity>>
fun observeTreeCount(): Flow<Int>
fun observeTotalMinutes(): Flow<Int>
suspend fun recordFocus(taskId: Long?, taskTitle: String?, durationMinutes: Int, startMillis: Long, epochDay: Long): Long
suspend fun plantTree(taskTitle: String?, durationMinutes: Int, epochDay: Long): Long

// 偏好
val preferences: Flow<UserPreferences>
suspend fun setDailyGoal(minutes: Int)
suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int)
```

## 数据表

- `tasks(id, title, date, done, created_at)`
- `focus_records(id, task_id, task_title, start_time_millis, duration_minutes, date, completed)`
- `trees(id, planted_at, duration_minutes, task_title, date)`
