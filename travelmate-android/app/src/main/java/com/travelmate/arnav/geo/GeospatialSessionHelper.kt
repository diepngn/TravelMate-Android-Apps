package com.travelmate.arnav.geo

import android.content.Context
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.VpsAvailability
import com.travelmate.arnav.domain.model.GeoPoint
import com.travelmate.arnav.domain.model.GeospatialLocalizationStatus
import com.travelmate.arnav.domain.model.GeospatialSnapshot
import com.travelmate.arnav.domain.model.RibbonGuidanceMode
import com.travelmate.arnav.domain.model.VpsCoverageStatus
import com.travelmate.arnav.routing.RouteRibbonGeometry
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

data class ResolvedRibbonPath(
    val centerlineWorldPoints: List<FloatArray>,
    val arrivalZoneCenter: FloatArray?,
    val geometrySignature: Long
)

/**
 * Điều phối Geospatial Pose, kiểm tra phủ VPS, Terrain Anchors và chế độ dự phòng GPS + La bàn
 * cho TravelMate AR Navigation (tách biệt UI Customer App).
 */
class GeospatialSessionHelper(context: Context) {

    private val compassHeadingProvider = CompassHeadingProvider(context)
    private val hysteresisTracker = GeospatialHysteresisTracker()
    private val terrainAnchorManager = TerrainAnchorManager()

    @Volatile
    private var vpsStatus: VpsCoverageStatus = VpsCoverageStatus.UNKNOWN

    @Volatile
    private var vpsAvailabilityName: String = "UNKNOWN"

    @Volatile
    private var vpsCheckedForCoordKey: String? = null

    @Volatile
    private var smoothedNorthOffsetDeg: Double? = null

    @Volatile
    private var lastGeospatialCameraPoseDeg: Double? = null

    private var anchoredGeoOrigin: GeoPoint? = null
    private var anchoredWorldX: Float = 0f
    private var anchoredWorldZ: Float = 0f
    private var smoothedAnchorGroundY: Float? = null
    private var lastRebuildRouteVersion: Int = -1
    private var lastRebuildMode: RibbonGuidanceMode? = null
    private var lastRebuildNorthDeg: Double = Double.NaN
    private var lastRebuildDestPoint: GeoPoint? = null
    private var lastRebuildWaypointCount: Int = -1
    private var lastClipCamX: Float = Float.NaN
    private var lastClipCamZ: Float = Float.NaN
    private var smoothedRawWorldPoints: List<FloatArray> = emptyList()
    private var smoothCurvedWorldRoute: List<FloatArray> = emptyList()
    private var cachedClippedCenterline: List<FloatArray> = emptyList()
    private var cachedArrivalPad: FloatArray? = null
    private var cachedSignature: Long = 0L

    private var uturnAnchored: Boolean = false
    private var uturnStartX: Float = 0f
    private var uturnStartZ: Float = 0f
    private var uturnDirX: Float = 0f
    private var uturnDirZ: Float = -1f
    private var uturnCachedLoop: List<FloatArray> = emptyList()

    fun onResume() {
        compassHeadingProvider.start()
    }

    fun onPause() {
        compassHeadingProvider.stop()
    }

    fun release() {
        compassHeadingProvider.stop()
        terrainAnchorManager.clear()
        hysteresisTracker.reset()
        vpsStatus = VpsCoverageStatus.UNKNOWN
        vpsAvailabilityName = "UNKNOWN"
        vpsCheckedForCoordKey = null
        smoothedNorthOffsetDeg = null
        lastGeospatialCameraPoseDeg = null
        clearStablePathCache()
    }

    private fun clearStablePathCache() {
        anchoredGeoOrigin = null
        smoothedAnchorGroundY = null
        lastRebuildRouteVersion = -1
        lastRebuildMode = null
        lastRebuildNorthDeg = Double.NaN
        lastRebuildDestPoint = null
        lastRebuildWaypointCount = -1
        lastClipCamX = Float.NaN
        lastClipCamZ = Float.NaN
        smoothedRawWorldPoints = emptyList()
        smoothCurvedWorldRoute = emptyList()
        cachedClippedCenterline = emptyList()
        cachedArrivalPad = null
        uturnAnchored = false
        uturnCachedLoop = emptyList()
    }

    fun updateDisplayRotation(rotation: Int) {
        compassHeadingProvider.displayRotation = rotation
    }

    /**
     * Bật GeospatialMode nếu thiết bị/phiên bản hỗ trợ; không làm sập AR Session nếu thiếu cấu hình.
     */
    fun tryEnableGeospatial(session: Session, config: Config): Boolean {
        return runCatching {
            if (session.isGeospatialModeSupported(Config.GeospatialMode.ENABLED)) {
                config.geospatialMode = Config.GeospatialMode.ENABLED
                ArDiagnosticsLogger.info("Session", "GeospatialMode=ENABLED (supported=true)")
                true
            } else {
                ArDiagnosticsLogger.warn("Session", "GeospatialMode=DISABLED (supported=false)")
                false
            }
        }.onFailure { err ->
            ArDiagnosticsLogger.error("Session", "tryEnableGeospatial failed", err)
        }.getOrDefault(false)
    }

    fun ensureVpsChecked(session: Session, originPoint: GeoPoint?) {
        val pt = originPoint ?: return
        val key = "${(pt.latitude * 1000).toInt()}:${(pt.longitude * 1000).toInt()}"
        if (key == vpsCheckedForCoordKey) return
        vpsCheckedForCoordKey = key
        vpsStatus = VpsCoverageStatus.CHECKING
        vpsAvailabilityName = "CHECKING"

        runCatching {
            session.checkVpsAvailabilityAsync(pt.latitude, pt.longitude) { availability ->
                vpsAvailabilityName = availability.name
                vpsStatus = mapVpsAvailability(availability)
                ArDiagnosticsLogger.info("VPS", "checkVpsAvailabilityAsync=${availability.name}, mapped=$vpsStatus")
            }
        }.onFailure { err ->
            vpsStatus = VpsCoverageStatus.ERROR
            vpsAvailabilityName = "ERROR_CALL"
            ArDiagnosticsLogger.error("VPS", "checkVpsAvailabilityAsync threw", err)
        }
    }

    fun onFrame(
        session: Session,
        frame: Frame,
        forwardWaypoints: List<GeoPoint>
    ): GeospatialSnapshot {
        val earth = runCatching { session.earth }.getOrNull()
        if (earth == null) {
            return GeospatialSnapshot(
                status = GeospatialLocalizationStatus.DISABLED,
                vpsStatus = vpsStatus,
                vpsAvailabilityName = vpsAvailabilityName,
                compassHeadingDegrees = compassHeadingProvider.smoothedHeadingDegrees,
                earthStateName = "NULL",
                earthTrackingStateName = "UNAVAILABLE",
                fallbackReason = "session.earth is null (GeospatialMode disabled or unavailable)"
            )
        }

        val earthStateName = earth.earthState.name
        val earthTrackingStateName = earth.trackingState.name
        val tracking = earth.trackingState == TrackingState.TRACKING
        val pose = if (tracking) runCatching { earth.cameraGeospatialPose }.getOrNull() else null

        val hAcc = pose?.horizontalAccuracy
        val vAcc = pose?.verticalAccuracy
        val yAcc = pose?.orientationYawAccuracy
        if (pose != null) {
            lastGeospatialCameraPoseDeg = geographicBearingFromEusQuaternion(pose.eastUpSouthQuaternion)
        } else {
            lastGeospatialCameraPoseDeg = null
        }

        val status = hysteresisTracker.evaluate(
            earthTracking = tracking,
            earthStateName = earthStateName,
            vpsStatus = vpsStatus,
            horizontalAccuracyMeters = hAcc,
            yawAccuracyDegrees = yAcc
        )

        if (status == GeospatialLocalizationStatus.LOCALIZED && forwardWaypoints.isNotEmpty()) {
            terrainAnchorManager.syncWindow(earth, forwardWaypoints)
        } else if (status == GeospatialLocalizationStatus.NOT_AUTHORIZED_FALLBACK ||
            status == GeospatialLocalizationStatus.UNAVAILABLE_FALLBACK
        ) {
            terrainAnchorManager.clear()
        }

        val anchorDiag = terrainAnchorManager.diagnostics()
        val fallbackReason = when (status) {
            GeospatialLocalizationStatus.NOT_AUTHORIZED_FALLBACK ->
                "earthState=$earthStateName, vps=$vpsAvailabilityName"
            GeospatialLocalizationStatus.UNAVAILABLE_FALLBACK ->
                "vps=$vpsAvailabilityName"
            GeospatialLocalizationStatus.DISABLED ->
                "earthState=$earthStateName"
            else -> null
        }

        val effectiveHeadingDeg = lastGeospatialCameraPoseDeg ?: compassHeadingProvider.smoothedHeadingDegrees
        return GeospatialSnapshot(
            status = status,
            vpsStatus = vpsStatus,
            vpsAvailabilityName = vpsAvailabilityName,
            latitude = pose?.latitude,
            longitude = pose?.longitude,
            altitudeMeters = pose?.altitude,
            horizontalAccuracyMeters = hAcc,
            verticalAccuracyMeters = vAcc,
            yawAccuracyDegrees = yAcc,
            compassHeadingDegrees = effectiveHeadingDeg,
            activeTerrainAnchors = anchorDiag.activeCount,
            terrainAnchorLastStateName = anchorDiag.lastResolveStateName,
            terrainAnchorPendingCount = anchorDiag.pendingCount,
            terrainAnchorFailedCount = anchorDiag.failedCount,
            earthStateName = earthStateName,
            earthTrackingStateName = earthTrackingStateName,
            fallbackReason = fallbackReason
        )
    }

    /**
     * Xuất tuyến Route Ribbon mượt và ổn định trong không gian ARCore VIO:
     *  - Giữ cố định mốc neo world khi đi bộ giữa các lần cập nhật GPS tránh đường trượt theo camera
     *  - Dùng mặt đất làm mượt + ngưỡng trễ, không bám rung theo depth từng pixel
     *  - Chỉ dựng lại cung cong khi đổi tuyến, di chuyển đủ xa hoặc đổi chế độ rẽ / quay đầu
     */
    fun resolveStableRibbonInArcoreWorld(
        cameraPose: Pose,
        userOrigin: GeoPoint?,
        forwardWaypoints: List<GeoPoint>,
        estimatedGroundY: Float,
        guidanceMode: RibbonGuidanceMode = RibbonGuidanceMode.NORMAL,
        destinationPoint: GeoPoint? = null,
        distanceToDestinationMeters: Double? = null,
        hasRealForwardUturn: Boolean = false,
        routeVersion: Int = 0
    ): ResolvedRibbonPath {
        val prevGroundY = smoothedAnchorGroundY
        val targetGroundY = if (prevGroundY == null || abs(estimatedGroundY - prevGroundY) >= 0.08f) {
            if (prevGroundY == null) estimatedGroundY else prevGroundY + (estimatedGroundY - prevGroundY) * 0.08f
        } else {
            prevGroundY
        }
        smoothedAnchorGroundY = targetGroundY

        val zAxis = cameraPose.zAxis
        val camFwdX = -zAxis[0]
        val camFwdZ = -zAxis[2]

        // Chế độ đi sai hướng -> hiển thị vòng lặp quay đầu dễ hiểu (đi thẳng ngắn -> rẽ trái 2 lần)
        if (guidanceMode == RibbonGuidanceMode.WRONG_WAY_UTURN && !hasRealForwardUturn) {
            val needRebuildUturn = !uturnAnchored ||
                lastRebuildMode != RibbonGuidanceMode.WRONG_WAY_UTURN ||
                lastRebuildRouteVersion != routeVersion ||
                hypot((cameraPose.tx() - uturnStartX).toDouble(), (cameraPose.tz() - uturnStartZ).toDouble()) >= 1.8 ||
                angleDeltaXZDeg(camFwdX, camFwdZ, uturnDirX, uturnDirZ) >= 24.0

            if (needRebuildUturn) {
                val fLen = hypot(camFwdX.toDouble(), camFwdZ.toDouble()).toFloat().coerceAtLeast(1e-4f)
                val nFx = camFwdX / fLen
                val nFz = camFwdZ / fLen
                uturnDirX = nFx
                uturnDirZ = nFz
                uturnStartX = cameraPose.tx() + nFx * 1.15f
                uturnStartZ = cameraPose.tz() + nFz * 1.15f
                uturnCachedLoop = RouteRibbonGeometry.buildWrongWayUturnLoopWorld(
                    startX = uturnStartX,
                    groundY = targetGroundY + 0.025f,
                    startZ = uturnStartZ,
                    forwardX = nFx,
                    forwardZ = nFz
                )
                uturnAnchored = true
                lastRebuildMode = RibbonGuidanceMode.WRONG_WAY_UTURN
                lastRebuildRouteVersion = routeVersion
                cachedSignature++
            }
            return ResolvedRibbonPath(
                centerlineWorldPoints = uturnCachedLoop,
                arrivalZoneCenter = null,
                geometrySignature = cachedSignature
            )
        }

        uturnAnchored = false
        val origin = userOrigin ?: forwardWaypoints.firstOrNull()
            ?: return ResolvedRibbonPath(emptyList(), null, cachedSignature)
        if (forwardWaypoints.size < 2 && destinationPoint == null) {
            return ResolvedRibbonPath(emptyList(), null, cachedSignature)
        }

        val headingDeg = lastGeospatialCameraPoseDeg ?: compassHeadingProvider.smoothedHeadingDegrees
            ?: return ResolvedRibbonPath(emptyList(), null, cachedSignature)
        val camAzimuthDeg = CompassWorldAligner.arcoreCameraHorizontalAzimuthDegrees(camFwdX, camFwdZ)
        val targetOffset = headingDeg - camAzimuthDeg
        val currentOffset = smoothedNorthOffsetDeg
        val nextOffset = if (currentOffset == null) {
            targetOffset
        } else {
            val delta = abs(GeoMath.shortestAngleDeltaDegrees(currentOffset, targetOffset))
            if (delta < 1.2) currentOffset
            else CompassWorldAligner.updateSmoothedAngleDegrees(currentOffset, targetOffset, alpha = 0.04)
        }
        smoothedNorthOffsetDeg = nextOffset

        val currentOriginAnchor = anchoredGeoOrigin
        val geoShift = currentOriginAnchor?.let { GeoMath.haversineDistanceMeters(it, origin) } ?: Double.MAX_VALUE
        val routeChanged = routeVersion != lastRebuildRouteVersion
        val modeChanged = guidanceMode != lastRebuildMode
        val headingDrifted = lastRebuildNorthDeg.isNaN() ||
            abs(GeoMath.shortestAngleDeltaDegrees(lastRebuildNorthDeg, nextOffset)) >= 3.2
        val destChanged = destinationPoint != lastRebuildDestPoint
        val needReanchor = currentOriginAnchor == null || routeChanged || geoShift >= 1.8

        if (needReanchor) {
            if (currentOriginAnchor == null || routeChanged) {
                anchoredWorldX = cameraPose.tx()
                anchoredWorldZ = cameraPose.tz()
            } else {
                // Hòa mượt vị trí neo mới tránh giật đường khi GPS nhảy bước
                anchoredWorldX += (cameraPose.tx() - anchoredWorldX) * 0.30f
                anchoredWorldZ += (cameraPose.tz() - anchoredWorldZ) * 0.30f
            }
            anchoredGeoOrigin = origin
        }

        val needRebuildCenterline = needReanchor ||
            modeChanged ||
            headingDrifted ||
            destChanged ||
            forwardWaypoints.size != lastRebuildWaypointCount ||
            smoothCurvedWorldRoute.size < 2

        if (needRebuildCenterline && forwardWaypoints.size >= 2) {
            val activeOrigin = anchoredGeoOrigin ?: origin
            val rawWorld = ArrayList<FloatArray>(forwardWaypoints.size)
            for (wp in forwardWaypoints) {
                val enu = GeoMath.toLocalEnu(activeOrigin, wp)
                val (wx, wz) = CompassWorldAligner.enuToArcoreHorizontal(
                    eastMeters = enu.eastMeters,
                    northMeters = enu.northMeters,
                    northToArcoreOffsetDeg = nextOffset
                )
                rawWorld += floatArrayOf(anchoredWorldX + wx, targetGroundY + 0.025f, anchoredWorldZ + wz)
            }

            smoothedRawWorldPoints = if (!routeChanged && smoothedRawWorldPoints.size == rawWorld.size) {
                rawWorld.mapIndexed { idx, target ->
                    val prev = smoothedRawWorldPoints[idx]
                    floatArrayOf(
                        prev[0] + (target[0] - prev[0]) * 0.16f,
                        targetGroundY + 0.025f,
                        prev[2] + (target[2] - prev[2]) * 0.16f
                    )
                }
            } else {
                rawWorld
            }

            smoothCurvedWorldRoute = RouteRibbonGeometry.smoothAndResampleCenterline(smoothedRawWorldPoints)
            lastRebuildRouteVersion = routeVersion
            lastRebuildMode = guidanceMode
            lastRebuildNorthDeg = nextOffset
            lastRebuildDestPoint = destinationPoint
            lastRebuildWaypointCount = forwardWaypoints.size
            lastClipCamX = Float.NaN
            lastClipCamZ = Float.NaN
        }

        val camMovedEnoughForClip = lastClipCamX.isNaN() ||
            hypot((cameraPose.tx() - lastClipCamX).toDouble(), (cameraPose.tz() - lastClipCamZ).toDouble()) >= 0.45

        if (needRebuildCenterline || camMovedEnoughForClip) {
            lastClipCamX = cameraPose.tx()
            lastClipCamZ = cameraPose.tz()

            val maxLen = if (guidanceMode == RibbonGuidanceMode.ARRIVAL_ZONE) {
                val rem = (distanceToDestinationMeters ?: 12.0).toFloat()
                rem.coerceIn(2.5f, 16.0f)
            } else {
                RouteRibbonGeometry.DEFAULT_MAX_RIBBON_LENGTH_METERS
            }
            val startClip = if (guidanceMode == RibbonGuidanceMode.ARRIVAL_ZONE) 0.85f else RouteRibbonGeometry.DEFAULT_START_CLIP_METERS
            cachedClippedCenterline = RouteRibbonGeometry.clipAndLimitWorldPath(
                points = smoothCurvedWorldRoute,
                camX = cameraPose.tx(),
                camZ = cameraPose.tz(),
                startClipMeters = startClip,
                maxLengthMeters = maxLen
            )

            cachedArrivalPad = if (guidanceMode == RibbonGuidanceMode.ARRIVAL_ZONE && destinationPoint != null) {
                val activeOrigin = anchoredGeoOrigin ?: origin
                val enuDest = GeoMath.toLocalEnu(activeOrigin, destinationPoint)
                val (dx, dz) = CompassWorldAligner.enuToArcoreHorizontal(
                    eastMeters = enuDest.eastMeters,
                    northMeters = enuDest.northMeters,
                    northToArcoreOffsetDeg = nextOffset
                )
                floatArrayOf(anchoredWorldX + dx, targetGroundY + 0.015f, anchoredWorldZ + dz)
            } else {
                null
            }
            cachedSignature++
        }

        return ResolvedRibbonPath(
            centerlineWorldPoints = cachedClippedCenterline,
            arrivalZoneCenter = cachedArrivalPad,
            geometrySignature = cachedSignature
        )
    }

    private fun geographicBearingFromEusQuaternion(q: FloatArray): Double? {
        if (q.size < 4) return null
        val qx = q[0].toDouble()
        val qy = q[1].toDouble()
        val qz = q[2].toDouble()
        val qw = q[3].toDouble()
        // Camera nhìn theo trục -Z trong EUS (+X Đông, +Y Lên, +Z Nam -> -Z = Bắc khi identity)
        val fwdEast = -2.0 * (qx * qz + qw * qy)
        val fwdNorth = 1.0 - 2.0 * (qx * qx + qy * qy)
        if (hypot(fwdEast, fwdNorth) < 0.20) return null
        val deg = Math.toDegrees(atan2(fwdEast, fwdNorth))
        return (deg + 360.0) % 360.0
    }

    private fun angleDeltaXZDeg(ax: Float, az: Float, bx: Float, bz: Float): Double {
        val la = hypot(ax.toDouble(), az.toDouble())
        val lb = hypot(bx.toDouble(), bz.toDouble())
        if (la < 1e-4 || lb < 1e-4) return 0.0
        val dot = ((ax * bx + az * bz) / (la * lb)).coerceIn(-1.0, 1.0)
        return Math.toDegrees(kotlin.math.acos(dot))
    }

    private fun mapVpsAvailability(availability: VpsAvailability): VpsCoverageStatus {
        return when (availability) {
            VpsAvailability.AVAILABLE -> VpsCoverageStatus.AVAILABLE
            VpsAvailability.UNAVAILABLE -> VpsCoverageStatus.UNAVAILABLE
            VpsAvailability.ERROR_NOT_AUTHORIZED -> VpsCoverageStatus.NOT_AUTHORIZED
            VpsAvailability.ERROR_NETWORK_CONNECTION,
            VpsAvailability.ERROR_RESOURCE_EXHAUSTED,
            VpsAvailability.ERROR_INTERNAL -> VpsCoverageStatus.ERROR
            VpsAvailability.UNKNOWN -> VpsCoverageStatus.UNKNOWN
        }
    }
}
