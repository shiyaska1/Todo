package com.quicknet.mytodo.data

import android.content.Context
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Builds (and rebuilds, if the user changes the server address in
 * Settings) the Retrofit client used everywhere in the app.
 */
object ApiClient {
    @Volatile private var cachedBaseUrl: String? = null
    @Volatile private var cachedApi: TodoApi? = null

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    /** Returns null if the server address hasn't been configured yet. */
    fun get(context: Context): TodoApi? {
        val baseUrl = Prefs.getApiBaseUrl(context)
        if (baseUrl.isEmpty()) return null

        val existing = cachedApi
        if (existing != null && cachedBaseUrl == baseUrl) return existing

        val api = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TodoApi::class.java)

        cachedApi = api
        cachedBaseUrl = baseUrl
        return api
    }
}
