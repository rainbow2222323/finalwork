package com.example.finalwork.feature.weather

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.example.finalwork.R
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.Executors

/**
 * 城市数据仓库（沿用实验八）。
 *
 * 在后台线程中读取 res/raw/citycode.json 并用 Gson 解析，
 * 结果通过主线程 Handler 回调，避免阻塞 UI 线程；内存中缓存一份。
 */
object CityRepository {

    private val gson = Gson()
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var cache: List<CityItem>? = null

    /** 异步加载全部城市数据（带内存缓存）。 */
    fun load(context: Context, callback: (List<CityItem>) -> Unit) {
        cache?.let {
            callback(it)
            return
        }
        val appContext = context.applicationContext
        executor.execute {
            val result = readFromRaw(appContext)
            cache = result
            mainHandler.post { callback(result) }
        }
    }

    /** 同步获取已缓存的数据，未加载完成时返回 null。 */
    fun cached(): List<CityItem>? = cache

    /** 一级列表：省份 / 直辖市。 */
    fun provinces(all: List<CityItem>): List<CityItem> = all.filter { it.pid == 0 }

    /** 某省份下的城市 / 区县。 */
    fun childrenOf(all: List<CityItem>, parentId: Int): List<CityItem> =
        all.filter { it.pid == parentId }

    private fun readFromRaw(context: Context): List<CityItem> {
        return try {
            context.resources.openRawResource(R.raw.citycode).use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                    val text = reader.readText()
                    val type = object : TypeToken<List<CityItem>>() {}.type
                    gson.fromJson(text, type) ?: emptyList()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}
