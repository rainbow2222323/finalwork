package com.example.finalwork.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.finalwork.core.data.DateUtils
import com.example.finalwork.core.rememberAppContainer

/**
 * 记录页：日历热力图 + 本周专注时长柱状图 + 统计卡片。
 *
 * 页面结构（Scaffold + 可滚动 Column，块间距 16.dp，从上到下）：
 * 1. TopAppBar —— 标题"专注记录"，primaryContainer 配色；
 * 2. [SummaryRow] —— 累计专注 / 种树 / 连续打卡三张统计卡片；
 * 3. 周柱状图卡片 —— [WeekBarChart] 绘制本周 7 天，下方"一"~"日"星期标签
 *    与柱子等宽对齐（各占 weight(1f)）；
 * 4. 热力图卡片 —— [Heatmap] 近 12 周日历热力图 + [HeatmapLegend] 图例，
 *    有最佳记录时追加"最佳的一天：X月X日 · 时长"高亮文案。
 *
 * 数据流：[statsViewModelFactory] 从 [rememberAppContainer] 取依赖构造
 * StatsViewModel，uiState 经 collectAsStateWithLifecycle 订阅，
 * 专注记录或种树数变化时整页自动重算刷新。
 *
 * 成员 B（犹锐）维护。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen() {

    val container = rememberAppContainer()
    val vm: StatsViewModel = viewModel(factory = statsViewModelFactory(container))
    val state by vm.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("专注记录") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SummaryRow(state)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("本周专注时长", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    WeekBarChart(state.week)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        val labels = listOf("一", "二", "三", "四", "五", "六", "日")
                        labels.forEach { label ->
                            Text(
                                text = label,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("近 12 周热力图", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    Heatmap(state.heatmap)
                    Spacer(Modifier.height(12.dp))
                    HeatmapLegend()
                    if (state.bestDay != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "最佳的一天：${state.bestDay!!.date.monthValue}月${state.bestDay!!.date.dayOfMonth}日" +
                                " · ${DateUtils.formatDuration(state.bestDay!!.minutes)}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
