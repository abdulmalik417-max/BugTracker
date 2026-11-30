/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: RetrofitProvider.kt
 * Purpose: Creates the configured Retrofit client with timeouts and debug-only request logging.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.data.remote

import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Builds the single Retrofit API instance used by the application. */
object RetrofitProvider {
    /** Creates an API instance, enabling HTTP logging only for debug builds. */
    fun create(loggingEnabled: Boolean): IssueApi {
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
        }

        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .apply {
                if (loggingEnabled) {
                    val logging = HttpLoggingInterceptor()
                    logging.level = HttpLoggingInterceptor.Level.BASIC
                    addInterceptor(logging)
                }
            }
            .build()

        return Retrofit.Builder()
            .baseUrl(ApiConfig.BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(IssueApi::class.java)
    }
}
