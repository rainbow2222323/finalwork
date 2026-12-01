package com.example.finalwork.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.finalwork.core.data.DateUtils

/**
 * 记录页顶部统计卡片行：累计专注 / 种树 / 连续打卡，三张等宽卡片横排。
 *
 * 布局说明：
 * - [Row] 内三张卡片各占 weight(1f)，等宽分布，间距 12.dp；
 * - 数值用 headlineMedium 加粗，标签用 labelLarge 置灰（onSurfaceVariant）；
 * - 数值来源均由 StatsViewModel 聚合（见 [StatsUiState]）：
 *     · 累计专注 = `DateUtils.formatDuration(state.totalMinutes)`，只统计 completed 记录；
 *     · 种树（棵）= `state.totalTrees`，完成一次专注种一棵树；
 *     · 连续打卡（天）= `state.streak`，今天没记录则从昨天往前回溯。
 *
 * @param state 记录页 UI 状态（StatsViewModel.uiState）
 *
 * 成员 B（犹锐）维护。
 */
@Composable
fun SummaryRow(state: StatsUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SummaryCard(
            modifier = Modifier.weight(1f),
            value = DateUtils.formatDuration(state.totalMinutes),
            label = "累计专注"
        )
        SummaryCard(
            modifier = Modifier.weight(1f),
            value = "${state.totalTrees}",
            label = "种树（棵）"
        )
        SummaryCard(
            modifier = Modifier.weight(1f),
            value = "${state.streak}",
            label = "连续打卡（天）"
        )
    }
}

/**
 * 单张统计卡片：上方大号数值 + 下方灰色标签，垂直居中。
 * 私有组件，仅由 [SummaryRow] 使用。
 *
 * @param modifier 外部布局约束（调用处传 weight）
 * @param value    数值文本（如 "1h 25m"、"8"、"3"）
 * @param label    标签文本（如 "累计专注"）
 */
@Composable
private fun SummaryCard(modifier: Modifier, value: String, label: String) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
