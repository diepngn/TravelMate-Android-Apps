package com.travelmate.android.ui.ar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.travelmate.android.data.model.WalkingRouteRequest
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmGreen
import com.travelmate.android.ui.theme.TmOrange
import com.travelmate.arnav.domain.model.ArCapabilityReport
import com.travelmate.arnav.domain.model.ArDestination
import com.travelmate.arnav.domain.model.GeoPoint
import com.travelmate.arnav.domain.model.NavManeuver
import com.travelmate.arnav.domain.model.OffRouteStatus
import com.travelmate.arnav.domain.model.RibbonGuidanceMode
import com.travelmate.arnav.domain.model.RouteProgressSnapshot
import com.travelmate.arnav.domain.model.WalkRoute
import com.travelmate.arnav.geo.ArLiveSessionSnapshot
import com.travelmate.arnav.geo.ArSessionState
import com.travelmate.arnav.geo.DeviceGeoFix
import com.travelmate.arnav.geo.DeviceLocationHelper
import com.travelmate.arnav.geo.SafetyAlertLevel
import com.travelmate.arnav.render.ArCameraSurfaceHost
import com.travelmate.arnav.routing.VietnameseManeuverFormatter
import com.travelmate.arnav.routing.WalkPathTracker
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

/**
 * Chế độ Camera AR Dẫn đường Thực tế Tăng cường (Giai đoạn 5–8):
 *  - Luồng camera sau + mũi tên 3D chuyển động bám mặt đường theo Depth/Gradient & Occlusion
 *  - Định vị kết hợp Geospatial VPS + TerrainAnchors và dự phòng GPS + La bàn
 *  - Cập nhật GPS liên tục khi đi bộ, tự động tính lại tuyến khi chệch > 15m (>= 3s),
 *    cảnh báo Scene Semantics an toàn và nhận biết đến nơi (<= 12m).
 */
@Composable
fun ArNavigationOverlay(
    destination: ArDestination,
    capabilityReport: ArCapabilityReport?,
    api: TravelMateApi,
    onChangeDestination: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var sessionSnapshot by remember(destination.stableKey) {
        mutableStateOf(ArLiveSessionSnapshot())
    }
    var routeReloadTrigger by remember { mutableIntStateOf(0) }
    var routeVersion by remember(destination.stableKey) { mutableIntStateOf(0) }
    var loadingRoute by remember { mutableStateOf(true) }
    var realFix by remember { mutableStateOf<DeviceGeoFix?>(null) }
    var activeWalkRoute by remember { mutableStateOf<WalkRoute?>(null) }
    var pathTracker by remember { mutableStateOf<WalkPathTracker?>(null) }
    var progressSnapshot by remember { mutableStateOf<RouteProgressSnapshot?>(null) }
    var routeError by remember { mutableStateOf<String?>(null) }
    var reroutingInProgress by remember { mutableStateOf(false) }
    var lastRerouteReason by remember { mutableStateOf<String?>(null) }

    val latestFix by rememberUpdatedState(realFix)
    val latestHeadingDeg by rememberUpdatedState(sessionSnapshot.geospatial.compassHeadingDegrees)

    LaunchedEffect(capabilityReport) {
        capabilityReport?.let { rep ->
            com.travelmate.arnav.geo.ArDiagnosticsLogger.info(
                "Capability",
                "arCore=${rep.arCoreStatus}, permissions=${rep.permissionState}, readiness=${rep.readiness}, " +
                    "depthSupported=${rep.depthSupported}, rawDepthSupported=${rep.rawDepthSupported}, " +
                    "rearCam=${rep.sensors.hasRearCamera}, compass=${rep.sensors.hasMagnetometer}, " +
                    "gyro=${rep.sensors.hasGyroscope}, gpsEnabled=${rep.sensors.isLocationEnabled}"
            )
        }
    }

    BackHandler(enabled = true, onBack = onDismiss)

    // Bước 1: Tải tuyến đi bộ ban đầu từ OpenRouteService bằng GPS thật của máy
    LaunchedEffect(destination.stableKey, routeReloadTrigger) {
        loadingRoute = true
        routeError = null

        val fix = realFix ?: DeviceLocationHelper.fetchRealLocation(context)
        if (fix == null) {
            loadingRoute = false
            routeError = "Đang chờ tín hiệu GPS thực tế từ điện thoại. Hãy bật GPS ngoài trời / gần cửa sổ."
            return@LaunchedEffect
        }
        realFix = fix

        runCatching {
            api.computeWalkingRoute(
                WalkingRouteRequest(
                    destinationType = destination.destinationType,
                    destinationId = destination.destinationId,
                    originLatitude = fix.latitude,
                    originLongitude = fix.longitude
                )
            )
        }.onSuccess { res ->
            val mapped = if (res.success && res.data != null) {
                TravelMateRouteMapper.toWalkRoute(res.data!!)
            } else {
                null
            }
            if (mapped != null) {
                activeWalkRoute = mapped
                routeVersion++
                lastRerouteReason = null
                val tracker = WalkPathTracker(mapped)
                pathTracker = tracker
                val initialSnap = tracker.updatePosition(
                    position = GeoPoint(fix.latitude, fix.longitude),
                    userHeadingDegrees = latestHeadingDeg,
                    gpsAccuracyMeters = fix.accuracyMeters
                )
                progressSnapshot = initialSnap
                com.travelmate.arnav.geo.ArDiagnosticsLogger.info(
                    "RouteLoad",
                    "provider=${mapped.provider}, ver=$routeVersion, rawPts=${mapped.rawWaypoints.size}, " +
                        "resPts=${initialSnap.resampledWaypointCount}, rawLen=${initialSnap.rawRouteLengthMeters.roundToInt()}m, " +
                        "resLen=${initialSnap.resampledRouteLengthMeters.roundToInt()}m, " +
                        "entranceVerified=${mapped.entranceVerified}, gap=${mapped.accessibleEndpointGapMeters}m"
                )
            } else {
                routeError = res.message ?: "Không nhận được hình học tuyến đi bộ hợp lệ."
            }
        }.onFailure { err ->
            routeError = ApiClient.extractErrorMessage(err, "Không thể kết nối Backend lấy tuyến đi bộ ORS.")
        }
        loadingRoute = false
    }

    // Bước 2: Lắng nghe luồng GPS liên tục khi đi bộ, phát hiện chệch hướng/ngược hướng (hysteresis) & đến nơi
    LaunchedEffect(destination.stableKey) {
        DeviceLocationHelper.locationFlow(context).collectLatest { fix ->
            realFix = fix
            val tracker = pathTracker ?: return@collectLatest
            val snap = tracker.updatePosition(
                position = GeoPoint(fix.latitude, fix.longitude),
                userHeadingDegrees = latestHeadingDeg,
                gpsAccuracyMeters = fix.accuracyMeters
            )
            progressSnapshot = snap

            if (snap.shouldRequestReroute && !reroutingInProgress) {
                reroutingInProgress = true
                val rerouteCause = if (snap.isWrongWay) {
                    "WRONG_WAY_OFF_ROUTE_${snap.distanceToRouteMeters.roundToInt()}m"
                } else {
                    "OFF_ROUTE_${snap.distanceToRouteMeters.roundToInt()}m"
                }
                lastRerouteReason = rerouteCause
                tracker.markRerouteTriggered()
                runCatching {
                    api.computeWalkingRoute(
                        WalkingRouteRequest(
                            destinationType = destination.destinationType,
                            destinationId = destination.destinationId,
                            originLatitude = fix.latitude,
                            originLongitude = fix.longitude,
                            bypassCache = true
                        )
                    )
                }.onSuccess { res ->
                    val rerouted = if (res.success && res.data != null) {
                        TravelMateRouteMapper.toWalkRoute(res.data!!)
                    } else {
                        null
                    }
                    if (rerouted != null) {
                        activeWalkRoute = rerouted
                        routeVersion++
                        val nextTracker = WalkPathTracker(rerouted)
                        pathTracker = nextTracker
                        progressSnapshot = nextTracker.updatePosition(
                            position = GeoPoint(fix.latitude, fix.longitude),
                            userHeadingDegrees = latestHeadingDeg,
                            gpsAccuracyMeters = fix.accuracyMeters
                        )
                    } else {
                        routeError = res.message ?: "Không tính lại được tuyến đi bộ hợp lệ."
                    }
                }.onFailure { err ->
                    routeError = ApiClient.extractErrorMessage(err, "Không thể tính lại tuyến đi bộ khi chệch đường.")
                }
                reroutingInProgress = false
            }
        }
    }

    // Bước 2b: Cập nhật hướng nhìn mỗi 1s khi người dùng xoay/đứng yên để xác định quay đầu mượt không cần di chuyển GPS
    LaunchedEffect(destination.stableKey) {
        while (true) {
            kotlinx.coroutines.delay(1_000L)
            val fix = latestFix ?: continue
            val tracker = pathTracker ?: continue
            progressSnapshot = tracker.updatePosition(
                position = GeoPoint(fix.latitude, fix.longitude),
                userHeadingDegrees = latestHeadingDeg,
                gpsAccuracyMeters = fix.accuracyMeters
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (sessionSnapshot.sessionState != ArSessionState.ERROR) {
            val userOriginPt = realFix?.let { GeoPoint(it.latitude, it.longitude) }
            val curSnap = progressSnapshot
            val forwardPts = curSnap?.forwardPathWindow
                ?: activeWalkRoute?.rawWaypoints
                ?: emptyList()
            val forwardVerts = curSnap?.forwardVertices ?: emptyList()
            ArCameraSurfaceHost(
                modifier = Modifier.fillMaxSize(),
                userOrigin = userOriginPt,
                forwardWaypoints = forwardPts,
                forwardVertices = forwardVerts,
                gpsAccuracyMeters = realFix?.accuracyMeters,
                progressSnapshot = curSnap,
                walkRoute = activeWalkRoute,
                rerouteReason = lastRerouteReason,
                guidanceMode = curSnap?.guidanceMode ?: RibbonGuidanceMode.NORMAL,
                destinationPoint = activeWalkRoute?.destinationPoint,
                distanceToDestinationMeters = curSnap?.distanceToDestinationMeters,
                hasRealForwardUturn = curSnap?.activeStep?.maneuver == NavManeuver.U_TURN,
                routeVersion = routeVersion,
                onSessionStateChanged = { snap -> sessionSnapshot = snap }
            )
        }

        // Top HUD: Thông tin điểm đến, Quãng đường còn lại & Cảnh báo an toàn Scene Semantics
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xCC0F172A),
                border = BorderStroke(1.dp, Color(0x33FFFFFF))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(shape = CircleShape, color = TmBlue.copy(alpha = 0.25f)) {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp).size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = destination.name,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val snap = progressSnapshot
                        val route = activeWalkRoute
                        val metaLine = when {
                            snap != null && snap.hasArrived -> "Đã đến phạm vi cổng điểm đến (<= 12m)"
                            snap != null -> "Còn ${snap.distanceRemainingMeters.roundToInt()}m • ~${(snap.estimatedSecondsRemaining + 59) / 60} phút đi bộ"
                            route != null -> "${route.totalDistanceMeters}m • ~${(route.totalDurationSeconds + 59) / 60} phút đi bộ"
                            else -> destination.address ?: "Đang tải tuyến đường..."
                        }
                        Text(
                            text = metaLine,
                            color = Color(0xFFCBD5E1),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0x33FFFFFF), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Đóng AR", tint = Color.White)
                    }
                }
            }

            // Trạng thái ARCore Tracking + Depth + Geospatial/Fallback
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (trackLabel, trackBg) = when (sessionSnapshot.sessionState) {
                    ArSessionState.ACTIVE -> when (sessionSnapshot.trackingState) {
                        TrackingState.TRACKING -> "ARCore đang theo dõi" to TmGreen
                        TrackingState.PAUSED -> trackingPausedMessage(sessionSnapshot.trackingFailureReason) to TmOrange
                        TrackingState.STOPPED -> "ARCore tạm dừng" to Color(0xFFDC2626)
                    }
                    ArSessionState.ERROR -> "Lỗi ARCore" to Color(0xFFDC2626)
                    else -> "Đang mở camera AR..." to TmBlue
                }

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0xCC0F172A),
                    border = BorderStroke(1.dp, trackBg.copy(alpha = 0.75f))
                ) {
                    Text(
                        text = trackLabel,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                val depthText = when {
                    sessionSnapshot.depthImageAvailable ->
                        "Depth 3D: Có dữ liệu (${sessionSnapshot.depthImageWidth}x${sessionSnapshot.depthImageHeight})"
                    sessionSnapshot.depthSupport?.automaticDepthSupported == true &&
                        sessionSnapshot.configuredDepthModeName == "AUTOMATIC" ->
                        "Depth 3D: Hỗ trợ (chờ frame)"
                    sessionSnapshot.depthSupport?.rawDepthSupported == true -> "Raw Depth: Hỗ trợ"
                    sessionSnapshot.depthSupport != null -> "Depth: Không khả dụng"
                    capabilityReport?.depthSupported == true -> "Depth: Hỗ trợ"
                    else -> "Depth: Kiểm tra"
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0xCC0F172A),
                    border = BorderStroke(1.dp, Color(0x44FFFFFF))
                ) {
                    Text(
                        text = depthText,
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Geospatial / Fallback badge
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = Color(0xCC0F172A),
                border = BorderStroke(
                    1.dp,
                    if (sessionSnapshot.geospatial.isGeospatialLocalized()) TmGreen.copy(alpha = 0.7f) else Color(0x44FFFFFF)
                )
            ) {
                val geoText = buildString {
                    append(sessionSnapshot.geospatial.badgeLabel())
                    if (sessionSnapshot.geospatial.activeTerrainAnchors > 0) {
                        append(" • ${sessionSnapshot.geospatial.activeTerrainAnchors} TerrainAnchor")
                    }
                }
                Text(
                    text = geoText,
                    color = Color(0xFFE2E8F0),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            // Cảnh báo an toàn ngữ cảnh Scene Semantics (tại chỗ, không dùng LLM)
            val safety = sessionSnapshot.safetyHint
            if (safety.level != SafetyAlertLevel.NONE && !safety.message.isNullOrBlank()) {
                val safetyColor = if (safety.level == SafetyAlertLevel.TRAFFIC_CAUTION) TmOrange else TmBlue
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xDE0F172A),
                    border = BorderStroke(1.dp, safetyColor.copy(alpha = 0.8f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = safetyColor, modifier = Modifier.size(16.dp))
                        Text(text = safety.message ?: "", color = Color.White, fontSize = 11.sp)
                    }
                }
            }
        }

        // Lỗi khởi tạo Camera / ARCore
        if (sessionSnapshot.sessionState == ArSessionState.ERROR) {
            Surface(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, TmOrange.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = TmOrange, modifier = Modifier.size(32.dp))
                    Text(text = sessionSnapshot.errorMessage ?: "Không khởi động được Camera ARCore.", color = Color.White, fontSize = 13.sp)
                    Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = TmBlue)) {
                        Text("Quay lại")
                    }
                }
            }
        }

        // Bottom Navigation HUD Card
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xDE0F172A),
            border = BorderStroke(1.dp, Color(0x33FFFFFF))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val snap = progressSnapshot
                when {
                    loadingRoute -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = TmBlue, strokeWidth = 2.dp)
                            Text("Đang lấy GPS thật và tải tuyến OpenRouteService...", color = Color.White, fontSize = 12.sp)
                        }
                    }
                    routeError != null -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = TmOrange, modifier = Modifier.size(18.dp))
                            Text(routeError ?: "", color = Color(0xFFFED7AA), fontSize = 12.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = { routeReloadTrigger++ }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Refresh, contentDescription = "Thử lại", tint = Color.White)
                            }
                        }
                    }
                    snap != null && snap.hasArrived -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TmGreen, modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Bạn đã đến ${destination.name}!", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Vui lòng quan sát lối vào cơ sở lưu trú phía trước.", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                            }
                        }
                    }
                    activeWalkRoute != null -> {
                        val activeRoute = activeWalkRoute!!
                        val currentStep = snap?.activeStep ?: activeRoute.steps.firstOrNull()
                        val maneuverIcon = when (currentStep?.maneuver) {
                            NavManeuver.TURN_LEFT, NavManeuver.SLIGHT_LEFT, NavManeuver.SHARP_LEFT, NavManeuver.KEEP_LEFT ->
                                Icons.Default.TurnLeft
                            NavManeuver.TURN_RIGHT, NavManeuver.SLIGHT_RIGHT, NavManeuver.SHARP_RIGHT, NavManeuver.KEEP_RIGHT ->
                                Icons.Default.TurnRight
                            else -> Icons.AutoMirrored.Filled.DirectionsWalk
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(maneuverIcon, contentDescription = null, tint = TmGreen)
                            Column(modifier = Modifier.weight(1f)) {
                                val mainInstruction = snap?.maneuverDisplayTitle
                                    ?: VietnameseManeuverFormatter.formatStepInstruction(currentStep)
                                Text(
                                    text = mainInstruction,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val upcomingText = snap?.nextManeuverDisplayTitle
                                    ?: VietnameseManeuverFormatter.formatUpcomingCue(
                                        snap?.nextStep,
                                        snap?.distanceToNextManeuverMeters
                                    )
                                upcomingText?.let { nextLine ->
                                    Text(
                                        text = nextLine,
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (!activeRoute.entranceVerified) {
                            Text(
                                text = "Chưa có tọa độ cổng đón riêng — dải AR dẫn tới mặt đường gần nhất, vui lòng quan sát cổng vào thực tế.",
                                color = Color(0xFFFDE68A),
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (snap?.isWrongWay == true && !snap.hasArrived) {
                            Text(
                                text = "Bạn đang đi ngược hướng — Quay đầu (đi thẳng ngắn rồi rẽ trái 2 lần) theo dải dẫn đường",
                                color = Color(0xFFFDE68A),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else if (reroutingInProgress || snap?.offRouteStatus == OffRouteStatus.OFF_ROUTE_CONFIRMED) {
                            Text(
                                text = "Phát hiện đi chệch tuyến (> 18m) — đang tính lại đường đi bộ...",
                                color = Color(0xFFFED7AA),
                                fontSize = 11.sp
                            )
                        }

                        realFix?.let { fix ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.GpsFixed, contentDescription = null, tint = TmBlue, modifier = Modifier.size(13.dp))
                                val gpsAccText = fix.accuracyMeters?.let {
                                    String.format(java.util.Locale.US, "%.1f", it)
                                } ?: "?"
                                val dirText = snap?.let { " • Hướng ${it.bearingToAheadDegrees.roundToInt()}°" } ?: ""
                                val offText = snap?.let { " • Lệch tuyến ${it.distanceToRouteMeters.roundToInt()}m" } ?: ""
                                Text(
                                    text = "GPS ±${gpsAccText}m$dirText$offText",
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Text(
                            text = "${activeRoute.attribution ?: "openrouteservice.org | OpenStreetMap contributors"} • Luôn chú ý quan sát thực tế khi di chuyển",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.sp
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onChangeDestination,
                        border = BorderStroke(1.dp, Color(0x55FFFFFF)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Đổi điểm đến", color = Color.White, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = if (snap?.hasArrived == true) TmGreen else TmBlue),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (snap?.hasArrived == true) Icons.Default.CheckCircle else Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (snap?.hasArrived == true) "Hoàn tất" else "Đóng AR", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

private fun trackingPausedMessage(reason: TrackingFailureReason): String {
    return when (reason) {
        TrackingFailureReason.INSUFFICIENT_LIGHT -> "Thiếu ánh sáng — đưa camera ra nơi sáng hơn"
        TrackingFailureReason.EXCESSIVE_MOTION -> "Di chuyển chậm lại để ARCore ổn định"
        TrackingFailureReason.INSUFFICIENT_FEATURES -> "Hướng camera xuống mặt đường/kết cấu rõ"
        TrackingFailureReason.CAMERA_UNAVAILABLE -> "Camera đang bận"
        else -> "Đang ổn định khung hình ARCore..."
    }
}
