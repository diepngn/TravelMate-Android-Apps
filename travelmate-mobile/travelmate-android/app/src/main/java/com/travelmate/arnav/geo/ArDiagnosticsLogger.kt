package com.travelmate.arnav.geo

import android.util.Log

/**
 * Bộ ghi log chẩn đoán ARCore chuẩn hóa cho `logcat` (tag `TravelMateAR`).
 * Không ghi JWT, API Key, địa chỉ hay dữ liệu cá nhân nhạy cảm; an toàn khi chạy JVM Unit Test.
 */
object ArDiagnosticsLogger {
    const val TAG = "TravelMateAR"

    fun info(section: String, message: String) {
        safeLog { Log.i(TAG, "[$section] $message") }
    }

    fun warn(section: String, message: String) {
        safeLog { Log.w(TAG, "[$section] $message") }
    }

    fun error(section: String, message: String, throwable: Throwable? = null) {
        safeLog {
            if (throwable != null) {
                Log.e(TAG, "[$section] $message (${throwable.javaClass.simpleName}: ${throwable.message})")
            } else {
                Log.e(TAG, "[$section] $message")
            }
        }
    }

    private inline fun safeLog(block: () -> Int) {
        try {
            block()
        } catch (_: Throwable) {
            // Bỏ qua khi chạy trong JVM unit test chưa mock android.util.Log
        }
    }
}
