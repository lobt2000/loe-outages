package ua.loe.outages.data.api

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import ua.loe.outages.BuildConfig
import java.util.concurrent.TimeUnit

object NetworkModule {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
                }
            }
            .build()
    }

    private fun retrofit(baseUrl: String): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    val addressApi: LoeAddressApi by lazy {
        retrofit("https://power-api.loe.lviv.ua/api/").create(LoeAddressApi::class.java)
    }

    val scheduleApi: LoeScheduleApi by lazy {
        retrofit("https://api.loe.lviv.ua/api/").create(LoeScheduleApi::class.java)
    }

    /** Changes every minute so close refreshes are less likely to share a stale CDN edge. */
    fun cacheBustParam(): Long = System.currentTimeMillis() / 1000L / 60L
}
