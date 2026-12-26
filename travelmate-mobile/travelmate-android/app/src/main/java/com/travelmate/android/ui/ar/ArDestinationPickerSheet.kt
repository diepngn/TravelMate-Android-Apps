package com.travelmate.android.ui.ar

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.AccommodationSummary
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.WorkspaceBottomSheetPortal
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmGreen
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmOrange
import com.travelmate.android.ui.theme.TmSlate
import com.travelmate.arnav.domain.model.ArCapabilityReport
import com.travelmate.arnav.domain.model.ArDestination
import com.travelmate.arnav.domain.model.ArDestinationCategory
import com.travelmate.arnav.domain.model.ArDestinationSorter
import com.travelmate.arnav.domain.model.ArReadinessLevel
import com.travelmate.arnav.geo.AndroidArCapabilityChecker
import com.travelmate.arnav.geo.ArCoreInstallOutcome
import kotlinx.coroutines.launch

@Composable
fun ArDestinationPickerSheet(
    visible: Boolean,
    api: TravelMateApi,
    sessionManager: SessionManager,
    viewedAccommodation: AccommodationSummary?,
    activelyViewingDetail: Boolean,
    onDismiss: () -> Unit,
    onStartArNavigation: (ArDestination, ArCapabilityReport) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rawCatalog by remember { mutableStateOf<List<ArDestination>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var onlyVerified by remember { mutableStateOf(false) }
    var loadingCatalog by remember { mutableStateOf(false) }
    var catalogError by remember { mutableStateOf<String?>(null) }

    var capabilityReport by remember { mutableStateOf<ArCapabilityReport?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var selectedDestination by remember { mutableStateOf<ArDestination?>(null) }
    var pendingStartAfterPermission by remember { mutableStateOf<ArDestination?>(null) }

    fun refreshCapabilities(afterCheck: ((ArCapabilityReport) -> Unit)? = null) {
        AndroidArCapabilityChecker.checkAvailabilityAsync(context) { report ->
            capabilityReport = report
            afterCheck?.invoke(report)
        }
    }

    fun reloadCatalog() {
        scope.launch {
            loadingCatalog = true
            catalogError = null
            runCatching {
                TravelMateDestinationAdapter.loadPrioritizedCatalog(
                    api = api,
                    sessionManager = sessionManager,
                    viewedAccommodation = viewedAccommodation,
                    activelyViewing = activelyViewingDetail
                )
            }.onSuccess { list ->
                rawCatalog = list
                val currentSelKey = selectedDestination?.stableKey
                selectedDestination = list.firstOrNull { it.stableKey == currentSelKey }
                    ?: list.firstOrNull { it.hasNavigableCoordinates() }
            }.onFailure { err ->
                catalogError = ApiClient.extractErrorMessage(err, "Không tải được danh sách điểm đến.")
            }
            loadingCatalog = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshCapabilities { freshReport ->
            val pending = pendingStartAfterPermission
            pendingStartAfterPermission = null
            if (pending != null) {
                if (freshReport.canStartArSession()) {
                    onDismiss()
                    onStartArNavigation(pending, freshReport)
                } else {
                    statusNotice = freshReport.summaryMessage()
                }
            }
        }
    }

    LaunchedEffect(visible, viewedAccommodation?.id, activelyViewingDetail) {
        if (visible) {
            statusNotice = null
            refreshCapabilities()
            reloadCatalog()
        }
    }

    val displayedItems = remember(rawCatalog, searchQuery, onlyVerified) {
        ArDestinationSorter.prioritizeAndFilter(
            rawItems = rawCatalog,
            keyword = searchQuery,
            onlyVerified = onlyVerified
        )
    }

    fun attemptStart(dest: ArDestination) {
        statusNotice = null
        if (!dest.hasNavigableCoordinates()) {
            statusNotice = "Cơ sở '${dest.name}' chưa có tọa độ GPS xác thực. Vui lòng chọn điểm đến đã xác thực hoặc cập nhật tọa độ thực trên Admin/Partner."
            return
        }

        refreshCapabilities { report ->
            when (report.readiness) {
                ArReadinessLevel.FULL_AR_WITH_DEPTH,
                ArReadinessLevel.AR_WITHOUT_DEPTH -> {
                    onDismiss()
                    onStartArNavigation(dest, report)
                }
                ArReadinessLevel.NEEDS_PERMISSION -> {
                    pendingStartAfterPermission = dest
                    permissionLauncher.launch(AndroidArCapabilityChecker.REQUIRED_RUNTIME_PERMISSIONS)
                }
                ArReadinessLevel.NEEDS_ARCORE_INSTALL -> {
                    val act = context.findActivity()
                    if (act != null) {
                        when (val outcome = AndroidArCapabilityChecker.requestInstallIfNeeded(act, true)) {
                            ArCoreInstallOutcome.Installed -> refreshCapabilities { next ->
                                if (next.canStartArSession()) {
                                    onDismiss()
                                    onStartArNavigation(dest, next)
                                } else {
                                    statusNotice = next.summaryMessage()
                                }
                            }
                            ArCoreInstallOutcome.InstallRequested -> {
                                statusNotice = "Vui lòng hoàn tất cài đặt Google Play Services for AR rồi thử lại."
                            }
                            is ArCoreInstallOutcome.Failed -> {
                                statusNotice = outcome.reason
                            }
                        }
                    } else {
                        statusNotice = report.summaryMessage()
                    }
                }
                ArReadinessLevel.NEEDS_LOCATION_SERVICE -> {
                    statusNotice = report.summaryMessage()
                }
                ArReadinessLevel.CHECKING,
                ArReadinessLevel.UNAVAILABLE -> {
                    statusNotice = report.summaryMessage()
                }
            }
        }
    }

    WorkspaceBottomSheetPortal(
        visible = visible,
        onDismissRequest = onDismiss
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 640.dp)
                .navigationBarsPadding(),
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            color = Color.White,
            shadowElevation = 24.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TmBlue.copy(alpha = 0.12f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Map,
                            contentDescription = null,
                            tint = TmBlue,
                            modifier = Modifier.padding(8.dp).size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chỉ đường AR TravelMate",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = TmSlate
                        )
                        Text(
                            text = "Chọn khách sạn, villa, homestay hoặc điểm hẹn tour",
                            fontSize = 12.sp,
                            color = TmMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { reloadCatalog(); refreshCapabilities() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Làm mới", tint = TmMuted)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Đóng", tint = TmMuted)
                    }
                }

                HorizontalDivider(color = TmBorder)

                // AR Readiness status banner
                capabilityReport?.let { report ->
                    ArCapabilityStatusBanner(
                        report = report,
                        onRequestPermissions = {
                            permissionLauncher.launch(AndroidArCapabilityChecker.REQUIRED_RUNTIME_PERMISSIONS)
                        },
                        onRequestInstall = {
                            context.findActivity()?.let { act ->
                                when (val out = AndroidArCapabilityChecker.requestInstallIfNeeded(act, true)) {
                                    is ArCoreInstallOutcome.Failed -> statusNotice = out.reason
                                    else -> refreshCapabilities()
                                }
                            }
                        },
                        onOpenLocationSettings = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            }
                        }
                    )
                }

                // Search & Verified Filter
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Tìm tên cơ sở lưu trú, thành phố, địa chỉ...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Xóa từ khóa")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = onlyVerified,
                            onClick = { onlyVerified = !onlyVerified },
                            label = { Text("Chỉ hiện có tọa độ AR", fontSize = 12.sp) }
                        )
                        val verifiedCount = rawCatalog.count { it.hasNavigableCoordinates() }
                        Text(
                            text = "Có tọa độ: $verifiedCount/${rawCatalog.size}",
                            fontSize = 12.sp,
                            color = TmMuted
                        )
                    }
                }

                statusNotice?.let { notice ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = TmOrange.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, TmOrange.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = TmOrange, modifier = Modifier.size(18.dp))
                            Text(notice, fontSize = 12.sp, color = TmSlate)
                        }
                    }
                }

                // Destination List
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 180.dp, max = 330.dp)
                ) {
                    when {
                        loadingCatalog -> {
                            Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = TmBlue)
                            }
                        }
                        catalogError != null -> {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(catalogError ?: "Lỗi tải dữ liệu", fontSize = 13.sp, color = Color(0xFFDC2626))
                                OutlinedButton(onClick = { reloadCatalog() }) {
                                    Text("Thử lại")
                                }
                            }
                        }
                        displayedItems.isEmpty() -> {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (onlyVerified) {
                                        "Chưa có điểm đến nào khớp và đã xác thực tọa độ GPS."
                                    } else {
                                        "Không tìm thấy điểm đến phù hợp."
                                    },
                                    fontSize = 13.sp,
                                    color = TmMuted
                                )
                                if (onlyVerified) {
                                    TextButton(onClick = { onlyVerified = false }) {
                                        Text("Hiển thị tất cả cơ sở")
                                    }
                                }
                            }
                        }
                        else -> {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(displayedItems, key = { it.stableKey }) { dest ->
                                    ArDestinationRow(
                                        destination = dest,
                                        selected = selectedDestination?.stableKey == dest.stableKey,
                                        imageUrl = ApiClient.resolveImageUrl(sessionManager, dest.thumbnailPath),
                                        onClick = {
                                            selectedDestination = dest
                                            if (!dest.hasNavigableCoordinates()) {
                                                statusNotice = "'${dest.name}' chưa có tọa độ GPS xác thực nên chưa thể bắt đầu dẫn đường AR."
                                            } else {
                                                statusNotice = null
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = TmBorder)

                // Footer action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF8FAFC))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Đóng")
                    }
                    val target = selectedDestination
                    Button(
                        onClick = { if (target != null) attemptStart(target) },
                        enabled = target != null && target.hasNavigableCoordinates(),
                        colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (target != null && !target.hasNavigableCoordinates()) {
                                "Chưa có tọa độ AR"
                            } else {
                                "Bắt đầu chỉ đường AR"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArCapabilityStatusBanner(
    report: ArCapabilityReport,
    onRequestPermissions: () -> Unit,
    onRequestInstall: () -> Unit,
    onOpenLocationSettings: () -> Unit
) {
    val (bgColor, tintColor) = when (report.readiness) {
        ArReadinessLevel.FULL_AR_WITH_DEPTH,
        ArReadinessLevel.AR_WITHOUT_DEPTH -> Color(0xFFECFDF5) to TmGreen
        ArReadinessLevel.NEEDS_PERMISSION,
        ArReadinessLevel.NEEDS_ARCORE_INSTALL,
        ArReadinessLevel.NEEDS_LOCATION_SERVICE -> Color(0xFFFFF7ED) to TmOrange
        ArReadinessLevel.CHECKING -> Color(0xFFF1F5F9) to TmBlue
        ArReadinessLevel.UNAVAILABLE -> Color(0xFFFEF2F2) to Color(0xFFDC2626)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = report.summaryMessage(),
                fontSize = 12.sp,
                color = TmSlate,
                modifier = Modifier.weight(1f)
            )
            when (report.readiness) {
                ArReadinessLevel.NEEDS_PERMISSION -> TextButton(onClick = onRequestPermissions) {
                    Text("Cấp quyền", color = tintColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                ArReadinessLevel.NEEDS_ARCORE_INSTALL -> TextButton(onClick = onRequestInstall) {
                    Text("Cài ARCore", color = tintColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                ArReadinessLevel.NEEDS_LOCATION_SERVICE -> TextButton(onClick = onOpenLocationSettings) {
                    Text("Bật GPS", color = tintColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun ArDestinationRow(
    destination: ArDestination,
    selected: Boolean,
    imageUrl: String?,
    onClick: () -> Unit
) {
    val verified = destination.hasNavigableCoordinates()
    val borderColor = when {
        selected && verified -> TmBlue
        selected -> TmOrange
        else -> TmBorder
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) TmBlue.copy(alpha = 0.05f) else Color.White,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = destination.name,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFE2E8F0)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFE0F2FE)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, tint = TmBlue)
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    destination.badgeLabel?.let { badge ->
                        val badgeColor = when (destination.category) {
                            ArDestinationCategory.CURRENTLY_VIEWED -> TmBlue
                            ArDestinationCategory.UPCOMING_BOOKING -> TmOrange
                            else -> Color(0xFF475569)
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = badge,
                                color = badgeColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (verified) TmGreen.copy(alpha = 0.12f) else Color(0xFFF1F5F9)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (verified) Icons.Default.LocationOn else Icons.Default.LocationOff,
                                contentDescription = null,
                                tint = if (verified) TmGreen else TmMuted,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = if (verified) {
                                    if (destination.isEntrancePin) "Sẵn sàng AR • Cổng đón" else "Sẵn sàng AR"
                                } else {
                                    "Chưa có tọa độ"
                                },
                                color = if (verified) TmGreen else TmMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Text(
                    text = destination.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = if (verified) TmSlate else TmMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val locationText = listOfNotNull(destination.address, destination.city)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (locationText.isNotBlank()) {
                    Text(
                        text = locationText,
                        fontSize = 11.sp,
                        color = TmMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
