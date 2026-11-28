package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.ApiErrorResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class DynamicBackendClient {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                    }
                )
            }
        }
        .build()

    @Volatile
    private var cachedUrl: String? = null

    @Volatile
    private var cachedService: SagenApiService? = null

    fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            "Backend URL must start with http:// or https://"
        }
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    fun getService(rawBaseUrl: String): SagenApiService {
        val normalized = normalizeBaseUrl(rawBaseUrl)
        val existing = cachedService
        if (existing != null && cachedUrl == normalized) {
            return existing
        }
        return synchronized(this) {
            val doubleCheck = cachedService
            if (doubleCheck != null && cachedUrl == normalized) {
                doubleCheck
            } else {
                val retrofit = Retrofit.Builder()
                    .baseUrl(normalized)
                    .client(okHttpClient)
                    .addConverterFactory(MoshiConverterFactory.create(moshi))
                    .build()
                retrofit.create(SagenApiService::class.java).also {
                    cachedUrl = normalized
                    cachedService = it
                }
            }
        }
    }

    fun resolveVideoUrl(rawBaseUrl: String, relativeOrAbsoluteUrl: String?, jobId: String): String {
        val base = rawBaseUrl.trim().trimEnd('/')
        if (relativeOrAbsoluteUrl.isNullOrBlank()) {
            return "$base/video/$jobId"
        }
        return if (relativeOrAbsoluteUrl.startsWith("http://") || relativeOrAbsoluteUrl.startsWith("https://")) {
            relativeOrAbsoluteUrl
        } else {
            val path = if (relativeOrAbsoluteUrl.startsWith("/")) relativeOrAbsoluteUrl else "/$relativeOrAbsoluteUrl"
            "$base$path"
        }
    }

    fun translateError(throwable: Throwable, baseUrl: String): String {
        return when (throwable) {
            is HttpException -> {
                val errorBody = throwable.response()?.errorBody()?.string()
                val detail = parseDetail(errorBody)
                when (throwable.code()) {
                    503 -> detail ?: "Backend is online, but no open-source AI video model is loaded."
                    400, 422 -> detail ?: "Invalid generation parameters (HTTP ${throwable.code()})."
                    404 -> detail ?: "Requested video job was not found on the backend."
                    else -> detail ?: "Backend server error (HTTP ${throwable.code()})."
                }
            }
            is ConnectException -> "Cannot reach FastAPI backend at $baseUrl. Start the Python server or update the URL in Settings."
            is UnknownHostException -> "Host could not be resolved for $baseUrl. Check your network or Backend URL in Settings."
            is SocketTimeoutException -> "Connection to $baseUrl timed out. Verify your FastAPI server is running."
            is IllegalArgumentException -> throwable.message ?: "Invalid backend URL."
            is IOException -> throwable.message ?: "Network I/O error contacting backend."
            else -> throwable.message ?: "Unexpected generation error."
        }
    }

    private fun parseDetail(rawJson: String?): String? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching {
            moshi.adapter(ApiErrorResponse::class.java).fromJson(rawJson)?.detail
        }.getOrNull()
    }
}
