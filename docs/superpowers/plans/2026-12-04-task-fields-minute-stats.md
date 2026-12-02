# 任务字段扩展与按分钟统计 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 任务支持描述、计划时间段、持续时间；持续时间驱动倒计时；专注每满一分钟累计一次，暂停/放弃保留分钟数。

**Architecture:** 数据层给 `tasks` 表加四个可空/带默认值的列（Room v2→v3）；`TimerViewModel` 在唯一的 tick 协程里按整分钟插入或更新同一条 `focus_records` 记录，完成时才标记 `completed = true` 并种一棵树；统计页改为聚合全部记录。

**Tech Stack:** Kotlin 2.2、Jetpack Compose Material 3、Room、kotlinx-coroutines-test、JUnit4。

**Spec:** `docs/superpowers/specs/2026-12-04-task-fields-minute-stats-design.md`

## Global Constraints

- 不新增依赖；数据库仍为 Room，`exportSchema = false`。
- 所有新查询/写入必须带 `ownerId`，保持账号隔离。
- 持续时间取值 1..720 分钟；时间段两字段要么都填要么都不填，都填时 `endMinuteOfDay > startMinuteOfDay`，不支持跨天。
- 「满分钟」口径：`elapsedSeconds / 60` 整数除法；完成时 `finalMinutes = maxOf(1, elapsedSeconds / 60)`。
- 暂停、放弃都保留已写入的整分钟；只有倒计时走完才种一棵树。
- 时间段只做声明，不参与提醒/自动开始/过滤。
- 迁移不得丢 v2 旧任务与旧记录；既有自动化测试不得修改。
- 文案使用中文；构建使用仓库自带 `./gradlew`。

## Review Focus

- 暂停状态（`isRunning = false` 且已有进度）下点「放弃」：必须能结束会话并保留已专注分钟（Task 6/7 测试）。
- 暂停后切换任务或改时长：必须被拒绝，直到放弃/完成重置（Task 6 测试）。
- 59s / 60s / 119s / 120s 边界与暂停恢复：59s 无记录，60s 一条，120s 仍一条且时长 2（Task 7 测试）。
- 自定义 5 秒倒计时走完：记录至少 1 分钟、`completed = true`、只种一棵树（Task 7 测试）。
- 跨零点：记录与后续分钟更新都归属计时开始那天（Task 7 测试）。

---

### Task 1: 任务字段、Room v3 迁移与仓库写入

**Files:**
- Modify: `app/src/main/java/com/example/finalwork/core/data/entity/TaskEntity.kt`
- Modify: `app/src/main/java/com/example/finalwork/core/data/db/AppDatabase.kt:20-47`
- Modify: `app/src/main/java/com/example/finalwork/core/data/repo/TaskRepository.kt:17-18`
- Create: `app/src/test/java/com/example/finalwork/testing/FakeDaos.kt`
- Test: `app/src/test/java/com/example/finalwork/core/data/repo/TaskRepositoryTest.kt`

**Interfaces:**
- Produces:
  - `TaskEntity.description: String = ""`、`startMinuteOfDay: Int? = null`、`endMinuteOfDay: Int? = null`、`durationMinutes: Int? = null`
  - `TaskRepository.add(userId: Long, title: String, epochDay: Long, description: String = "", startMinuteOfDay: Int? = null, endMinuteOfDay: Int? = null, durationMinutes: Int? = null): Long`
  - `AppDatabase.MIGRATION_2_3`，`AppDatabase` 版本 3
  - 测试用 `FakeTaskDao`（含 `inserted: MutableList<TaskEntity>` 与 `emit(tasks)`）

- [ ] **Step 1: 写失败测试与假 DAO**

创建 `FakeDaos.kt`（本任务先放 `FakeTaskDao`，后续任务在同一文件追加 `FakeRecordDao`/`FakeTreeDao`）：

```kotlin
package com.example.finalwork.testing

import com.example.finalwork.core.data.dao.TaskDao
import com.example.finalwork.core.data.entity.TaskEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeTaskDao : TaskDao {
    val today = MutableStateFlow<List<TaskEntity>>(emptyList())
    val inserted = mutableListOf<TaskEntity>()

    fun emit(tasks: List<TaskEntity>) { today.value = tasks }

    override fun observeByDate(ownerId: Long, epochDay: Long): Flow<List<TaskEntity>> = today
    override fun observeAll(ownerId: Long): Flow<List<TaskEntity>> = today
    override suspend fun findById(ownerId: Long, id: Long): TaskEntity? =
        today.value.firstOrNull { it.id == id }
    override suspend fun insert(task: TaskEntity): Long {
        val id = (inserted.maxOfOrNull { it.id } ?: 0L) + 1
        inserted += task.copy(id = id)
        emit(today.value + task.copy(id = id))
        return id
    }
    override suspend fun update(task: TaskEntity) {
        emit(today.value.map { if (it.id == task.id) task else it })
    }
    override suspend fun delete(task: TaskEntity) {
        emit(today.value.filterNot { it.id == task.id })
    }
    override suspend fun claimLegacy(userId: Long): Int = 0
}
```

创建 `TaskRepositoryTest.kt`：

```kotlin
package com.example.finalwork.core.data.repo

import com.example.finalwork.testing.FakeTaskDao
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskRepositoryTest {

    @Test
    fun addPersistsAllOptionalFields() = runTest {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao)

        repo.add(
            userId = 1L,
            title = "  复习高等数学  ",
            epochDay = 100L,
            description = "第三章 极限",
            startMinuteOfDay = 540,
            endMinuteOfDay = 660,
            durationMinutes = 45
        )

        val saved = dao.inserted.single()
        assertEquals("复习高等数学", saved.title)
        assertEquals("第三章 极限", saved.description)
        assertEquals(540, saved.startMinuteOfDay)
        assertEquals(660, saved.endMinuteOfDay)
        assertEquals(45, saved.durationMinutes)
        assertEquals(1L, saved.ownerId)
    }

    @Test
    fun addWithoutOptionalFieldsUsesDefaults() = runTest {
        val dao = FakeTaskDao()
        TaskRepository(dao).add(userId = 1L, title = "背单词", epochDay = 100L)

        val saved = dao.inserted.single()
        assertEquals("", saved.description)
        assertEquals(null, saved.startMinuteOfDay)
        assertEquals(null, saved.endMinuteOfDay)
        assertEquals(null, saved.durationMinutes)
    }
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.core.data.repo.TaskRepositoryTest"`
Expected: 编译失败，`add` 不接受 `description` 等参数（`too many arguments`）。

- [ ] **Step 3: 实现实体、迁移与仓库**

`TaskEntity` 在 `createdAt` 前追加：

```kotlin
@ColumnInfo(defaultValue = "''") val description: String = "",
val startMinuteOfDay: Int? = null,
val endMinuteOfDay: Int? = null,
val durationMinutes: Int? = null,
```

`AppDatabase`：`version = 3`，新增并注册迁移：

```kotlin
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tasks ADD COLUMN description TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE tasks ADD COLUMN startMinuteOfDay INTEGER")
        db.execSQL("ALTER TABLE tasks ADD COLUMN endMinuteOfDay INTEGER")
        db.execSQL("ALTER TABLE tasks ADD COLUMN durationMinutes INTEGER")
    }
}
```

`build()` 改为 `.addMigrations(MIGRATION_1_2, MIGRATION_2_3)`。

`TaskRepository.add` 使用上面的完整签名，`dao.insert(TaskEntity(ownerId = userId, title = title.trim(), date = epochDay, description = description.trim(), startMinuteOfDay = startMinuteOfDay, endMinuteOfDay = endMinuteOfDay, durationMinutes = durationMinutes))`。

- [ ] **Step 4: 运行测试确认通过**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.core.data.repo.TaskRepositoryTest"`
Expected: `BUILD SUCCESSFUL`，2 个测试通过。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/example/finalwork/core/data/entity/TaskEntity.kt \
  app/src/main/java/com/example/finalwork/core/data/db/AppDatabase.kt \
  app/src/main/java/com/example/finalwork/core/data/repo/TaskRepository.kt \
  app/src/test/java/com/example/finalwork/testing/FakeDaos.kt \
  app/src/test/java/com/example/finalwork/core/data/repo/TaskRepositoryTest.kt
git commit -m "feat(data): 任务增加描述/时间段/持续时间字段与 v3 迁移

Co-Authored-By: Claude Code <noreply@anthropic.com>"
```

---

### Task 2: TaskViewModel 表单状态与校验

**Files:**
- Modify: `app/src/main/java/com/example/finalwork/feature/task/TaskViewModel.kt`
- Create: `app/src/test/java/com/example/finalwork/testing/MainDispatcherRule.kt`
- Test: `app/src/test/java/com/example/finalwork/feature/task/TaskViewModelTest.kt`

**Interfaces:**
- Consumes: Task 1 的 `TaskRepository.add` 新签名。
- Produces:
  - `enum class TaskTimeField { START, END }`
  - `TaskUiState` 新字段：`descriptionInput: String`、`startMinuteOfDay: Int?`、`endMinuteOfDay: Int?`、`durationInput: String`、`showTimePickerFor: TaskTimeField?`
  - 计算属性：`parsedDurationMinutes: Int?`、`timeRangeMessage: String?`、`durationError: Boolean`、`canSubmit: Boolean`
  - 方法：`onDescriptionChange(String)`、`onDurationChange(String)`、`showTimePicker(TaskTimeField)`、`dismissTimePicker()`、`applyTime(hour: Int, minute: Int)`、`clearTimeRange()`
  - `addTask()` 落库四个新字段；`showAddDialog()` 重置全部草稿

- [ ] **Step 1: 写失败测试**

`MainDispatcherRule.kt`（与 `AuthViewModelTest` 里的同名类不同包，互不影响）：

```kotlin
package com.example.finalwork.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) { Dispatchers.setMain(dispatcher) }
    override fun finished(description: Description) { Dispatchers.resetMain() }
}
```

`TaskViewModelTest.kt`：

```kotlin
package com.example.finalwork.feature.task

import com.example.finalwork.core.data.repo.TaskRepository
import com.example.finalwork.testing.FakeTaskDao
import com.example.finalwork.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TaskViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dao = FakeTaskDao()
    private val vm by lazy { TaskViewModel(userId = 1L, repository = TaskRepository(dao)) }

    private fun idle() = mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

    @Test
    fun addTaskPersistsAllFields() {
        vm.showAddDialog()
        vm.onInputChange("复习高等数学")
        vm.onDescriptionChange("第三章")
        vm.showTimePicker(TaskTimeField.START)
        vm.applyTime(9, 0)
        vm.showTimePicker(TaskTimeField.END)
        vm.applyTime(11, 0)
        vm.onDurationChange("45")

        vm.addTask()
        idle()

        val saved = dao.inserted.single()
        assertEquals("复习高等数学", saved.title)
        assertEquals("第三章", saved.description)
        assertEquals(540, saved.startMinuteOfDay)
        assertEquals(660, saved.endMinuteOfDay)
        assertEquals(45, saved.durationMinutes)
        assertFalse(vm.uiState.value.showAddDialog)
    }

    @Test
    fun addTaskWithOnlyTitleUsesDefaults() {
        vm.showAddDialog()
        vm.onInputChange("背单词")
        vm.addTask()
        idle()

        val saved = dao.inserted.single()
        assertEquals("", saved.description)
        assertNull(saved.startMinuteOfDay)
        assertNull(saved.endMinuteOfDay)
        assertNull(saved.durationMinutes)
    }

    @Test
    fun durationOutsideOneTo720BlocksSubmit() {
        vm.showAddDialog()
        vm.onInputChange("任务")
        vm.onDurationChange("0")
        assertFalse(vm.uiState.value.canSubmit)
        vm.onDurationChange("721")
        assertFalse(vm.uiState.value.canSubmit)
        vm.onDurationChange("45")
        assertTrue(vm.uiState.value.canSubmit)
    }

    @Test
    fun endNotAfterStartBlocksSubmit() {
        vm.showAddDialog()
        vm.onInputChange("任务")
        vm.showTimePicker(TaskTimeField.START)
        vm.applyTime(11, 0)
        vm.showTimePicker(TaskTimeField.END)
        vm.applyTime(11, 0)

        assertFalse(vm.uiState.value.canSubmit)
        assertEquals("结束时间需晚于开始时间", vm.uiState.value.timeRangeMessage)
    }

    @Test
    fun onlyOneTimeBoundaryBlocksSubmit() {
        vm.showAddDialog()
        vm.onInputChange("任务")
        vm.showTimePicker(TaskTimeField.START)
        vm.applyTime(9, 0)

        assertFalse(vm.uiState.value.canSubmit)
        assertEquals("开始和结束时间需同时填写", vm.uiState.value.timeRangeMessage)
    }

    @Test
    fun clearTimeRangeRemovesBothBoundaries() {
        vm.showAddDialog()
        vm.onInputChange("任务")
        vm.showTimePicker(TaskTimeField.START)
        vm.applyTime(9, 0)
        vm.showTimePicker(TaskTimeField.END)
        vm.applyTime(10, 0)

        vm.clearTimeRange()

        assertNull(vm.uiState.value.startMinuteOfDay)
        assertNull(vm.uiState.value.endMinuteOfDay)
    }

    @Test
    fun showAddDialogResetsDraft() {
        vm.showAddDialog()
        vm.onInputChange("旧任务")
        vm.onDescriptionChange("旧描述")
        vm.onDurationChange("30")
        vm.dismissAddDialog()

        vm.showAddDialog()

        assertEquals("", vm.uiState.value.input)
        assertEquals("", vm.uiState.value.descriptionInput)
        assertEquals("", vm.uiState.value.durationInput)
        assertNull(vm.uiState.value.startMinuteOfDay)
    }
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.feature.task.TaskViewModelTest"`
Expected: 编译失败，`TaskTimeField`、`onDescriptionChange` 等不存在。

- [ ] **Step 3: 实现状态与方法**

`TaskUiState` 追加字段与计算属性：

```kotlin
val descriptionInput: String = "",
val startMinuteOfDay: Int? = null,
val endMinuteOfDay: Int? = null,
val durationInput: String = "",
val showTimePickerFor: TaskTimeField? = null
```

```kotlin
val parsedDurationMinutes: Int?
    get() = durationInput.trim().toIntOrNull()?.takeIf { it in 1..720 }

val timeRangeMessage: String?
    get() = when {
        (startMinuteOfDay == null) != (endMinuteOfDay == null) -> "开始和结束时间需同时填写"
        startMinuteOfDay != null && endMinuteOfDay != null &&
            endMinuteOfDay <= startMinuteOfDay -> "结束时间需晚于开始时间"
        else -> null
    }

val durationError: Boolean
    get() = durationInput.isNotBlank() && parsedDurationMinutes == null

val canSubmit: Boolean
    get() = input.isNotBlank() && timeRangeMessage == null && !durationError
```

在文件内定义 `enum class TaskTimeField { START, END }`。

方法：
- `onDescriptionChange(value)`：写入 `descriptionInput`。
- `onDurationChange(value)`：只保留数字（`value.filter { it.isDigit() }`）写入 `durationInput`。
- `showTimePicker(field)`：`showTimePickerFor = field`。
- `dismissTimePicker()`：`showTimePickerFor = null`。
- `applyTime(hour, minute)`：按 `showTimePickerFor` 写入 `hour * 60 + minute`，然后清空 `showTimePickerFor`。
- `clearTimeRange()`：两个时间字段置 null。
- `showAddDialog()`：置 `showAddDialog = true`，并清空 `input/descriptionInput/startMinuteOfDay/endMinuteOfDay/durationInput/showTimePickerFor`。
- `dismissAddDialog()`：关闭对话框并清空 `showTimePickerFor`。
- `addTask()`：先取 `state`，`if (!state.canSubmit) return`；用 `state.parsedDurationMinutes`、`state.timeRangeMessage == null` 已保证的字段调用：

```kotlin
repository.add(
    userId = userId,
    title = state.input.trim(),
    epochDay = DateUtils.todayEpochDay(),
    description = state.descriptionInput.trim(),
    startMinuteOfDay = state.startMinuteOfDay,
    endMinuteOfDay = state.endMinuteOfDay,
    durationMinutes = state.parsedDurationMinutes
)
```

写库成功后关闭对话框并清空 `input`。

- [ ] **Step 4: 运行测试确认通过**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.feature.task.TaskViewModelTest"`
Expected: `BUILD SUCCESSFUL`，7 个测试通过。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/example/finalwork/feature/task/TaskViewModel.kt \
  app/src/test/java/com/example/finalwork/testing/MainDispatcherRule.kt \
  app/src/test/java/com/example/finalwork/feature/task/TaskViewModelTest.kt
git commit -m "feat(task): 任务表单支持描述/时间段/持续时间与校验

Co-Authored-By: Claude Code <noreply@anthropic.com>"
```

---

### Task 3: 时间格式化与添加任务对话框 UI

**Files:**
- Modify: `app/src/main/java/com/example/finalwork/core/data/DateUtils.kt`
- Create: `app/src/main/java/com/example/finalwork/feature/task/TaskAddDialog.kt`
- Modify: `app/src/main/java/com/example/finalwork/feature/task/TaskScreen.kt:126-149`
- Test: `app/src/test/java/com/example/finalwork/core/data/DateUtilsTest.kt`

**Interfaces:**
- Consumes: Task 2 的 `TaskUiState`、`TaskTimeField`。
- Produces: `DateUtils.formatMinuteOfDay(minuteOfDay: Int): String`

- [ ] **Step 1: 写失败测试**

```kotlin
package com.example.finalwork.core.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DateUtilsTest {
    @Test
    fun formatMinuteOfDayPadsHoursAndMinutes() {
        assertEquals("00:00", DateUtils.formatMinuteOfDay(0))
        assertEquals("09:00", DateUtils.formatMinuteOfDay(540))
        assertEquals("23:59", DateUtils.formatMinuteOfDay(1439))
    }
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.core.data.DateUtilsTest"`
Expected: 编译失败，`formatMinuteOfDay` 不存在。

- [ ] **Step 3: 实现格式化**

`DateUtils`：

```kotlin
fun formatMinuteOfDay(minuteOfDay: Int): String =
    formatTime(minuteOfDay / 60, minuteOfDay % 60)
```

- [ ] **Step 4: 创建 `TaskAddDialog`**

签名：

```kotlin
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
)
```

`AlertDialog` 结构（`text` 内容用 `Column(Modifier.verticalScroll(rememberScrollState()))`，字段间距 12.dp）：
1. 标题输入：`OutlinedTextField(state.input, label = "任务名称", placeholder = "例如：复习高等数学", singleLine = true, supportingText = { Text("必填") })`。
2. 描述输入：`OutlinedTextField(state.descriptionInput, label = "任务描述（可选）", minLines = 2, maxLines = 3)`。
3. 时间段：`Row(horizontalArrangement = Arrangement.spacedBy(8.dp))`，两个 `OutlinedButton` 各 `weight(1f)`；文案分别为 `state.startMinuteOfDay?.let(DateUtils::formatMinuteOfDay) ?: "选择开始时间"` 与 `"选择结束时间"`；点击 `onPickTime(TaskTimeField.START/END)`。下方 `state.timeRangeMessage?.let { Text(it, color = error, style = bodySmall) }`；任一时间非空时显示 `TextButton(onClick = onClearTimeRange) { Text("清除时间段") }`。
4. 持续时间：`OutlinedTextField(state.durationInput, label = "持续时间（分钟，可选）", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = state.durationError, supportingText = { Text(if (state.durationError) "持续时间为 1–720 分钟" else "可选，1–720 分钟") })`。
5. `confirmButton`：`TextButton(onClick = onConfirm, enabled = state.canSubmit) { Text("添加") }`；`dismissButton`：`TextButton(onClick = onDismiss) { Text("取消") }`。

时间选择器：`state.showTimePickerFor?.let { field -> key(field) { ... } }`，内部 `rememberTimePickerState(initialHour, initialMinute, is24Hour = true)`，初始值取对应字段（已选过则用它，否则 8:00），`AlertDialog(title = "选择开始时间"/"选择结束时间", text = TimePicker(...), confirm = 确定 → onApplyTime(...), dismiss = 取消 → onDismissTimePicker)`。

- [ ] **Step 5: 接入 TaskScreen**

删除原 `AlertDialog` 块，替换为：

```kotlin
if (state.showAddDialog) {
    TaskAddDialog(
        state = state,
        onTitleChange = vm::onInputChange,
        onDescriptionChange = vm::onDescriptionChange,
        onPickTime = vm::showTimePicker,
        onClearTimeRange = vm::clearTimeRange,
        onDurationChange = vm::onDurationChange,
        onConfirm = vm::addTask,
        onDismiss = vm::dismissAddDialog,
        onApplyTime = vm::applyTime,
        onDismissTimePicker = vm::dismissTimePicker
    )
}
```

删除 TaskScreen 中不再使用的 `AlertDialog`/`OutlinedTextField`/`TextButton` 导入。

- [ ] **Step 6: 测试与构建验证**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.core.data.DateUtilsTest"`
Expected: `BUILD SUCCESSFUL`。

Run: `./gradlew :app:assembleDebug`
Expected: `BUILD SUCCESSFUL`。

（Compose 排版本身无 JVM 单测；表单逻辑已由 Task 2 覆盖，界面在 Task 10 模拟器验收。）

- [ ] **Step 7: 提交**

```bash
git add app/src/main/java/com/example/finalwork/core/data/DateUtils.kt \
  app/src/main/java/com/example/finalwork/feature/task/TaskAddDialog.kt \
  app/src/main/java/com/example/finalwork/feature/task/TaskScreen.kt \
  app/src/test/java/com/example/finalwork/core/data/DateUtilsTest.kt
git commit -m "feat(task): 添加任务对话框支持描述/时间段/持续时间

Co-Authored-By: Claude Code <noreply@anthropic.com>"
```

---

### Task 4: 任务卡展示

**Files:**
- Modify: `app/src/main/java/com/example/finalwork/feature/task/TaskRow.kt:72-83`

**Interfaces:**
- Consumes: Task 1 的 `TaskEntity` 新字段；Task 3 的 `DateUtils.formatMinuteOfDay`。

- [ ] **Step 1: 改 TaskRow**

`TaskRow` 中间区域由单个 `Text` 改为 `Column(Modifier.weight(1f).padding(horizontal = 4.dp))`：
- 标题保持原样式与完成删除线。
- `task.description.isNotBlank()` 时显示描述：`bodyMedium`、`onSurfaceVariant`、`maxLines = 2`、`TextOverflow.Ellipsis`。
- 元信息用 `buildList` 拼接 `formatMinuteOfDay(start) + "–" + formatMinuteOfDay(end)`（仅两者都非空）与 `"预计 ${durationMinutes} 分钟"`（仅非空），`joinToString(" · ")`；非空时显示，`labelMedium`、`onSurfaceVariant`。
- 删除线仍只作用于标题。

- [ ] **Step 2: 构建验证**

Run: `./gradlew :app:assembleDebug`
Expected: `BUILD SUCCESSFUL`。

- [ ] **Step 3: 提交**

```bash
git add app/src/main/java/com/example/finalwork/feature/task/TaskRow.kt
git commit -m "feat(task): 任务卡展示描述与计划时间段/时长

Co-Authored-By: Claude Code <noreply@anthropic.com>"
```

---

### Task 5: 专注记录的进度写入

**Files:**
- Modify: `app/src/main/java/com/example/finalwork/core/data/dao/FocusRecordDao.kt`
- Modify: `app/src/main/java/com/example/finalwork/core/data/repo/FocusRepository.kt:31-49`
- Modify: `app/src/test/java/com/example/finalwork/testing/FakeDaos.kt`
- Test: `app/src/test/java/com/example/finalwork/core/data/repo/FocusRepositoryTest.kt`

**Interfaces:**
- Produces:
  - `FocusRecordDao.updateProgress(ownerId: Long, id: Long, durationMinutes: Int, completed: Boolean)`
  - `FocusRepository.recordFocus(..., completed: Boolean = false): Long`
  - `FocusRepository.updateFocusProgress(userId: Long, recordId: Long, durationMinutes: Int, completed: Boolean)`
  - 测试用 `FakeRecordDao(initial: List<FocusRecordEntity> = emptyList())`（`records`、`emitAll()`）、`FakeTreeDao(count: Int = 0)`（`trees`）

- [ ] **Step 1: 写失败测试并补假 DAO**

`FakeDaos.kt` 追加：

```kotlin
class FakeRecordDao(initial: List<FocusRecordEntity> = emptyList()) : FocusRecordDao {
    val records = initial.toMutableList()
    private val flow = MutableStateFlow(initial)

    fun emitAll() { flow.value = records.toList() }

    override suspend fun insert(record: FocusRecordEntity): Long {
        val id = (records.maxOfOrNull { it.id } ?: 0L) + 1
        records += record.copy(id = id)
        emitAll()
        return id
    }
    override fun observeAll(ownerId: Long): Flow<List<FocusRecordEntity>> = flow
    override fun observeByDate(ownerId: Long, epochDay: Long): Flow<List<FocusRecordEntity>> = flow
    override fun observeBetween(ownerId: Long, from: Long, to: Long): Flow<List<FocusRecordEntity>> = flow
    override fun observeCount(ownerId: Long): Flow<Int> = MutableStateFlow(records.size)
    override fun observeTotalMinutes(ownerId: Long): Flow<Int> =
        MutableStateFlow(records.sumOf { it.durationMinutes })
    override suspend fun claimLegacy(userId: Long): Int = 0
    override suspend fun updateProgress(
        ownerId: Long, id: Long, durationMinutes: Int, completed: Boolean
    ) {
        val index = records.indexOfFirst { it.id == id }
        if (index >= 0) {
            records[index] = records[index].copy(
                durationMinutes = durationMinutes, completed = completed
            )
            emitAll()
        }
    }
}

class FakeTreeDao(private val count: Int = 0) : TreeDao {
    val trees = mutableListOf<TreeEntity>()
    override suspend fun insert(tree: TreeEntity): Long {
        trees += tree
        return trees.size.toLong()
    }
    override fun observeAll(ownerId: Long): Flow<List<TreeEntity>> = MutableStateFlow(trees.toList())
    override fun observeCount(ownerId: Long): Flow<Int> = MutableStateFlow(count + trees.size)
    override fun observeTotalMinutes(ownerId: Long): Flow<Int> = MutableStateFlow(0)
    override suspend fun claimLegacy(userId: Long): Int = 0
}
```

`FocusRepositoryTest.kt`：

```kotlin
package com.example.finalwork.core.data.repo

import com.example.finalwork.testing.FakeRecordDao
import com.example.finalwork.testing.FakeTreeDao
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusRepositoryTest {

    @Test
    fun recordFocusDefaultsToUncompleted() = runTest {
        val dao = FakeRecordDao()
        val repo = FocusRepository(dao, FakeTreeDao())

        val id = repo.recordFocus(1L, null, null, 3, 1_000L, 200L)

        val saved = dao.records.single()
        assertEquals(id, saved.id)
        assertFalse(saved.completed)
        assertEquals(3, saved.durationMinutes)
    }

    @Test
    fun updateFocusProgressRewritesSameRow() = runTest {
        val dao = FakeRecordDao()
        val repo = FocusRepository(dao, FakeTreeDao())
        val id = repo.recordFocus(1L, null, null, 2, 1_000L, 200L)

        repo.updateFocusProgress(1L, id, 5, true)

        assertEquals(1, dao.records.size)
        assertEquals(5, dao.records.single().durationMinutes)
        assertTrue(dao.records.single().completed)
    }
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.core.data.repo.FocusRepositoryTest"`
Expected: 编译失败，`updateProgress` / `updateFocusProgress` / `completed` 参数不存在。

- [ ] **Step 3: 实现 DAO 与仓库**

`FocusRecordDao` 追加：

```kotlin
@Query("UPDATE focus_records SET durationMinutes = :durationMinutes, completed = :completed WHERE id = :id AND ownerId = :ownerId")
suspend fun updateProgress(ownerId: Long, id: Long, durationMinutes: Int, completed: Boolean)
```

`FocusRepository.recordFocus` 末尾加 `completed: Boolean = false`，实体构造改为 `completed = completed`；新增：

```kotlin
suspend fun updateFocusProgress(
    userId: Long,
    recordId: Long,
    durationMinutes: Int,
    completed: Boolean
) = recordDao.updateProgress(userId, recordId, durationMinutes, completed)
```

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.core.data.repo.FocusRepositoryTest"`
Expected: `BUILD SUCCESSFUL`，2 个测试通过。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/example/finalwork/core/data/dao/FocusRecordDao.kt \
  app/src/main/java/com/example/finalwork/core/data/repo/FocusRepository.kt \
  app/src/test/java/com/example/finalwork/testing/FakeDaos.kt \
  app/src/test/java/com/example/finalwork/core/data/repo/FocusRepositoryTest.kt
git commit -m "feat(data): 专注记录支持逐分钟更新进度

Co-Authored-By: Claude Code <noreply@anthropic.com>"
```

---

### Task 6: TimerViewModel 任务时长与会话锁

**Files:**
- Modify: `app/src/main/java/com/example/finalwork/feature/timer/TimerViewModel.kt`
- Test: `app/src/test/java/com/example/finalwork/feature/timer/TimerViewModelTest.kt`

**Interfaces:**
- Consumes: Task 1 的 `TaskEntity.durationMinutes`；Task 5 的 `FocusRepository`。
- Produces:
  - `TimerUiState.hasProgress: Boolean`（`remainingSeconds < totalSeconds`）
  - `TimerViewModel` 构造参数追加带默认值的 `nowMillis: () -> Long = System::currentTimeMillis` 与 `todayEpochDay: () -> Long = DateUtils::todayEpochDay`
  - 选择带时长任务：`totalSeconds = remainingSeconds = durationMinutes * 60`，命中 15/25/45/60 时 `presetMinutes` 对应值，否则 `CUSTOM_PRESET`
  - 有进度（运行或暂停）后 `selectTask` / `selectPreset` / `applyCustomSeconds` 全部拒绝
  - `requestAbandon()` 在有进度时（含暂停）也弹确认框
  - 测试工具：`newTimerViewModel(...)` 辅助与 `FakeTaskDao.emit`

- [ ] **Step 1: 写失败测试**

`TimerViewModelTest.kt`（本任务先写以下用例；Task 7 在同一文件追加）：

```kotlin
package com.example.finalwork.feature.timer

import com.example.finalwork.core.data.entity.TaskEntity
import com.example.finalwork.core.data.repo.FocusRepository
import com.example.finalwork.core.data.repo.TaskRepository
import com.example.finalwork.testing.FakeRecordDao
import com.example.finalwork.testing.FakeTaskDao
import com.example.finalwork.testing.FakeTreeDao
import com.example.finalwork.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TimerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val taskDao = FakeTaskDao()
    private val recordDao = FakeRecordDao()
    private val treeDao = FakeTreeDao()
    private var now = 1_000_000L
    private var day = 200L

    private fun newVm() = TimerViewModel(
        userId = 1L,
        taskRepository = TaskRepository(taskDao),
        focusRepository = FocusRepository(recordDao, treeDao),
        nowMillis = { now },
        todayEpochDay = { day }
    )

    private fun runCurrent() = mainDispatcherRule.dispatcher.scheduler.runCurrent()
    private fun advance(ms: Long) {
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(ms)
        mainDispatcherRule.dispatcher.scheduler.runCurrent()
    }

    private fun task(id: Long, title: String, duration: Int? = null) =
        TaskEntity(id = id, ownerId = 1L, title = title, date = day, durationMinutes = duration)

    @Test
    fun selectingTaskWithPresetDurationSetsCountdown() {
        taskDao.emit(listOf(task(1L, "数学", 45)))
        val vm = newVm(); runCurrent()

        vm.selectTask(1L)

        assertEquals(45 * 60, vm.uiState.value.totalSeconds)
        assertEquals(45 * 60, vm.uiState.value.remainingSeconds)
        assertEquals(45, vm.uiState.value.presetMinutes)
    }

    @Test
    fun selectingTaskWithNonPresetDurationUsesCustomPreset() {
        taskDao.emit(listOf(task(1L, "阅读", 30)))
        val vm = newVm(); runCurrent()

        vm.selectTask(1L)

        assertEquals(30 * 60, vm.uiState.value.totalSeconds)
        assertEquals(TimerUiState.CUSTOM_PRESET, vm.uiState.value.presetMinutes)
    }

    @Test
    fun selectingTaskWithoutDurationKeepsCurrentLength() {
        taskDao.emit(listOf(task(1L, "数学", 45), task(2L, "自由任务", null)))
        val vm = newVm(); runCurrent()
        vm.applyCustomSeconds(600)

        vm.selectTask(2L)

        assertEquals(600, vm.uiState.value.totalSeconds)
        assertEquals(2L, vm.uiState.value.selectedTaskId)
    }

    @Test
    fun flowRefreshDoesNotResetManualDuration() {
        taskDao.emit(listOf(task(1L, "数学", 45)))
        val vm = newVm(); runCurrent()
        vm.selectTask(1L)
        vm.applyCustomSeconds(600)

        taskDao.emit(listOf(task(1L, "数学", 45).copy(done = true)))
        runCurrent()

        assertEquals(600, vm.uiState.value.totalSeconds)
        assertEquals("数学", vm.uiState.value.selectedTaskTitle)
    }

    @Test
    fun cannotSwitchTaskOrLengthAfterProgress() {
        taskDao.emit(listOf(task(1L, "数学", 45), task(2L, "英语", 25)))
        val vm = newVm(); runCurrent()
        vm.selectTask(1L)
        vm.start()
        advance(1_500)

        vm.selectTask(2L)
        vm.selectPreset(15)
        vm.applyCustomSeconds(300)

        assertEquals(1L, vm.uiState.value.selectedTaskId)
        assertEquals(45 * 60, vm.uiState.value.totalSeconds)
        assertEquals(45, vm.uiState.value.presetMinutes)

        vm.pause()
        vm.selectTask(2L)
        vm.selectPreset(15)
        assertEquals(1L, vm.uiState.value.selectedTaskId)
        assertEquals(45 * 60, vm.uiState.value.totalSeconds)
    }

    @Test
    fun abandonIsAvailableWhilePaused() {
        val vm = newVm(); runCurrent()
        vm.start()
        advance(1_500)
        vm.pause()

        vm.requestAbandon()

        assertTrue(vm.uiState.value.showAbandonDialog)
        vm.confirmAbandon()
        assertFalse(vm.uiState.value.showAbandonDialog)
        assertEquals(vm.uiState.value.totalSeconds, vm.uiState.value.remainingSeconds)
    }

    @Test
    fun restoreTaskAppliesDurationOnceTasksLoad() {
        taskDao.emit(listOf(task(7L, "数学", 45)))
        val vm = newVm()
        vm.restoreTask(7L)

        runCurrent()

        assertEquals(7L, vm.uiState.value.selectedTaskId)
        assertEquals(45 * 60, vm.uiState.value.totalSeconds)
        assertEquals(45, vm.uiState.value.presetMinutes)
    }
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.feature.timer.TimerViewModelTest"`
Expected: 编译失败（`hasProgress`、构造参数、暂停放弃行为缺失）或断言失败。

- [ ] **Step 3: 实现选择、锁与放弃**

`TimerUiState` 增加：

```kotlin
val hasProgress: Boolean
    get() = remainingSeconds < totalSeconds
```

`TimerViewModel` 构造参数追加（工厂不变）：

```kotlin
private val nowMillis: () -> Long = System::currentTimeMillis,
private val todayEpochDay: () -> Long = DateUtils::todayEpochDay
```

新增纯函数 `applySelection(state, task: TaskEntity?)`：任务非空且 `durationMinutes != null` 时按 Task 6 Interfaces 设置时长与 preset；否则只更新 `selectedTaskId/selectedTaskTitle`。

- `selectTask(taskId)`：`if (state.isRunning || state.hasProgress) return`；`pendingTaskId = null`；`clearSession()`（此时必无进度，保证下次开始重新捕获任务与开始时间）；用 `applySelection`。
- `restoreTask(taskId)` 命中缓存时先 `clearSession()` 再用 `applySelection`；否则保持 pending。
- `selectPreset` / `applyCustomSeconds` 的守卫改为 `if (state.isRunning || state.hasProgress) return`，通过后同样 `clearSession()`。
- init 的 Flow 收集：已选任务仍存在时只更新 `todayTasks` 与 `selectedTaskTitle`（不得重置时长）；已选任务被删除时清空选择；有 pending 时用 `applySelection` 解析。
- `requestAbandon()`：`if (state.isRunning || state.hasProgress) showAbandonDialog = true`。
- `start()` 首次开始时记录 `sessionStartMillis = nowMillis()`、`sessionEpochDay = todayEpochDay()`、`sessionTaskId/sessionTaskTitle`（Task 7 使用）；暂停恢复不得覆盖。
- 新增四个会话字段 `sessionStartMillis/sessionEpochDay/sessionTaskId/sessionTaskTitle` 与 `private fun clearSession()`（先只清空这四个；Task 7 再把 `currentRecordId`、`recordedMinutes` 纳入）。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.feature.timer.TimerViewModelTest"`
Expected: `BUILD SUCCESSFUL`，7 个测试通过。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/example/finalwork/feature/timer/TimerViewModel.kt \
  app/src/test/java/com/example/finalwork/feature/timer/TimerViewModelTest.kt
git commit -m "feat(timer): 任务时长驱动倒计时并锁定进行中的会话

Co-Authored-By: Claude Code <noreply@anthropic.com>"
```

---

### Task 7: 每分钟累计、放弃保留与完成种树

**Files:**
- Modify: `app/src/main/java/com/example/finalwork/feature/timer/TimerViewModel.kt`
- Test: `app/src/test/java/com/example/finalwork/feature/timer/TimerViewModelTest.kt`

**Interfaces:**
- Consumes: Task 5 的 `recordFocus(completed = false)` 与 `updateFocusProgress`；Task 6 的会话元数据。
- Produces: 每满一分钟写入/更新同一条记录；完成时 `completed = true` + 一棵树；放弃不清记录。

- [ ] **Step 1: 追加失败测试**

在 `TimerViewModelTest` 追加：

```kotlin
@Test
fun noRecordBeforeFullMinute() {
    val vm = newVm(); runCurrent()
    vm.start()
    advance(59_500)
    assertTrue(recordDao.records.isEmpty())
}

@Test
fun firstFullMinuteInsertsThenSecondUpdatesSameRow() {
    val vm = newVm(); runCurrent()
    vm.start()
    advance(59_500)
    assertTrue(recordDao.records.isEmpty())

    advance(1_000) // 60s
    assertEquals(1, recordDao.records.size)
    assertEquals(1, recordDao.records.single().durationMinutes)
    assertFalse(recordDao.records.single().completed)

    advance(60_000) // 120s
    assertEquals(1, recordDao.records.size)
    assertEquals(2, recordDao.records.single().durationMinutes)
}

@Test
fun pauseKeepsMinutesAndResumeContinuesSameRow() {
    val vm = newVm(); runCurrent()
    vm.start()
    advance(60_500)

    vm.pause()
    advance(120_000)
    assertEquals(1, recordDao.records.size)
    assertEquals(1, recordDao.records.single().durationMinutes)

    vm.resume()
    advance(60_500)
    assertEquals(1, recordDao.records.size)
    assertEquals(2, recordDao.records.single().durationMinutes)
}

@Test
fun abandonKeepsUncompletedRecord() {
    val vm = newVm(); runCurrent()
    vm.start()
    advance(60_500)

    vm.requestAbandon()
    vm.confirmAbandon()

    assertEquals(1, recordDao.records.size)
    assertEquals(1, recordDao.records.single().durationMinutes)
    assertFalse(recordDao.records.single().completed)
    assertTrue(treeDao.trees.isEmpty())
    assertEquals(vm.uiState.value.totalSeconds, vm.uiState.value.remainingSeconds)
}

@Test
fun finishMarksCompletedAndPlantsExactlyOneTree() {
    val vm = newVm(); runCurrent()
    vm.applyCustomSeconds(60)
    vm.start()
    advance(60_500)

    assertEquals(1, recordDao.records.size)
    assertTrue(recordDao.records.single().completed)
    assertEquals(1, recordDao.records.single().durationMinutes)
    assertEquals(1, treeDao.trees.size)
    assertTrue(vm.uiState.value.showFinishDialog)

    advance(120_000)
    assertEquals(1, treeDao.trees.size)
}

@Test
fun finishUnderOneMinuteCountsOneMinute() {
    val vm = newVm(); runCurrent()
    vm.applyCustomSeconds(5)
    vm.start()
    advance(5_500)

    assertEquals(1, recordDao.records.single().durationMinutes)
    assertTrue(recordDao.records.single().completed)
    assertEquals(1, treeDao.trees.size)
}

@Test
fun sessionStaysOnStartDayAcrossMidnight() {
    val vm = newVm(); runCurrent()
    vm.start()
    advance(60_500)

    day = 201L
    now += 60_000
    advance(60_500)

    assertEquals(1, recordDao.records.size)
    assertEquals(200L, recordDao.records.single().date)
    assertEquals(2, recordDao.records.single().durationMinutes)
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.feature.timer.TimerViewModelTest"`
Expected: 新用例失败（无记录 / 完成仍为 false 等）。

- [ ] **Step 3: 实现逐分钟写入与完成**

`TimerViewModel` 新增会话字段：

```kotlin
private var currentRecordId: Long? = null
private var recordedMinutes: Int = 0
private var sessionStartMillis: Long? = null
private var sessionEpochDay: Long? = null
private var sessionTaskId: Long? = null
private var sessionTaskTitle: String? = null
```

tick 循环在每次递减并更新 `remainingSeconds` 后调用 `persistProgressIfNeeded()`（在同一个 tick 协程内串行执行，不另起协程）：

```kotlin
private suspend fun persistProgressIfNeeded() {
    val state = _uiState.value
    val fullMinutes = state.elapsedSeconds / 60
    if (fullMinutes <= recordedMinutes) return
    val startMillis = sessionStartMillis ?: return
    val epochDay = sessionEpochDay ?: return
    val id = currentRecordId
    currentRecordId = if (id == null) {
        focusRepository.recordFocus(
            userId, sessionTaskId, sessionTaskTitle, fullMinutes, startMillis, epochDay,
            completed = false
        )
    } else {
        focusRepository.updateFocusProgress(userId, id, fullMinutes, false)
        id
    }
    recordedMinutes = fullMinutes
}
```

`onCountdownFinished()` 改为 `private suspend fun`，在 tick 协程里直接调用：

```kotlin
val finalMinutes = maxOf(1, state.elapsedSeconds / 60)
val startMillis = sessionStartMillis ?: (nowMillis() - state.totalSeconds * 1000L)
val epochDay = sessionEpochDay ?: todayEpochDay()
val id = currentRecordId
if (id == null) {
    focusRepository.recordFocus(
        userId, sessionTaskId ?: state.selectedTaskId,
        sessionTaskTitle ?: state.selectedTaskTitle,
        finalMinutes, startMillis, epochDay, completed = true
    )
} else {
    focusRepository.updateFocusProgress(userId, id, finalMinutes, true)
}
focusRepository.plantTree(
    userId, sessionTaskTitle ?: state.selectedTaskTitle, finalMinutes, epochDay
)
clearSession()
_uiState.update { it.copy(showFinishDialog = true) }
```

`clearSession()` 置空 `currentRecordId/recordedMinutes/sessionStartMillis/sessionEpochDay/sessionTaskId/sessionTaskTitle`。`reset()`（放弃/关闭完成框）调用 `clearSession()`，记录本身不动。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.feature.timer.TimerViewModelTest"`
Expected: `BUILD SUCCESSFUL`，14 个测试通过。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/example/finalwork/feature/timer/TimerViewModel.kt \
  app/src/test/java/com/example/finalwork/feature/timer/TimerViewModelTest.kt
git commit -m "feat(timer): 每满一分钟累计专注，放弃保留分钟

Co-Authored-By: Claude Code <noreply@anthropic.com>"
```

---

### Task 8: 计时页暂停放弃与选择器禁用

**Files:**
- Modify: `app/src/main/java/com/example/finalwork/feature/timer/TimerScreen.kt:80-113,215-260`
- Modify: `app/src/main/java/com/example/finalwork/feature/timer/TimerTaskSelector.kt:36-77`

**Interfaces:**
- Consumes: Task 6 的 `TimerUiState.hasProgress` 与暂停放弃行为。

- [ ] **Step 1: 改选择器与预设禁用条件**

- `TimerTaskSelector` 签名加 `enabled: Boolean = true`，两个分支的 `FilterChip` 都传 `enabled = enabled`。
- `TimerScreen` 调用处传 `enabled = !state.isRunning && !state.hasProgress`。
- `PresetSelector` 调用处 `enabled` 改为 `!state.isRunning && !state.hasProgress`。

- [ ] **Step 2: 暂停态提供「继续 + 放弃」**

`ControlButtons` 的 `else` 分支拆成两段：
- `isPaused == true`：`Row` 内 `Button(onClick = onResume, Modifier.weight(1f).height(52.dp))` 显示播放图标 + `"继续专注"`；`TextButton(onClick = onAbandon, Modifier.weight(1f).height(52.dp))` 显示红色 `"放弃"`。
- `isPaused == false`：保持原来的全宽 `"开始专注"` `Button`。

- [ ] **Step 3: 构建验证**

Run: `./gradlew :app:assembleDebug`
Expected: `BUILD SUCCESSFUL`。

- [ ] **Step 4: 提交**

```bash
git add app/src/main/java/com/example/finalwork/feature/timer/TimerScreen.kt \
  app/src/main/java/com/example/finalwork/feature/timer/TimerTaskSelector.kt
git commit -m "feat(timer): 暂停时可放弃，进行中禁用任务与时长切换

Co-Authored-By: Claude Code <noreply@anthropic.com>"
```

---

### Task 9: 统计口径改为全部记录

**Files:**
- Modify: `app/src/main/java/com/example/finalwork/feature/stats/StatsViewModel.kt:86-118`
- Modify: `app/src/main/java/com/example/finalwork/feature/profile/ProfileViewModel.kt:91-105`
- Test: `app/src/test/java/com/example/finalwork/feature/stats/StatsViewModelTest.kt`

**Interfaces:**
- Consumes: Task 5 的 `FakeRecordDao(initial)` 与 `FakeTreeDao(count)`。

- [ ] **Step 1: 写失败测试**

```kotlin
package com.example.finalwork.feature.stats

import com.example.finalwork.core.data.DateUtils
import com.example.finalwork.core.data.entity.FocusRecordEntity
import com.example.finalwork.core.data.repo.FocusRepository
import com.example.finalwork.testing.FakeRecordDao
import com.example.finalwork.testing.FakeTreeDao
import com.example.finalwork.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class StatsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun partialRecordsCountTowardTotalsAndWeek() {
        val today = DateUtils.todayEpochDay()
        val dao = FakeRecordDao(
            listOf(
                FocusRecordEntity(ownerId = 1L, startTimeMillis = 0, durationMinutes = 10, date = today, completed = true),
                FocusRecordEntity(ownerId = 1L, startTimeMillis = 0, durationMinutes = 5, date = today, completed = false)
            )
        )
        val vm = StatsViewModel(1L, FocusRepository(dao, FakeTreeDao(count = 2)))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        assertEquals(15, vm.uiState.value.totalMinutes)
        assertEquals(15, vm.uiState.value.week.first { it.date == LocalDate.now() }.minutes)
        assertEquals(2, vm.uiState.value.totalTrees)
    }
}
```

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.feature.stats.StatsViewModelTest"`
Expected: `expected:<15> but was:<10>`。

- [ ] **Step 3: 修改统计过滤与注释**

`StatsViewModel.compute`：

```kotlin
val counted = records.filter { it.durationMinutes > 0 }
val minutesByDay: Map<Long, Int> = counted
    .groupBy { it.date }
    .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }
// totalMinutes = counted.sumOf { it.durationMinutes }
```

同步更新 KDoc：不再写「只统计 completed 记录」，改为「统计全部有分钟数的记录（含暂停/放弃的部分专注）；种树数仍只随完成增加」。

`ProfileViewModel.applyRecords` 同样把 `records.filter { it.completed }` 改为 `records.filter { it.durationMinutes > 0 }`，后续引用改名（今日、累计、连续打卡）。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.finalwork.feature.stats.StatsViewModelTest"`
Expected: `BUILD SUCCESSFUL`。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/example/finalwork/feature/stats/StatsViewModel.kt \
  app/src/main/java/com/example/finalwork/feature/profile/ProfileViewModel.kt \
  app/src/test/java/com/example/finalwork/feature/stats/StatsViewModelTest.kt
git commit -m "feat(stats): 部分专注计入今日/累计/周图等统计

Co-Authored-By: Claude Code <noreply@anthropic.com>"
```

---

### Task 10: 全量验收与模拟器迁移验证

**Files:** 无新增源码；仅在发现问题时按 TDD 修复。

- [ ] **Step 1: 全量单测**

Run: `./gradlew :app:testDebugUnitTest`
Expected: `BUILD SUCCESSFUL`，既有测试与新增测试全部通过。

- [ ] **Step 2: 构建 APK**

Run: `./gradlew :app:assembleDebug`
Expected: `BUILD SUCCESSFUL`。

- [ ] **Step 3: 覆盖安装验证 v2→v3 迁移**

前置：模拟器里已有旧版本 App 数据（登录账号 `acct_a`，含任务与专注记录）；不要卸载 App。若 `adb` 不在 PATH，使用 `C:/Users/forever alone/AppData/Local/Android/Sdk/platform-tools/adb.exe`。
Run:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am force-stop com.example.finalwork
adb shell am start -n com.example.finalwork/.MainActivity
```
Expected: 应用正常启动，用 `acct_a` 登录后旧任务与旧专注记录仍在（记录页数字与升级前一致）。

- [ ] **Step 4: 端到端手动验收**

逐项对照 spec §14：
1. 添加任务：填描述、开始 09:00、结束 11:00、持续 45 分钟 → 任务卡显示描述与 `09:00–11:00 · 预计 45 分钟`。
2. 点该任务播放 → 计时页从 `45:00` 开始。
3. 专注满 1 分钟后切到记录页 → 今日时长 +1（无需倒计时完成）。
4. 返回计时页暂停 → 出现「继续专注 / 放弃」；点放弃 → 已专注分钟仍保留。
5. 再起一次 1 分钟自定义时长并跑完 → 完成对话框出现、记录标记完成、种树数 +1。
6. 浅色/深色各截图一次，确认新对话框与任务卡无回归。

- [ ] **Step 5: 提交（如有验收修复）**

```bash
git add app
git commit -m "fix: 验收发现的问题

Co-Authored-By: Claude Code <noreply@anthropic.com>"
```

（无修复则跳过提交。）
