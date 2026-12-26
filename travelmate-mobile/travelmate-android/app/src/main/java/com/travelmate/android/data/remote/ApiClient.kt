package com.travelmate.android.data.remote

import android.content.Context
import coil.Coil
import coil.ImageLoader
import com.travelmate.android.BuildConfig
import com.travelmate.android.data.local.SessionManager
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

object ApiClient {
    @Volatile
    private var preferUsbLoopback: Boolean = false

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
        val base = if (BuildConfig.DEBUG && preferUsbLoopback) {
            SessionManager.DEFAULT_USB_URL
        } else {
            sessionManager.getServerUrl()
        }
        val clean = if (path.startsWith("/")) path.substring(1) else path
        return base + clean
    }

    fun create(sessionManager: SessionManager): TravelMateApi {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        val baseUrl = sessionManager.getServerUrl()
        val clientBuilder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val reqBuilder = chain.request().newBuilder()
                sessionManager.getToken()?.let { token ->
                    reqBuilder.addHeader("Authorization", "Bearer $token")
                }
                chain.proceed(reqBuilder.build())
            }

        if (BuildConfig.DEBUG) {
            val parsedBase = baseUrl.toHttpUrlOrNull()
            val canFallbackToUsb = parsedBase != null &&
                parsedBase.host != "127.0.0.1" &&
                parsedBase.host != "localhost" &&
                parsedBase.host != "10.0.2.2"
            if (canFallbackToUsb) {
                clientBuilder.addInterceptor(createDevUsbFallbackInterceptor())
            }
        }

        val client = clientBuilder
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TravelMateApi::class.java)
    }

    /**
     * Ở bản debug: giữ nguyên Tailscale/DEV_SERVER_URL làm chính, nhưng nếu Tailscale đang ngủ/offline
     * trong khi điện thoại đang cắm cáp USB (adb reverse tcp:8080), tự động chuyển qua 127.0.0.1:8080
     * và ngược lại tự quay về Tailscale ngay khi rút USB.
     */
    private fun createDevUsbFallbackInterceptor(): Interceptor = Interceptor { chain ->
        val original = chain.request()
        val bodyRepeatable = original.body?.isOneShot() != true
        if (!bodyRepeatable) {
            return@Interceptor chain.proceed(original)
        }

        fun rewriteToUsb(req: okhttp3.Request): okhttp3.Request {
            val usbUrl = req.url.newBuilder()
                .scheme("http")
                .host("127.0.0.1")
                .port(8080)
                .build()
            return req.newBuilder().url(usbUrl).build()
        }

        if (preferUsbLoopback) {
            try {
                return@Interceptor chain
                    .withConnectTimeout(2, TimeUnit.SECONDS)
                    .proceed(rewriteToUsb(original))
            } catch (_: IOException) {
                preferUsbLoopback = false
            }
            return@Interceptor chain.proceed(original)
        }

        try {
            chain.withConnectTimeout(5, TimeUnit.SECONDS).proceed(original)
        } catch (primaryEx: IOException) {
            try {
                val fallbackResp: Response = chain
                    .withConnectTimeout(2, TimeUnit.SECONDS)
                    .proceed(rewriteToUsb(original))
                preferUsbLoopback = true
                fallbackResp
            } catch (_: IOException) {
                throw primaryEx
            }
        }
    }

    private fun isOwnBackendRequest(reqUrl: okhttp3.HttpUrl, sessionManager: SessionManager): Boolean {
        val configuredHost = sessionManager.getServerUrl().toHttpUrlOrNull()?.host
        return (configuredHost != null && reqUrl.host.equals(configuredHost, ignoreCase = true)) ||
            (BuildConfig.DEBUG && (reqUrl.host == "127.0.0.1" || reqUrl.host == "localhost" || reqUrl.host == "10.0.2.2"))
    }

    fun installCoilImageLoader(context: Context, sessionManager: SessionManager) {
        Coil.setImageLoader {
            val clientBuilder = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val req = chain.request()
                    val path = req.url.encodedPath
                    val needsAuth = isOwnBackendRequest(req.url, sessionManager) &&
                        (path.startsWith("/media/private/") || path.startsWith("/uploads/avatars/"))
                    if (!needsAuth) {
                        return@addInterceptor chain.proceed(req)
                    }
                    val reqBuilder = req.newBuilder()
                    sessionManager.getToken()?.takeIf { it.isNotBlank() }?.let { token ->
                        reqBuilder.header("Authorization", "Bearer $token")
                    }
                    chain.proceed(reqBuilder.build())
                }

            if (BuildConfig.DEBUG) {
                val parsedBase = sessionManager.getServerUrl().toHttpUrlOrNull()
                val canFallbackToUsb = parsedBase != null &&
                    parsedBase.host != "127.0.0.1" &&
                    parsedBase.host != "localhost" &&
                    parsedBase.host != "10.0.2.2"
                if (canFallbackToUsb) {
                    val usbFallback = createDevUsbFallbackInterceptor()
                    clientBuilder.addInterceptor { chain ->
                        if (isOwnBackendRequest(chain.request().url, sessionManager)) {
                            usbFallback.intercept(chain)
                        } else {
                            chain.proceed(chain.request())
                        }
                    }
                }
            }

            ImageLoader.Builder(context.applicationContext)
                .okHttpClient(clientBuilder.build())
                .build()
        }
    }
}
