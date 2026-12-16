package com.travelmate.partner.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.travelmate.partner.data.model.*
import com.travelmate.partner.data.remote.ApiClient
import com.travelmate.partner.data.remote.PartnerApi
import com.travelmate.partner.ui.components.*
import com.travelmate.partner.ui.theme.*
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun PartnerBookingsScreen(api: PartnerApi) {
    val scope = rememberCoroutineScope()
    var bookings by remember { mutableStateOf<List<PartnerBookingDto>>(emptyList()) }
    var accommodations by remember { mutableStateOf<List<PartnerAccommodationDto>>(emptyList()) }
    var filter by remember { mutableStateOf("ALL") }
    var loading by remember { mutableStateOf(true) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var selectedBooking by remember { mutableStateOf<PartnerBookingDto?>(null) }
    var showWalkInDialog by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            loading = true
            try {
                val res = api.getBookings()
                if (res.success && res.data != null) bookings = res.data
                val accRes = api.getAccommodations()
                if (accRes.success && accRes.data != null) accommodations = accRes.data
            } catch (e: Exception) {
                feedback = false to ApiClient.extractErrorMessage(e)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    val filtered = bookings.filter { b ->
        when (filter) {
            "TOUR" -> b.tripOrderId != null || b.bookingSource == "TOUR_COMBO"
            "CONFIRMED" -> b.bookingStatus == "CONFIRMED" && b.bookingSource != "MANUAL_BLOCK"
            "CHECKED_IN" -> b.bookingStatus == "CHECKED_IN"
            "COMPLETED" -> b.bookingStatus == "COMPLETED"
            "DIRECT_BLOCK" -> b.bookingSource == "DIRECT" || b.bookingSource == "MANUAL_BLOCK"
            "OTHER" -> b.bookingStatus == "NO_SHOW" || b.bookingStatus == "CANCELLED"
            else -> true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TmBg)
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp)
    ) {
        // ── Header ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Quản lý Đơn đặt",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 19.sp,
                color = TmSlate
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { load() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Tải lại", tint = TmBlue)
                }
                Button(
                    onClick = { showWalkInDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Quầy / Khóa", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // ── Feedback banner ──
        FeedbackBanner(
            feedback = feedback,
            onDismiss = { feedback = null },
            modifier = Modifier.padding(top = 6.dp)
        )

        Spacer(Modifier.height(10.dp))

        // ── Filter chips ──
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val chips = listOf(
                "ALL" to "Tất cả (${bookings.size})",
                "TOUR" to "Từ Tour (${bookings.count { it.tripOrderId != null || it.bookingSource == "TOUR_COMBO" }})",
                "CONFIRMED" to "Chờ check-in",
                "CHECKED_IN" to "Đang ở",
                "COMPLETED" to "Hoàn tất",
                "DIRECT_BLOCK" to "Tại quầy & Khóa",
                "OTHER" to "No-show/Hủy"
            )
            items(chips) { (k, lbl) ->
                FilterChip(
                    selected = filter == k,
                    onClick = { filter = k },
                    label = { Text(lbl, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TmBlue.copy(alpha = 0.12f),
                        selectedLabelColor = TmBlueDark
                    )
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // ── List ──
        if (loading && bookings.isEmpty()) {
            ShimmerList(count = 5)
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Default.EventBusy,
                            message = "Không có đơn đặt phù hợp."
                        )
                    }
                } else {
                    itemsIndexed(filtered, key = { _, b -> b.id }) { index, b ->
                        AnimatedListItem(index = index) {
                            BookingListCard(
                                booking = b,
                                onClick = { selectedBooking = b }
                            )
                        }
                    }
                }
            }
        }
    }

    // ── Detail dialog ──
    selectedBooking?.let { booking ->
        BookingActionDialog(
            booking = booking,
            api = api,
            onDismiss = { selectedBooking = null },
            onActionDone = { ok, msg ->
                selectedBooking = null
                feedback = ok to msg
                load()
            }
        )
    }

    // ── Walk-in / block dialog ──
    if (showWalkInDialog) {
        WalkInOrBlockDialog(
            accommodations = accommodations.filter { it.approvalStatus == "APPROVED" },
            api = api,
            onDismiss = { showWalkInDialog = false },
            onCreated = { ok, msg ->
                showWalkInDialog = false
                feedback = ok to msg
                load()
            }
        )
    }
}

// ════════════════════════════════════════════════════════════════════════════════
//  CONDENSED LIST CARD
// ════════════════════════════════════════════════════════════════════════════════

@Composable
private fun BookingListCard(
    booking: PartnerBookingDto,
    onClick: () -> Unit
) {
    val (stLbl, stBg, stFg) = bookingStatusStyle(booking.bookingStatus)
    val srcLabel = bookingSourceLabel(booking.bookingSource)
    val srcIcon = bookingSourceIcon(booking.bookingSource)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp, pressedElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {

            // Row 1: booking code + source badge + status badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        booking.bookingCode,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = TmBlueDark
                    )
                    // Source badge with icon
                    Surface(
                        color = Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                srcIcon,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = TmSlate
                            )
                            Text(
                                srcLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TmSlate
                            )
                        }
                    }
                }
                StatusBadge(stLbl, stBg, stFg)
            }

            // Row 2: room name (single line)
            Text(
                booking.roomName ?: "—",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = TmSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!booking.tourName.isNullOrBlank() || !booking.tripCode.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFE0F2FE),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "${booking.tourCode ?: booking.tripCode ?: "TOUR"} · ${booking.tourName ?: booking.tourStaySegmentTitle ?: "Tour đồng bộ"}" +
                            if (booking.stayIncludedInTourPrice) " (Đã gồm trong Tour)" else "",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TmBlueDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Row 3: check-in date + total amount
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = TmMuted
                    )
                    Text(
                        booking.checkIn ?: "—",
                        fontSize = 12.sp,
                        color = Color(0xFF334155)
                    )
                }
                if (booking.stayIncludedInTourPrice) {
                    Text(
                        "Gồm trong Tour",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = TmGreen
                    )
                } else if (booking.bookingSource != "MANUAL_BLOCK") {
                    Text(
                        formatVnd(booking.totalAmount),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = TmBlueDark
                    )
                }
            }

            // Row 4: customer name (or block reason)
            Text(
                if (booking.bookingSource == "MANUAL_BLOCK") "Khóa: ${booking.blockReason ?: "—"}"
                else booking.customerName ?: "—",
                fontSize = 12.sp,
                color = TmMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════════
//  BOOKING ACTION DIALOG — Full-screen-like detail
// ════════════════════════════════════════════════════════════════════════════════

@Composable
private fun BookingActionDialog(
    booking: PartnerBookingDto,
    api: PartnerApi,
    onDismiss: () -> Unit,
    onActionDone: (Boolean, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var noteInput by remember { mutableStateOf("") }
    var collectRemaining by remember { mutableStateOf(booking.paymentOption == "DEPOSIT_30") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var showFinancials by remember { mutableStateOf(false) }

    fun runAction(block: suspend () -> ApiResponse<PartnerBookingDto>) {
        scope.launch {
            busy = true
            err = null
            try {
                val res = block()
                if (res.success) {
                    onActionDone(true, res.message ?: "Đã cập nhật đơn.")
                } else {
                    err = res.message ?: "Thao tác thất bại"
                }
            } catch (e: Exception) {
                err = ApiClient.extractErrorMessage(e)
            } finally {
                busy = false
            }
        }
    }

    val (stLbl, stBg, stFg) = bookingStatusStyle(booking.bookingStatus)
    val srcLabel = bookingSourceLabel(booking.bookingSource)
    val srcIcon = bookingSourceIcon(booking.bookingSource)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = TmBg,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {

                // ── Top drag indicator ──
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(TmBorder)
                    )
                }

                // ── Header card ──
                Surface(
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                booking.bookingCode,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = TmBlueDark
                            )
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Đóng", tint = TmMuted)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusBadge(stLbl, stBg, stFg)
                            Surface(
                                color = Color(0xFFF1F5F9),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(srcIcon, null, modifier = Modifier.size(13.dp), tint = TmSlate)
                                    Text(srcLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TmSlate)
                                }
                            }
                        }
                    }
                }

                // ── Scrollable body ──
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    // ── Customer info section ──
                    if (booking.bookingSource != "MANUAL_BLOCK") {
                        DetailSection(title = "Thông tin khách hàng", icon = Icons.Default.Person) {
                            DetailInfoRow("Họ tên", booking.customerName ?: "—")
                            DetailInfoRow("Điện thoại", booking.customerPhone ?: "—")
                            if (!booking.customerEmail.isNullOrBlank()) {
                                DetailInfoRow("Email", booking.customerEmail)
                            }
                        }
                    } else {
                        DetailSection(title = "Thông tin khóa phòng", icon = Icons.Default.Lock) {
                            DetailInfoRow("Lý do khóa", booking.blockReason ?: "—")
                        }
                    }

                    // ── Tour / TripOrder section ──
                    if (booking.tripOrderId != null || booking.bookingSource == "TOUR_COMBO" || !booking.tourName.isNullOrBlank()) {
                        DetailSection(title = "Thông tin Tour đồng bộ", icon = Icons.Default.Explore) {
                            DetailInfoRow("Mã TripOrder", booking.tripCode ?: "#${booking.tripOrderId ?: "—"}")
                            DetailInfoRow("Tour", listOfNotNull(booking.tourCode, booking.tourName).joinToString(" · ").ifBlank { "—" })
                            DetailInfoRow("Chặng lưu trú", booking.tourStaySegmentTitle ?: "—")
                            DetailInfoRow(
                                "Khởi hành Tour",
                                listOfNotNull(booking.tourDepartureDate, booking.tourDepartureTime).joinToString(" ").ifBlank { "—" }
                            )
                            DetailInfoRow(
                                "Thanh toán phòng",
                                when {
                                    booking.stayIncludedInTourPrice -> "Bao gồm trong giá Tour (0đ tại quầy)"
                                    booking.paidInTripOrder -> "Đã thanh toán gộp qua TripOrder — KHÔNG thu thêm"
                                    else -> "Thanh toán theo đơn tổng"
                                },
                                valueColor = if (booking.stayIncludedInTourPrice || booking.paidInTripOrder) TmGreen else TmOrange,
                                valueFontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // ── Stay details section ──
                    DetailSection(title = "Chi tiết lưu trú", icon = Icons.Default.Hotel) {
                        DetailInfoRow("Cơ sở", booking.accommodationName ?: "—")
                        DetailInfoRow("Phòng", booking.roomName ?: "—")
                        DetailInfoRow("Số lượng", "${booking.roomQuantity ?: 1} phòng")
                        DetailInfoRow("Nhận phòng", booking.checkIn ?: "—")
                        DetailInfoRow("Trả phòng", booking.checkOut ?: "—")
                        if ((booking.adults ?: 0) > 0 || (booking.children ?: 0) > 0 || (booking.infants ?: 0) > 0) {
                            val parts = buildList {
                                add("${booking.adults ?: 0} người lớn")
                                if ((booking.children ?: 0) > 0) add("${booking.children} trẻ em")
                                if ((booking.infants ?: 0) > 0) add("${booking.infants} trẻ nhỏ")
                            }
                            DetailInfoRow("Khách", parts.joinToString(", "))
                        }
                        if (booking.childrenAges.isNotEmpty()) {
                            DetailInfoRow(
                                "Tuổi trẻ em",
                                booking.childrenAges.joinToString(", ") { "${it}T" }
                            )
                        }
                        if ((booking.requestedExtraBeds ?: 0) > 0) {
                            DetailInfoRow("Giường phụ", "${booking.requestedExtraBeds} giường")
                        }
                        if (!booking.pricingPolicySummarySnapshot.isNullOrBlank()) {
                            DetailInfoRow("Chính sách giá", booking.pricingPolicySummarySnapshot)
                        }
                    }

                    // ── Financial breakdown (collapsible) ──
                    if (booking.bookingSource != "MANUAL_BLOCK") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                // Toggle header
                                Surface(
                                    onClick = { showFinancials = !showFinancials },
                                    color = Color.White,
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(TmGreen.copy(alpha = 0.1f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Default.AccountBalanceWallet,
                                                    null,
                                                    tint = TmGreen,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    "Chi tiết tài chính",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = TmSlate
                                                )
                                                Text(
                                                    "Tổng: ${formatVnd(booking.totalAmount)}",
                                                    fontSize = 12.sp,
                                                    color = TmMuted
                                                )
                                            }
                                        }
                                        Icon(
                                            if (showFinancials) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            tint = TmMuted
                                        )
                                    }
                                }

                                // Expandable content
                                AnimatedVisibility(
                                    visible = showFinancials,
                                    enter = fadeIn(tween(200)) + expandVertically(tween(250)),
                                    exit = fadeOut(tween(200)) + shrinkVertically(tween(250))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(
                                            start = 16.dp,
                                            end = 16.dp,
                                            bottom = 16.dp
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(0.dp)
                                    ) {
                                        HorizontalDivider(color = TmBorder)
                                        Spacer(Modifier.height(8.dp))
                                        if (booking.stayIncludedInTourPrice) {
                                            DetailInfoRow(
                                                "Giá phòng",
                                                "Đã bao gồm trong giá Tour (0đ)",
                                                valueColor = TmGreen,
                                                valueFontWeight = FontWeight.Bold
                                            )
                                        } else {
                                            DetailInfoRow(
                                                "Tổng đơn",
                                                formatVnd(booking.totalAmount),
                                                valueFontWeight = FontWeight.Bold
                                            )
                                            DetailInfoRow(
                                                "Đã trả qua TravelMate",
                                                formatVnd(booking.paidAmount)
                                            )
                                            if (booking.paidInTripOrder) {
                                                DetailInfoRow(
                                                    "Trạng thái thanh toán",
                                                    "Đã thanh toán gộp qua TripOrder — Không thu thêm",
                                                    valueColor = TmGreen,
                                                    valueFontWeight = FontWeight.Bold
                                                )
                                            } else if (booking.paymentOption == "DEPOSIT_30") {
                                                val isPaid = booking.remainingPaymentStatus == "PAID_AT_PROPERTY"
                                                DetailInfoRow(
                                                    "Phần 70% tại quầy",
                                                    "${if (isPaid) "Đã thu" else "Chưa thu"} · ${formatVnd(booking.remainingAmount)}",
                                                    valueColor = if (isPaid) TmGreen else TmOrange,
                                                    valueFontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        if ((booking.commissionAmountSnapshot ?: 0.0) > 0) {
                                            DetailInfoRow(
                                                "Hoa hồng TravelMate",
                                                "-${formatVnd(booking.commissionAmountSnapshot)}",
                                                valueColor = TmMuted
                                            )
                                        }
                                        if ((booking.partnerPayoutSnapshot ?: 0.0) > 0) {
                                            DetailInfoRow(
                                                "Admin quyết toán",
                                                formatVnd(booking.partnerPayoutSnapshot),
                                                valueColor = TmGreen,
                                                valueFontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ── Notes section ──
                    if (!booking.note.isNullOrBlank()) {
                        DetailSection(title = "Ghi chú hiện tại", icon = Icons.AutoMirrored.Filled.StickyNote2) {
                            Text(
                                booking.note,
                                fontSize = 13.sp,
                                color = Color(0xFF334155),
                                lineHeight = 18.sp
                            )
                        }
                    }

                    // ── Error message ──
                    err?.let { errMsg ->
                        Surface(
                            color = Color(0xFFFEF2F2),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Error,
                                    null,
                                    tint = TmRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(errMsg, color = TmRed, fontSize = 12.sp)
                            }
                        }
                    }

                    // ── Add note input ──
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = noteInput,
                                onValueChange = { noteInput = it },
                                label = { Text("Thêm ghi chú vận hành") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedButton(
                                enabled = !busy && noteInput.isNotBlank(),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    runAction { api.addNote(booking.id, BookingNoteRequest(noteInput.trim())) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.NoteAdd, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Lưu ghi chú")
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }

                // ── Bottom action buttons bar ──
                Surface(
                    color = Color.White,
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Business-rule action buttons
                        BookingActionButtons(
                            booking = booking,
                            busy = busy,
                            collectRemaining = collectRemaining,
                            onCollectRemainingChange = { collectRemaining = it },
                            onRunAction = { block -> runAction(block) },
                            api = api,
                            haptic = haptic
                        )
                    }
                }
            }
        }
    }
}

// ── Detail section wrapper ──

@Composable
private fun DetailSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TmBlue.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = TmBlue, modifier = Modifier.size(18.dp))
                }
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TmSlate)
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = TmBorder)
            Spacer(Modifier.height(4.dp))
            content()
        }
    }
}

// ── Action buttons based on business rules ──

@Composable
private fun BookingActionButtons(
    booking: PartnerBookingDto,
    busy: Boolean,
    collectRemaining: Boolean,
    onCollectRemainingChange: (Boolean) -> Unit,
    onRunAction: (suspend () -> ApiResponse<PartnerBookingDto>) -> Unit,
    api: PartnerApi,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback
) {
    if (booking.bookingSource == "MANUAL_BLOCK" && booking.bookingStatus == "CONFIRMED") {
        Button(
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = TmRed),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onRunAction { api.cancelBlock(booking.id) }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(vertical = 14.dp)
        ) {
            Icon(Icons.Default.LockOpen, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Hủy khóa phòng / mở lại quota", fontWeight = FontWeight.Bold)
        }
    } else if (booking.bookingSource == "DIRECT" && booking.bookingStatus == "CONFIRMED") {
        Button(
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onRunAction { api.checkIn(booking.id) }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(vertical = 14.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.Login, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Check-in khách tại quầy", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            enabled = !busy,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onRunAction { api.cancelDirectBooking(booking.id) }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(vertical = 14.dp)
        ) {
            Icon(Icons.Default.Cancel, null, modifier = Modifier.size(18.dp), tint = TmRed)
            Spacer(Modifier.width(8.dp))
            Text("Hủy đơn trực tiếp", color = TmRed, fontWeight = FontWeight.Bold)
        }
    } else if (booking.bookingStatus == "CONFIRMED") {
        if (booking.partnerStatus == "PENDING_PARTNER_CONFIRMATION" || booking.partnerStatus == null) {
            Button(
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = TmBlueDark),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onRunAction { api.confirmHold(booking.id) }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Xác nhận giữ chỗ", fontWeight = FontWeight.Bold)
            }
        }
        if (booking.paymentOption == "DEPOSIT_30"
            && !booking.paidInTripOrder
            && !booking.stayIncludedInTourPrice
            && booking.remainingPaymentStatus != "PAID_AT_PROPERTY"
        ) {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = TmOrange.copy(alpha = 0.06f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { onCollectRemainingChange(!collectRemaining) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Checkbox(
                        checked = collectRemaining,
                        onCheckedChange = onCollectRemainingChange,
                        colors = CheckboxDefaults.colors(checkedColor = TmOrange)
                    )
                    Text(
                        "Xác nhận đã thu 70% còn lại khi check-in",
                        fontSize = 12.sp,
                        color = TmSlate
                    )
                }
            }
            Button(
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onRunAction {
                        api.checkInWithConfirm(booking.id, CheckInConfirmRequest(collectRemaining, null))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Login, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Check-in khách", fontWeight = FontWeight.Bold)
            }
        } else {
            Button(
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onRunAction { api.checkIn(booking.id) }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Login, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Check-in khách", fontWeight = FontWeight.Bold)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                enabled = !busy,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onRunAction { api.reportNoShow(booking.id) }
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                Icon(Icons.Default.PersonOff, null, modifier = Modifier.size(16.dp), tint = TmOrange)
                Spacer(Modifier.width(4.dp))
                Text("Báo No-show", fontSize = 12.sp, color = TmOrange, fontWeight = FontWeight.Bold)
            }
            if (booking.tripOrderId == null) {
                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onRunAction { api.cancelHold(booking.id) }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(Icons.Default.Cancel, null, modifier = Modifier.size(16.dp), tint = TmRed)
                    Spacer(Modifier.width(4.dp))
                    Text("Hủy giữ", fontSize = 12.sp, color = TmRed, fontWeight = FontWeight.Bold)
                }
            }
        }
    } else if (booking.bookingStatus == "CHECKED_IN") {
        if (booking.paymentOption == "DEPOSIT_30"
            && !booking.paidInTripOrder
            && !booking.stayIncludedInTourPrice
            && booking.remainingPaymentStatus != "PAID_AT_PROPERTY"
        ) {
            Button(
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = TmOrange),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onRunAction { api.confirmRemaining(booking.id, RemainingConfirmRequest("Thu đủ 70% tại quầy")) }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                Icon(Icons.Default.Payments, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Xác nhận đã thu 70% tại quầy", fontWeight = FontWeight.Bold)
            }
        }
        Button(
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = TmGreen),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onRunAction { api.checkOut(booking.id) }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(vertical = 14.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Check-out & Hoàn tất đơn", fontWeight = FontWeight.Bold)
        }
    }

    // Loading indicator
    if (busy) {
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp)),
            color = TmBlue
        )
    }
}

// ════════════════════════════════════════════════════════════════════════════════
//  WALK-IN OR BLOCK DIALOG — polished AlertDialog
// ════════════════════════════════════════════════════════════════════════════════

@Composable
private fun WalkInOrBlockDialog(
    accommodations: List<PartnerAccommodationDto>,
    api: PartnerApi,
    onDismiss: () -> Unit,
    onCreated: (Boolean, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var mode by remember { mutableIntStateOf(0) } // 0 = Direct Booking, 1 = Block Room
    var selectedAccIdx by remember { mutableIntStateOf(0) }
    val acc = accommodations.getOrNull(selectedAccIdx)
    val approvedRooms = acc?.rooms?.filter { it.approvalStatus == "APPROVED" } ?: emptyList()
    var selectedRoomIdx by remember { mutableIntStateOf(0) }
    val room = approvedRooms.getOrNull(selectedRoomIdx)

    var checkIn by remember { mutableStateOf(LocalDate.now().toString()) }
    var checkOut by remember { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var qty by remember { mutableStateOf("1") }
    var adultsText by remember { mutableStateOf("2") }
    var childrenText by remember { mutableStateOf("0") }
    val childAges = remember { mutableStateListOf<Int>() }
    var extraBedsText by remember { mutableStateOf("0") }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var noteOrReason by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(TmBlue.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (mode == 0) Icons.Default.PersonAdd else Icons.Default.Lock,
                    null,
                    tint = TmBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        title = {
            Text(
                "Đặt tại quầy / Khóa phòng",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Mode tabs
                TabRow(
                    selectedTabIndex = mode,
                    containerColor = Color(0xFFF1F5F9),
                    contentColor = TmBlueDark
                ) {
                    Tab(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        text = { Text("Khách tại quầy", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        text = { Text("Khóa/Bảo trì", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    )
                }

                if (accommodations.isEmpty()) {
                    Surface(
                        color = Color(0xFFFEF2F2),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, null, tint = TmRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Bạn chưa có cơ sở nào đã được duyệt.", color = TmRed, fontSize = 12.sp)
                        }
                    }
                } else {
                    // Accommodation selection
                    Text("Chọn cơ sở:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TmSlate)
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(4.dp)) {
                            accommodations.forEachIndexed { idx, a ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedAccIdx = idx
                                            selectedRoomIdx = 0
                                        }
                                        .padding(vertical = 2.dp)
                                ) {
                                    RadioButton(
                                        selected = selectedAccIdx == idx,
                                        onClick = {
                                            selectedAccIdx = idx
                                            selectedRoomIdx = 0
                                        },
                                        colors = RadioButtonDefaults.colors(selectedColor = TmBlue)
                                    )
                                    Text(a.name, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    // Room selection
                    Text("Chọn loại phòng/căn:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TmSlate)
                    if (approvedRooms.isEmpty()) {
                        Surface(
                            color = Color(0xFFFEF9C3),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Info, null, tint = TmOrange, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Cơ sở này chưa có phòng được duyệt.", color = TmOrange, fontSize = 12.sp)
                            }
                        }
                    } else {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(4.dp)) {
                                approvedRooms.forEachIndexed { idx, r ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { selectedRoomIdx = idx }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        RadioButton(
                                            selected = selectedRoomIdx == idx,
                                            onClick = { selectedRoomIdx = idx },
                                            colors = RadioButtonDefaults.colors(selectedColor = TmBlue)
                                        )
                                        Text(
                                            "${r.roomName} (còn ${r.availableQuantity ?: 0})",
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Date inputs
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = checkIn,
                            onValueChange = { checkIn = it },
                            label = { Text("Từ ngày") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = checkOut,
                            onValueChange = { checkOut = it },
                            label = { Text("Đến ngày") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it.filter(Char::isDigit) },
                        label = { Text("Số lượng") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                    if (mode == 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = adultsText,
                                onValueChange = { adultsText = it.filter(Char::isDigit) },
                                label = { Text("Người lớn *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp)
                            )
                            OutlinedTextField(
                                value = childrenText,
                                onValueChange = { raw ->
                                    val digits = raw.filter(Char::isDigit)
                                    childrenText = digits
                                    val c = (digits.toIntOrNull() ?: 0).coerceIn(0, 10)
                                    while (childAges.size < c) childAges.add(6)
                                    while (childAges.size > c) childAges.removeAt(childAges.lastIndex)
                                },
                                label = { Text("Trẻ em") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp)
                            )
                            OutlinedTextField(
                                value = extraBedsText,
                                onValueChange = { extraBedsText = it.filter(Char::isDigit) },
                                label = { Text("Giường phụ") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                        if (childAges.isNotEmpty()) {
                            Text("Tuổi từng trẻ (0–17):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TmSlate)
                            childAges.forEachIndexed { idx, ageVal ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Trẻ ${idx + 1}", fontSize = 12.sp, color = TmSlate)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { childAges[idx] = (ageVal - 1).coerceAtLeast(0) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Remove, null, modifier = Modifier.size(16.dp))
                                        }
                                        Text(
                                            if (ageVal == 0) "<1T" else "${ageVal}T",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        )
                                        IconButton(onClick = { childAges[idx] = (ageVal + 1).coerceAtMost(17) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = { customerName = it },
                            label = { Text("Tên khách *") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = { customerPhone = it },
                            label = { Text("Số điện thoại *") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = noteOrReason,
                            onValueChange = { noteOrReason = it },
                            label = { Text("Ghi chú") },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = noteOrReason,
                            onValueChange = { noteOrReason = it },
                            label = { Text("Lý do khóa phòng *") },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                err?.let { errMsg ->
                    Surface(
                        color = Color(0xFFFEF2F2),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Error, null, tint = TmRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(errMsg, color = TmRed, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && acc != null && room != null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val q = (qty.toIntOrNull() ?: 1).coerceAtLeast(1)
                    scope.launch {
                        saving = true
                        err = null
                        try {
                            val res = if (mode == 0) {
                                val ad = (adultsText.toIntOrNull() ?: 1).coerceAtLeast(1)
                                val ch = (childrenText.toIntOrNull() ?: 0).coerceAtLeast(0)
                                val eb = (extraBedsText.toIntOrNull() ?: 0).coerceAtLeast(0)
                                api.createDirectBooking(
                                    DirectBookingRequest(
                                        accommodationId = acc!!.id,
                                        roomId = room!!.id,
                                        checkIn = checkIn.trim(),
                                        checkOut = checkOut.trim(),
                                        adults = ad,
                                        children = ch,
                                        roomQuantity = q,
                                        customerName = customerName.trim().ifBlank { "Khách tại quầy" },
                                        customerPhone = customerPhone.trim(),
                                        customerEmail = null,
                                        note = noteOrReason.trim(),
                                        childrenAges = childAges.take(ch),
                                        extraBedCount = eb
                                    )
                                )
                            } else {
                                api.blockRoom(
                                    BlockRoomRequest(
                                        accommodationId = acc!!.id,
                                        roomId = room!!.id,
                                        checkIn = checkIn.trim(),
                                        checkOut = checkOut.trim(),
                                        roomQuantity = q,
                                        blockReason = noteOrReason.trim().ifBlank { "Khóa phòng bảo trì / khách ngoài" }
                                    )
                                )
                            }
                            if (res.success) {
                                onCreated(true, res.message ?: "Đã tạo thành công.")
                            } else {
                                err = res.message ?: "Không tạo được"
                            }
                        } catch (e: Exception) {
                            err = ApiClient.extractErrorMessage(e)
                        } finally {
                            saving = false
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (saving) "Đang xử lý..." else "Xác nhận", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        },
        shape = RoundedCornerShape(20.dp)
    )
}
