package com.mytuin.gardenplanner.platform.network

import com.mytuin.gardenplanner.ui.garden.MapBasemapConfig
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/**
 * Shared OkHttp client root for the entire application.
 *
 * Derived clients created via [OkHttpClient.newBuilder] share the same
 * connection pool, dispatcher, and TLS session cache while customizing
 * per-subsystem timeouts or headers.
 */
object SharedHttpClient {
    private const val WEATHER_CONNECT_TIMEOUT_S = 10L
    private const val WEATHER_READ_TIMEOUT_S = 15L
    private const val WEATHER_CALL_TIMEOUT_S = 20L

    private const val MAP_CONNECT_TIMEOUT_S = 15L
    private const val MAP_READ_TIMEOUT_S = 20L
    private const val MAP_CALL_TIMEOUT_S = 30L

    private const val TILE_CONNECT_TIMEOUT_MS = 8_000L
    private const val TILE_READ_TIMEOUT_MS = 8_000L
    private const val TILE_CALL_TIMEOUT_MS = 16_000L

    val baseClient: OkHttpClient by lazy {
        OkHttpClient.Builder().build()
    }

    val weatherClient: OkHttpClient by lazy {
        baseClient
            .newBuilder()
            .connectTimeout(WEATHER_CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
            .readTimeout(WEATHER_READ_TIMEOUT_S, TimeUnit.SECONDS)
            .callTimeout(WEATHER_CALL_TIMEOUT_S, TimeUnit.SECONDS)
            .build()
    }

    val mapTileClient: OkHttpClient by lazy {
        baseClient
            .newBuilder()
            .connectTimeout(MAP_CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
            .readTimeout(MAP_READ_TIMEOUT_S, TimeUnit.SECONDS)
            .callTimeout(MAP_CALL_TIMEOUT_S, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request =
                    chain
                        .request()
                        .newBuilder()
                        .header("User-Agent", MapBasemapConfig.TILE_USER_AGENT)
                        .build()
                chain.proceed(request)
            }.build()
    }

    val fallbackTileClient: OkHttpClient by lazy {
        baseClient
            .newBuilder()
            .connectTimeout(TILE_CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(TILE_READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(TILE_CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .addInterceptor { chain ->
                val request =
                    chain
                        .request()
                        .newBuilder()
                        .header("User-Agent", MapBasemapConfig.TILE_USER_AGENT)
                        .build()
                chain.proceed(request)
            }.build()
    }
}
