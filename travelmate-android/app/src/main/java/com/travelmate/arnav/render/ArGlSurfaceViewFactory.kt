package com.travelmate.arnav.render

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.ar.core.Plane
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.travelmate.arnav.domain.model.ForwardRouteVertex
import com.travelmate.arnav.domain.model.GeoPoint
import com.travelmate.arnav.domain.model.RibbonGuidanceMode
import com.travelmate.arnav.domain.model.RouteProgressSnapshot
import com.travelmate.arnav.domain.model.WalkRoute
import com.travelmate.arnav.geo.ArCoreSessionLifecycleHelper
import com.travelmate.arnav.geo.ArLiveSessionSnapshot
import com.travelmate.arnav.geo.ArRouteDebugExporter
import com.travelmate.arnav.geo.DepthSurfaceSampler
import com.travelmate.arnav.geo.DisplayRotationHelper
import com.travelmate.arnav.geo.GeospatialSessionHelper
import com.travelmate.arnav.geo.SceneSemanticsTracker
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/**
 * Renderer OpenGL ES 3.0 gắn với ARCore Session (Camera + Geospatial + Route Ribbon Cyan mượt + Depth Occlusion nhẹ + Scene Semantics).
 */
class ArCameraGlRenderer(
    private val sessionHelper: ArCoreSessionLifecycleHelper,
    private val displayRotationHelper: DisplayRotationHelper,
    private val geospatialHelper: GeospatialSessionHelper,
    private val semanticsTracker: SceneSemanticsTracker
) : GLSurfaceView.Renderer {

    private val backgroundRenderer = CameraBackgroundRenderer()
    private val depthSampler = DepthSurfaceSampler()
    private val routeRibbonRenderer = RouteRibbonRenderer()

    private val viewMatrix = FloatArray(16)
    private val projectionMatrix = FloatArray(16)
    private var fpsWindowStartNs: Long = 0L
    private var fpsFrameCount: Int = 0
    @Volatile
    private var currentFps: Double = 0.0
    @Volatile
    private var lastRenderError: String? = null

    private var smoothedFloorY: Float? = null

    @Volatile
    var userOriginPoint: GeoPoint? = null

    @Volatile
    var forwardWaypoints: List<GeoPoint> = emptyList()

    @Volatile
    var forwardVertices: List<ForwardRouteVertex> = emptyList()

    @Volatile
    var gpsAccuracyMeters: Float? = null

    @Volatile
    var progressSnapshot: RouteProgressSnapshot? = null

    @Volatile
    var walkRoute: WalkRoute? = null

    @Volatile
    var rerouteReason: String? = null

    @Volatile
    var guidanceMode: RibbonGuidanceMode = RibbonGuidanceMode.NORMAL

    @Volatile
    var destinationPoint: GeoPoint? = null

    @Volatile
    var distanceToDestinationMeters: Double? = null

    @Volatile
    var hasRealForwardUturn: Boolean = false

    @Volatile
    var routeVersion: Int = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.05f, 0.08f, 0.12f, 1.0f)
        backgroundRenderer.createOnGlThread()
        routeRibbonRenderer.createOnGlThread()
        sessionHelper.onSurfaceCreated()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        displayRotationHelper.onSurfaceChanged(width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        if (fpsWindowStartNs == 0L) fpsWindowStartNs = nowNs
        fpsFrameCount++
        val elapsedNs = nowNs - fpsWindowStartNs
        if (elapsedNs >= 1_000_000_000L) {
            currentFps = (fpsFrameCount * 1_000_000_000.0) / elapsedNs.toDouble()
            fpsFrameCount = 0
            fpsWindowStartNs = nowNs
        }

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        sessionHelper.withActiveSession { session, shouldBindTexture ->
            try {
                if (shouldBindTexture && backgroundRenderer.cameraTextureId != -1) {
                    session.setCameraTextureNames(intArrayOf(backgroundRenderer.cameraTextureId))
                }
                displayRotationHelper.updateSessionIfNeeded(session)
                geospatialHelper.updateDisplayRotation(displayRotationHelper.currentDisplayRotation())
                geospatialHelper.ensureVpsChecked(session, userOriginPoint ?: forwardWaypoints.firstOrNull())

                val frame = session.update()
                val camera = frame.camera
                val waypoints = forwardWaypoints
                val geoSnapshot = geospatialHelper.onFrame(session, frame, waypoints)
                val safetyHint = semanticsTracker.updateIfDue(frame)
                backgroundRenderer.draw(frame)

                if (camera.trackingState == TrackingState.TRACKING) {
                    depthSampler.updateFromFrame(frame)
                    val cameraPose = camera.pose
                    val baselineGroundY = estimateStableGroundElevation(session, cameraPose.ty())
                    val currentMode = guidanceMode
                    val resolvedRibbon = geospatialHelper.resolveStableRibbonInArcoreWorld(
                        cameraPose = cameraPose,
                        userOrigin = userOriginPoint,
                        forwardWaypoints = waypoints,
                        estimatedGroundY = baselineGroundY,
                        guidanceMode = currentMode,
                        destinationPoint = destinationPoint,
                        distanceToDestinationMeters = distanceToDestinationMeters,
                        hasRealForwardUturn = hasRealForwardUturn,
                        routeVersion = routeVersion,
                        forwardVertices = forwardVertices,
                        gpsAccuracyMeters = gpsAccuracyMeters,
                        progressSnapshot = progressSnapshot,
                        walkRoute = walkRoute,
                        rerouteReason = rerouteReason,
                        isCameraTracking = true
                    )
                    if (resolvedRibbon.centerlineWorldPoints.size >= 2 || resolvedRibbon.arrivalZoneCenter != null) {
                        camera.getViewMatrix(viewMatrix, 0)
                        camera.getProjectionMatrix(projectionMatrix, 0, 0.1f, 110.0f)
                        routeRibbonRenderer.draw(
                            viewMatrix = viewMatrix,
                            projectionMatrix = projectionMatrix,
                            centerlineWorldPoints = resolvedRibbon.centerlineWorldPoints,
                            arrivalZoneCenter = resolvedRibbon.arrivalZoneCenter,
                            geometrySignature = resolvedRibbon.geometrySignature,
                            depthSampler = depthSampler,
                            widthMeters = resolvedRibbon.ribbonWidthMeters
                        )
                    }
                    latestRouteReportJson = walkRoute?.let { route ->
                        ArRouteDebugExporter.buildThreeLayerGeoJsonReport(
                            route = route,
                            progress = progressSnapshot,
                            worldCenterlinePoints = resolvedRibbon.centerlineWorldPoints,
                            alignmentDiag = resolvedRibbon.alignmentDiagnostics
                        )
                    }
                } else {
                    geospatialHelper.resolveStableRibbonInArcoreWorld(
                        cameraPose = camera.pose,
                        userOrigin = userOriginPoint,
                        forwardWaypoints = waypoints,
                        estimatedGroundY = smoothedFloorY ?: (camera.pose.ty() - 1.45f),
                        guidanceMode = guidanceMode,
                        destinationPoint = destinationPoint,
                        distanceToDestinationMeters = distanceToDestinationMeters,
                        hasRealForwardUturn = hasRealForwardUturn,
                        routeVersion = routeVersion,
                        forwardVertices = forwardVertices,
                        gpsAccuracyMeters = gpsAccuracyMeters,
                        progressSnapshot = progressSnapshot,
                        walkRoute = walkRoute,
                        rerouteReason = rerouteReason,
                        isCameraTracking = false
                    )
                }
                lastRenderError = null
                sessionHelper.updateFrameTracking(
                    trackingState = camera.trackingState,
                    reason = camera.trackingFailureReason,
                    geospatial = geoSnapshot,
                    safetyHint = safetyHint,
                    depthImageAvailable = depthSampler.isDepthImageAvailable,
                    depthImageWidth = depthSampler.depthImageWidth,
                    depthImageHeight = depthSampler.depthImageHeight,
                    lastDepthError = depthSampler.lastDepthError,
                    renderFps = currentFps,
                    lastRenderError = lastRenderError
                )
            } catch (e: com.google.ar.core.exceptions.CameraNotAvailableException) {
                lastRenderError = "CameraNotAvailableException: ${e.message}"
                com.travelmate.arnav.geo.ArDiagnosticsLogger.error("Render", "CameraNotAvailable during onDrawFrame", e)
                sessionHelper.onPause { }
            } catch (t: Throwable) {
                lastRenderError = "${t.javaClass.simpleName}: ${t.message}"
                com.travelmate.arnav.geo.ArDiagnosticsLogger.error("Render", "onDrawFrame failure", t)
            }
        }
    }

    @Volatile
    var latestRouteReportJson: String? = null
        private set

    fun releaseOnGlThread() {
        backgroundRenderer.releaseOnGlThread()
        routeRibbonRenderer.releaseOnGlThread()
    }

    private fun estimateStableGroundElevation(session: Session, cameraY: Float): Float {
        val defaultFloor = cameraY - 1.48f
        var bestFloorY = defaultFloor
        var lowestStreetPlaneY = Float.MAX_VALUE
        runCatching {
            for (plane in session.getAllTrackables(Plane::class.java)) {
                if (plane.trackingState != TrackingState.TRACKING) continue
                if (plane.type != Plane.Type.HORIZONTAL_UPWARD_FACING) continue
                val planeY = plane.centerPose.ty()
                // Ưu tiên mặt đường thấp hơn vỉa hè khi người đi bộ đứng trên vỉa hè nhìn ra lòng đường
                if (planeY in (cameraY - 1.85f)..(cameraY - 1.20f) && planeY < lowestStreetPlaneY) {
                    lowestStreetPlaneY = planeY
                    bestFloorY = planeY
                }
            }
        }
        val prev = smoothedFloorY
        val updated = if (prev == null) {
            bestFloorY
        } else {
            val diff = bestFloorY - prev
            // Bỏ qua biến động nhỏ (< 8cm), chỉ hòa mượt chậm khi thực sự lên/xuống dốc
            if (abs(diff) < 0.08f) {
                prev
            } else {
                val clamped = (diff * 0.05f).coerceIn(-0.025f, 0.025f)
                prev + clamped
            }
        }
        smoothedFloorY = updated
        return updated
    }
}

/**
 * Composable quản lý GLSurfaceView + vòng đời ARCore Session, tự động giải phóng camera khi đóng/onDispose.
 */
@Composable
fun ArCameraSurfaceHost(
    modifier: Modifier = Modifier,
    userOrigin: GeoPoint? = null,
    forwardWaypoints: List<GeoPoint> = emptyList(),
    forwardVertices: List<ForwardRouteVertex> = emptyList(),
    gpsAccuracyMeters: Float? = null,
    progressSnapshot: RouteProgressSnapshot? = null,
    walkRoute: WalkRoute? = null,
    rerouteReason: String? = null,
    guidanceMode: RibbonGuidanceMode = RibbonGuidanceMode.NORMAL,
    destinationPoint: GeoPoint? = null,
    distanceToDestinationMeters: Double? = null,
    hasRealForwardUturn: Boolean = false,
    routeVersion: Int = 0,
    onSessionStateChanged: (ArLiveSessionSnapshot) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findHostingActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestCallback by rememberUpdatedState(onSessionStateChanged)

    if (activity == null) {
        onSessionStateChanged(
            ArLiveSessionSnapshot(errorMessage = "Không tìm thấy Activity chứa màn hình AR.")
        )
        return
    }

    val controller = remember(activity) {
        val rotationHelper = DisplayRotationHelper(activity)
        val geospatialHelper = GeospatialSessionHelper(activity)
        val semanticsTracker = SceneSemanticsTracker()
        val sessionHelper = ArCoreSessionLifecycleHelper(activity, geospatialHelper, semanticsTracker) { snapshot ->
            latestCallback(snapshot)
        }
        val renderer = ArCameraGlRenderer(sessionHelper, rotationHelper, geospatialHelper, semanticsTracker)
        val glSurfaceView = GLSurfaceView(activity).apply {
            preserveEGLContextOnPause = true
            setEGLContextClientVersion(3)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            setWillNotDraw(false)
        }
        ArCameraHostBundle(glSurfaceView, sessionHelper, rotationHelper, geospatialHelper, renderer)
    }

    controller.renderer.userOriginPoint = userOrigin
    controller.renderer.forwardWaypoints = forwardWaypoints
    controller.renderer.forwardVertices = forwardVertices
    controller.renderer.gpsAccuracyMeters = gpsAccuracyMeters
    controller.renderer.progressSnapshot = progressSnapshot
    controller.renderer.walkRoute = walkRoute
    controller.renderer.rerouteReason = rerouteReason
    controller.renderer.guidanceMode = guidanceMode
    controller.renderer.destinationPoint = destinationPoint
    controller.renderer.distanceToDestinationMeters = distanceToDestinationMeters
    controller.renderer.hasRealForwardUturn = hasRealForwardUturn
    controller.renderer.routeVersion = routeVersion

    DisposableEffect(controller, lifecycleOwner) {
        fun resumeChain() {
            controller.geospatialHelper.onResume()
            val resumed = controller.sessionHelper.onResume()
            controller.rotationHelper.onResume()
            if (resumed) {
                controller.glSurfaceView.onResume()
            }
        }

        fun pauseChain() {
            controller.sessionHelper.onPause {
                controller.glSurfaceView.onPause()
            }
            controller.rotationHelper.onPause()
            controller.geospatialHelper.onPause()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumeChain()
                Lifecycle.Event.ON_PAUSE -> pauseChain()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.glSurfaceView.preserveEGLContextOnPause = false
            controller.glSurfaceView.queueEvent {
                controller.renderer.releaseOnGlThread()
            }
            controller.rotationHelper.onPause()
            controller.geospatialHelper.onPause()
            controller.sessionHelper.close {
                controller.glSurfaceView.onPause()
            }
        }
    }

    AndroidView(
        factory = { controller.glSurfaceView },
        modifier = modifier
    )
}

private data class ArCameraHostBundle(
    val glSurfaceView: GLSurfaceView,
    val sessionHelper: ArCoreSessionLifecycleHelper,
    val rotationHelper: DisplayRotationHelper,
    val geospatialHelper: GeospatialSessionHelper,
    val renderer: ArCameraGlRenderer
)

private tailrec fun Context.findHostingActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostingActivity()
    else -> null
}
