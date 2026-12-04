# 记录页（feature/stats）

负责人：犹锐（2024110544）

> 本模块为"专注森林"App 的记录统计模块：聚合 Room 中的专注记录
> （FocusRecordEntity）与种树数量，展示统计卡片、本周柱状图与
> 近 12 周日历热力图。数据由 `StatsViewModel` 的 combine 流驱动，
> 任一数据源变化时全部统计量自动重算。

## 功能

- 顶部统计卡片：累计专注时长、种树数量、连续打卡天数
- 本周专注时长柱状图（近 7 天，`Canvas` 绘制圆角柱）
- 日历热力图（近 12 周，周一对齐，按专注时长分 0~4 级着色）+ “少 → 多”图例
- 最佳的一天

## 架构（单向数据流）

```
StatsScreen（Composable，可滚动 Column）
   │  viewModel(factory = statsViewModelFactory(container))
   ▼
StatsViewModel（StateFlow<StatsUiState>）
   │  combine(observeRecords, observeTreeCount) → compute()
   ▼
FocusRepository（core/data/repo，Room DAO 封装）
   │
   ▼
FocusRecordEntity / TreeEntity（core/data/entity，Room 表）
```

UI 渲染按 UiState 分块：`SummaryRow(state)` 统计卡片、
`WeekBarChart(state.week)` 周柱状图、`Heatmap(state.heatmap)` 热力图，
全部为无状态 Composable，便于复用与测试。

## 文件

| 文件 | 说明 |
| --- | --- |
| `StatsViewModel.kt` | `StatsUiState` / `DayStat`，聚合专注记录与种树数量，`statsViewModelFactory` |
| `StatsScreen.kt` | 页面组装 |
| `StatsCard.kt` | 顶部三张统计卡片 |
| `StatsBarChart.kt` | 本周柱状图 |
| `StatsHeatmap.kt` | 热力图与图例、颜色分级 |

## 数据来源

```kotlin
combine(repository.observeRecords(), repository.observeTreeCount()) { records, trees -> ... }
```

连续打卡：以今天为终点，今天无记录则从昨天往前数连续有记录的天数。

## 统计口径

| 指标 | 计算方式 |
| --- | --- |
| 累计专注 | 只统计 `completed == true` 的记录时长之和 |
| 种树（棵） | `observeTreeCount()`，完成一次专注种一棵树 |
| 连续打卡 | 今天有记录从今天起算，否则从昨天回溯，遇到断档停止 |
| 最佳的一天 | 按天聚合分钟数的最大值（`maxByOrNull`） |
| 热力图分级 | 0 / <30 / <60 / <120 / ≥120 分钟 → HeatLevel0~4 |

## 与其他模块的协作

| 模块 | 协作方式 |
| --- | --- |
| `feature/timer` | 计时完成写入 FocusRecord，本模块实时聚合展示 |
| `core/data` | 共享 FocusRepository / DateUtils（currentWeek、recentWeeks） |
| `core/ui/theme` | 热力图 HeatLevel0~4 色板 |
| `core/nav` | 注册记录页路由 |
