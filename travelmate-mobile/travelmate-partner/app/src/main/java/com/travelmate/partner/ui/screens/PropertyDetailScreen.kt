package com.travelmate.partner.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.text.input.KeyboardType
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PropertyDetailScreen(
    accommodationId: Long,
    api: PartnerApi,
    sessionManager: SessionManager,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var acc by remember { mutableStateOf<PartnerAccommodationDto?>(null) }
    var allAmenities by remember { mutableStateOf<List<AmenityDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var showCreateRoom by remember { mutableStateOf(false) }
    var editingRoom by remember { mutableStateOf<PartnerRoomDto?>(null) }
    var editingAmenitiesRoom by remember { mutableStateOf<PartnerRoomDto?>(null) }

    fun load() {
        scope.launch {
            loading = true
            try {
                val res = api.getAccommodationDetail(accommodationId)
                if (res.success && res.data != null) {
                    acc = res.data
                } else {
                    feedback = false to (res.message ?: "Không tải được chi tiết cơ sở")
                }
                val amRes = api.getAmenities()
                if (amRes.success && amRes.data != null) {
                    allAmenities = amRes.data
                }
            } catch (e: Exception) {
                feedback = false to ApiClient.extractErrorMessage(e)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(accommodationId) { load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TmBg)
    ) {
        // ═══════════════════ HEADER BAR ═══════════════════
        Surface(
            color = Color.White,
            shadowElevation = 4.dp,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = TmBlueDark
                        )
                    }
                    Column {
                        Text(
                            acc?.name ?: "Chi tiết cơ sở",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = TmSlate
                        )
                        Text(
                            acc?.let { "${propertyTypeLabel(it.propertyType)} · ${it.city ?: ""}" } ?: "",
                            fontSize = 11.sp,
                            color = TmMuted
                        )
                    }
                }
                if (acc?.approvalStatus == "APPROVED") {
                    Button(
                        onClick = { showCreateRoom = true },
                        colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Thêm ${unitWord(acc?.propertyType)}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                }
            }
        }

        // ═══════════════════ FEEDBACK BANNER ═══════════════════
        FeedbackBanner(
            feedback = feedback,
            onDismiss = { feedback = null },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        // ═══════════════════ LOADING STATE ═══════════════════
        if (loading && acc == null) {
            ShimmerList(
                count = 3,
                modifier = Modifier.padding(16.dp)
            )
            return@Column
        }

        // ═══════════════════ MAIN CONTENT ═══════════════════
        acc?.let { property ->
            val uWord = unitWord(property.propertyType)
            val (apLbl, apBg, apFg) = approvalStatusStyle(property.approvalStatus)
            var descriptionExpanded by remember { mutableStateOf(false) }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ─────────── Property Info Card ───────────
                item {
                    AnimatedListItem(index = 0) {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                // Thumbnail with status badge overlay
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    AsyncImage(
                                        model = ApiClient.resolveImageUrl(sessionManager, property.thumbnailUrl),
                                        contentDescription = property.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(200.dp)
                                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                                    )
                                    // Gradient overlay at bottom of image
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(60.dp)
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.4f))
                                                )
                                            )
                                    )
                                    // Status badge overlaid on image
                                    StatusBadge(
                                        apLbl, apBg, apFg,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(12.dp)
                                    )
                                    // Room count chip overlaid at bottom-left
                                    Surface(
                                        color = Color.White.copy(alpha = 0.9f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(12.dp)
                                    ) {
                                        Row(
                                            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.MeetingRoom,
                                                null,
                                                tint = TmBlueDark,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                "${property.rooms.size} loại $uWord",
                                                fontWeight = FontWeight.Bold,
                                                color = TmBlueDark,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }

                                // Property info
                                Column(
                                    Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Address row
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.LocationOn,
                                            null,
                                            tint = TmMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            property.address ?: "",
                                            fontSize = 13.sp,
                                            color = TmMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Description with expand/collapse
                                    if (!property.description.isNullOrBlank()) {
                                        Column(
                                            modifier = Modifier.animateContentSize(
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessLow
                                                )
                                            )
                                        ) {
                                            Text(
                                                property.description,
                                                fontSize = 13.sp,
                                                color = Color(0xFF334155),
                                                maxLines = if (descriptionExpanded) Int.MAX_VALUE else 2,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 20.sp
                                            )
                                            if (property.description.length > 80) {
                                                Text(
                                                    text = if (descriptionExpanded) "Thu gọn ▲" else "Xem thêm ▼",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TmBlue,
                                                    modifier = Modifier
                                                        .clickable { descriptionExpanded = !descriptionExpanded }
                                                        .padding(top = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Approval warning
                                    if (property.approvalStatus != "APPROVED") {
                                        Surface(
                                            color = Color(0xFFFFFBEB),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Warning,
                                                    null,
                                                    tint = Color(0xFF92400E),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    "Cơ sở cần được Admin duyệt (APPROVED) trước khi thêm loại $uWord mới.",
                                                    color = Color(0xFF92400E),
                                                    fontSize = 12.sp,
                                                    lineHeight = 18.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ─────────── Section Header: Room list ───────────
                item {
                    AnimatedListItem(index = 1) {
                        SectionHeader(
                            title = "Danh sách loại $uWord (${property.rooms.size})"
                        )
                    }
                }

                // ─────────── Empty State ───────────
                if (property.rooms.isEmpty()) {
                    item {
                        AnimatedListItem(index = 2) {
                            EmptyState(
                                icon = Icons.Default.MeetingRoom,
                                message = "Chưa có loại $uWord nào."
                            )
                        }
                    }
                } else {
                    // ─────────── Room Cards ───────────
                    itemsIndexed(property.rooms, key = { _, r -> r.id }) { index, room ->
                        AnimatedListItem(index = index + 2) {
                            RoomCard(
                                room = room,
                                uWord = uWord,
                                sessionManager = sessionManager,
                                onToggleSelling = {
                                    scope.launch {
                                        try {
                                            val t = api.toggleRoomSelling(room.id)
                                            feedback = t.success to (t.message ?: "Đã đổi trạng thái mở bán.")
                                            load()
                                        } catch (e: Exception) {
                                            feedback = false to ApiClient.extractErrorMessage(e)
                                        }
                                    }
                                },
                                onEdit = { editingRoom = room },
                                onEditAmenities = { editingAmenitiesRoom = room }
                            )
                        }
                    }
                }
            }
        }
    }

    // ═══════════════════ DIALOGS ═══════════════════
    if (showCreateRoom || editingRoom != null) {
        RoomFormDialog(
            api = api,
            context = context,
            accommodationId = accommodationId,
            initial = editingRoom,
            allAmenities = allAmenities,
            onDismiss = {
                showCreateRoom = false
                editingRoom = null
            },
            onSaved = { ok, msg ->
                showCreateRoom = false
                editingRoom = null
                feedback = ok to msg
                load()
            }
        )
    }

    editingAmenitiesRoom?.let { targetRoom ->
        AmenitiesDialog(
            room = targetRoom,
            allAmenities = allAmenities,
            api = api,
            onDismiss = { editingAmenitiesRoom = null },
            onSaved = { ok, msg ->
                editingAmenitiesRoom = null
                feedback = ok to msg
                load()
            }
        )
    }
}

// ════════════════════════════════════════════════════════════════
//  ROOM CARD — Expandable detail card with premium styling
// ════════════════════════════════════════════════════════════════

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomCard(
    room: PartnerRoomDto,
    uWord: String,
    sessionManager: SessionManager,
    onToggleSelling: () -> Unit,
    onEdit: () -> Unit,
    onEditAmenities: () -> Unit
) {
    val (rLbl, rBg, rFg) = approvalStatusStyle(room.approvalStatus)
    var expanded by remember { mutableStateOf(false) }
    val thumb = room.images.firstOrNull { it.primary }?.imageUrl ?: room.imageUrl

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // ── Top Row: Image + Info ──
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Room image
                Box {
                    AsyncImage(
                        model = ApiClient.resolveImageUrl(sessionManager, thumb),
                        contentDescription = room.roomName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    // Booking status indicator
                    Surface(
                        color = if (room.availableForBooking) TmGreen.copy(alpha = 0.9f) else TmOrange.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    ) {
                        Text(
                            if (room.availableForBooking) "ON" else "OFF",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                // Room info
                Column(Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(rLbl, rBg, rFg)
                        StatusBadge(
                            roomCategoryLabel(room.roomCategory),
                            Color(0xFFE0F2FE),
                            TmBlueDark
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        room.roomName,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = TmSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "[${room.roomCode}]",
                        fontSize = 11.sp,
                        color = TmMuted
                    )
                    Spacer(Modifier.height(4.dp))
                    // Price row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            formatVnd(room.pricePerNight) + "/đêm",
                            fontWeight = FontWeight.ExtraBold,
                            color = TmOrange,
                            fontSize = 15.sp
                        )
                        Surface(
                            color = Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                "CK: ${room.effectiveCommissionPercent?.toInt() ?: 15}%",
                                fontSize = 10.sp,
                                color = TmMuted,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // ── Compact info chips ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Bed, null, tint = TmBlueDark, modifier = Modifier.size(14.dp))
                        Text(
                            room.bedType ?: "Giường chuẩn",
                            fontSize = 11.sp,
                            color = TmSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.People, null, tint = TmBlueDark, modifier = Modifier.size(14.dp))
                        Text(
                            "Tối đa ${room.capacity ?: 2} người",
                            fontSize = 11.sp,
                            color = TmSlate,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    color = Color(0xFFECFDF5),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Inventory2, null, tint = TmGreen, modifier = Modifier.size(14.dp))
                        Text(
                            "SL: ${room.totalQuantity ?: room.availableQuantity ?: 0}",
                            fontSize = 11.sp,
                            color = TmGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // ── Expand/Collapse toggle ──
            Surface(
                color = Color(0xFFF8FAFC),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        null,
                        tint = TmBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (expanded) "Thu gọn ▲" else "Xem thêm ▼",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmBlue
                    )
                }
            }

            // ── Expandable Details Section ──
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Description
                    if (!room.description.isNullOrBlank()) {
                        Surface(
                            color = Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    "Mô tả",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TmMuted
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    room.description,
                                    fontSize = 12.sp,
                                    color = Color(0xFF334155),
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }

                    room.childPolicy?.policySummary?.let { policySummary ->
                        Surface(
                            color = if (room.childPolicy.policyNeedsSetup) Color(0xFFFFFBEB) else Color(0xFFEAF4FF),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    "Chính sách trẻ em & sức chứa",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (room.childPolicy.policyNeedsSetup) Color(0xFFB45309) else TmBlueDark
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    policySummary,
                                    fontSize = 12.sp,
                                    color = Color(0xFF1E293B),
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }

                    // Amenities
                    if (room.amenities.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Tiện nghi",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TmMuted
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                room.amenities.forEach { am ->
                                    Surface(
                                        color = TmBlue.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            am.name,
                                            fontSize = 11.sp,
                                            color = TmBlueDark,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = TmBorder, modifier = Modifier.padding(vertical = 2.dp))

                    // ── Action Buttons ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (room.approvalStatus == "APPROVED") {
                            Button(
                                onClick = onToggleSelling,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (room.availableForBooking) TmOrange.copy(alpha = 0.1f) else TmGreen.copy(alpha = 0.1f)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(12.dp),
                                elevation = ButtonDefaults.buttonElevation(0.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    if (room.availableForBooking) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                    null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (room.availableForBooking) TmOrange else TmGreen
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (room.availableForBooking) "Tạm ngừng" else "Mở bán",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (room.availableForBooking) TmOrange else TmGreen
                                )
                            }
                        }
                        Button(
                            onClick = onEdit,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TmBlue.copy(alpha = 0.1f)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                null,
                                modifier = Modifier.size(16.dp),
                                tint = TmBlue
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Sửa $uWord",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TmBlue
                            )
                        }
                        Button(
                            onClick = onEditAmenities,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TmYellow.copy(alpha = 0.1f)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                null,
                                modifier = Modifier.size(16.dp),
                                tint = TmYellow
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Tiện nghi",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFB45309)
                            )
                        }
                    }
                }
            }

            // ── Collapsed amenities preview (when not expanded) ──
            if (!expanded && room.amenities.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    room.amenities.take(5).forEach { am ->
                        Surface(color = Color(0xFFF1F5F9), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                am.name,
                                fontSize = 10.sp,
                                color = TmSlate,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (room.amenities.size > 5) {
                        Surface(color = TmBlue.copy(alpha = 0.08f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                "+${room.amenities.size - 5}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TmBlue,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════
//  ROOM FORM DIALOG — Polished with better spacing & shapes
// ════════════════════════════════════════════════════════════════

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomFormDialog(
    api: PartnerApi,
    context: android.content.Context,
    accommodationId: Long,
    initial: PartnerRoomDto?,
    allAmenities: List<AmenityDto>,
    onDismiss: () -> Unit,
    onSaved: (Boolean, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val categories = listOf("STANDARD", "DELUXE", "FAMILY", "VIP", "SUITE", "OTHER")

    var roomCode by remember { mutableStateOf(initial?.roomCode ?: "") }
    var roomName by remember { mutableStateOf(initial?.roomName ?: "") }
    var roomCategory by remember { mutableStateOf(initial?.roomCategory ?: "STANDARD") }
    var bedType by remember { mutableStateOf(initial?.bedType ?: "1 giường đôi") }
    var capacity by remember { mutableStateOf((initial?.capacity ?: 2).toString()) }
    var pricePerNight by remember { mutableStateOf((initial?.pricePerNight?.toLong() ?: 800000L).toString()) }
    var availableQuantity by remember { mutableStateOf((initial?.totalQuantity ?: initial?.availableQuantity ?: 5).toString()) }
    var commissionOverride by remember { mutableStateOf(initial?.commissionRateOverride?.toString() ?: "") }
    var imageUrl by remember { mutableStateOf(initial?.imageUrl ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    val p = initial?.childPolicy
    var childPolicyExpanded by remember { mutableStateOf(false) }
    var childPolicyConfigured by remember { mutableStateOf(p?.childPolicyConfigured ?: false) }
    var includedAdults by remember { mutableStateOf((p?.includedAdults ?: initial?.capacity ?: 2).toString()) }
    var maxAdults by remember { mutableStateOf((p?.maxAdults ?: initial?.capacity ?: 2).toString()) }
    var maxChildren by remember { mutableStateOf((p?.maxChildren ?: 1).toString()) }
    var maxOccupancy by remember { mutableStateOf((p?.maxOccupancy ?: ((initial?.capacity ?: 2) + 1)).toString()) }
    var maxFreeChildren by remember { mutableStateOf((p?.maxFreeChildren ?: 1).toString()) }
    var freeChildMaxAge by remember { mutableStateOf((p?.freeChildMaxAge ?: 6).toString()) }
    var adultAgeThreshold by remember { mutableStateOf((p?.adultAgeThreshold ?: 16).toString()) }
    var childPolicyMode by remember { mutableStateOf(p?.childPolicyMode ?: "FIXED_AMOUNT") }
    var childFeeValue by remember { mutableStateOf(((p?.childFeeValue ?: 150000.0).toLong()).toString()) }
    var extraAdultFee by remember { mutableStateOf(((p?.extraAdultFee ?: 0.0).toLong()).toString()) }
    var extraBedAvailable by remember { mutableStateOf(p?.extraBedAvailable ?: false) }
    var extraBedFee by remember { mutableStateOf(((p?.extraBedFee ?: 0.0).toLong()).toString()) }
    val selectedAmenities = remember {
        mutableStateListOf<Long>().apply {
            if (initial != null) addAll(initial.amenities.map { it.id })
        }
    }

    var uploading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                uploading = true
                err = null
                try {
                    val part = ApiClient.uriToMultipart(context, uri, "file")
                    if (part != null) {
                        val res = api.uploadImage(part, "rooms")
                        val u = res.data?.get("url")
                        if (!u.isNullOrBlank()) imageUrl = u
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
        tonalElevation = 4.dp,
        icon = {
            Icon(
                if (initial == null) Icons.Default.AddHome else Icons.Default.Edit,
                null,
                tint = TmBlue,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                if (initial == null) "Thêm loại phòng / căn" else "Cập nhật ${initial.roomCode}",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial == null) {
                    OutlinedTextField(
                        value = roomCode,
                        onValueChange = { roomCode = it.uppercase() },
                        label = { Text("Mã phòng * (VD: DLX01)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = roomName,
                    onValueChange = { roomName = it },
                    label = { Text("Tên loại phòng *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Phân loại:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TmBlueDark)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = roomCategory == cat,
                            onClick = { roomCategory = cat },
                            label = { Text(roomCategoryLabel(cat), fontSize = 11.sp) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = bedType,
                    onValueChange = { bedType = it },
                    label = { Text("Loại giường") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = capacity,
                        onValueChange = { capacity = it.filter(Char::isDigit) },
                        label = { Text("Sức chứa *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = availableQuantity,
                        onValueChange = { availableQuantity = it.filter(Char::isDigit) },
                        label = { Text("Số lượng *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
                OutlinedTextField(
                    value = pricePerNight,
                    onValueChange = { pricePerNight = it.filter(Char::isDigit) },
                    label = { Text("Giá/đêm (VNĐ) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (initial == null) {
                    OutlinedTextField(
                        value = commissionOverride,
                        onValueChange = { commissionOverride = it },
                        label = { Text("Hoa hồng riêng % (trống = mặc định)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Image picker row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = imageUrl,
                        onValueChange = { imageUrl = it },
                        label = { Text("URL ảnh phòng") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Button(
                        onClick = { picker.launch("image/*") },
                        enabled = !uploading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            if (uploading) Icons.Default.HourglassTop else Icons.Default.PhotoCamera,
                            null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (uploading) "..." else "Chọn", fontSize = 11.sp)
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Mô tả") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { childPolicyExpanded = !childPolicyExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Chính sách trẻ em & sức chứa",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TmBlueDark
                            )
                            Icon(
                                if (childPolicyExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = TmBlueDark
                            )
                        }
                        if (childPolicyExpanded) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Kích hoạt quy tắc trẻ em", fontSize = 12.sp, color = TmSlate)
                                Switch(
                                    checked = childPolicyConfigured,
                                    onCheckedChange = { childPolicyConfigured = it }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = includedAdults,
                                    onValueChange = { includedAdults = it.filter(Char::isDigit) },
                                    label = { Text("NL tiêu chuẩn") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                OutlinedTextField(
                                    value = maxAdults,
                                    onValueChange = { maxAdults = it.filter(Char::isDigit) },
                                    label = { Text("Tối đa NL") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = maxChildren,
                                    onValueChange = { maxChildren = it.filter(Char::isDigit) },
                                    label = { Text("Tối đa TE") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                OutlinedTextField(
                                    value = maxOccupancy,
                                    onValueChange = { maxOccupancy = it.filter(Char::isDigit) },
                                    label = { Text("Tổng tối đa") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = freeChildMaxAge,
                                    onValueChange = { freeChildMaxAge = it.filter(Char::isDigit) },
                                    label = { Text("Tuổi MP (<)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                OutlinedTextField(
                                    value = maxFreeChildren,
                                    onValueChange = { maxFreeChildren = it.filter(Char::isDigit) },
                                    label = { Text("Số TE MP") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                OutlinedTextField(
                                    value = adultAgeThreshold,
                                    onValueChange = { adultAgeThreshold = it.filter(Char::isDigit) },
                                    label = { Text("Tuổi NL (>=)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                            Text("Hình thức thu phí trẻ lớn hơn:", fontSize = 11.sp, color = TmMuted)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(
                                    "FREE" to "Miễn phí",
                                    "FIXED_AMOUNT" to "Cố định/đêm",
                                    "PERCENTAGE" to "% giá phòng",
                                    "ADULT_RATE" to "Giá NL",
                                    "NOT_ALLOWED" to "Không nhận"
                                ).forEach { (code, lbl) ->
                                    FilterChip(
                                        selected = childPolicyMode == code,
                                        onClick = { childPolicyMode = code },
                                        label = { Text(lbl, fontSize = 10.sp) }
                                    )
                                }
                            }
                            if (childPolicyMode == "FIXED_AMOUNT" || childPolicyMode == "PERCENTAGE") {
                                OutlinedTextField(
                                    value = childFeeValue,
                                    onValueChange = { childFeeValue = it.filter(Char::isDigit) },
                                    label = { Text(if (childPolicyMode == "PERCENTAGE") "Phần trăm (%)" else "Phụ thu TE / đêm (VNĐ)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            OutlinedTextField(
                                value = extraAdultFee,
                                onValueChange = { extraAdultFee = it.filter(Char::isDigit) },
                                label = { Text("Phụ thu người lớn vượt chuẩn / đêm") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Hỗ trợ kê giường phụ", fontSize = 12.sp, color = TmSlate)
                                Switch(
                                    checked = extraBedAvailable,
                                    onCheckedChange = { extraBedAvailable = it }
                                )
                            }
                            if (extraBedAvailable) {
                                OutlinedTextField(
                                    value = extraBedFee,
                                    onValueChange = { extraBedFee = it.filter(Char::isDigit) },
                                    label = { Text("Phí giường phụ / đêm (VNĐ)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (initial == null && allAmenities.isNotEmpty()) {
                    Text("Tiện nghi đi kèm:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TmBlueDark)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        allAmenities.take(16).forEach { am ->
                            val checked = am.id in selectedAmenities
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    if (checked) selectedAmenities.remove(am.id) else selectedAmenities.add(am.id)
                                },
                                label = { Text(am.name, fontSize = 10.sp) },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                err?.let {
                    Surface(
                        color = Color(0xFFFEF2F2),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Error, null, tint = TmRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(it, color = TmRed, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && !uploading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                onClick = {
                    val cap = capacity.toIntOrNull() ?: 0
                    val qty = availableQuantity.toIntOrNull() ?: -1
                    val price = pricePerNight.toDoubleOrNull() ?: 0.0
                    val incAd = includedAdults.toIntOrNull() ?: cap.coerceAtLeast(1)
                    val maxAd = maxAdults.toIntOrNull() ?: cap.coerceAtLeast(1)
                    val maxCh = maxChildren.toIntOrNull() ?: 0
                    val maxOcc = maxOccupancy.toIntOrNull() ?: (maxAd + maxCh)
                    val freeMax = freeChildMaxAge.toIntOrNull() ?: 6
                    val adMin = (adultAgeThreshold.toIntOrNull() ?: 16).coerceAtLeast(freeMax)
                    val maxFree = maxFreeChildren.toIntOrNull() ?: 0
                    val chVal = childFeeValue.toDoubleOrNull() ?: 0.0
                    val exAdFee = extraAdultFee.toDoubleOrNull() ?: 0.0
                    val exBedFee = extraBedFee.toDoubleOrNull() ?: 0.0
                    val generatedRules = buildList {
                        if (freeMax > 0) {
                            add(
                                RoomChildAgeRuleInput(
                                    minAgeInclusive = 0,
                                    maxAgeExclusive = freeMax,
                                    pricingType = if (maxFree > 0) "FREE" else childPolicyMode,
                                    feeValue = if (maxFree > 0) 0.0 else chVal,
                                    chargeUnit = "PER_NIGHT",
                                    beddingCondition = "SHARED_BED",
                                    countsTowardFreeQuota = maxFree > 0
                                )
                            )
                        }
                        if (adMin > freeMax) {
                            add(
                                RoomChildAgeRuleInput(
                                    minAgeInclusive = freeMax,
                                    maxAgeExclusive = adMin,
                                    pricingType = childPolicyMode,
                                    feeValue = if (childPolicyMode == "FREE" || childPolicyMode == "ADULT_RATE" || childPolicyMode == "NOT_ALLOWED") 0.0 else chVal,
                                    chargeUnit = "PER_NIGHT",
                                    beddingCondition = "ANY",
                                    countsTowardFreeQuota = false
                                )
                            )
                        }
                    }
                    scope.launch {
                        saving = true
                        err = null
                        try {
                            val res = if (initial == null) {
                                api.createRoom(
                                    accommodationId,
                                    CreateRoomRequest(
                                        roomCode = roomCode.trim(),
                                        roomName = roomName.trim(),
                                        bedType = bedType.trim(),
                                        capacity = cap,
                                        pricePerNight = price,
                                        availableQuantity = qty,
                                        imageUrl = imageUrl.trim().ifBlank { null },
                                        description = description.trim(),
                                        roomCategory = roomCategory,
                                        commissionRateOverride = commissionOverride.trim().toDoubleOrNull(),
                                        amenityIds = selectedAmenities.toList(),
                                        includedAdults = incAd,
                                        includedChildren = 0,
                                        maxAdults = maxAd,
                                        maxChildren = maxCh,
                                        maxOccupancy = maxOcc,
                                        extraAdultFee = exAdFee,
                                        maxFreeChildren = maxFree,
                                        freeChildMaxAge = freeMax,
                                        adultAgeThreshold = adMin,
                                        childPolicyMode = childPolicyMode,
                                        childFeeValue = chVal,
                                        extraBedAvailable = extraBedAvailable,
                                        extraBedFee = exBedFee,
                                        childPolicyConfigured = childPolicyConfigured,
                                        ageRules = generatedRules
                                    )
                                )
                            } else {
                                api.updateRoom(
                                    initial.id,
                                    UpdateRoomRequest(
                                        roomName = roomName.trim(),
                                        bedType = bedType.trim(),
                                        capacity = cap,
                                        pricePerNight = price,
                                        availableQuantity = qty,
                                        roomCategory = roomCategory,
                                        description = description.trim(),
                                        imageUrl = imageUrl.trim().ifBlank { null },
                                        includedAdults = incAd,
                                        includedChildren = 0,
                                        maxAdults = maxAd,
                                        maxChildren = maxCh,
                                        maxOccupancy = maxOcc,
                                        extraAdultFee = exAdFee,
                                        maxFreeChildren = maxFree,
                                        freeChildMaxAge = freeMax,
                                        adultAgeThreshold = adMin,
                                        childPolicyMode = childPolicyMode,
                                        childFeeValue = chVal,
                                        extraBedAvailable = extraBedAvailable,
                                        extraBedFee = exBedFee,
                                        childPolicyConfigured = childPolicyConfigured,
                                        ageRules = generatedRules
                                    )
                                )
                            }
                            if (res.success) {
                                onSaved(true, res.message ?: "Đã lưu loại phòng.")
                            } else {
                                err = res.message ?: "Lỗi lưu phòng"
                            }
                        } catch (e: Exception) {
                            err = ApiClient.extractErrorMessage(e)
                        } finally {
                            saving = false
                        }
                    }
                }
            ) {
                Icon(
                    if (saving) Icons.Default.HourglassTop else Icons.Default.Save,
                    null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (saving) "Đang lưu..." else "Lưu", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                Text("Hủy", color = TmMuted)
            }
        }
    )
}

// ════════════════════════════════════════════════════════════════
//  AMENITIES DIALOG — Polished grouped checklist
// ════════════════════════════════════════════════════════════════

@Composable
private fun AmenitiesDialog(
    room: PartnerRoomDto,
    allAmenities: List<AmenityDto>,
    api: PartnerApi,
    onDismiss: () -> Unit,
    onSaved: (Boolean, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val selected = remember { mutableStateListOf<Long>().apply { addAll(room.amenities.map { it.id }) } }
    var saving by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val grouped = remember(allAmenities) { allAmenities.groupBy { it.category ?: "Khác" } }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        tonalElevation = 4.dp,
        icon = {
            Icon(
                Icons.Default.AutoAwesome,
                null,
                tint = TmYellow,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Tiện nghi",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    room.roomName,
                    fontSize = 13.sp,
                    color = TmMuted
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                grouped.forEach { (cat, list) ->
                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Category,
                                    null,
                                    tint = TmBlueDark,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    cat,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = TmBlueDark
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            list.forEach { am ->
                                val checked = am.id in selected
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (checked) selected.remove(am.id) else selected.add(am.id)
                                        }
                                        .padding(vertical = 2.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { if (it) selected.add(am.id) else selected.remove(am.id) },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = TmBlue,
                                            uncheckedColor = TmBorder
                                        )
                                    )
                                    Text(
                                        am.name,
                                        fontSize = 13.sp,
                                        color = if (checked) TmSlate else TmMuted,
                                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }

                err?.let {
                    Surface(
                        color = Color(0xFFFEF2F2),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Error, null, tint = TmRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(it, color = TmRed, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                onClick = {
                    scope.launch {
                        saving = true
                        err = null
                        try {
                            val res = api.updateRoomAmenities(room.id, UpdateAmenitiesRequest(selected.toList()))
                            if (res.success) {
                                onSaved(true, res.message ?: "Đã cập nhật tiện nghi.")
                            } else {
                                err = res.message ?: "Cập nhật thất bại"
                            }
                        } catch (e: Exception) {
                            err = ApiClient.extractErrorMessage(e)
                        } finally {
                            saving = false
                        }
                    }
                }
            ) {
                Icon(
                    if (saving) Icons.Default.HourglassTop else Icons.Default.CheckCircle,
                    null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (saving) "Đang lưu..." else "Cập nhật",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                Text("Hủy", color = TmMuted)
            }
        }
    )
}
