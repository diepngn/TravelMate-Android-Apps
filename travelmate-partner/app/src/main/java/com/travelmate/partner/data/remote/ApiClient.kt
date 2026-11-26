package com.travelmate.partner.data.remote

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.travelmate.partner.data.local.SessionManager
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    fun create(sessionManager: SessionManager): PartnerApi {
        val authInterceptor = Interceptor { chain ->
            val token = sessionManager.getToken()
            val reqBuilder = chain.request().newBuilder()
            if (!token.isNullOrBlank()) {
                reqBuilder.addHeader("Authorization", "Bearer $token")
            }
            chain.proceed(reqBuilder.build())
        }

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        val okHttp = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(sessionManager.getServerUrl())
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PartnerApi::class.java)
    }

    fun resolveImageUrl(sessionManager: SessionManager, raw: String?): String {
        if (raw.isNullOrBlank()) {
            return sessionManager.getServerUrl() + "assets/images/accommodations/catalog/hotel-exterior.jpg"
        }
        if (raw.startsWith("http://") || raw.startsWith("https://")) {
            return raw
        }
        val base = sessionManager.getServerUrl().trimEnd('/')
        val path = if (raw.startsWith("/")) raw else "/$raw"
        return base + path
    }

    fun extractErrorMessage(throwable: Throwable, fallback: String = "Thao tác thất bại"): String {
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

    fun uriToMultipart(context: Context, uri: Uri, partName: String = "file"): MultipartBody.Part? {
        val resolver = context.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val mime = resolver.getType(uri) ?: "image/jpeg"
        var fileName = "upload_${System.currentTimeMillis()}.jpg"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) fileName = name
                }
            }
        }
        if (!fileName.contains('.')) {
            val ext = when {
                mime.contains("png") -> ".png"
                mime.contains("webp") -> ".webp"
                else -> ".jpg"
            }
            fileName += ext
        }
        val body = bytes.toRequestBody(mime.toMediaTypeOrNull())
        return MultipartBody.Part.createFormData(partName, fileName, body)
    }
}
