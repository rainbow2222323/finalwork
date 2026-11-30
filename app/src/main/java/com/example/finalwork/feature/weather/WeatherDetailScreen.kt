package com.example.finalwork.feature.weather

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * 天气详情页：用 Volley 请求接口、Gson 解析后展示当前天气与未来预报。
 * 交互与数据结构沿用实验八。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherDetailScreen(cityCode: String, onBack: () -> Unit) {

    val context = LocalContext.current
    val vm: WeatherViewModel = viewModel(
        factory = weatherViewModelFactory(context.applicationContext as Application)
    )
    val state by vm.detail.collectAsStateWithLifecycle()

    LaunchedEffect(cityCode) { vm.loadWeather(cityCode) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.cityName.ifBlank { "天气详情" }) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )

                state.error || state.response == null -> Text(
                    text = "网络请求失败，请稍后重试",
                    modifier = Modifier.align(Alignment.Center),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                else -> WeatherContent(state.response!!)
            }
        }
    }
}

@Composable
private fun WeatherContent(response: WeatherResponse) {
    val info = response.cityInfo
    val data = response.data ?: return
    val today = data.forecast.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = info?.city ?: "--",
                    style = MaterialTheme.typography.headlineSmall
                )
                info?.parent?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "更新时间 ${info?.updateTime ?: "--"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text(text = weatherEmoji(today?.type), style = MaterialTheme.typography.displayMedium)
                Text(
                    text = "${data.wendu ?: "--"}℃",
                    style = MaterialTheme.typography.displayLarge
                )
                Text(
                    text = today?.type ?: "--",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${today?.low ?: "--"}  ~  ${today?.high ?: "--"}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("空气质量", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    DetailCell("湿度", data.shidu ?: "--", Modifier.weight(1f))
                    DetailCell("空气质量", data.quality ?: "--", Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    DetailCell("PM2.5", data.pm25.toDisplayText(), Modifier.weight(1f))
                    DetailCell("PM10", data.pm10.toDisplayText(), Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "提示：${data.ganmao ?: "--"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("未来预报", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                data.forecast.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.4f)) {
                            Text(
                                text = listOfNotNull(item.ymd, item.week)
                                    .joinToString(" ")
                                    .ifBlank { "--" },
                                style = MaterialTheme.typography.bodyLarge
                            )
                            item.notice?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "${weatherEmoji(item.type)} ${item.type ?: "--"}",
                            modifier = Modifier.weight(1.2f),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "${item.low ?: "--"} ~ ${item.high ?: "--"}",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}

/** 天气现象 -> 表情，纯文本图标，避免引入额外图标库。 */
private fun weatherEmoji(type: String?): String = when {
    type == null -> "🌈"
    type.contains("晴") -> "☀️"
    type.contains("多云") -> "⛅"
    type.contains("阴") -> "☁️"
    type.contains("雷") -> "⛈️"
    type.contains("雪") -> "❄️"
    type.contains("雨") -> "🌧️"
    type.contains("雾") || type.contains("霾") -> "🌫️"
    type.contains("沙") || type.contains("尘") -> "🌪️"
    else -> "🌈"
}

/** 接口里 pm25 / pm10 可能是数字或字符串，统一成可读文本。 */
private fun Any?.toDisplayText(): String = when (this) {
    null -> "--"
    is Number -> {
        val d = toDouble()
        if (d % 1.0 == 0.0) toInt().toString() else d.toString()
    }
    else -> toString()
}
