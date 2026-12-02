package com.example.data.remote

import com.example.data.remote.dto.ErrorResponse
import com.example.security.SecureKeyManager
import com.squareup.moshi.Moshi
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class NetworkClientProvider(
    private val keyManager: SecureKeyManager,
) {
    val moshi: Moshi = Moshi.Builder().build()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .addInterceptor(DynamicBaseUrlInterceptor(keyManager))
        .addInterceptor(AuthTokenInterceptor(keyManager))
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    val apiService: IrcApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://placeholder.irc-chat.invalid/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(IrcApiService::class.java)
    }

    fun normalizeHttpBaseUrl(rawUrl: String): okhttp3.HttpUrl {
        val cleaned = rawUrl.trim().trimEnd('/')
        val normalized = when {
            cleaned.startsWith("wss://", ignoreCase = true) -> "https://" + cleaned.substring(6)
            cleaned.startsWith("ws://", ignoreCase = true) -> "http://" + cleaned.substring(5)
            else -> cleaned
        }
        return normalized.toHttpUrlOrNull()
            ?: "https://irm-chat-edge.irm-chat.workers.dev".toHttpUrlOrNull()!!
    }

    fun buildWebSocketHttpUrl(token: String): okhttp3.HttpUrl {
        val httpBase = normalizeHttpBaseUrl(keyManager.getServerUrl())
        return httpBase.newBuilder()
            .addPathSegment("ws")
            .addQueryParameter("token", token)
            .build()
    }

    fun buildWebSocketUrl(token: String): String {
        val httpUrl = buildWebSocketHttpUrl(token).toString()
        return when {
            httpUrl.startsWith("https://") -> "wss://" + httpUrl.substring(8)
            httpUrl.startsWith("http://") -> "ws://" + httpUrl.substring(7)
            else -> httpUrl
        }
    }

    fun extractErrorMessage(throwable: Throwable): String {
        if (throwable is HttpException) {
            val raw = throwable.response()?.errorBody()?.string()
            if (!raw.isNullOrBlank()) {
                val parsed = runCatching {
                    moshi.adapter(ErrorResponse::class.java).fromJson(raw)
                }.getOrNull()
                if (!parsed?.error.isNullOrBlank()) {
                    return parsed!!.error!!
                }
            }
            return "Erro HTTP ${throwable.code()}"
        }
        return throwable.localizedMessage ?: "Falha de comunicação com o servidor"
    }

    private class DynamicBaseUrlInterceptor(
        private val keyManager: SecureKeyManager,
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
            val original = chain.request()
            val targetBase = normalizeBaseOrNull(keyManager.getServerUrl())
                ?: return chain.proceed(original)

            val newUrl = original.url.newBuilder()
                .scheme(targetBase.scheme)
                .host(targetBase.host)
                .port(targetBase.port)
                .build()

            val updated = original.newBuilder().url(newUrl).build()
            return chain.proceed(updated)
        }

        private fun normalizeBaseOrNull(rawUrl: String): okhttp3.HttpUrl? {
            val cleaned = rawUrl.trim().trimEnd('/')
            val normalized = when {
                cleaned.startsWith("wss://", ignoreCase = true) -> "https://" + cleaned.substring(6)
                cleaned.startsWith("ws://", ignoreCase = true) -> "http://" + cleaned.substring(5)
                else -> cleaned
            }
            return normalized.toHttpUrlOrNull()
        }
    }

    private class AuthTokenInterceptor(
        private val keyManager: SecureKeyManager,
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
            val original = chain.request()
            val token = keyManager.getToken()
            val request = if (!token.isNullOrBlank() && original.header("Authorization") == null) {
                original.newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            } else {
                original
            }
            return chain.proceed(request)
        }
    }
}
