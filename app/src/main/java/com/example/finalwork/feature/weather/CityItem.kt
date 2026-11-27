package com.example.finalwork.feature.weather

import com.google.gson.annotations.SerializedName

/**
 * 城市列表条目，对应 res/raw/citycode.json 中的每一个对象。
 *
 * 数据是三级结构（沿用实验八）：
 *  - pid == 0 且 city_code 非空：直辖市（如北京），其下挂区县
 *  - pid == 0 且 city_code 为空：省份，其下挂地级市
 *  - pid != 0：地级市 / 区县，city_code 非空时可直接查天气
 */
data class CityItem(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("pid") val pid: Int = 0,
    @SerializedName("city_code") val cityCode: String? = null,
    @SerializedName("city_name") val cityName: String? = null,
    @SerializedName("post_code") val postCode: String? = null,
    @SerializedName("area_code") val areaCode: String? = null,
    @SerializedName("ctime") val ctime: String? = null
) {
    /** 是否可以直接查询天气（有城市编码）。 */
    val hasWeatherCode: Boolean get() = !cityCode.isNullOrBlank()

    /** 显示名称，缺失时回退到占位符。 */
    val displayName: String get() = cityName?.takeIf { it.isNotBlank() } ?: "未知"
}
