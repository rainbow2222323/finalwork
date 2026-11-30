package com.example.finalwork.core.network

import android.content.Context
import com.android.volley.Request
import com.android.volley.VolleyError
import com.android.volley.toolbox.JsonObjectRequest
import com.example.finalwork.BuildConfig
import org.json.JSONObject

interface AuthApi {
    fun register(
        username: String,
        password: String,
        nickname: String?,
        onResult: (ApiResult<AuthPayload>) -> Unit
    )

    fun login(
        username: String,
        password: String,
        onResult: (ApiResult<AuthPayload>) -> Unit
    )

    fun me(
        token: String,
        onResult: (ApiResult<UserInfo>) -> Unit
    )
}

class VolleyAuthApi(private val context: Context) : AuthApi {

    private val queue = ApiClient.requestQueue(context)
    private val gson = ApiClient.gson

    override fun register(
        username: String,
        password: String,
        nickname: String?,
        onResult: (ApiResult<AuthPayload>) -> Unit
    ) {
        val body = JSONObject().apply {
            put("username", username)
            put("password", password)
            if (!nickname.isNullOrBlank()) put("nickname", nickname)
        }
        val request = JsonObjectRequest(
            Request.Method.POST,
            "${BuildConfig.API_BASE_URL}api/auth/register",
            body,
            { response -> onResult(ApiResult.Success(gson.fromJson(response.toString(), AuthPayload::class.java))) },
            { error -> onResult(parseError(error)) }
        )
        queue.add(request)
    }

    override fun login(
        username: String,
        password: String,
        onResult: (ApiResult<AuthPayload>) -> Unit
    ) {
        val body = JSONObject().apply {
            put("username", username)
            put("password", password)
        }
        val request = JsonObjectRequest(
            Request.Method.POST,
            "${BuildConfig.API_BASE_URL}api/auth/login",
            body,
            { response -> onResult(ApiResult.Success(gson.fromJson(response.toString(), AuthPayload::class.java))) },
            { error -> onResult(parseError(error)) }
        )
        queue.add(request)
    }

    override fun me(
        token: String,
        onResult: (ApiResult<UserInfo>) -> Unit
    ) {
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            "${BuildConfig.API_BASE_URL}api/auth/me",
            null,
            { response -> onResult(ApiResult.Success(gson.fromJson(response.toString(), UserInfo::class.java))) },
            { error -> onResult(parseError(error)) }
        ) {
            override fun getHeaders(): MutableMap<String, String> =
                mutableMapOf("Authorization" to "Bearer $token")
        }
        queue.add(request)
    }

    private fun <T> parseError(error: VolleyError): ApiResult<T> {
        val response = error.networkResponse
            ?: return ApiResult.NetworkError("网络连接失败，请稍后重试")
        val raw = response.data?.toString(Charsets.UTF_8)
        val body = raw?.let {
            runCatching { gson.fromJson(it, ApiErrorBody::class.java) }.getOrNull()
        }
        return if (body != null && body.code != 0) {
            ApiResult.ApiError(body.code, body.message)
        } else {
            ApiResult.ApiError(response.statusCode, "请求失败（${response.statusCode}）")
        }
    }
}
