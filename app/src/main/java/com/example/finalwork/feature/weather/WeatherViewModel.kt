package com.example.finalwork.feature.weather

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 城市目录 UI 状态。 */
data class CatalogUiState(
    val loaded: Boolean = false,
    val provinces: List<CityItem> = emptyList(),
    val all: List<CityItem> = emptyList()
) {
    /** 某省份下可直接查天气的城市 / 区县。 */
    fun childrenOf(provinceId: Int): List<CityItem> =
        all.filter { it.pid == provinceId && it.hasWeatherCode }

    /** 省份显示名。 */
    fun provinceName(provinceId: Int): String =
        all.firstOrNull { it.id == provinceId }?.displayName ?: "天气"
}

/** 天气详情 UI 状态。 */
data class WeatherDetailUiState(
    val loading: Boolean = false,
    val cityName: String = "",
    val response: WeatherResponse? = null,
    val error: Boolean = false
)

/**
 * 天气页逻辑：城市目录加载与天气详情请求。
 * 网络部分沿用实验八（Volley + Gson）。
 */
class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val _catalog = MutableStateFlow(CatalogUiState())
    val catalog: StateFlow<CatalogUiState> = _catalog.asStateFlow()

    private val _detail = MutableStateFlow(WeatherDetailUiState())
    val detail: StateFlow<WeatherDetailUiState> = _detail.asStateFlow()

    /** 加载城市目录（仓库内部有缓存，重复调用开销很小）。 */
    fun loadCatalog() {
        val app = getApplication<Application>()
        CityRepository.load(app) { all ->
            _catalog.update {
                CatalogUiState(loaded = true, provinces = CityRepository.provinces(all), all = all)
            }
        }
    }

    /** 按城市编码请求天气。 */
    fun loadWeather(cityCode: String) {
        if (cityCode.isBlank()) {
            _detail.update { it.copy(error = true) }
            return
        }
        _detail.update { WeatherDetailUiState(loading = true) }
        WeatherApi.fetchWeather(getApplication(), cityCode) { response ->
            if (response == null || response.status != 200 || response.data == null) {
                _detail.update { it.copy(loading = false, error = true) }
            } else {
                _detail.update {
                    it.copy(
                        loading = false,
                        error = false,
                        response = response,
                        cityName = response.cityInfo?.city ?: ""
                    )
                }
            }
        }
    }
}

/** 天气模块 ViewModel 工厂（由页面调用）。 */
fun weatherViewModelFactory(application: Application): ViewModelProvider.Factory = viewModelFactory {
    initializer { WeatherViewModel(application) }
}
