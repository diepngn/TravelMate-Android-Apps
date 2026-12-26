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
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RoundaboutRight
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.TurnSharpLeft
import androidx.compose.material.icons.filled.TurnSharpRight
import androidx.compose.material.icons.filled.TurnSlightLeft
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.travelmate.arnav.render.ArCameraSurfaceHost
import com.travelmate.arnav.routing.ArNavigationHudFormatter
import com.travelmate.arnav.routing.WalkPathTracker
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

/**
 * Chế độ Camera AR Dẫn đường Thực tế Tăng cường (HUD tối giản kiểu bản đồ Turn-by-Turn):
 *  - Giữ toàn bộ khung hình camera & dải dẫn đường AR Route Ribbon thông thoáng
 *  - Banner trên hiển thị ngắn gọn hướng đi / đường rẽ hiện tại (+ thẻ "Sau đó" khi sắp rẽ)
 *  - Thanh dưới hiển thị thời gian còn lại (phút/giờ) + quãng đường (m dưới 1km, km từ 1km)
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

    // Tải tuyến đi bộ ban đầu từ OpenRouteService bằng GPS thật của máy
    LaunchedEffect(destination.stableKey, routeReloadTrigger) {
        loadingRoute = true
        routeError = null

        val fix = realFix ?: DeviceLocationHelper.fetchRealLocation(context)
        if (fix == null) {
            loadingRoute = false
            routeError = "Chưa có tín hiệu GPS"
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
                routeError = res.message ?: "Không tìm thấy tuyến đi bộ phù hợp."
            }
        }.onFailure { err ->
            routeError = ApiClient.extractErrorMessage(err, "Không thể tải tuyến đường.")
        }
        loadingRoute = false
    }

    // Lắng nghe GPS liên tục khi đi bộ & tự tính lại tuyến khi chệch đường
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
                    }
                }
                reroutingInProgress = false
            }
        }
    }

    // Cập nhật hướng nhìn mỗi 1s khi người dùng xoay/đứng yên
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

    val snap = progressSnapshot
    val activeRoute = activeWalkRoute
    val currentStep = snap?.activeStep ?: activeRoute?.steps?.firstOrNull()
    val hasArrived = snap?.hasArrived == true
    val isWrongWay = snap?.isWrongWay == true && !hasArrived

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (sessionSnapshot.sessionState != ArSessionState.ERROR) {
            val userOriginPt = realFix?.let { GeoPoint(it.latitude, it.longitude) }
            val forwardPts = snap?.forwardPathWindow
                ?: activeRoute?.rawWaypoints
                ?: emptyList()
            val forwardVerts = snap?.forwardVertices ?: emptyList()
            ArCameraSurfaceHost(
                modifier = Modifier.fillMaxSize(),
                userOrigin = userOriginPt,
                forwardWaypoints = forwardPts,
                forwardVertices = forwardVerts,
                gpsAccuracyMeters = realFix?.accuracyMeters,
                progressSnapshot = snap,
                walkRoute = activeRoute,
                rerouteReason = lastRerouteReason,
                guidanceMode = snap?.guidanceMode ?: RibbonGuidanceMode.NORMAL,
                destinationPoint = activeRoute?.destinationPoint,
                distanceToDestinationMeters = snap?.distanceToDestinationMeters,
                hasRealForwardUturn = currentStep?.maneuver == NavManeuver.U_TURN,
                routeVersion = routeVersion,
                onSessionStateChanged = { nextSnap -> sessionSnapshot = nextSnap }
            )
        }

        // Top HUD: Chỉ hiển thị hướng rẽ & tên đường ngắn gọn (+ thẻ "Sau đó" khi có bước rẽ tiếp)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            val bannerBg = when {
                hasArrived -> Color(0xED14532D)
                isWrongWay -> Color(0xED9A3412)
                else -> Color(0xED0F3D75)
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = bannerBg,
                border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                shadowElevation = 6.dp
            ) {
                when {
                    loadingRoute -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = "Đang tìm đường đi bộ...",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    routeError != null -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = routeError ?: "Chưa tải được đường đi",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { routeReloadTrigger++ },
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(Color(0x26FFFFFF), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Thử lại",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    else -> {
                        val primaryIcon = when {
                            hasArrived -> Icons.Default.Flag
                            isWrongWay -> Icons.Default.UTurnLeft
                            else -> maneuverVectorIcon(currentStep?.maneuver)
                        }
                        val primaryText = ArNavigationHudFormatter.formatPrimaryTurnBanner(
                            step = currentStep,
                            isWrongWay = isWrongWay,
                            hasArrived = hasArrived,
                            destinationName = destination.name
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = primaryIcon,
                                contentDescription = null,
                                tint = if (hasArrived) Color(0xFF86EFAC) else Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = primaryText,
                                color = Color.White,
                                fontSize = 20.sp,
                                lineHeight = 25.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Thẻ "Sau đó [mũi tên rẽ]" gắn gọn ngay dưới góc trái banner chính (chỉ hiện khi có khúc rẽ tiếp theo)
            val nextBadge = if (!loadingRoute && routeError == null) {
                ArNavigationHudFormatter.buildNextTurnBadge(
                    nextStep = snap?.nextStep,
                    distanceToManeuverMeters = snap?.distanceToNextManeuverMeters,
                    hasArrived = hasArrived,
                    isWrongWay = isWrongWay
                )
            } else {
                null
            }
            if (nextBadge != null) {
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xE80A2E5C),
                    border = BorderStroke(1.dp, Color(0x28FFFFFF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Sau đó",
                            color = Color(0xFFE2E8F0),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = maneuverVectorIcon(nextBadge.maneuver),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        val detailSuffix = buildList {
                            nextBadge.distanceText?.let(::add)
                            nextBadge.streetName?.let(::add)
                        }.joinToString(" · ")
                        if (detailSuffix.isNotEmpty()) {
                            Text(
                                text = detailSuffix,
                                color = Color(0xFFBFDBFE),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }
            }

            if (reroutingInProgress || (!loadingRoute && routeError == null && snap?.offRouteStatus == OffRouteStatus.OFF_ROUTE_CONFIRMED)) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0xE67C2D12),
                    border = BorderStroke(1.dp, Color(0x55FDBA74))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            color = Color(0xFFFED7AA),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Đang tìm lại đường...",
                            color = Color(0xFFFED7AA),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Lỗi khởi tạo Camera / ARCore
        if (sessionSnapshot.sessionState == ArSessionState.ERROR) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0F172A),
                border = BorderStroke(1.dp, TmOrange.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = TmOrange,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = sessionSnapshot.errorMessage ?: "Không mở được camera AR.",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                    Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = TmBlue)) {
                        Text("Quay lại")
                    }
                }
            }
        }

        // Bottom Compact Bar: Đóng | Thời gian đến + Quãng đường (m / km) + Điểm đến | Đổi điểm đến
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            shape = RoundedCornerShape(30.dp),
            color = Color(0xEB0B1324),
            border = BorderStroke(1.dp, Color(0x28FFFFFF)),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0x1FFFFFFF), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Đóng AR",
                        tint = Color.White
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val remainingMeters = snap?.distanceRemainingMeters
                        ?: activeRoute?.totalDistanceMeters?.toDouble()
                    val remainingSeconds = snap?.estimatedSecondsRemaining
                        ?: activeRoute?.totalDurationSeconds

                    when {
                        hasArrived -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF4ADE80),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Đã đến nơi",
                                    color = Color(0xFF4ADE80),
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = destination.name,
                                color = Color(0xFFCBD5E1),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        remainingMeters != null && remainingSeconds != null -> {
                            val durationText = ArNavigationHudFormatter.formatRemainingDuration(
                                seconds = remainingSeconds,
                                hasArrived = false
                            )
                            val distanceText = ArNavigationHudFormatter.formatRemainingDistance(remainingMeters)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = durationText,
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                                    contentDescription = null,
                                    tint = Color(0xFF4ADE80),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "$distanceText · ${destination.name}",
                                color = Color(0xFFCBD5E1),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        else -> {
                            Text(
                                text = destination.name,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (loadingRoute) "Đang tính thời gian..." else "Chạm nút phải để chọn điểm đến",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onChangeDestination,
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            if (hasArrived) TmGreen.copy(alpha = 0.25f) else TmBlue.copy(alpha = 0.25f),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Đổi điểm đến",
                        tint = if (hasArrived) Color(0xFF86EFAC) else Color(0xFF93C5FD)
                    )
                }
            }
        }
    }
}

private fun maneuverVectorIcon(maneuver: NavManeuver?): ImageVector = when (maneuver) {
    NavManeuver.TURN_LEFT, NavManeuver.KEEP_LEFT -> Icons.Default.TurnLeft
    NavManeuver.TURN_RIGHT, NavManeuver.KEEP_RIGHT -> Icons.Default.TurnRight
    NavManeuver.SLIGHT_LEFT -> Icons.Default.TurnSlightLeft
    NavManeuver.SLIGHT_RIGHT -> Icons.Default.TurnSlightRight
    NavManeuver.SHARP_LEFT -> Icons.Default.TurnSharpLeft
    NavManeuver.SHARP_RIGHT -> Icons.Default.TurnSharpRight
    NavManeuver.U_TURN -> Icons.Default.UTurnLeft
    NavManeuver.ROUNDABOUT -> Icons.Default.RoundaboutRight
    NavManeuver.ARRIVE -> Icons.Default.Flag
    NavManeuver.DEPART, NavManeuver.STRAIGHT, NavManeuver.UNKNOWN, null -> Icons.Default.ArrowUpward
}
