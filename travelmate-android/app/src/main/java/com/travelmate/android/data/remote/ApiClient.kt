package com.travelmate.android.data.remote

import com.travelmate.android.data.local.SessionManager
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    fun extractErrorMessage(throwable: Throwable, fallback: String = "Lỗi kết nối máy chủ"): String {
        if (throwable is HttpException) {
            val raw = throwable.response()?.errorBody()?.string()
            if (!raw.isNullOrBlank()) {
                runCatching {
                    val obj = JSONObject(raw)
                    val msg = obj.optString("message")
                    if (msg.isNotBlank()) return msg
                }
            }
            return "Lỗi HTTP ${throwable.code()}"
        }
        return throwable.message ?: fallback
    }

    fun resolveImageUrl(sessionManager: SessionManager, path: String?): String? {
        if (path.isNullOrBlank()) return null
        if (path.startsWith("http://") || path.startsWith("https://")) return path
        val base = sessionManager.getServerUrl()
        val clean = if (path.startsWith("/")) path.substring(1) else path
        return base + clean
    }

    fun create(sessionManager: SessionManager): TravelMateApi {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val reqBuilder = chain.request().newBuilder()
                sessionManager.getToken()?.let { token ->
                    reqBuilder.addHeader("Authorization", "Bearer $token")
                }
                chain.proceed(reqBuilder.build())
            }
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(sessionManager.getServerUrl())
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TravelMateApi::class.java)
    }
}
