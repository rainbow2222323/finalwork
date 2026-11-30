package com.example.finalwork.core.network

import android.content.Context
import com.android.volley.RequestQueue
import com.android.volley.toolbox.Volley
import com.google.gson.Gson
import com.google.gson.GsonBuilder

object ApiClient {

    val gson: Gson = GsonBuilder().create()

    @Volatile
    private var queue: RequestQueue? = null

    fun requestQueue(context: Context): RequestQueue =
        queue ?: synchronized(this) {
            queue ?: Volley.newRequestQueue(context.applicationContext).also { queue = it }
        }
}
