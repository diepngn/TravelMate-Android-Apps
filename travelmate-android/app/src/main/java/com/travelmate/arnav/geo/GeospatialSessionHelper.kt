package com.travelmate.arnav.geo

import android.content.Context
import com.google.ar.core.Config
import com.google.ar.core.Earth
import com.google.ar.core.Frame
import com.google.ar.core.GeospatialPose
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.VpsAvailability
import com.travelmate.arnav.domain.model.EnuVector
import com.travelmate.arnav.domain.model.ForwardRouteVertex
import com.travelmate.arnav.domain.model.GeoPoint
import com.travelmate.arnav.domain.model.GeospatialLocalizationStatus
import com.travelmate.arnav.domain.model.GeospatialSnapshot
import com.travelmate.arnav.domain.model.RibbonGuidanceMode
import com.travelmate.arnav.domain.model.RouteProgressSnapshot
import com.travelmate.arnav.domain.model.VpsCoverageStatus
import com.travelmate.arnav.domain.model.WalkRoute
import com.travelmate.arnav.routing.RouteRibbonGeometry
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

data class ResolvedRibbonPath(
    val centerlineWorldPoints: List<FloatArray>,
    val arrivalZoneCenter: FloatArray?,
    val geometrySignature: Long,
    val ribbonWidthMeters: Float = RouteRibbonGeometry.DEFAULT_RIBBON_WIDTH_METERS,
    val alignmentDiagnostics: RouteAlignmentDiagnostics = RouteAlignmentDiagnostics()
)

/**
 * Điều phối Geospatial Pose, kiểm tra phủ VPS, Terrain Anchors và phép chuyển tọa độ Bản đồ -> ARCore World
 * ưu tiên `Earth.getPose()` + EUS đồng nhất khi tracking, kèm fallback GPS + La bàn đồng bộ nguyên tử.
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

    @Volatile
    private var activeEarth: Earth? = null

    @Volatile
    private var latestEarthGeoPose: GeospatialPose? = null

    @Volatile
    private var latestGeoSnapshot: GeospatialSnapshot = GeospatialSnapshot()

    private var anchoredGeoOrigin: GeoPoint? = null
    private var anchoredWorldX: Float = 0f
    private var anchoredWorldZ: Float = 0f
    private var smoothedAnchorGroundY: Float? = null

    private var earthProbeOrigin: GeoPoint? = null
    private var cachedProbeWorldX: Float = 0f
    private var cachedProbeWorldZ: Float = 0f
    private var cachedNorthVecX: Float = 0f
    private var cachedNorthVecZ: Float = -10f
    private var cachedTransformMode: String = "NONE"
    private var cachedMaxDisplayRange: Float = RouteRibbonGeometry.DEFAULT_MAX_RIBBON_LENGTH_METERS
    private var worldByStableIndex: MutableMap<Int, FloatArray> = HashMap()

    private var lastRebuildRouteVersion: Int = -1
    private var lastRebuildMode: RibbonGuidanceMode? = null
    private var lastRebuildNorthDeg: Double = Double.NaN
    private var lastRebuildDestPoint: GeoPoint? = null
    private var lastRebuildFirstStableIdx: Int = Int.MIN_VALUE
    private var lastRebuildLastStableIdx: Int = Int.MIN_VALUE
    private var lastClipCamX: Float = Float.NaN
    private var lastClipCamZ: Float = Float.NaN
    private var smoothCurvedWorldRoute: List<FloatArray> = emptyList()
    private var cachedClippedCenterline: List<FloatArray> = emptyList()
    private var cachedArrivalPad: FloatArray? = null
    private var cachedSignature: Long = 0L
    private var lastDiagEmitMs: Long = 0L
    private var lastDiagRouteVersion: Int = -1
    private var lastReanchorReason: String = "INIT"
    private var lastGeospatialAlignmentErrorMeters: Double? = null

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
        activeEarth = null
        latestEarthGeoPose = null
        latestGeoSnapshot = GeospatialSnapshot()
        vpsStatus = VpsCoverageStatus.UNKNOWN
        vpsAvailabilityName = "UNKNOWN"
        vpsCheckedForCoordKey = null
        smoothedNorthOffsetDeg = null
        lastGeospatialCameraPoseDeg = null
        clearStablePathCache()
    }

    private fun clearStablePathCache() {
        anchoredGeoOrigin = null
        earthProbeOrigin = null
        cachedTransformMode = "NONE"
        worldByStableIndex.clear()
        smoothedAnchorGroundY = null
        lastRebuildRouteVersion = -1
        lastRebuildMode = null
        lastRebuildNorthDeg = Double.NaN
        lastRebuildDestPoint = null
        lastRebuildFirstStableIdx = Int.MIN_VALUE
        lastRebuildLastStableIdx = Int.MIN_VALUE
        lastClipCamX = Float.NaN
        lastClipCamZ = Float.NaN
        smoothCurvedWorldRoute = emptyList()
        cachedClippedCenterline = emptyList()
        cachedArrivalPad = null
        uturnAnchored = false
        uturnCachedLoop = emptyList()
        lastReanchorReason = "CLEAR"
        lastGeospatialAlignmentErrorMeters = null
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
        activeEarth = earth
        if (earth == null) {
            latestEarthGeoPose = null
            val snap = GeospatialSnapshot(
                status = GeospatialLocalizationStatus.DISABLED,
                vpsStatus = vpsStatus,
                vpsAvailabilityName = vpsAvailabilityName,
                compassHeadingDegrees = compassHeadingProvider.smoothedHeadingDegrees,
                earthStateName = "NULL",
                earthTrackingStateName = "UNAVAILABLE",
                fallbackReason = "session.earth is null (GeospatialMode disabled or unavailable)"
            )
            latestGeoSnapshot = snap
            return snap
        }

        val earthStateName = earth.earthState.name
        val earthTrackingStateName = earth.trackingState.name
        val tracking = earth.trackingState == TrackingState.TRACKING
        val pose = if (tracking) runCatching { earth.cameraGeospatialPose }.getOrNull() else null
        latestEarthGeoPose = pose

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
        val snap = GeospatialSnapshot(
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
        latestGeoSnapshot = snap
        return snap
    }

    /**
     * Xuất tuyến Route Ribbon bám tuyến bản đồ ổn định trong không gian ARCore World:
     *  - Ưu tiên tuyệt đối `Earth.getPose()` + cao độ ellipsoid WGS84 đồng nhất + TerrainAnchor Y khi Earth đang TRACKING
     *  - Chuyển sang ENU + Căn hướng nguyên tử khi ở chế độ dự phòng (không làm lệch gốc neo 30%/70%)
     *  - Smooth từng đỉnh theo `stableIndex` bất biến, giữ nguyên mọi góc rẽ & điều chỉnh tầm hiển thị theo độ tin cậy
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
        routeVersion: Int = 0,
        forwardVertices: List<ForwardRouteVertex> = emptyList(),
        gpsAccuracyMeters: Float? = null,
        progressSnapshot: RouteProgressSnapshot? = null,
        walkRoute: WalkRoute? = null,
        rerouteReason: String? = null,
        isCameraTracking: Boolean = true
    ): ResolvedRibbonPath {
        val prevGroundY = smoothedAnchorGroundY
        val targetGroundY = if (prevGroundY == null || abs(estimatedGroundY - prevGroundY) >= 0.08f) {
            if (prevGroundY == null) estimatedGroundY else prevGroundY + (estimatedGroundY - prevGroundY) * 0.08f
        } else {
            prevGroundY
        }
        smoothedAnchorGroundY = targetGroundY

        val displayPolicy = ConfidenceRibbonPolicy.evaluate(
            geo = latestGeoSnapshot,
            gpsAccuracyMeters = gpsAccuracyMeters,
            isCameraTracking = isCameraTracking
        )
        if (!displayPolicy.visible) {
            val diag = buildDiagnosticsSnapshot(
                transformMode = "HIDDEN:${displayPolicy.reason}",
                displayPolicy = displayPolicy,
                renderedPoints = emptyList(),
                routeVersion = routeVersion,
                progressSnapshot = progressSnapshot,
                walkRoute = walkRoute,
                rerouteReason = rerouteReason
            )
            emitThrottledDiagnostics(diag, routeVersion)
            return ResolvedRibbonPath(
                centerlineWorldPoints = emptyList(),
                arrivalZoneCenter = null,
                geometrySignature = cachedSignature,
                ribbonWidthMeters = displayPolicy.widthMeters,
                alignmentDiagnostics = diag
            )
        }

        val zAxis = cameraPose.zAxis
        val camFwdX = -zAxis[0]
        val camFwdZ = -zAxis[2]

        // Chế độ đi sai hướng -> chỉ dùng vòng quay đầu gọn khi chưa có tuyến quay đầu ORS hợp lệ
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
                lastReanchorReason = "WRONG_WAY_UTURN_CUE"
                cachedSignature++
            }
            val diag = buildDiagnosticsSnapshot(
                transformMode = "UTURN_CUE",
                displayPolicy = displayPolicy,
                renderedPoints = uturnCachedLoop,
                routeVersion = routeVersion,
                progressSnapshot = progressSnapshot,
                walkRoute = walkRoute,
                rerouteReason = rerouteReason
            )
            emitThrottledDiagnostics(diag, routeVersion)
            return ResolvedRibbonPath(
                centerlineWorldPoints = uturnCachedLoop,
                arrivalZoneCenter = null,
                geometrySignature = cachedSignature,
                ribbonWidthMeters = displayPolicy.widthMeters.coerceAtMost(1.30f),
                alignmentDiagnostics = diag
            )
        }

        uturnAnchored = false
        val effectiveVertices = if (forwardVertices.isNotEmpty()) {
            forwardVertices
        } else {
            forwardWaypoints.mapIndexed { idx, pt ->
                ForwardRouteVertex(
                    point = pt,
                    routeDistanceMeters = idx.toDouble(),
                    stableIndex = idx,
                    isCorner = false
                )
            }
        }
        val arrivalTargetGeo = progressSnapshot?.accessibleEndpointPoint
            ?: walkRoute?.let {
                val gap = it.accessibleEndpointGapMeters
                    ?: it.rawWaypoints.lastOrNull()?.let { endPt -> GeoMath.haversineDistanceMeters(endPt, it.destinationPoint) }
                    ?: 0.0
                if (it.entranceVerified && gap <= 6.0) it.destinationPoint else it.rawWaypoints.lastOrNull()
            }
            ?: effectiveVertices.lastOrNull()?.point
            ?: destinationPoint

        if (effectiveVertices.size < 2 && arrivalTargetGeo == null) {
            return ResolvedRibbonPath(emptyList(), null, cachedSignature)
        }

        val earth = activeEarth
        val geoPose = latestEarthGeoPose
        val canUseEarthPose = earth != null &&
            earth.trackingState == TrackingState.TRACKING &&
            geoPose != null &&
            geoPose.horizontalAccuracy <= EARTH_TRANSFORM_MAX_H_ACC_M &&
            geoPose.orientationYawAccuracy <= EARTH_TRANSFORM_MAX_YAW_ACC_DEG

        val routeChanged = routeVersion != lastRebuildRouteVersion
        if (routeChanged) {
            worldByStableIndex.clear()
            earthProbeOrigin = null
            anchoredGeoOrigin = null
        }

        val modeChanged = guidanceMode != lastRebuildMode
        val destChanged = arrivalTargetGeo != lastRebuildDestPoint
        val rangeDelta = abs(displayPolicy.maxLengthMeters - cachedMaxDisplayRange) >= 2.5f
        val firstStableIdx = effectiveVertices.firstOrNull()?.stableIndex ?: Int.MIN_VALUE
        val lastStableIdx = effectiveVertices.lastOrNull()?.stableIndex ?: Int.MIN_VALUE
        val windowChanged = firstStableIdx != lastRebuildFirstStableIdx || lastStableIdx != lastRebuildLastStableIdx

        val trackedAnchors = terrainAnchorManager.resolvedAnchors()
        var transformModeName = cachedTransformMode

        if (canUseEarthPose) {
            checkNotNull(earth)
            checkNotNull(geoPose)
            transformModeName = "EARTH_POSE"
            // Altitude trong ARCore Earth là WGS84 ellipsoid: suy ra cao độ mặt đất từ camera pose trên cùng hệ quy chiếu
            val streetWgs84Alt = geoPose.altitude - (cameraPose.ty() - targetGroundY)
            val probeCandidate = earthProbeOrigin ?: effectiveVertices.firstOrNull()?.point ?: arrivalTargetGeo
            val probeMovedFar = probeCandidate != null && earthProbeOrigin != null &&
                GeoMath.haversineDistanceMeters(earthProbeOrigin!!, probeCandidate) >= 45.0

            var earthTransformShifted = false
            var earthShiftReason = ""
            if (probeCandidate != null) {
                val probePose = runCatching {
                    earth.getPose(probeCandidate.latitude, probeCandidate.longitude, streetWgs84Alt, 0f, 0f, 0f, 1f)
                }.getOrNull()
                val northPt = GeoMath.enuToGeoPoint(probeCandidate, EnuVector(0.0, 10.0))
                val northPose = runCatching {
                    earth.getPose(northPt.latitude, northPt.longitude, streetWgs84Alt, 0f, 0f, 0f, 1f)
                }.getOrNull()

                if (probePose != null && northPose != null) {
                    val curNx = northPose.tx() - probePose.tx()
                    val curNz = northPose.tz() - probePose.tz()
                    if (earthProbeOrigin == null || probeMovedFar || cachedTransformMode != "EARTH_POSE") {
                        earthTransformShifted = true
                        earthShiftReason = if (probeMovedFar) "EARTH_PROBE_ADVANCE" else "EARTH_INIT"
                    } else {
                        val shiftM = hypot(
                            (probePose.tx() - cachedProbeWorldX).toDouble(),
                            (probePose.tz() - cachedProbeWorldZ).toDouble()
                        )
                        val yawDriftDeg = angleDeltaXZDeg(curNx, curNz, cachedNorthVecX, cachedNorthVecZ)
                        if (shiftM >= 0.45) {
                            earthTransformShifted = true
                            earthShiftReason = String.format(java.util.Locale.US, "EARTH_SHIFT_%.2fm", shiftM)
                        } else if (yawDriftDeg >= 1.8) {
                            earthTransformShifted = true
                            earthShiftReason = String.format(java.util.Locale.US, "EARTH_YAW_%.1fdeg", yawDriftDeg)
                        }
                    }
                    if (earthTransformShifted) {
                        earthProbeOrigin = probeCandidate
                        cachedProbeWorldX = probePose.tx()
                        cachedProbeWorldZ = probePose.tz()
                        cachedNorthVecX = curNx
                        cachedNorthVecZ = curNz
                    }
                }
            }

            // Đo sai lệch giữa Earth Pose và camera thật trên mặt phẳng XZ để chẩn đoán alignment error
            lastGeospatialAlignmentErrorMeters = runCatching {
                val camEarthPose = earth.getPose(geoPose.latitude, geoPose.longitude, streetWgs84Alt, 0f, 0f, 0f, 1f)
                hypot((camEarthPose.tx() - cameraPose.tx()).toDouble(), (camEarthPose.tz() - cameraPose.tz()).toDouble())
            }.getOrNull()

            val needRebuild = routeChanged ||
                modeChanged ||
                destChanged ||
                rangeDelta ||
                earthTransformShifted ||
                cachedTransformMode != "EARTH_POSE" ||
                windowChanged ||
                smoothCurvedWorldRoute.size < 2

            if (needRebuild && effectiveVertices.size >= 2) {
                lastReanchorReason = when {
                    routeChanged -> "ROUTE_CHANGED"
                    earthShiftReason.isNotBlank() -> earthShiftReason
                    windowChanged -> "WINDOW_ADVANCE"
                    modeChanged -> "MODE_${guidanceMode.name}"
                    else -> "REFRESH"
                }

                val nextStableMap = HashMap<Int, FloatArray>(effectiveVertices.size)
                val rawWorld = ArrayList<FloatArray>(effectiveVertices.size)
                for (v in effectiveVertices) {
                    val wpPose = runCatching {
                        earth.getPose(v.point.latitude, v.point.longitude, streetWgs84Alt, 0f, 0f, 0f, 1f)
                    }.getOrNull() ?: continue

                    val resolvedY = resolveSurfaceYWithTerrainAnchors(
                        pt = v.point,
                        baselineSurfaceY = targetGroundY + 0.015f,
                        anchors = trackedAnchors
                    )
                    var wx = wpPose.tx()
                    var wz = wpPose.tz()
                    val prevWorld = if (!routeChanged && v.stableIndex >= 0 && v.stableIndex < 1_000_000) {
                        worldByStableIndex[v.stableIndex]
                    } else {
                        null
                    }
                    if (prevWorld != null) {
                        wx = prevWorld[0] + (wx - prevWorld[0]) * 0.30f
                        wz = prevWorld[2] + (wz - prevWorld[2]) * 0.30f
                    }
                    val worldPt = floatArrayOf(wx, resolvedY, wz)
                    rawWorld += worldPt
                    nextStableMap[v.stableIndex] = worldPt
                }

                if (rawWorld.size >= 2) {
                    worldByStableIndex = nextStableMap
                    smoothCurvedWorldRoute = buildRightCurbSmoothCenterline(
                        rawWorld = rawWorld,
                        arrivalTargetGeo = arrivalTargetGeo,
                        effectiveVertices = effectiveVertices
                    )
                    cachedTransformMode = transformModeName
                    cachedMaxDisplayRange = displayPolicy.maxLengthMeters
                    lastRebuildRouteVersion = routeVersion
                    lastRebuildMode = guidanceMode
                    lastRebuildDestPoint = arrivalTargetGeo
                    lastRebuildFirstStableIdx = firstStableIdx
                    lastRebuildLastStableIdx = lastStableIdx
                    lastClipCamX = Float.NaN
                    lastClipCamZ = Float.NaN
                }
            }
        } else {
            transformModeName = "FALLBACK_ENU"
            val origin = userOrigin ?: effectiveVertices.firstOrNull()?.point
                ?: return ResolvedRibbonPath(emptyList(), null, cachedSignature)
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
                else CompassWorldAligner.updateSmoothedAngleDegrees(currentOffset, targetOffset, alpha = 0.05)
            }
            smoothedNorthOffsetDeg = nextOffset

            val currentOriginAnchor = anchoredGeoOrigin
            val geoShift = currentOriginAnchor?.let { GeoMath.haversineDistanceMeters(it, origin) } ?: Double.MAX_VALUE
            val headingDrifted = lastRebuildNorthDeg.isNaN() ||
                abs(GeoMath.shortestAngleDeltaDegrees(lastRebuildNorthDeg, nextOffset)) >= 3.2
            val acceptableGpsForReanchor = gpsAccuracyMeters == null || gpsAccuracyMeters <= 18.0f
            val needReanchor = currentOriginAnchor == null ||
                routeChanged ||
                cachedTransformMode != "FALLBACK_ENU" ||
                (geoShift >= 3.5 && acceptableGpsForReanchor)

            if (needReanchor) {
                // Cập nhật đồng bộ 100% cặp (anchoredGeoOrigin, anchoredWorldX/Z) để không tạo độ lệch tích lũy
                anchoredGeoOrigin = origin
                anchoredWorldX = cameraPose.tx()
                anchoredWorldZ = cameraPose.tz()
                lastReanchorReason = when {
                    routeChanged -> "FALLBACK_ROUTE_CHANGED"
                    currentOriginAnchor == null -> "FALLBACK_INIT"
                    cachedTransformMode != "FALLBACK_ENU" -> "FALLBACK_SWITCH"
                    else -> String.format(java.util.Locale.US, "FALLBACK_GPS_SHIFT_%.1fm", geoShift)
                }
            }
            lastGeospatialAlignmentErrorMeters = geoPose?.horizontalAccuracy

            val needRebuild = needReanchor ||
                modeChanged ||
                headingDrifted ||
                destChanged ||
                rangeDelta ||
                windowChanged ||
                smoothCurvedWorldRoute.size < 2

            if (needRebuild && effectiveVertices.size >= 2) {
                val activeOrigin = anchoredGeoOrigin ?: origin
                val nextStableMap = HashMap<Int, FloatArray>(effectiveVertices.size)
                val rawWorld = ArrayList<FloatArray>(effectiveVertices.size)
                for (v in effectiveVertices) {
                    val enu = GeoMath.toLocalEnu(activeOrigin, v.point)
                    val (wx0, wz0) = CompassWorldAligner.enuToArcoreHorizontal(
                        eastMeters = enu.eastMeters,
                        northMeters = enu.northMeters,
                        northToArcoreOffsetDeg = nextOffset
                    )
                    var wx = anchoredWorldX + wx0
                    var wz = anchoredWorldZ + wz0
                    val prevWorld = if (!routeChanged && v.stableIndex >= 0 && v.stableIndex < 1_000_000) {
                        worldByStableIndex[v.stableIndex]
                    } else {
                        null
                    }
                    if (prevWorld != null) {
                        wx = prevWorld[0] + (wx - prevWorld[0]) * 0.25f
                        wz = prevWorld[2] + (wz - prevWorld[2]) * 0.25f
                    }
                    val worldPt = floatArrayOf(wx, targetGroundY + 0.015f, wz)
                    rawWorld += worldPt
                    nextStableMap[v.stableIndex] = worldPt
                }

                worldByStableIndex = nextStableMap
                smoothCurvedWorldRoute = buildRightCurbSmoothCenterline(
                    rawWorld = rawWorld,
                    arrivalTargetGeo = arrivalTargetGeo,
                    effectiveVertices = effectiveVertices
                )
                cachedTransformMode = transformModeName
                cachedMaxDisplayRange = displayPolicy.maxLengthMeters
                lastRebuildRouteVersion = routeVersion
                lastRebuildMode = guidanceMode
                lastRebuildNorthDeg = nextOffset
                lastRebuildDestPoint = arrivalTargetGeo
                lastRebuildFirstStableIdx = firstStableIdx
                lastRebuildLastStableIdx = lastStableIdx
                lastClipCamX = Float.NaN
                lastClipCamZ = Float.NaN
            }
        }

        val camMovedEnoughForClip = lastClipCamX.isNaN() ||
            hypot((cameraPose.tx() - lastClipCamX).toDouble(), (cameraPose.tz() - lastClipCamZ).toDouble()) >= 0.45

        if (cachedClippedCenterline.isEmpty() ||
            routeChanged ||
            modeChanged ||
            destChanged ||
            rangeDelta ||
            windowChanged ||
            camMovedEnoughForClip
        ) {
            lastClipCamX = cameraPose.tx()
            lastClipCamZ = cameraPose.tz()

            val maxLen = if (guidanceMode == RibbonGuidanceMode.ARRIVAL_ZONE) {
                val rem = (progressSnapshot?.distanceRemainingMeters ?: distanceToDestinationMeters ?: 12.0).toFloat()
                rem.coerceIn(2.5f, minOf(15.0f, displayPolicy.maxLengthMeters))
            } else {
                displayPolicy.maxLengthMeters
            }
            val startClip = if (guidanceMode == RibbonGuidanceMode.ARRIVAL_ZONE) 0.85f else RouteRibbonGeometry.DEFAULT_START_CLIP_METERS
            cachedClippedCenterline = RouteRibbonGeometry.clipAndLimitWorldPath(
                points = smoothCurvedWorldRoute,
                camX = cameraPose.tx(),
                camZ = cameraPose.tz(),
                startClipMeters = startClip,
                maxLengthMeters = maxLen
            )

            cachedArrivalPad = if (guidanceMode == RibbonGuidanceMode.ARRIVAL_ZONE && arrivalTargetGeo != null) {
                computeArrivalPadWorld(
                    earth = if (canUseEarthPose) earth else null,
                    geoPose = if (canUseEarthPose) geoPose else null,
                    cameraPose = cameraPose,
                    targetGroundY = targetGroundY,
                    padGeo = arrivalTargetGeo
                )
            } else {
                null
            }
            cachedSignature++
        }

        val diag = buildDiagnosticsSnapshot(
            transformMode = transformModeName,
            displayPolicy = displayPolicy,
            renderedPoints = cachedClippedCenterline,
            routeVersion = routeVersion,
            progressSnapshot = progressSnapshot,
            walkRoute = walkRoute,
            rerouteReason = rerouteReason
        )
        emitThrottledDiagnostics(diag, routeVersion)

        return ResolvedRibbonPath(
            centerlineWorldPoints = cachedClippedCenterline,
            arrivalZoneCenter = cachedArrivalPad,
            geometrySignature = cachedSignature,
            ribbonWidthMeters = displayPolicy.widthMeters,
            alignmentDiagnostics = diag
        )
    }

    private fun buildRightCurbSmoothCenterline(
        rawWorld: List<FloatArray>,
        arrivalTargetGeo: GeoPoint?,
        effectiveVertices: List<ForwardRouteVertex>
    ): List<FloatArray> {
        val windowReachesDestination = arrivalTargetGeo != null &&
            effectiveVertices.lastOrNull()?.point?.let {
                GeoMath.haversineDistanceMeters(it, arrivalTargetGeo) <= 4.0
            } == true
        val offsetRight = RouteRibbonGeometry.offsetCenterlineRightXZ(
            rawPoints = rawWorld,
            rightOffsetMeters = RouteRibbonGeometry.DEFAULT_RIGHT_LANE_OFFSET_METERS,
            taperEndToZero = windowReachesDestination
        )
        return RouteRibbonGeometry.smoothAndResampleCenterline(
            rawPoints = offsetRight,
            cornerRadiusMeters = RouteRibbonGeometry.DEFAULT_CORNER_RADIUS_METERS
        )
    }

    private fun resolveSurfaceYWithTerrainAnchors(
        pt: GeoPoint,
        baselineSurfaceY: Float,
        anchors: List<ResolvedTerrainAnchor>
    ): Float {
        if (anchors.isEmpty()) return baselineSurfaceY
        var weightSum = 0.0
        var weightedY = 0.0
        for (anc in anchors) {
            val dist = GeoMath.haversineDistanceMeters(pt, anc.point)
            if (dist <= 12.0) {
                val clampedY = anc.worldY.toDouble().coerceIn(baselineSurfaceY - 0.35, baselineSurfaceY + 0.35)
                val w = 1.0 / (1.0 + dist * dist * 0.25)
                weightedY += clampedY * w
                weightSum += w
            }
        }
        if (weightSum <= 1e-6) return baselineSurfaceY
        val anchorAvgY = (weightedY / weightSum).toFloat()
        return baselineSurfaceY + (anchorAvgY - baselineSurfaceY) * 0.35f
    }

    private fun computeArrivalPadWorld(
        earth: Earth?,
        geoPose: GeospatialPose?,
        cameraPose: Pose,
        targetGroundY: Float,
        padGeo: GeoPoint
    ): FloatArray? {
        if (earth != null && geoPose != null && earth.trackingState == TrackingState.TRACKING) {
            val streetAlt = geoPose.altitude - (cameraPose.ty() - targetGroundY)
            val padPose = runCatching {
                earth.getPose(padGeo.latitude, padGeo.longitude, streetAlt, 0f, 0f, 0f, 1f)
            }.getOrNull()
            if (padPose != null) {
                return floatArrayOf(padPose.tx(), targetGroundY + 0.015f, padPose.tz())
            }
        }
        val activeOrigin = anchoredGeoOrigin ?: return null
        val offset = smoothedNorthOffsetDeg ?: return null
        val enuDest = GeoMath.toLocalEnu(activeOrigin, padGeo)
        val (dx, dz) = CompassWorldAligner.enuToArcoreHorizontal(
            eastMeters = enuDest.eastMeters,
            northMeters = enuDest.northMeters,
            northToArcoreOffsetDeg = offset
        )
        return floatArrayOf(anchoredWorldX + dx, targetGroundY + 0.015f, anchoredWorldZ + dz)
    }

    private fun buildDiagnosticsSnapshot(
        transformMode: String,
        displayPolicy: RibbonDisplayPolicy,
        renderedPoints: List<FloatArray>,
        routeVersion: Int,
        progressSnapshot: RouteProgressSnapshot?,
        walkRoute: WalkRoute?,
        rerouteReason: String?
    ): RouteAlignmentDiagnostics {
        var renderLen = 0f
        for (i in 1 until renderedPoints.size) {
            val a = renderedPoints[i - 1]
            val b = renderedPoints[i]
            renderLen += hypot((b[0] - a[0]).toDouble(), (b[2] - a[2]).toDouble()).toFloat()
        }
        val anchorDiag = terrainAnchorManager.diagnostics()
        return RouteAlignmentDiagnostics(
            provider = walkRoute?.provider ?: "OPENROUTESERVICE",
            routeVersion = routeVersion,
            transformMode = transformMode,
            rawWaypointCount = progressSnapshot?.rawWaypointCount ?: walkRoute?.rawWaypoints?.size ?: 0,
            resampledWaypointCount = progressSnapshot?.resampledWaypointCount ?: 0,
            droppedWaypointCount = progressSnapshot?.droppedWaypointCount ?: 0,
            rawLengthMeters = progressSnapshot?.rawRouteLengthMeters ?: 0.0,
            processedLengthMeters = progressSnapshot?.resampledRouteLengthMeters ?: 0.0,
            renderedLengthMeters = renderLen,
            renderedPointCount = renderedPoints.size,
            activeSegmentIndex = progressSnapshot?.activeSegmentIndex ?: 0,
            traversedMeters = progressSnapshot?.traversedDistanceMeters ?: 0.0,
            remainingMeters = progressSnapshot?.distanceRemainingMeters ?: 0.0,
            nextManeuver = progressSnapshot?.nextStep?.maneuver?.name,
            distanceToNextManeuverMeters = progressSnapshot?.distanceToNextManeuverMeters,
            distanceToRouteMeters = progressSnapshot?.distanceToRouteMeters ?: 0.0,
            geospatialAlignmentErrorMeters = lastGeospatialAlignmentErrorMeters,
            reanchorReason = lastReanchorReason,
            terrainAnchorState = "${anchorDiag.lastResolveStateName ?: "NONE"}(active=${anchorDiag.activeCount},fail=${anchorDiag.failedCount})",
            geometrySignature = cachedSignature,
            rerouteReason = rerouteReason,
            visibleMaxRangeMeters = displayPolicy.maxLengthMeters,
            confidenceTier = displayPolicy.tier
        )
    }

    private fun emitThrottledDiagnostics(diag: RouteAlignmentDiagnostics, routeVersion: Int) {
        val now = System.currentTimeMillis()
        if (routeVersion != lastDiagRouteVersion || now - lastDiagEmitMs >= 2_500L) {
            lastDiagEmitMs = now
            lastDiagRouteVersion = routeVersion
            ArDiagnosticsLogger.info("RouteAlign", diag.toLogLine())
        }
    }

    companion object {
        private const val EARTH_TRANSFORM_MAX_H_ACC_M = 18.0
        private const val EARTH_TRANSFORM_MAX_YAW_ACC_DEG = 28.0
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
