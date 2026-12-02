# 任务字段扩展与按分钟统计设计

**日期：** 2026-12-04
**状态：** 已确认（2026-12-04）

## 1. 意图与原因

现在的任务只有标题和完成状态；计时器只有倒计时走完才写入一条专注记录并种树。实际使用中，用户经常在倒计时结束前暂停或放弃，这段时间目前**完全不计入**任何统计，任务也无法记录「计划做什么、什么时候做、预计多久」。

本次改造：

- 任务增加**描述、计划时间段（开始/结束）、持续时间**；
- 持续时间用于计时（选中任务后倒计时直接采用该时长）；
- 专注统计改为**每满一分钟累计一次**：暂停、放弃都保留已专注的分钟数，不再要求倒计时走完。

## 2. 目标

- 任务卡上能看到任务描述与计划信息；添加任务时可填写这四个新字段。
- 选中带「持续时间」的任务，计时器直接使用该时长。
- 专注过程中每满一分钟就写入/更新一条记录；暂停、放弃、完成都不丢已专注分钟。
- 记录页、我的页统计覆盖「部分专注」：今日时长、累计时长、周柱状图、热力图、每日目标进度、连续打卡。
- 数据库从 v2 平滑升级到 v3，旧任务/旧记录完整保留。

## 3. 非目标（本次不做）

- **时间段只做声明，不参与任何逻辑**：不提醒、不自动开始、不过滤任务、不限制开始时间。
- 不提供「编辑已有任务」功能（与现状一致；本次只扩展添加与展示）。
- 不做专注记录明细列表 UI。
- 不改种树规则：只有倒计时走完才种一棵树（见 §8）。
- 不改账号隔离、服务端、天气等模块。

## 4. 反目标（即便实现简单也不接受）

- 放弃后已专注分钟被清零或丢失。
- 同一次计时因每分钟刷新而插入多条重复记录，导致统计重复计数。
- 数据库迁移丢旧数据或让旧 App 数据无法读取。
- 每分钟写库造成统计页明显卡顿（本机 Room 写入，正常应无感）。

## 5. 约束

- Kotlin + Jetpack Compose Material 3 + Room（现有版本），不新增依赖。
- 现有自动化测试不得因本次改动修改或失效；新增行为必须有自动化测试覆盖（见 §12）。
- 数据仍按 `ownerId` 隔离；所有新查询/写入必须带 ownerId。
- 文案沿用中文，「满分钟」口径全局一致（见 §8）。

## 6. 方案对比（已选 A）

| 方案 | 描述 | 取舍 |
|------|------|------|
| **A. 一次计时一条记录，逐分钟累加（已选）** | 满第 1 分钟时创建记录，之后每满一分钟把同一条记录的时长 +1；暂停/放弃保留；完成时标记 completed 并种树 | 数据量小、语义是「一次专注」、以后做记录列表干净；需要维护当前记录 id |
| B. 每满一分钟插入一条 1 分钟记录 | 字面意义的「每分钟一条」，统计求和相同 | 实现直接，但一次 25 分钟产生 25 行，记录语义碎片化 |

选 A 的理由：统计页只做按天聚合，两种方案读数相同；A 的行数少一个数量级，且「一次专注一条记录」更利于以后扩展。

## 7. 数据模型

### 7.1 TaskEntity 新字段（均可选）

```kotlin
val description: String = "",          // 任务描述，默认空串
val startMinuteOfDay: Int? = null,     // 计划开始时间，0..1439（当天第几分钟）
val endMinuteOfDay: Int? = null,       // 计划结束时间，0..1439
val durationMinutes: Int? = null       // 持续时间（分钟），1..720（与计时器 12 小时上限一致）
```

- 时间段两个字段**要么都填、要么都不填**；都填时 `endMinuteOfDay > startMinuteOfDay`（不支持跨天）。
- `durationMinutes` 与时间段无换算关系，独立填写。

### 7.2 Room v3 迁移

`AppDatabase.version = 3`，新增 `MIGRATION_2_3`：

```sql
ALTER TABLE tasks ADD COLUMN description TEXT NOT NULL DEFAULT ''
ALTER TABLE tasks ADD COLUMN startMinuteOfDay INTEGER
ALTER TABLE tasks ADD COLUMN endMinuteOfDay INTEGER
ALTER TABLE tasks ADD COLUMN durationMinutes INTEGER
```

- 旧数据：description 为空串，其余为 NULL，任务行为不变。
- v1 → v2 迁移保持不变，`build()` 同时注册 `MIGRATION_1_2`、`MIGRATION_2_3`。

### 7.3 FocusRecordEntity 语义

字段不变。`completed` 的含义明确为「倒计时走完」：

- 进行中的计时每满一分钟更新记录（`completed = false`）；
- 倒计时走完时置 `completed = true`；
- 暂停/放弃保留最后一条未完成记录。

新增 DAO 方法：

```kotlin
@Query("UPDATE focus_records SET durationMinutes = :durationMinutes, completed = :completed WHERE id = :id AND ownerId = :ownerId")
suspend fun updateProgress(ownerId: Long, id: Long, durationMinutes: Int, completed: Boolean)
```

`FocusRepository.recordFocus(...)` 增加 `completed: Boolean = false` 参数；新增 `updateFocusProgress(ownerId, recordId, durationMinutes, completed)`。

## 8. 计时行为

### 8.1 选中任务

- `selectTask(taskId)`（含从任务页「开始」带 id 进入的自动选中）：
  - 任务有 `durationMinutes` → `totalSeconds = remainingSeconds = durationMinutes * 60`；`presetMinutes` 若命中 15/25/45/60 则对应高亮，否则记为自定义。
  - 任务无 `durationMinutes` → 保持当前时长（默认 25 分钟）。
- 只在**用户显式选择任务**时应用持续时间；数据库 Flow 刷新已选任务时不得重置用户手动调整过的时长。
- 计时**一旦开始**（不论运行或暂停，只要有进度）就不允许切换任务或改时长；需先放弃或完成、重置后再选。这样保证一次计时的记录不会被中途换任务污染。
- 预设按钮/自定义时长仍可临时覆盖本次时长，任务字段不变。

### 8.2 每分钟累计（核心规则）

- 计时开始后，`elapsedSeconds = totalSeconds - remainingSeconds`，`fullMinutes = elapsedSeconds / 60`。
- 每当 `fullMinutes` 超过已记录分钟数：
  - 首次（当前记录 id 为空）：插入一条记录，`durationMinutes = fullMinutes`，`completed = false`，`startTimeMillis` 取本次计时开始时刻，`date` 取本次计时开始日的 epochDay；
  - 之后：用新增的 `updateProgress` 更新同一条记录。
- **只有满 60 秒才计 1 分钟**；不足 1 分钟的尾部不计。
- 暂停：停止走动，记录停在此刻已累计的分钟数；恢复后继续更新同一条记录。
- 放弃（确认后）：结束本次计时，记录**保留**在数据库（`completed = false`）；若不足 1 分钟则不会产生记录。
- 放弃/完成后再开始：视为新的一次计时，新建记录。
- 进程被杀/App 重启：最后已写入的整分钟保留，当前不足 1 分钟的部分丢失（可接受，不做恢复）。
- 跨零点：记录归属计时开始那天。
- 同一会话的写库需串行执行：放弃/完成与迟到的分钟写入之间不得产生重复记录或「复活」状态（实现上用单协程/Mutex 保证）。

### 8.3 倒计时走完

- 最终分钟数 `finalMinutes = maxOf(1, elapsedSeconds / 60)`（不足 1 分钟保底 1 分钟；不再沿用旧的向上取整）。
- 若有当前记录：更新为 `finalMinutes`、`completed = true`；若无（总时长不足 1 分钟）：插入一条 `completed = true` 记录。
- 种一棵树，时长用 `finalMinutes`；随后显示现有完成对话框。
- 每完成一次计时只种一棵树，不随每分钟累计重复种树。

## 9. 统计口径

- 记录页（`StatsViewModel`）与我的页（`ProfileViewModel`）改为统计**全部记录**（`durationMinutes > 0`），不再只统计 `completed == true`。
- 由此：暂停/放弃的部分专注计入今日时长、累计时长、周柱状图、热力图、每日目标进度与连续打卡。
- 种树数仍只随完成的计时增加。
- 旧记录全部为 `completed = true`，升级后统计读数不变。

## 10. 任务 UI

### 10.1 添加任务对话框

字段与校验：

- **任务名称**：必填（trim 后非空）。
- **任务描述**：可选，多行（最多 3 行高度）。
- **时间段**：两个入口按钮，分别显示已选时间或「选择开始时间」「选择结束时间」；点击弹出 24 小时制时间选择器（复用提醒页的 `TimePicker` + `AlertDialog` 模式）。两者必须同时填写或同时为空；都填时结束必须晚于开始。
- **持续时间**：数字输入框（分钟），可选，范围 1..720 的整数。
- 时间段支持清除（清除后回到「两者都不填」）；填写时间段不会自动填充持续时间（两者独立）。
- 「添加」按钮：校验全部通过才可点击；不通过时显示对应提示（名称必填 / 结束时间需晚于开始时间 / 持续时间需为 1–720 分钟）。

### 10.2 任务卡（TaskRow）

在现有「复选框 + 标题 + 播放 + 删除」布局内补充：

- 标题下方（可选）：描述，`bodyMedium`、`onSurfaceVariant`、最多 2 行省略。
- 再下方（可选）：元信息，`labelMedium`、`onSurfaceVariant`，形如 `09:00–11:00 · 预计 45 分钟`，只拼接存在的部分。
- 完成态仍只对标题加删除线。

## 11. 文件影响面（预估）

- `core/data/entity/TaskEntity.kt`
- `core/data/db/AppDatabase.kt`（v3 + `MIGRATION_2_3`）
- `core/data/dao/FocusRecordDao.kt`（`updateProgress`）
- `core/data/repo/TaskRepository.kt`（`add` 扩展参数）
- `core/data/repo/FocusRepository.kt`（`completed` 参数、`updateFocusProgress`）
- `core/data/DateUtils.kt`（`formatMinuteOfDay`）
- `feature/task/TaskViewModel.kt`（对话框状态与校验）
- `feature/task/TaskScreen.kt`（添加对话框，可抽 `TaskAddDialog.kt`）
- `feature/task/TaskRow.kt`（描述与元信息）
- `feature/timer/TimerViewModel.kt`（选中任务应用时长、逐分钟累计）
- `feature/stats/StatsViewModel.kt`、`feature/profile/ProfileViewModel.kt`（统计口径）
- 测试：`TaskViewModelTest`（新增）、`TimerViewModelTest`（新增）

## 12. 测试策略

- **TaskViewModel**：用假 `TaskDao`（接口，返回 `MutableStateFlow`）构造 `TaskRepository`，验证填写四字段后落库、仅标题时其余为默认值、非法输入被拒绝。
- **TimerViewModel**：用假 `FocusRecordDao`/`TreeDao` 构造 `FocusRepository`，配合 `kotlinx-coroutines-test` 的虚拟时间推进 60 秒：
  - 满 1 分钟插入 1 条记录；再满 1 分钟更新同一条记录（不新增行）；
  - 暂停保留记录，恢复继续同一条；
  - 放弃后记录仍在且 `completed = false`；
  - 倒计时走完 `completed = true` 且只种一棵树。
- **统计口径**：`StatsViewModel`/`ProfileViewModel` 的聚合逻辑通过假仓库验证部分记录被计入（若现有结构不便单测，按实现者判断抽取纯函数）。
- **数据库迁移**：模拟器上安装覆盖旧版本并查看旧任务/记录仍在。
- 全部既有单测与 `AccountDataIsolationTest` 保持通过。

## 13. 留给实现者的决定

- 添加对话框是否抽成独立文件、时间选择器的具体排布与提示文案。
- 校验逻辑放在 ViewModel 还是独立校验对象（只要可单测）。
- 逐分钟写入失败时的处理（本地 Room 失败概率极低，可仅记录日志）。

## 14. 验收标准

1. 旧 v2 数据库升级后，旧任务与旧专注记录完整保留。
2. 添加任务时可填写描述、开始/结束时间、持续时间，并在任务卡正确展示。
3. 选中「45 分钟」的任务进入计时，倒计时从 45:00 开始；无持续时间的任务仍用预设时长。
4. 专注 3 分钟后暂停：记录页今日时长 +3；放弃后这 3 分钟仍保留。
5. 每满一分钟，记录页今日时长自动 +1（无需倒计时完成；可在专注中切到记录页观察）。
6. 倒计时走完：记录标记完成、种树数 +1、完成对话框出现。
7. 既有测试全部通过，浅色/深色界面无回归。
