package com.travelmate.partner.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.partner.data.local.SessionManager
import com.travelmate.partner.data.model.*
import com.travelmate.partner.data.remote.ApiClient
import com.travelmate.partner.data.remote.PartnerApi
import com.travelmate.partner.ui.components.*
import com.travelmate.partner.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun PropertiesScreen(
    api: PartnerApi,
    sessionManager: SessionManager,
    onOpenPropertyDetail: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val partnerType = sessionManager.getUser()?.partnerPropertyType

    var subTab by remember { mutableIntStateOf(0) }
    var filterStatus by remember { mutableStateOf("ALL") }
    var accommodations by remember { mutableStateOf<List<PartnerAccommodationDto>>(emptyList()) }
    var roomStatuses by remember { mutableStateOf<List<PartnerRoomStatusDto>>(emptyList()) }
    var linkedTours by remember { mutableStateOf<List<PartnerLinkedTourDto>>(emptyList()) }
    var availabilityList by remember { mutableStateOf<List<RoomAvailabilityDto>>(emptyList()) }
    var checkInQuery by remember { mutableStateOf("") }
    var checkOutQuery by remember { mutableStateOf("") }

    var loading by remember { mutableStateOf(true) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingAccommodation by remember { mutableStateOf<PartnerAccommodationDto?>(null) }

    fun loadAll() {
        scope.launch {
            loading = true
            try {
                val res = api.getAccommodations()
                if (res.success && res.data != null) {
                    accommodations = res.data
                }
                val rsRes = api.getRoomStatus()
                if (rsRes.success && rsRes.data != null) {
                    roomStatuses = rsRes.data
                }
                val tourRes = runCatching { api.getLinkedTours() }.getOrNull()
                if (tourRes?.success == true && tourRes.data != null) {
                    linkedTours = tourRes.data
                }
            } catch (e: Exception) {
                feedback = false to ApiClient.extractErrorMessage(e)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadAll() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TmBg)
    ) {
        // ── Header ──
        Surface(
            color = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Cơ sở & Loại ${unitWord(partnerType)}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp,
                            color = TmSlate
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Loại hình đăng ký: ${propertyTypeLabel(partnerType)}",
                            fontSize = 12.sp,
                            color = TmMuted
                        )
                    }
                    FilledTonalButton(
                        onClick = { showCreateDialog = true },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = TmBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Thêm cơ sở", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(12.dp))

                // ── Tabs ──
                TabRow(
                    selectedTabIndex = subTab,
                    containerColor = Color.Transparent,
                    contentColor = TmBlue,
                    divider = {}
                ) {
                    Tab(
                        selected = subTab == 0,
                        onClick = { subTab = 0 },
                        text = {
                            Text(
                                "Cơ sở (${accommodations.size})",
                                fontSize = 12.sp,
                                fontWeight = if (subTab == 0) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                    Tab(
                        selected = subTab == 1,
                        onClick = { subTab = 1 },
                        text = {
                            Text(
                                "Hôm nay (${roomStatuses.size})",
                                fontSize = 12.sp,
                                fontWeight = if (subTab == 1) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                    Tab(
                        selected = subTab == 2,
                        onClick = { subTab = 2 },
                        text = {
                            Text(
                                "Kiểm tra trống",
                                fontSize = 12.sp,
                                fontWeight = if (subTab == 2) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                    Tab(
                        selected = subTab == 3,
                        onClick = { subTab = 3 },
                        text = {
                            Text(
                                "Tour (${linkedTours.size})",
                                fontSize = 12.sp,
                                fontWeight = if (subTab == 3) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }
        }

        // ── Feedback banner ──
        FeedbackBanner(
            feedback = feedback,
            onDismiss = { feedback = null },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        // ── Content ──
        if (loading && accommodations.isEmpty()) {
            ShimmerList(
                count = 4,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        } else {
            AnimatedContent(
                targetState = subTab,
                transitionSpec = {
                    fadeIn(tween(280)) + slideInVertically(tween(280)) { it / 8 } togetherWith
                            fadeOut(tween(200))
                },
                label = "tabContent"
            ) { tab ->
                when (tab) {
                    0 -> AccommodationsTab(
                        accommodations = accommodations,
                        filterStatus = filterStatus,
                        onFilterChange = { filterStatus = it },
                        partnerType = partnerType,
                        sessionManager = sessionManager,
                        onOpenDetail = onOpenPropertyDetail,
                        onEdit = { editingAccommodation = it }
                    )
                    1 -> RoomStatusTab(
                        roomStatuses = roomStatuses,
                        onOpenDetail = onOpenPropertyDetail
                    )
                    2 -> AvailabilityTab(
                        api = api,
                        checkInQuery = checkInQuery,
                        checkOutQuery = checkOutQuery,
                        onCheckInChange = { checkInQuery = it },
                        onCheckOutChange = { checkOutQuery = it },
                        availabilityList = availabilityList,
                        onAvailabilityChange = { availabilityList = it },
                        onFeedback = { feedback = it }
                    )
                    3 -> {
                        if (linkedTours.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(20.dp)) {
                                EmptyState(
                                    icon = Icons.Default.Explore,
                                    message = "Chưa có Tour nào liên kết với cơ sở lưu trú của bạn."
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(linkedTours, key = { it.linkId }) { lt ->
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(color = Color(0xFFE0F2FE), shape = RoundedCornerShape(6.dp)) {
                                                    Text(
                                                        lt.tourCode ?: "TOUR",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = TmBlueDark,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                                Text(
                                                    lt.tourTypeLabel ?: lt.tourType ?: "",
                                                    fontSize = 11.sp,
                                                    color = TmMuted,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            Text(lt.tourName ?: "—", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TmSlate)
                                            Text(
                                                "Cơ sở: ${lt.accommodationName ?: "—"}" +
                                                    if (!lt.segmentTitle.isNullOrBlank()) " • Chặng: ${lt.segmentTitle}" else "",
                                                fontSize = 12.sp,
                                                color = TmMuted
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    "Vai trò: ${lt.packageRole ?: "Tùy chọn"}",
                                                    fontSize = 11.5.sp,
                                                    color = TmBlueDark
                                                )
                                                Text(
                                                    "${lt.openDeparturesCount} lịch mở • ${lt.confirmedStayBookingsCount} đơn phòng",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = TmGreen
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ── Dialogs ──
    if (showCreateDialog || editingAccommodation != null) {
        val editing = editingAccommodation
        AccommodationFormDialog(
            api = api,
            context = context,
            initial = editing,
            partnerPropertyType = partnerType,
            onDismiss = {
                showCreateDialog = false
                editingAccommodation = null
            },
            onSaved = { ok, msg ->
                showCreateDialog = false
                editingAccommodation = null
                feedback = ok to msg
                loadAll()
            }
        )
    }
}

// ════════════════════════════ TAB 0: ACCOMMODATIONS ════════════════════════════

@Composable
private fun AccommodationsTab(
    accommodations: List<PartnerAccommodationDto>,
    filterStatus: String,
    onFilterChange: (String) -> Unit,
    partnerType: String?,
    sessionManager: SessionManager,
    onOpenDetail: (Long) -> Unit,
    onEdit: (PartnerAccommodationDto) -> Unit
) {
    val filtered = accommodations.filter {
        filterStatus == "ALL" || it.approvalStatus.equals(filterStatus, ignoreCase = true)
    }

    Column(Modifier.padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))

        // ── Filter chips with AnimatedVisibility ──
        AnimatedVisibility(
            visible = accommodations.isNotEmpty(),
            enter = fadeIn(tween(300)) + expandVertically(tween(300)),
            exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 10.dp)
            ) {
                val chips = listOf(
                    "ALL" to "Tất cả (${accommodations.size})",
                    "APPROVED" to "Đã duyệt (${accommodations.count { it.approvalStatus == "APPROVED" }})",
                    "PENDING" to "Chờ duyệt (${accommodations.count { it.approvalStatus == "PENDING" }})",
                    "REJECTED" to "Từ chối (${accommodations.count { it.approvalStatus == "REJECTED" }})"
                )
                items(chips) { (key, label) ->
                    FilterChip(
                        selected = filterStatus == key,
                        onClick = { onFilterChange(key) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TmBlue.copy(alpha = 0.12f),
                            selectedLabelColor = TmBlue
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            EmptyState(
                icon = Icons.Default.HomeWork,
                message = "Không có cơ sở lưu trú phù hợp."
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(filtered, key = { _, acc -> acc.id }) { index, acc ->
                    AnimatedListItem(index = index) {
                        AccommodationCard(
                            acc = acc,
                            partnerType = partnerType,
                            sessionManager = sessionManager,
                            onOpenDetail = onOpenDetail,
                            onEdit = onEdit
                        )
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun AccommodationCard(
    acc: PartnerAccommodationDto,
    partnerType: String?,
    sessionManager: SessionManager,
    onOpenDetail: (Long) -> Unit,
    onEdit: (PartnerAccommodationDto) -> Unit
) {
    val (lbl, bg, fg) = approvalStatusStyle(acc.approvalStatus)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDetail(acc.id) }
    ) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail
            AsyncImage(
                model = ApiClient.resolveImageUrl(sessionManager, acc.thumbnailUrl),
                contentDescription = acc.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp))
            )

            // Info
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        acc.name,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(lbl, bg, fg)
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.MeetingRoom,
                        null,
                        modifier = Modifier.size(14.dp),
                        tint = TmMuted
                    )
                    Text(
                        "${acc.roomCount} loại ${unitWord(acc.propertyType)} · ${acc.approvedRoomCount} mở bán",
                        fontSize = 12.sp,
                        color = TmMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (acc.approvalStatus != "APPROVED") {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onEdit(acc) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sửa", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

// ════════════════════════════ TAB 1: ROOM STATUS ════════════════════════════

@Composable
private fun RoomStatusTab(
    roomStatuses: List<PartnerRoomStatusDto>,
    onOpenDetail: (Long) -> Unit
) {
    if (roomStatuses.isEmpty()) {
        Column(Modifier.padding(16.dp)) {
            EmptyState(
                icon = Icons.Default.BedtimeOff,
                message = "Chưa có phòng/căn nào được Admin duyệt."
            )
        }
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
        ) {
            itemsIndexed(roomStatuses, key = { _, s -> s.roomId }) { index, s ->
                AnimatedListItem(index = index) {
                    RoomStatusCard(s = s, onClick = { onOpenDetail(s.accommodationId) })
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun RoomStatusCard(
    s: PartnerRoomStatusDto,
    onClick: () -> Unit
) {
    val (stText, stBg, stFg) = when (s.statusLabel) {
        "STOPPED" -> Triple("Tạm ngừng", Color(0xFFF1F5F9), TmMuted)
        "FULL" -> Triple("Hết hôm nay", Color(0xFFFEE2E2), TmRed)
        "LIMITED" -> Triple("Sắp hết", Color(0xFFFEF3C7), Color(0xFFB45309))
        else -> Triple("Còn ${s.freeToday} trống", Color(0xFFDCFCE7), TmGreen)
    }

    val totalUsed = s.heldOnline + s.checkedIn + s.directOccupied + s.blocked
    val occupancyFraction = if (s.platformQuantity > 0)
        (totalUsed.toFloat() / s.platformQuantity).coerceIn(0f, 1f) else 0f
    val occupancyColor = when {
        occupancyFraction >= 0.9f -> TmRed
        occupancyFraction >= 0.6f -> Color(0xFFD97706)
        else -> TmGreen
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        s.roomName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        s.accommodationName,
                        fontSize = 11.sp,
                        color = TmMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadge(stText, stBg, stFg)
            }

            Spacer(Modifier.height(8.dp))

            // Occupancy progress
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LinearProgressIndicator(
                    progress = { occupancyFraction },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = occupancyColor,
                    trackColor = Color(0xFFE2E8F0)
                )
                Text(
                    "${s.freeToday}/${s.platformQuantity} trống",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = occupancyColor
                )
            }
        }
    }
}

// ════════════════════════════ TAB 2: AVAILABILITY CHECK ════════════════════════════

@Composable
private fun AvailabilityTab(
    api: PartnerApi,
    checkInQuery: String,
    checkOutQuery: String,
    onCheckInChange: (String) -> Unit,
    onCheckOutChange: (String) -> Unit,
    availabilityList: List<RoomAvailabilityDto>,
    onAvailabilityChange: (List<RoomAvailabilityDto>) -> Unit,
    onFeedback: (Pair<Boolean, String>) -> Unit
) {
    val scope = rememberCoroutineScope()

    var localCheckIn by remember { mutableStateOf(checkInQuery) }
    var localCheckOut by remember { mutableStateOf(checkOutQuery) }
    var searching by remember { mutableStateOf(false) }

    // Initialize dates if blank
    LaunchedEffect(Unit) {
        if (localCheckIn.isBlank() || localCheckOut.isBlank()) {
            val today = java.time.LocalDate.now()
            localCheckIn = today.toString()
            localCheckOut = today.plusDays(1).toString()
            onCheckInChange(localCheckIn)
            onCheckOutChange(localCheckOut)
        }
    }

    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Date inputs in a card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.DateRange, null, tint = TmBlue, modifier = Modifier.size(18.dp))
                    Text("Chọn khoảng ngày", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TmSlate)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = localCheckIn,
                        onValueChange = {
                            localCheckIn = it
                            onCheckInChange(it)
                        },
                        label = { Text("Nhận phòng", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = localCheckOut,
                        onValueChange = {
                            localCheckOut = it
                            onCheckOutChange(it)
                        },
                        label = { Text("Trả phòng", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        scope.launch {
                            searching = true
                            try {
                                val r = api.checkAvailability(localCheckIn.trim(), localCheckOut.trim())
                                if (r.success && r.data != null) {
                                    onAvailabilityChange(r.data)
                                } else {
                                    onFeedback(false to (r.message ?: "Lỗi kiểm tra phòng trống"))
                                }
                            } catch (e: Exception) {
                                onFeedback(false to ApiClient.extractErrorMessage(e))
                            } finally {
                                searching = false
                            }
                        }
                    },
                    enabled = !searching,
                    colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (searching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Default.Search, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Kiểm tra phòng trống", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        // Results
        if (availabilityList.isEmpty() && !searching) {
            EmptyState(
                icon = Icons.Default.EventAvailable,
                message = "Nhập ngày và nhấn kiểm tra để xem phòng trống."
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(availabilityList, key = { _, item -> item.roomId }) { index, item ->
                    AnimatedListItem(index = index) {
                        AvailabilityCard(item = item)
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun AvailabilityCard(item: RoomAvailabilityDto) {
    val availFraction = if (item.totalQuantity > 0)
        (item.availableQuantity.toFloat() / item.totalQuantity).coerceIn(0f, 1f) else 0f
    val availColor = if (item.availableQuantity > 0) TmGreen else TmRed

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${item.roomName} (${roomCategoryLabel(item.roomCategory)})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${item.accommodationName} · ${formatVnd(item.pricePerNight)}/đêm",
                        fontSize = 11.sp,
                        color = TmMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = availColor.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        "Trống ${item.availableQuantity}/${item.totalQuantity}",
                        fontWeight = FontWeight.ExtraBold,
                        color = availColor,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { availFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = availColor,
                trackColor = Color(0xFFE2E8F0)
            )
        }
    }
}

// ════════════════════════════ ACCOMMODATION FORM DIALOG ════════════════════════════

@Composable
private fun AccommodationFormDialog(
    api: PartnerApi,
    context: android.content.Context,
    initial: PartnerAccommodationDto?,
    partnerPropertyType: String?,
    onDismiss: () -> Unit,
    onSaved: (Boolean, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var city by remember { mutableStateOf(initial?.city ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var thumbnailUrl by remember { mutableStateOf(initial?.thumbnailUrl ?: "") }
    var saving by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                uploading = true
                err = null
                try {
                    val part = ApiClient.uriToMultipart(context, uri, "file")
                    if (part != null) {
                        val up = api.uploadImage(part, "accommodations")
                        val url = up.data?.get("url")
                        if (!url.isNullOrBlank()) {
                            thumbnailUrl = url
                        }
                    }
                } catch (e: Exception) {
                    err = ApiClient.extractErrorMessage(e)
                } finally {
                    uploading = false
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(TmBlue.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (initial == null) Icons.Default.AddBusiness else Icons.Default.Edit,
                    null,
                    tint = TmBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        title = {
            Text(
                if (initial == null) "Đăng ký cơ sở"
                else "Chỉnh sửa cơ sở",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Property type info
                Surface(
                    color = TmBlue.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Info, null, tint = TmBlue, modifier = Modifier.size(16.dp))
                        Text(
                            "Loại hình: ${propertyTypeLabel(partnerPropertyType)}",
                            fontSize = 12.sp,
                            color = TmBlueDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Section: Basic info
                Text(
                    "THÔNG TIN CƠ BẢN",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmMuted,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.height(2.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên cơ sở *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("Thành phố / Điểm đến *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Địa chỉ chi tiết") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(6.dp))

                // Section: Details
                Text(
                    "MÔ TẢ & HÌNH ẢNH",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmMuted,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.height(2.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Mô tả") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = thumbnailUrl,
                        onValueChange = { thumbnailUrl = it },
                        label = { Text("URL ảnh đại diện") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = { picker.launch("image/*") },
                        enabled = !uploading,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (uploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = TmBlue
                            )
                        } else {
                            Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Chọn", fontSize = 11.sp)
                        }
                    }
                }

                // Error message
                AnimatedVisibility(visible = err != null) {
                    err?.let {
                        Surface(
                            color = Color(0xFFFEF2F2),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                it,
                                color = TmRed,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && !uploading,
                onClick = {
                    scope.launch {
                        saving = true
                        err = null
                        try {
                            val res = if (initial == null) {
                                api.createAccommodation(
                                    CreateAccommodationRequest(
                                        name = name.trim(),
                                        address = address.trim(),
                                        city = city.trim(),
                                        description = description.trim(),
                                        thumbnailUrl = thumbnailUrl.trim().ifBlank { null },
                                        propertyType = partnerPropertyType
                                    )
                                )
                            } else {
                                api.updateAccommodation(
                                    initial.id,
                                    UpdateAccommodationRequest(
                                        name = name.trim(),
                                        address = address.trim(),
                                        city = city.trim(),
                                        description = description.trim(),
                                        thumbnailUrl = thumbnailUrl.trim().ifBlank { null }
                                    )
                                )
                            }
                            if (res.success) {
                                onSaved(true, res.message ?: "Đã lưu cơ sở lưu trú.")
                            } else {
                                err = res.message ?: "Không lưu được"
                            }
                        } catch (e: Exception) {
                            err = ApiClient.extractErrorMessage(e)
                        } finally {
                            saving = false
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TmBlue)
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (saving) "Đang lưu..."
                    else if (initial == null) "Gửi Admin duyệt"
                    else "Lưu thay đổi",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}
