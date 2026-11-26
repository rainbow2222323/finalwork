package com.example.finalwork.feature.weather

import com.google.gson.annotations.SerializedName

/**
 * 天气接口 http://t.weather.itboy.net/api/weather/city/{cityCode} 的返回结构。
 * 与实验八保持一致。
 */
data class WeatherResponse(
    @SerializedName("message") val message: String? = null,
    @SerializedName("status") val status: Int = 0,
    @SerializedName("date") val date: String? = null,
    @SerializedName("time") val time: String? = null,
    @SerializedName("cityInfo") val cityInfo: CityInfo? = null,
    @SerializedName("data") val data: WeatherData? = null
)

data class CityInfo(
    @SerializedName("city") val city: String? = null,
    @SerializedName("citykey") val cityKey: String? = null,
    @SerializedName("parent") val parent: String? = null,
    @SerializedName("updateTime") val updateTime: String? = null
)

data class WeatherData(
    @SerializedName("shidu") val shidu: String? = null,
    @SerializedName("pm25") val pm25: Any? = null,
    @SerializedName("pm10") val pm10: Any? = null,
    @SerializedName("quality") val quality: String? = null,
    @SerializedName("wendu") val wendu: String? = null,
    @SerializedName("ganmao") val ganmao: String? = null,
    @SerializedName("forecast") val forecast: List<ForecastItem> = emptyList(),
    @SerializedName("yesterday") val yesterday: ForecastItem? = null
)

data class ForecastItem(
    @SerializedName("date") val date: String? = null,
    @SerializedName("high") val high: String? = null,
    @SerializedName("low") val low: String? = null,
    @SerializedName("ymd") val ymd: String? = null,
    @SerializedName("week") val week: String? = null,
    @SerializedName("sunrise") val sunrise: String? = null,
    @SerializedName("sunset") val sunset: String? = null,
    @SerializedName("aqi") val aqi: Any? = null,
    @SerializedName("fx") val fx: String? = null,
    @SerializedName("fl") val fl: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("notice") val notice: String? = null
)
