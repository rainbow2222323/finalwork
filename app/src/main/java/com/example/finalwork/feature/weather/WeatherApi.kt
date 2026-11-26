package com.example.finalwork.feature.weather

import android.content.Context
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import com.google.gson.Gson

/**
 * 基于 Volley 的天气接口封装，返回结果由 Gson 解析成 [WeatherResponse]。
 * 与实验八保持一致；Volley 回调在主线程执行，可直接刷新 UI。
 */
object WeatherApi {

    private const val BASE_URL = "http://t.weather.itboy.net/api/weather/city/"

    private val gson = Gson()

    @Volatile
    private var queue: RequestQueue? = null

    fun fetchWeather(context: Context, cityCode: String, callback: (WeatherResponse?) -> Unit) {
        val requestQueue = queue ?: Volley.newRequestQueue(context.applicationContext)
            .also { queue = it }

        val request = StringRequest(
            Request.Method.GET,
            BASE_URL + cityCode,
            { response ->
                try {
                    callback(gson.fromJson(response, WeatherResponse::class.java))
                } catch (e: Exception) {
                    e.printStackTrace()
                    callback(null)
                }
            },
            { error ->
                error.printStackTrace()
                callback(null)
            }
        )
        requestQueue.add(request)
    }
}
