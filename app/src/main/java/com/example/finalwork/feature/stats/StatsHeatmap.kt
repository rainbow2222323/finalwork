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
 * 日历热力图（近 12 周，周一对齐）与图例。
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

/** 按专注时长分为 0~4 级。 */
private fun heatColor(minutes: Int): Color = when {
    minutes <= 0 -> HeatLevel0
    minutes < 30 -> HeatLevel1
    minutes < 60 -> HeatLevel2
    minutes < 120 -> HeatLevel3
    else -> HeatLevel4
}
