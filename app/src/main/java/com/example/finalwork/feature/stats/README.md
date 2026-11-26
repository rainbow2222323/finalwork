# 记录页（feature/stats）

负责人：犹锐（2024110544）

## 功能

- 顶部统计卡片：累计专注时长、种树数量、连续打卡天数
- 本周专注时长柱状图（近 7 天，`Canvas` 绘制圆角柱）
- 日历热力图（近 12 周，周一对齐，按专注时长分 0~4 级着色）+ “少 → 多”图例
- 最佳的一天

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
