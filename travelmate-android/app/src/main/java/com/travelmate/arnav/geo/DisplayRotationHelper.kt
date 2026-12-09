package com.travelmate.arnav.geo

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import com.google.ar.core.Session

/**
 * Đồng bộ hướng xoay màn hình và kích thước viewport GL với ARCore Session.
 */
class DisplayRotationHelper(context: Context) : DisplayManager.DisplayListener {

    private val appContext = context.applicationContext
    private val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    @Suppress("DEPRECATION")
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    @Volatile
    private var viewportChanged = false

    @Volatile
    private var viewportWidth = 0

    @Volatile
    private var viewportHeight = 0

    fun onResume() {
        displayManager.registerDisplayListener(this, null)
    }

    fun onPause() {
        displayManager.unregisterDisplayListener(this)
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        viewportWidth = width
        viewportHeight = height
        viewportChanged = true
    }

    fun updateSessionIfNeeded(session: Session) {
        if (viewportChanged && viewportWidth > 0 && viewportHeight > 0) {
            val rotation = currentDisplayRotation()
            session.setDisplayGeometry(rotation, viewportWidth, viewportHeight)
            viewportChanged = false
        }
    }

    override fun onDisplayAdded(displayId: Int) = Unit

    override fun onDisplayRemoved(displayId: Int) = Unit

    override fun onDisplayChanged(displayId: Int) {
        viewportChanged = true
    }

    @Suppress("DEPRECATION")
    fun currentDisplayRotation(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.let { return it.rotation }
        }
        return windowManager.defaultDisplay?.rotation ?: Surface.ROTATION_0
    }
}
