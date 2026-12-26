package com.travelmate.android.data.local

import android.content.Context
import android.os.Build
import com.google.gson.Gson
import com.travelmate.android.BuildConfig
import com.travelmate.android.data.model.UserSummary

class SessionManager(context: Context) {
    private val prefs = context.getSharedPreferences("travelmate_session", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun saveSession(token: String, user: UserSummary) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_USER, gson.toJson(user))
            .apply()
    }

    fun updateUser(user: UserSummary) {
        prefs.edit().putString(KEY_USER, gson.toJson(user)).apply()
    }

    fun getToken(): String? = prefs.getString(KEY_TOKEN, null)

    fun getUser(): UserSummary? {
        val json = prefs.getString(KEY_USER, null) ?: return null
        return runCatching { gson.fromJson(json, UserSummary::class.java) }.getOrNull()
    }

    fun hasActiveCustomerSession(): Boolean {
        val token = getToken()
        val user = getUser()
        return !token.isNullOrBlank() && user != null && user.role.equals("USER", ignoreCase = true)
    }

    /**
     * Trả về Base URL từ cấu hình môi trường phát triển (`local.properties` -> BuildConfig)
     * hoặc URL đã lưu hợp lệ trước đó ở bản debug, tuyệt đối không dùng URL tùy ý ở bản release.
     */
    fun getServerUrl(): String {
        if (!BuildConfig.DEBUG) {
            return normalizeUrl(BuildConfig.PROD_API_URL)
        }

        val devEnvUrl = BuildConfig.DEV_SERVER_URL.trim()
        if (isValidHttpUrl(devEnvUrl)) {
            return normalizeUrl(devEnvUrl)
        }

        val migrated = prefs.getString(KEY_SERVER_URL, null)?.trim()
        if (isValidHttpUrl(migrated) && (isEmulator() || !migrated.orEmpty().contains("10.0.2.2"))) {
            return normalizeUrl(migrated!!)
        }

        return if (isEmulator()) DEFAULT_EMULATOR_URL else DEFAULT_USB_URL
    }

    /** Chỉ xóa JWT và snapshot tài khoản, giữ nguyên cấu hình kết nối môi trường phát triển. */
    fun clearAuth() {
        prefs.edit().remove(KEY_TOKEN).remove(KEY_USER).apply()
    }

    private fun isValidHttpUrl(url: String?): Boolean {
        val raw = url?.trim()?.lowercase() ?: return false
        return raw.startsWith("http://") || raw.startsWith("https://")
    }

    private fun normalizeUrl(url: String): String {
        val trimmed = url.trim()
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    private fun isEmulator(): Boolean {
        return Build.FINGERPRINT.startsWith("generic")
            || Build.FINGERPRINT.startsWith("unknown")
            || Build.MODEL.contains("google_sdk")
            || Build.MODEL.contains("Emulator")
            || Build.MODEL.contains("Android SDK built for x86")
            || Build.MANUFACTURER.contains("Genymotion")
            || Build.PRODUCT.contains("sdk")
    }

    companion object {
        private const val KEY_TOKEN = "jwt_token"
        private const val KEY_USER = "user_json"
        private const val KEY_SERVER_URL = "server_url"
        const val DEFAULT_USB_URL = "http://127.0.0.1:8080/"
        const val DEFAULT_EMULATOR_URL = "http://10.0.2.2:8080/"
    }
}
