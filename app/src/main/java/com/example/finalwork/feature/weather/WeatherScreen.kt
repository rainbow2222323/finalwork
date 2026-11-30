package com.example.finalwork.feature.weather

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * 天气页一级列表：省份 / 直辖市。
 * 数据来自本地 res/raw/citycode.json（沿用实验八）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(onSelectProvince: (Int) -> Unit) {

    val context = LocalContext.current
    val vm: WeatherViewModel = viewModel(
        factory = weatherViewModelFactory(context.applicationContext as Application)
    )
    val catalog by vm.catalog.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.loadCatalog() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("天气") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        if (!catalog.loaded) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(catalog.provinces, key = { it.id }) { province ->
                    ListItem(
                        headlineContent = { Text(province.displayName) },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        },
                        modifier = Modifier.clickable { onSelectProvince(province.id) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
