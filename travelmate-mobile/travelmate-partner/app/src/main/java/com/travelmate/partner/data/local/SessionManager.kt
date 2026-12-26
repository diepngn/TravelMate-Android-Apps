package com.travelmate.partner.data.local

import android.content.Context
import android.os.Build
import com.google.gson.Gson
import com.travelmate.partner.data.model.UserSummary

class SessionManager(context: Context) {
    private val prefs = context.getSharedPreferences("travelmate_partner_session", Context.MODE_PRIVATE)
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

    fun hasActivePartnerSession(): Boolean {
        val token = getToken()
        val user = getUser()
        return !token.isNullOrBlank() && user != null && user.role.equals("PARTNER", ignoreCase = true)
    }

    fun getServerUrl(): String {
        val fallback = if (isEmulator()) DEFAULT_EMULATOR_URL else DEFAULT_USB_URL
        val saved = prefs.getString(KEY_SERVER_URL, fallback) ?: fallback
        if (!isEmulator() && saved.contains("10.0.2.2")) {
            setServerUrl(DEFAULT_USB_URL)
            return DEFAULT_USB_URL
        }
        return saved
    }

    fun setServerUrl(url: String) {
        val normalized = if (url.endsWith("/")) url else "$url/"
        prefs.edit().putString(KEY_SERVER_URL, normalized).apply()
    }

    fun clearAuth() {
        prefs.edit().remove(KEY_TOKEN).remove(KEY_USER).apply()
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
        const val DEFAULT_LAN_URL = "http://10.18.250.68:8080/"
        const val DEFAULT_EMULATOR_URL = "http://10.0.2.2:8080/"
    }
}
