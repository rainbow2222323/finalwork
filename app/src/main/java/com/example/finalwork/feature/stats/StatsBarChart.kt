package com.example.finalwork.feature.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

/**
 * 本周专注时长柱状图（Canvas 绘制 7 根圆角柱）。
 *
 * 绘制规则：
 * - 每天占一个等宽 slot，柱宽为 slot 的 50%，水平居中；
 * - 柱高与当天分钟数成正比（最大值撑满画布高），最少保留 4f 像素可见；
 * - 有专注的日期用 primary 实色，无专注的日期用 15% 透明的 primary 占位；
 * - maxMinutes 下限 coerceAtLeast(1) 防止全零周除零。
 *
 * @param week 本周 7 天的统计数据（见 [DayStat]），由 StatsViewModel 计算
 *
 * 成员 B（犹锐）维护。
 */
@Composable
fun WeekBarChart(week: List<DayStat>) {
    val barColor = MaterialTheme.colorScheme.primary
    val emptyColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
    ) {
        if (week.isEmpty()) return@Canvas
        val maxMinutes = (week.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)
        val slot = size.width / week.size
        val barWidth = slot * 0.5f

        week.forEachIndexed { index, day ->
            val barHeight = (size.height * (day.minutes.toFloat() / maxMinutes)).coerceAtLeast(4f)
            val left = index * slot + (slot - barWidth) / 2f
            drawRoundRect(
                color = if (day.minutes > 0) barColor else emptyColor,
                topLeft = Offset(left, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(8f, 8f)
            )
        }
    }
}
