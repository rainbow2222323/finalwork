package com.example.finalwork.core.nav

/**
 * 全局路由常量。成员 A（张恩鸣）维护。
 *
 * 说明：计时页只有一条路由；任务页点播放不新增导航条目，而是把任务
 * 预选进共享的计时 ViewModel 后切到计时 tab，避免任务 tab 的返回栈
 * 里残留计时页、导致「任务」tab 无法回到任务列表。
 */
object Destinations {

    const val TIMER = "timer"
    const val TASK = "task"
    const val STATS = "stats"
    const val WEATHER = "weather"
    const val PROFILE = "profile"

    // 天气（联网功能，沿用实验八）：省 / 直辖市 -> 城市 / 区县 -> 天气详情
    const val WEATHER_CITY = "weather/city/{provinceId}"
    const val WEATHER_DETAIL = "weather/detail/{cityCode}"

    fun weatherCityRoute(provinceId: Int): String = "weather/city/$provinceId"

    fun weatherDetailRoute(cityCode: String): String = "weather/detail/$cityCode"
}
