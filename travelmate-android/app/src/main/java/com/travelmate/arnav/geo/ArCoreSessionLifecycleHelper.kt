package com.travelmate.arnav.geo

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.travelmate.arnav.domain.model.DepthSupport
import com.travelmate.arnav.domain.model.GeospatialSnapshot
import java.util.concurrent.Executors

enum class ArSessionState {
    IDLE,
    INITIALIZING,
    ACTIVE,
    PAUSED,
    CLOSING,
    CLOSED,
    ERROR
}

/**
 * Máy trạng thái thuần Kotlin đảm bảo thứ tự nghiêm ngặt khi tạm dừng/đóng ARCore & GLSurfaceView.
 * Cho phép Unit Test JVM kiểm tra không bị rò rỉ camera hay gọi sai thứ tự vòng đời.
 */
class ArSessionLifecycleTracker {
    var state: ArSessionState = ArSessionState.IDLE
        private set

    var hasBoundCameraTexture: Boolean = false
        private set

    private val eventTrace = mutableListOf<String>()
    fun traceSnapshot(): List<String> = eventTrace.toList()

    fun onResumeRequested() {
        if (state == ArSessionState.CLOSING || state == ArSessionState.CLOSED) return
        if (state == ArSessionState.IDLE || state == ArSessionState.ERROR) {
            state = ArSessionState.INITIALIZING
            eventTrace += "INIT"
        }
    }

    fun onSessionResumed() {
        if (state == ArSessionState.CLOSING || state == ArSessionState.CLOSED) return
        state = ArSessionState.ACTIVE
        eventTrace += "SESSION_RESUMED"
    }

    fun markCameraTextureBound(): Boolean {
        if (hasBoundCameraTexture || state != ArSessionState.ACTIVE) return false
        hasBoundCameraTexture = true
        eventTrace += "TEXTURE_BOUND"
        return true
    }

    fun onSurfaceRecreated() {
        hasBoundCameraTexture = false
        eventTrace += "SURFACE_RECREATED"
    }

    fun onPauseSequence(pauseGl: () -> Unit, pauseSession: () -> Unit) {
        pauseGl()
        eventTrace += "GL_PAUSED"
        if (state == ArSessionState.ACTIVE || state == ArSessionState.INITIALIZING) {
            pauseSession()
            state = ArSessionState.PAUSED
            eventTrace += "SESSION_PAUSED"
        }
    }

    fun onCloseSequence(
        pauseGl: () -> Unit,
        pauseSession: () -> Unit,
        closeSession: () -> Unit
    ) {
        if (state == ArSessionState.CLOSED || state == ArSessionState.CLOSING) return
        onPauseSequence(pauseGl, pauseSession)
        state = ArSessionState.CLOSING
        eventTrace += "SESSION_CLOSING"
        closeSession()
        hasBoundCameraTexture = false
        state = ArSessionState.CLOSED
        eventTrace += "SESSION_CLOSED"
    }

    fun onError() {
        state = ArSessionState.ERROR
        eventTrace += "ERROR"
    }
}

data class ArLiveSessionSnapshot(
    val sessionState: ArSessionState = ArSessionState.IDLE,
    val trackingState: TrackingState = TrackingState.PAUSED,
    val trackingFailureReason: TrackingFailureReason = TrackingFailureReason.NONE,
    val depthSupport: DepthSupport? = null,
    val configuredDepthModeName: String = "DISABLED",
    val depthImageAvailable: Boolean = false,
    val depthImageWidth: Int = 0,
    val depthImageHeight: Int = 0,
    val lastDepthError: String? = null,
    val renderFps: Double = 0.0,
    val lastRenderError: String? = null,
    val geospatial: GeospatialSnapshot = GeospatialSnapshot(),
    val safetyHint: SceneSafetyHint = SceneSafetyHint(),
    val errorMessage: String? = null
)

/**
 * Quản lý vòng đời an toàn cho ARCore Session trên thiết bị thật:
 *  - Pause đồng bộ, giải phóng Session.close() tuần tự trên luồng nền tránh treo UI thread
 *  - Khóa bảo vệ để render thread và main thread không xung đột khi đóng/mở Overlay nhiều lần
 */
class ArCoreSessionLifecycleHelper(
    private val activity: Activity,
    private val geospatialHelper: GeospatialSessionHelper? = null,
    private val semanticsTracker: SceneSemanticsTracker? = null,
    private val onStateChanged: (ArLiveSessionSnapshot) -> Unit
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lifecycleLock = Any()
    private val closeExecutor = Executors.newSingleThreadExecutor()
    private val tracker = ArSessionLifecycleTracker()

    @Volatile
    private var session: Session? = null

    @Volatile
    private var installRequested = false

    @Volatile
    private var lastSnapshot = ArLiveSessionSnapshot()

    @Volatile
    private var lastDiagLogMs: Long = 0L

    @Volatile
    private var lastLoggedDiagKey: String = ""

    fun onResume(): Boolean {
        synchronized(lifecycleLock) {
            if (tracker.state == ArSessionState.CLOSING || tracker.state == ArSessionState.CLOSED) {
                return false
            }
            if (activity.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                publishError("Chưa cấp quyền Camera cho chế độ AR.")
                return false
            }

            tracker.onResumeRequested()
            emitState(sessionState = tracker.state, errorMessage = null)

            return try {
                var currentSession = session
                if (currentSession == null) {
                    when (ArCoreApk.getInstance().requestInstall(activity, !installRequested)) {
                        ArCoreApk.InstallStatus.INSTALL_REQUESTED -> {
                            installRequested = true
                            emitState(
                                sessionState = ArSessionState.PAUSED,
                                errorMessage = "Đang chuyển sang cài đặt/cập nhật Google Play Services for AR..."
                            )
                            return false
                        }
                        ArCoreApk.InstallStatus.INSTALLED -> Unit
                    }

                    currentSession = synchronized(cameraHardwareLock) {
                        val created = Session(activity)
                        val (depthSupport, depthModeName) = configureSession(created)
                        lastSnapshot = lastSnapshot.copy(
                            depthSupport = depthSupport,
                            configuredDepthModeName = depthModeName
                        )
                        created
                    }
                    session = currentSession
                }

                currentSession.resume()
                tracker.onSessionResumed()
                emitState(sessionState = tracker.state, errorMessage = null)
                true
            } catch (e: CameraNotAvailableException) {
                publishError("Camera đang bị ứng dụng khác chiếm dụng hoặc không sẵn sàng.")
                false
            } catch (e: Throwable) {
                publishError(e.message ?: "Không khởi tạo được phiên ARCore trên thiết bị này.")
                false
            }
        }
    }

    fun onPause(pauseGlView: () -> Unit) {
        synchronized(lifecycleLock) {
            tracker.onPauseSequence(
                pauseGl = pauseGlView,
                pauseSession = {
                    runCatching { session?.pause() }
                }
            )
            emitState(sessionState = tracker.state)
        }
    }

    fun close(pauseGlView: () -> Unit) {
        val toClose: Session?
        synchronized(lifecycleLock) {
            toClose = session
            tracker.onPauseSequence(
                pauseGl = pauseGlView,
                pauseSession = {
                    runCatching { toClose?.pause() }
                }
            )
            session = null
            emitState(sessionState = ArSessionState.CLOSED)
        }

        if (toClose != null) {
            closeExecutor.execute {
                synchronized(cameraHardwareLock) {
                    runCatching { toClose.close() }
                }
            }
        }
        geospatialHelper?.release()
        closeExecutor.shutdown()
    }

    private companion object {
        val cameraHardwareLock = Any()
    }

    fun onSurfaceCreated() {
        synchronized(lifecycleLock) {
            tracker.onSurfaceRecreated()
        }
    }

    fun <T> withActiveSession(block: (Session, shouldBindTexture: Boolean) -> T): T? {
        val active: Session
        val bindTexture: Boolean
        synchronized(lifecycleLock) {
            if (tracker.state != ArSessionState.ACTIVE) return null
            active = session ?: return null
            bindTexture = tracker.markCameraTextureBound()
        }
        return block(active, bindTexture)
    }

    fun updateFrameTracking(
        trackingState: TrackingState,
        reason: TrackingFailureReason,
        geospatial: GeospatialSnapshot = lastSnapshot.geospatial,
        safetyHint: SceneSafetyHint = lastSnapshot.safetyHint,
        depthImageAvailable: Boolean = lastSnapshot.depthImageAvailable,
        depthImageWidth: Int = lastSnapshot.depthImageWidth,
        depthImageHeight: Int = lastSnapshot.depthImageHeight,
        lastDepthError: String? = lastSnapshot.lastDepthError,
        renderFps: Double = lastSnapshot.renderFps,
        lastRenderError: String? = lastSnapshot.lastRenderError
    ) {
        val prev = lastSnapshot
        val changedCore = prev.trackingState != trackingState ||
            prev.trackingFailureReason != reason ||
            prev.geospatial != geospatial ||
            prev.safetyHint != safetyHint ||
            prev.depthImageAvailable != depthImageAvailable ||
            prev.lastDepthError != lastDepthError ||
            prev.lastRenderError != lastRenderError
        val fpsMoved = kotlin.math.abs(prev.renderFps - renderFps) >= 1.5
        if (changedCore || fpsMoved) {
            emitState(
                trackingState = trackingState,
                trackingFailureReason = reason,
                geospatial = geospatial,
                safetyHint = safetyHint,
                depthImageAvailable = depthImageAvailable,
                depthImageWidth = depthImageWidth,
                depthImageHeight = depthImageHeight,
                lastDepthError = lastDepthError,
                renderFps = renderFps,
                lastRenderError = lastRenderError
            )
        }
        logDiagnosticsIfDue(lastSnapshot)
    }

    private fun configureSession(targetSession: Session): Pair<DepthSupport, String> {
        val depthSupport = AndroidArCapabilityChecker.inspectDepthSupport(targetSession)
        val desiredDepthMode = if (depthSupport.automaticDepthSupported) {
            Config.DepthMode.AUTOMATIC
        } else {
            Config.DepthMode.DISABLED
        }
        val config = targetSession.config.apply {
            updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
            focusMode = Config.FocusMode.AUTO
            planeFindingMode = Config.PlaneFindingMode.HORIZONTAL
            depthMode = desiredDepthMode
            geospatialHelper?.tryEnableGeospatial(targetSession, this)
            semanticsTracker?.tryEnable(targetSession, this)
        }
        try {
            targetSession.configure(config)
        } catch (err: Throwable) {
            // Fallback an toàn nếu Geospatial hoặc Scene Semantics chưa khả dụng cùng cấu hình này
            ArDiagnosticsLogger.warn("Session", "configure fallback triggered: ${err.javaClass.simpleName}: ${err.message}")
            config.geospatialMode = Config.GeospatialMode.DISABLED
            config.semanticMode = Config.SemanticMode.DISABLED
            semanticsTracker?.disableOnFallback()
            targetSession.configure(config)
        }
        val configuredDepthName = config.depthMode.name
        ArDiagnosticsLogger.info(
            "Session",
            "configured depthSupport(auto=${depthSupport.automaticDepthSupported}, raw=${depthSupport.rawDepthSupported}), depthMode=$configuredDepthName, geoMode=${config.geospatialMode.name}, semanticMode=${config.semanticMode.name}"
        )
        return depthSupport to configuredDepthName
    }

    private fun publishError(message: String) {
        tracker.onError()
        ArDiagnosticsLogger.error("Session", "ARSession ERROR: $message")
        emitState(sessionState = ArSessionState.ERROR, errorMessage = message)
    }

    private fun logDiagnosticsIfDue(snap: ArLiveSessionSnapshot) {
        val now = System.currentTimeMillis()
        val geo = snap.geospatial
        val stateKey = "${snap.sessionState}:${snap.trackingState}:${snap.trackingFailureReason}:${geo.earthStateName}:${geo.earthTrackingStateName}:${geo.vpsAvailabilityName}:${geo.status}:${snap.depthImageAvailable}:${geo.activeTerrainAnchors}:${geo.terrainAnchorLastStateName}:${snap.lastRenderError}"
        if (stateKey == lastLoggedDiagKey && now - lastDiagLogMs < 2_000L) return
        lastLoggedDiagKey = stateKey
        lastDiagLogMs = now

        val hAcc = geo.horizontalAccuracyMeters?.let { String.format(java.util.Locale.US, "%.2fm", it) } ?: "null"
        val vAcc = geo.verticalAccuracyMeters?.let { String.format(java.util.Locale.US, "%.2fm", it) } ?: "null"
        val yAcc = geo.yawAccuracyDegrees?.let { String.format(java.util.Locale.US, "%.2fdeg", it) } ?: "null"
        val fpsStr = String.format(java.util.Locale.US, "%.1f", snap.renderFps)
        ArDiagnosticsLogger.info(
            "Diag",
            "session=${snap.sessionState}, camTrack=${snap.trackingState}, trackFail=${snap.trackingFailureReason}, " +
                "earthState=${geo.earthStateName}, earthTrack=${geo.earthTrackingStateName}, " +
                "vps=${geo.vpsAvailabilityName}, geoStatus=${geo.status}, fallback=${geo.fallbackReason}, " +
                "hAcc=$hAcc, vAcc=$vAcc, yawAcc=$yAcc, " +
                "terrainAnchors(active=${geo.activeTerrainAnchors}, pending=${geo.terrainAnchorPendingCount}, failed=${geo.terrainAnchorFailedCount}, last=${geo.terrainAnchorLastStateName}), " +
                "depthSupport(auto=${snap.depthSupport?.automaticDepthSupported}, raw=${snap.depthSupport?.rawDepthSupported}), " +
                "depthMode=${snap.configuredDepthModeName}, depthImgAvail=${snap.depthImageAvailable}(${snap.depthImageWidth}x${snap.depthImageHeight}), " +
                "depthErr=${snap.lastDepthError}, fps=$fpsStr, renderErr=${snap.lastRenderError}"
        )
    }

    private fun emitState(
        sessionState: ArSessionState = lastSnapshot.sessionState,
        trackingState: TrackingState = lastSnapshot.trackingState,
        trackingFailureReason: TrackingFailureReason = lastSnapshot.trackingFailureReason,
        geospatial: GeospatialSnapshot = lastSnapshot.geospatial,
        safetyHint: SceneSafetyHint = lastSnapshot.safetyHint,
        depthImageAvailable: Boolean = lastSnapshot.depthImageAvailable,
        depthImageWidth: Int = lastSnapshot.depthImageWidth,
        depthImageHeight: Int = lastSnapshot.depthImageHeight,
        lastDepthError: String? = lastSnapshot.lastDepthError,
        renderFps: Double = lastSnapshot.renderFps,
        lastRenderError: String? = lastSnapshot.lastRenderError,
        errorMessage: String? = lastSnapshot.errorMessage
    ) {
        val updated = lastSnapshot.copy(
            sessionState = sessionState,
            trackingState = trackingState,
            trackingFailureReason = trackingFailureReason,
            geospatial = geospatial,
            safetyHint = safetyHint,
            depthImageAvailable = depthImageAvailable,
            depthImageWidth = depthImageWidth,
            depthImageHeight = depthImageHeight,
            lastDepthError = lastDepthError,
            renderFps = renderFps,
            lastRenderError = lastRenderError,
            errorMessage = errorMessage
        )
        lastSnapshot = updated
        if (Looper.myLooper() == Looper.getMainLooper()) {
            onStateChanged(updated)
        } else {
            mainHandler.post { onStateChanged(updated) }
        }
    }
}
