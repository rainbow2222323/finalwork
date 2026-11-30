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
