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

    fun extractErrorMessage(throwable: Throwable, fallback: String = "Không thể kết nối máy chủ TravelMate. Vui lòng thử lại."): String {
        if (throwable is HttpException) {
            val raw = throwable.response()?.errorBody()?.string()
            if (!raw.isNullOrBlank()) {
                val extracted = runCatching {
                    val obj = JSONObject(raw)
                    obj.optString("message").trim()
                }.getOrNull()
                if (!extracted.isNullOrBlank()) {
                    return sanitizePublicErrorMessage(extracted, fallback)
                }
            }
            return when (throwable.code()) {
                401 -> "Email hoặc mật khẩu không đúng."
                403 -> "Bạn không có quyền truy cập hoặc tài khoản đang bị khóa."
                404 -> "Không tìm thấy dữ liệu yêu cầu."
                else -> fallback
            }
        }
        return sanitizePublicErrorMessage(throwable.message, fallback)
    }

    fun sanitizePublicErrorMessage(rawMessage: String?, fallback: String): String {
        val cleaned = rawMessage?.trim().orEmpty()
        if (cleaned.isEmpty()) return fallback
        val lower = cleaned.lowercase()
        val leaksNetworkOrAddress = lower.contains("http://") ||
            lower.contains("https://") ||
            lower.contains("failed to connect") ||
            lower.contains("unable to resolve host") ||
            lower.contains("timeout") ||
            lower.contains("timed out") ||
            lower.contains("connection refused") ||
            lower.contains("127.0.0.1") ||
            lower.contains("10.0.2.2") ||
            lower.contains("100.64.") ||
            lower.contains(":8080") ||
            Regex("""\b\d{1,3}(?:\.\d{1,3}){3}\b""").containsMatchIn(cleaned)
        return if (leaksNetworkOrAddress) fallback else cleaned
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
