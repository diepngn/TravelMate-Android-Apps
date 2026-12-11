package com.travelmate.android.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.BookingSummary
import com.travelmate.android.data.model.CreateReviewRequest
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.WorkspaceModal
import com.travelmate.android.ui.components.formatVnd
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmOrange
import com.travelmate.android.ui.theme.TmYellow
import kotlinx.coroutines.launch

@Composable
fun MyBookingsScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onOpenLogin: () -> Unit,
    onOpenTripOrder: (Long) -> Unit = {},
    onBookSuggestedTour: (Long, Long, Long) -> Unit = { _, _, _ -> },
    onOpenTours: (String) -> Unit = {}
) {
    val user = sessionManager.getUser()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var bookings by remember { mutableStateOf<List<BookingSummary>>(emptyList()) }
    var activeStatus by remember { mutableStateOf("ALL") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reviewTarget by remember { mutableStateOf<BookingSummary?>(null) }
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    fun refresh() {
        if (sessionManager.getToken() == null) return
        scope.launch {
            loading = true
            error = null
            try {
                val res = api.getMyBookings()
                if (res.success) {
                    bookings = res.data ?: emptyList()
                } else {
                    error = res.message
                }
            } catch (e: Exception) {
                error = "Lỗi tải đơn đặt phòng: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(user?.id) { refresh() }

    if (user == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC)).padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Đặt chỗ của tôi", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                Text("Đăng nhập để xem lịch sử đặt phòng và thanh toán VNPAY", color = TmMuted)
                Button(onClick = onOpenLogin, colors = ButtonDefaults.buttonColors(containerColor = TmBlue)) {
                    Text("Đăng nhập ngay")
                }
            }
        }
        return
    }

    val statusFilters = listOf(
        "ALL" to "Tất cả",
        "PENDING_PAYMENT" to "Chờ TT",
        "CONFIRMED" to "Đã xác nhận",
        "CHECKED_IN" to "Đang lưu trú",
        "COMPLETED" to "Hoàn thành",
        "CANCELLED" to "Đã hủy"
    )
    val filtered = if (activeStatus == "ALL") bookings else bookings.filter { it.bookingStatus == activeStatus }

    var bookingSection by remember { mutableStateOf("ROOMS") }
    var tripOrders by remember { mutableStateOf<List<com.travelmate.android.data.model.TripOrderSummaryDto>>(emptyList()) }
    var loadingTrips by remember { mutableStateOf(false) }
    var suggestBookingTarget by remember { mutableStateOf<BookingSummary?>(null) }
    var suggestedResp by remember { mutableStateOf<com.travelmate.android.data.model.SuggestedDayToursForBookingResponse?>(null) }
    var loadingSuggest by remember { mutableStateOf(false) }

    fun refreshTrips() {
        scope.launch {
            loadingTrips = true
            runCatching { api.getMyTripOrders() }
                .onSuccess { if (it.success) tripOrders = it.data ?: emptyList() }
                .onFailure { error = it.message }
            loadingTrips = false
        }
    }

    LaunchedEffect(Unit) { refreshTrips() }

    val tripStatusFilters = listOf(
        "ALL" to "Tất cả",
        "PENDING_PAYMENT" to "Chờ TT",
        "CONFIRMED" to "Đã xác nhận",
        "COMPLETED" to "Hoàn thành",
        "CANCELLED" to "Đã hủy"
    )
    val filteredTrips = if (activeStatus == "ALL") tripOrders else tripOrders.filter { it.orderStatus == activeStatus }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC))) {
        Column(modifier = Modifier.background(Color.White).padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Đặt chỗ của tôi", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                androidx.compose.material3.TextButton(onClick = { onOpenTours("") }) {
                    Text("+ Đặt Tour", color = TmBlue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = bookingSection == "ROOMS",
                    onClick = {
                        bookingSection = "ROOMS"
                        activeStatus = "ALL"
                    },
                    label = { Text("Phòng lưu trú (${bookings.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TmBlue,
                        selectedLabelColor = Color.White
                    )
                )
                FilterChip(
                    selected = bookingSection == "TOURS",
                    onClick = {
                        bookingSection = "TOURS"
                        activeStatus = "ALL"
                        refreshTrips()
                    },
                    label = { Text("Tour & Combo (${tripOrders.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TmBlue,
                        selectedLabelColor = Color.White
                    )
                )
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(if (bookingSection == "TOURS") tripStatusFilters else statusFilters) { (key, label) ->
                    FilterChip(
                        selected = activeStatus == key,
                        onClick = { activeStatus = key },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TmBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }

        if (bookingSection == "TOURS") {
            if (loadingTrips) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = TmBlue)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (filteredTrips.isEmpty()) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Chưa có đơn Tour / Combo nào trong mục này.", color = TmMuted)
                                    Button(onClick = { onOpenTours("") }, colors = ButtonDefaults.buttonColors(containerColor = TmBlue)) {
                                        Text("Khám phá Tour du lịch")
                                    }
                                }
                            }
                        }
                    }
                    items(filteredTrips, key = { it.id }) { o ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(color = Color(0xFFEFF6FF), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            o.tripCode,
                                            color = TmBlue,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(color = Color(0xFFF1F5F9), shape = RoundedCornerShape(50)) {
                                        Text(
                                            o.orderStatus,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(o.primaryTourName ?: "Đơn Tour du lịch", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(
                                    "Khởi hành: ${o.departureDate ?: ""} • ${o.totalGuests} khách" +
                                        if (o.roomBookingCount > 0) " • ${o.roomBookingCount} chặng lưu trú" else "",
                                    fontSize = 12.5.sp,
                                    color = TmMuted
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Tổng: ${formatVnd(o.totalAmount)}",
                                    color = TmOrange,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(onClick = { onOpenTripOrder(o.id) }) {
                                        Text("Chi tiết", fontSize = 12.sp)
                                    }
                                    if (o.orderStatus == "PENDING_PAYMENT") {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    runCatching { api.getTripOrderVnpayUrl(o.id) }
                                                        .onSuccess { res ->
                                                            val url = res.data?.get("paymentUrl")
                                                            if (!url.isNullOrBlank()) {
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                            }
                                                        }
                                                        .onFailure { error = it.message }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = TmBlue)
                                        ) { Text("Thanh toán VNPAY", fontSize = 12.sp) }
                                    }
                                    if (o.canCancel) {
                                        OutlinedButton(onClick = {
                                            scope.launch {
                                                runCatching { api.cancelTripOrder(o.id) }
                                                    .onFailure { error = it.message }
                                                refreshTrips()
                                            }
                                        }) { Text("Hủy đơn", fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TmBlue)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Text("Chưa có đơn đặt phòng nào trong mục này.", modifier = Modifier.padding(20.dp), color = TmMuted)
                        }
                    }
                }
                items(filtered) { b ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(color = Color(0xFFEFF6FF), shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        b.bookingCode,
                                        color = TmBlue,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(color = Color(0xFFF1F5F9), shape = RoundedCornerShape(50)) {
                                    Text(
                                        b.bookingStatus ?: "",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(b.accommodationName ?: "", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(b.roomName ?: "", color = TmMuted, fontSize = 13.sp)
                            Text("${b.checkIn ?: ""} → ${b.checkOut ?: ""} • ${b.roomQuantity ?: 1} phòng", fontSize = 12.sp, color = TmMuted)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Tổng: ${formatVnd(b.totalAmount)}",
                                color = TmOrange,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (b.bookingStatus == "PENDING_PAYMENT") {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                runCatching { api.getVnpayUrl(b.id) }
                                                    .onSuccess { res ->
                                                        val url = res.data?.get("paymentUrl")
                                                        if (!url.isNullOrBlank()) {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                        }
                                                    }
                                                    .onFailure { error = it.message }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = TmBlue)
                                    ) { Text("Thanh toán VNPAY", fontSize = 12.sp) }
                                }
                                if (b.bookingStatus == "PENDING_PAYMENT" || b.bookingStatus == "CONFIRMED") {
                                    OutlinedButton(onClick = {
                                        scope.launch {
                                            runCatching { api.cancelBooking(b.id) }
                                            refresh()
                                        }
                                    }) { Text("Hủy đơn", fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }
                                }
                                if (b.bookingStatus == "COMPLETED" && !b.reviewed) {
                                    Button(
                                        onClick = {
                                            reviewTarget = b
                                            rating = 5
                                            comment = ""
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = TmYellow, contentColor = Color(0xFF0F172A))
                                    ) { Text("Đánh giá", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                            if (b.bookingStatus == "CONFIRMED" || b.bookingStatus == "CHECKED_IN") {
                                OutlinedButton(
                                    onClick = {
                                        suggestBookingTarget = b
                                        loadingSuggest = true
                                        suggestedResp = null
                                        scope.launch {
                                            runCatching { api.getSuggestedDayToursForBooking(b.id) }
                                                .onSuccess { if (it.success) suggestedResp = it.data }
                                                .onFailure { error = it.message }
                                            loadingSuggest = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                ) { Text("Gợi ý ghép Tour trong ngày tại ${b.accommodationCity ?: "điểm đến"}", fontSize = 12.sp, color = TmBlue) }
                            }
                        }
                    }
                }
            }
        }
    }

    var lastReviewTarget by remember { mutableStateOf<BookingSummary?>(null) }
    reviewTarget?.let { lastReviewTarget = it }
    lastReviewTarget?.let { target ->
        WorkspaceModal(
            visible = reviewTarget != null,
            title = "Đánh giá ${target.accommodationName ?: ""}",
            subtitle = "Chọn mức độ hài lòng trên thang chuẩn 5.0",
            headerIcon = {
                Icon(Icons.Default.Star, contentDescription = null, tint = TmYellow)
            },
            closeOnOutsideClick = false,
            onDismissRequest = { reviewTarget = null },
            footer = {
                TextButton(onClick = { reviewTarget = null }) { Text("Đóng") }
                Button(onClick = {
                    scope.launch {
                        runCatching { api.createReview(target.id, CreateReviewRequest((rating * 2).coerceIn(2, 10), comment)) }
                        reviewTarget = null
                        refresh()
                    }
                }) { Text("Gửi đánh giá") }
            }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                (1..5).forEach { s ->
                    IconButton(onClick = { rating = s }) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = null,
                            tint = if (s <= rating) TmYellow else Color(0xFFCBD5E1)
                        )
                    }
                }
                Text(
                    "${rating}.0/5.0",
                    fontWeight = FontWeight.Bold,
                    color = TmBlue,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                label = { Text("Nhận xét trải nghiệm") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    var lastSuggestTarget by remember { mutableStateOf<BookingSummary?>(null) }
    suggestBookingTarget?.let { lastSuggestTarget = it }
    lastSuggestTarget?.let { bTarget ->
        WorkspaceModal(
            visible = suggestBookingTarget != null,
            title = "Gợi ý Tour ghép kỳ nghỉ",
            subtitle = "${bTarget.accommodationName ?: ""} (${bTarget.checkIn ?: ""} → ${bTarget.checkOut ?: ""})",
            onDismissRequest = { suggestBookingTarget = null },
            footer = {
                TextButton(onClick = { suggestBookingTarget = null }) { Text("Đóng") }
                Button(
                    onClick = {
                        val city = bTarget.accommodationCity ?: ""
                        suggestBookingTarget = null
                        onOpenTours(city)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TmBlue)
                ) { Text("Tìm thêm Tour") }
            }
        ) {
            if (loadingSuggest) {
                Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = TmBlue)
                }
            } else {
                val list = suggestedResp?.suggestedTours.orEmpty()
                if (list.isEmpty()) {
                    Text(
                        "Hiện chưa có lịch Tour trong ngày trùng khung thời gian lưu trú này.",
                        color = TmMuted,
                        fontSize = 13.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        list.forEach { t ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(t.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    t.durationLabel?.let { Text(it, fontSize = 12.sp, color = TmMuted) }
                                    t.matchingDepartures.forEach { dep ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "${dep.departureDate} (${dep.departureTime ?: "Sáng"})",
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    "${formatVnd(dep.adultPrice)} • Còn ${dep.remainingSlots} chỗ",
                                                    fontSize = 11.5.sp,
                                                    color = TmOrange
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    suggestBookingTarget = null
                                                    onBookSuggestedTour(t.tourId, dep.departureId, bTarget.id)
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = TmBlue)
                                            ) { Text("Đặt", fontSize = 12.sp) }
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
