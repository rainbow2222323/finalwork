package com.example.finalwork.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.finalwork.core.ui.theme.HeatLevel0
import com.example.finalwork.core.ui.theme.HeatLevel1
import com.example.finalwork.core.ui.theme.HeatLevel2
import com.example.finalwork.core.ui.theme.HeatLevel3
import com.example.finalwork.core.ui.theme.HeatLevel4

/**
 * 日历热力图（近 [StatsViewModel.HEATMAP_WEEKS] 周 = 12 周，每周一行，周一对齐）。
 *
 * 绘制规则：
 * - 每天一个 16.dp 圆角方块（RoundedCornerShape(3.dp)），行/列间距均 4.dp；
 * - 方块颜色由 [heatColor] 按当天专注分钟数分级（0~4 级，颜色取自
 *   core/ui/theme 的 HeatLevel0..4）；
 * - 数据源为 `StatsUiState.heatmap`（List<周>，每周 7 个 [DayStat]），
 *   与 GitHub 主页绿格子样式一致。
 *
 * @param weeks 按周分组的热力图数据，外层 List 为周，内层 List 为该周 7 天
 *
 * 成员 B（犹锐）维护。
 */
@Composable
fun Heatmap(weeks: List<List<DayStat>>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        weeks.forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { day ->
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(heatColor(day.minutes))
                    )
                }
            }
        }
    }
}

/**
 * 热力图图例：左"少" → 右"多"，中间依次排列 HeatLevel0..4 五个色块
 * （12.dp 方块，RoundedCornerShape(2.dp)），与热力图配色一一对应。
 */
@Composable
fun HeatmapLegend() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "少",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        listOf(HeatLevel0, HeatLevel1, HeatLevel2, HeatLevel3, HeatLevel4).forEach { color ->
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
        Text(
            text = "多",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 按专注时长分为 0~4 级，区间与图例色块对应：
 * 0 分钟 → L0 | <30 → L1 | <60 → L2 | <120 → L3 | ≥120 → L4。
 */
private fun heatColor(minutes: Int): Color = when {
    minutes <= 0 -> HeatLevel0
    minutes < 30 -> HeatLevel1
    minutes < 60 -> HeatLevel2
    minutes < 120 -> HeatLevel3
    else -> HeatLevel4
}
