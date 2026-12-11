package com.travelmate.android.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.model.CreateTourReviewRequest
import com.travelmate.android.data.model.TripOrderDetailDto
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.formatVnd
import com.travelmate.android.ui.theme.*
import com.travelmate.arnav.domain.model.ArDestination
import com.travelmate.arnav.domain.model.ArDestinationCategory
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripOrderDetailScreen(
    tripOrderId: Long,
    api: TravelMateApi,
    onBack: () -> Unit,
    onOpenVnpay: (String) -> Unit,
    onOpenArDestination: (ArDestination) -> Unit
) {
    val scope = rememberCoroutineScope()
    var order by remember { mutableStateOf<TripOrderDetailDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var actionLoading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showReviewDialog by remember { mutableStateOf(false) }
    var reviewStars by remember { mutableStateOf(5) }
    var reviewComment by remember { mutableStateOf("") }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                val res = api.getTripOrderDetail(tripOrderId)
                if (res.success) {
                    order = res.data
                } else {
                    error = res.message ?: "Không tải được đơn Tour"
                }
            } catch (e: Exception) {
                error = "Lỗi tải chi tiết đơn: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(tripOrderId) { load() }

    if (showReviewDialog) {
        AlertDialog(
            onDismissRequest = { showReviewDialog = false },
            title = { Text("Đánh giá chuyến Tour", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Chọn số sao hài lòng (1 - 5):", fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { s ->
                            FilterChip(
                                selected = reviewStars == s,
                                onClick = { reviewStars = s },
                                label = { Text("$s ★") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = reviewComment,
                        onValueChange = { reviewComment = it },
                        label = { Text("Chia sẻ cảm nhận về lịch trình & dịch vụ") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        actionLoading = true
                        try {
                            val res = api.reviewTripOrder(tripOrderId, CreateTourReviewRequest(reviewStars, reviewComment.trim().ifBlank { null }))
                            if (res.success) {
                                message = "Cảm ơn bạn đã đánh giá chuyến đi!"
                                showReviewDialog = false
                                load()
                            } else {
                                error = res.message
                            }
                        } catch (e: Exception) {
                            error = "Gửi đánh giá thất bại: ${e.message}"
                        } finally {
                            actionLoading = false
                        }
                    }
                }) { Text("Gửi đánh giá") }
            },
            dismissButton = { TextButton(onClick = { showReviewDialog = false }) { Text("Hủy") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(order?.tripCode ?: "Chi tiết TripOrder", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = TmBg
    ) { padding ->
        if (loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TmBlue)
            }
            return@Scaffold
        }
        val d = order ?: run {
            Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                Text(error ?: "Không tìm thấy đơn du lịch", color = Color(0xFFDC2626))
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (message != null) {
                item {
                    Surface(color = Color(0xFFECFDF5), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(message ?: "", color = Color(0xFF065F46), fontSize = 12.5.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            if (error != null) {
                item {
                    Surface(color = Color(0xFFFEF2F2), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(error ?: "", color = Color(0xFF991B1B), fontSize = 12.5.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            // Summary & Financial Card
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${d.tripCode} (${d.orderType})", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = TmBlueDark)
                        Text("Trạng thái: ${d.orderStatus} • Thanh toán: ${d.paymentStatus}", fontSize = 13.sp, color = TmSlate)
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        QuoteRow("Tiền Tour", formatVnd(d.tourSubtotal))
                        QuoteRow("Tiền lưu trú thêm", formatVnd(d.accommodationSubtotal))
                        if (d.discountAmount > 0.0) {
                            QuoteRow("Giảm giá (${d.voucherCode ?: ""})", "-${formatVnd(d.discountAmount)}", TmGreen)
                        }
                        QuoteRow("Tổng đơn", formatVnd(d.totalAmount), bold = true)
                        QuoteRow("Đã thanh toán VNPAY", formatVnd(d.paidAmount), TmGreen)
                        if (d.remainingAmount > 0.0) QuoteRow("Còn lại tại cơ sở", formatVnd(d.remainingAmount), TmOrange)
                        if (d.refundAmount > 0.0) QuoteRow("Số tiền hoàn lại", formatVnd(d.refundAmount), Color(0xFF7C3AED))

                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (d.orderStatus == "PENDING_PAYMENT") {
                                Button(
                                    onClick = {
                                        val existingUrl = d.vnpayUrl
                                        if (!existingUrl.isNullOrBlank()) {
                                            onOpenVnpay(existingUrl)
                                        } else {
                                            scope.launch {
                                                runCatching { api.getTripOrderVnpayUrl(d.id) }.onSuccess { res ->
                                                    val u = res.data?.get("paymentUrl")
                                                    if (!u.isNullOrBlank()) onOpenVnpay(u)
                                                }
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = TmBlue)
                                ) { Text("Thanh toán VNPAY") }
                            }
                            if (d.canCancel) {
                                OutlinedButton(
                                    enabled = !actionLoading,
                                    onClick = {
                                        scope.launch {
                                            actionLoading = true
                                            try {
                                                val res = api.cancelTripOrder(d.id)
                                                if (res.success) {
                                                    order = res.data
                                                    message = "Đã hủy đơn đồng bộ. ${res.data?.note ?: ""}"
                                                } else error = res.message
                                            } catch (e: Exception) {
                                                error = e.message
                                            } finally {
                                                actionLoading = false
                                            }
                                        }
                                    }
                                ) { Text("Hủy đơn", color = Color(0xFFDC2626)) }
                            }
                            if (d.canReview) {
                                Button(
                                    onClick = { showReviewDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = TmYellow, contentColor = TmSlate)
                                ) {
                                    Icon(Icons.Default.Star, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Đánh giá Tour")
                                }
                            }
                        }
                    }
                }
            }

            // Tour Snapshot + AR Meeting Point
            d.tourBookings.forEach { tb ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${tb.tourCode ?: ""} • ${tb.tourName ?: ""}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TmSlate)
                            Text("Ngày đi: ${tb.departureDate ?: ""} → Về: ${tb.returnDate ?: ""} (${tb.durationLabel ?: ""})", fontSize = 12.5.sp, color = TmMuted)
                            Text("Khách: ${tb.adults} người lớn, ${tb.children} trẻ em", fontSize = 12.5.sp, color = TmSlate)
                            if (!tb.meetingPoint.isNullOrBlank()) {
                                Text("Điểm đón/tập trung: ${tb.meetingPoint} (${tb.departureTime ?: ""})", fontSize = 12.5.sp, color = TmBlueDark)
                            }
                            if (tb.hasVerifiedMeetingCoordinates() && tb.departureId != null) {
                                OutlinedButton(onClick = {
                                    onOpenArDestination(
                                        ArDestination(
                                            destinationType = "TOUR_MEETING_POINT",
                                            destinationId = tb.departureId,
                                            name = "${tb.tourCode ?: "Tour"}: ${tb.meetingPoint ?: tb.tourName ?: ""}",
                                            subtitle = "Điểm đón chuyến đi ${d.tripCode}",
                                            city = tb.departureLocation,
                                            address = tb.meetingPoint,
                                            latitude = tb.meetingLatitude,
                                            longitude = tb.meetingLongitude,
                                            isEntrancePin = true,
                                            coordinateVerified = true,
                                            category = ArDestinationCategory.TOUR_MEETING_POINT,
                                            badgeLabel = "Điểm đón Tour"
                                        )
                                    )
                                }) {
                                    Icon(Icons.Default.Explore, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Dẫn đường AR tới điểm tập trung Tour", fontSize = 12.sp)
                                }
                            }
                            if (!tb.cancellationPolicy.isNullOrBlank()) {
                                Text("Chính sách hủy: ${tb.cancellationPolicy}", fontSize = 11.5.sp, color = TmMuted)
                            }
                            if (tb.itinerarySnapshot.isNotEmpty()) {
                                Text("Lịch trình đã chốt:", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                tb.itinerarySnapshot.forEach { day ->
                                    Text("• Ngày ${day.dayNumber}: ${day.title}", fontSize = 12.sp, color = TmSlate)
                                }
                            }
                        }
                    }
                }
            }

            // Component Room Bookings
            if (d.roomBookings.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Các chặng lưu trú liên kết (${d.roomBookings.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TmSlate)
                            d.roomBookings.forEach { rm ->
                                Surface(color = Color(0xFFF8FAFC), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("${rm.segmentTitle ?: "Chặng lưu trú"} • ${rm.bookingCode}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TmBlueDark)
                                        Text("${rm.accommodationName ?: ""} — ${rm.roomName ?: ""} (${rm.roomQuantity} phòng)", fontSize = 12.5.sp, color = TmSlate)
                                        Text("${rm.checkIn} → ${rm.checkOut}", fontSize = 12.sp, color = TmMuted)
                                        Text(
                                            if (rm.stayIncludedInTourPrice) "Đã bao gồm trong giá Tour" else "Chi phí: ${formatVnd(rm.totalAmount)}",
                                            fontSize = 12.sp,
                                            color = if (rm.stayIncludedInTourPrice) TmGreen else TmOrange,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text("Trạng thái phòng: ${rm.bookingStatus} (${rm.partnerStatusLabel ?: ""})", fontSize = 11.5.sp, color = TmMuted)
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

@Composable
private fun QuoteRow(label: String, value: String, valueColor: Color = TmSlate, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = TmMuted)
        Text(value, fontSize = if (bold) 15.sp else 13.sp, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold, color = valueColor)
    }
}
