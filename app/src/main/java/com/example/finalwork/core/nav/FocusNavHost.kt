package com.example.finalwork.core.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.finalwork.core.rememberAppContainer
import com.example.finalwork.feature.profile.ProfileScreen
import com.example.finalwork.feature.stats.StatsScreen
import com.example.finalwork.feature.task.TaskScreen
import com.example.finalwork.feature.timer.TimerScreen
import com.example.finalwork.feature.timer.TimerViewModel
import com.example.finalwork.feature.timer.timerViewModelFactory
import com.example.finalwork.feature.weather.CityListScreen
import com.example.finalwork.feature.weather.WeatherDetailScreen
import com.example.finalwork.feature.weather.WeatherScreen

private data class BottomItem(
    val route: String,
    val baseRoute: String,
    val label: String,
    val icon: ImageVector
)

/**
 * 全局导航：底部导航栏 + NavHost。成员 A（张恩鸣）维护。
 * 页面实现分别来自 B（任务/记录）与 C（我的）以及 A 自己（计时）。
 */
@Composable
fun FocusNavHost(
    userId: Long,
    navController: NavHostController = rememberNavController()
) {

    val items = listOf(
        BottomItem(Destinations.TIMER, Destinations.TIMER, "计时", Icons.Filled.PlayArrow),
        BottomItem(Destinations.TASK, Destinations.TASK, "任务", Icons.Filled.List),
        BottomItem(Destinations.STATS, Destinations.STATS, "记录", Icons.Filled.DateRange),
        BottomItem(Destinations.WEATHER, Destinations.WEATHER, "天气", Icons.Filled.LocationOn),
        BottomItem(Destinations.PROFILE, Destinations.PROFILE, "我的", Icons.Filled.Person)
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 底部 tab 与「任务页点播放后回到计时页」共用同一套跳转规则：
    // 只保留 start（计时）为根，其余页面各自保存/恢复状态。
    val switchTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                items.forEach { item ->
                    NavigationBarItem(
                        selected = currentRoute?.startsWith(item.baseRoute) == true,
                        onClick = { switchTab(item.route) },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destinations.TIMER,
            modifier = Modifier.padding(padding)
        ) {
            composable(Destinations.TIMER) {
                TimerScreen(vm = rememberSharedTimerViewModel(navController, userId))
            }
            composable(Destinations.TASK) {
                val timerVm = rememberSharedTimerViewModel(navController, userId)
                TaskScreen(
                    userId = userId,
                    onStartTimer = { id ->
                        timerVm.restoreTask(id)
                        switchTab(Destinations.TIMER)
                    }
                )
            }
            composable(Destinations.STATS) { StatsScreen(userId = userId) }
            composable(Destinations.WEATHER) {
                WeatherScreen(
                    onSelectProvince = { id -> navController.navigate(Destinations.weatherCityRoute(id)) }
                )
            }
            composable(
                route = Destinations.WEATHER_CITY,
                arguments = listOf(
                    navArgument("provinceId") { type = NavType.IntType }
                )
            ) { entry ->
                val provinceId = entry.arguments?.getInt("provinceId") ?: -1
                CityListScreen(
                    provinceId = provinceId,
                    onBack = { navController.popBackStack() },
                    onSelectCity = { code ->
                        navController.navigate(Destinations.weatherDetailRoute(code))
                    }
                )
            }
            composable(
                route = Destinations.WEATHER_DETAIL,
                arguments = listOf(
                    navArgument("cityCode") { type = NavType.StringType }
                )
            ) { entry ->
                val cityCode = entry.arguments?.getString("cityCode").orEmpty()
                WeatherDetailScreen(
                    cityCode = cityCode,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Destinations.PROFILE) { ProfileScreen(userId = userId) }
        }
    }
}

/**
 * 计时会话的共享 ViewModel。
 *
 * 作用域挂在计时页（start destination）的返回栈条目上，任务页点播放与
 * 计时页拿到的是同一个实例：预选任务后切到计时 tab 立即可见，切换底部
 * tab 时计时也不会被销毁。计时页是导航根，该条目常驻，ViewModel 随
 * NavHost 一起释放。
 */
@Composable
private fun rememberSharedTimerViewModel(
    navController: NavHostController,
    userId: Long
): TimerViewModel {
    val container = rememberAppContainer()
    val owner = navController.getBackStackEntry(Destinations.TIMER)
    return viewModel(
        viewModelStoreOwner = owner,
        factory = timerViewModelFactory(container, userId)
    )
}
