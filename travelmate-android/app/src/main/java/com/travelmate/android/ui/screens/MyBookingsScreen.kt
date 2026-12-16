package com.travelmate.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.BookingSummary
import com.travelmate.android.data.model.CreateReviewRequest
import com.travelmate.android.data.model.CreateTourReviewRequest
import com.travelmate.android.data.model.OrderFilterKey
import com.travelmate.android.data.model.OrderManagementPolicy
import com.travelmate.android.data.model.TripOrderSummaryDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.OrderStatusBadge
import com.travelmate.android.ui.components.ReviewBottomSheet
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmPrice
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmSuccess
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.launch

@Composable
fun MyBookingsScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    selectedFilter: OrderFilterKey,
    onFilterSelected: (OrderFilterKey) -> Unit,
    stayListState: LazyListState,
    tripListState: LazyListState,
    refreshSignal: Int = 0,
    onOpenLogin: () -> Unit,
    onOpenBookingDetail: (Long) -> Unit,
    onOpenTripOrder: (Long) -> Unit,
    onLaunchVnpayForBooking: (paymentUrl: String, txnRef: String, bookingId: Long) -> Unit,
    onLaunchVnpayForTripOrder: (paymentUrl: String, txnRef: String, tripOrderId: Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTours: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val token = sessionManager.getToken()

    var bookings by remember { mutableStateOf<List<BookingSummary>>(emptyList()) }
    var tripOrders by remember { mutableStateOf<List<TripOrderSummaryDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var actionBusyId by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var noticeMsg by remember { mutableStateOf<String?>(null) }

    var reviewTargetBooking by remember { mutableStateOf<BookingSummary?>(null) }
    var reviewTargetTrip by remember { mutableStateOf<TripOrderSummaryDto?>(null) }
    var reviewError by remember { mutableStateOf<String?>(null) }
    var reviewSubmitting by remember { mutableStateOf(false) }

    fun loadOrders() {
        if (token.isNullOrBlank()) {
            loading = false
            return
        }
        scope.launch {
            loading = true
            errorMsg = null
            try {
                val stayRes = api.getMyBookings(includeTripStays = false)
                if (stayRes.success) {
                    bookings = OrderManagementPolicy.sortStayBookingsForDisplay(
                        OrderManagementPolicy.filterDisplayableBookings(stayRes.data ?: emptyList())
                    )
                } else if (stayRes.message != null) {
                    errorMsg = stayRes.message
                }

                val tripRes = runCatching { api.getMyTripOrders() }.getOrNull()
                if (tripRes != null && tripRes.success) {
                    tripOrders = OrderManagementPolicy.sortTripOrdersForDisplay(
                        OrderManagementPolicy.filterDisplayableTripOrders(tripRes.data ?: emptyList())
                    )
                }
            } catch (e: Exception) {
                errorMsg = ApiClient.extractErrorMessage(e, "Không tải được danh sách đơn đặt.")
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(token, refreshSignal) {
        loadOrders()
    }

    reviewTargetBooking?.let { target ->
        ReviewBottomSheet(
            visible = true,
            title = target.accommodationName ?: "Cơ sở lưu trú",
            usageSubtitle = "${target.roomName ?: "Phòng lưu trú"} (${OrderManagementPolicy.formatDateRangeCompactVn(target.checkIn, target.checkOut)})",
            submitting = reviewSubmitting,
            errorMessage = reviewError,
            onDismiss = {
                reviewTargetBooking = null
                reviewError = null
            },
            onSubmit = { stars, comment ->
                scope.launch {
                    reviewSubmitting = true
                    reviewError = null
                    try {
                        val res = api.createReview(target.id, CreateReviewRequest(stars * 2, comment))
                        if (res.success) {
                            noticeMsg = "Cảm ơn bạn đã gửi đánh giá trải nghiệm!"
                            reviewTargetBooking = null
                            loadOrders()
                        } else {
                            reviewError = res.message ?: "Không thể gửi đánh giá."
                        }
                    } catch (e: Exception) {
                        reviewError = ApiClient.extractErrorMessage(e, "Lỗi gửi đánh giá.")
                    } finally {
                        reviewSubmitting = false
                    }
                }
            }
        )
    }

    reviewTargetTrip?.let { target ->
        ReviewBottomSheet(
            visible = true,
            title = target.primaryTourName ?: target.tripCode,
            usageSubtitle = "Khởi hành ${OrderManagementPolicy.formatDateVn(target.departureDate)} (${target.totalGuests} khách)",
            submitting = reviewSubmitting,
            errorMessage = reviewError,
            onDismiss = {
                reviewTargetTrip = null
                reviewError = null
            },
            onSubmit = { stars, comment ->
                scope.launch {
                    reviewSubmitting = true
                    reviewError = null
                    try {
                        val res = api.reviewTripOrder(target.id, CreateTourReviewRequest(stars, comment))
                        if (res.success) {
                            noticeMsg = "Cảm ơn bạn đã đánh giá chuyến Tour!"
                            reviewTargetTrip = null
                            loadOrders()
                        } else {
                            reviewError = res.message ?: "Không thể gửi đánh giá."
                        }
                    } catch (e: Exception) {
                        reviewError = ApiClient.extractErrorMessage(e, "Lỗi gửi đánh giá.")
                    } finally {
                        reviewSubmitting = false
                    }
                }
            }
        )
    }

    if (token.isNullOrBlank()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TmPageBg)
                .statusBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = TmIceBlue,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Luggage,
                        contentDescription = null,
                        tint = TmPrimaryButton,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Đơn đặt của tôi",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TmTextPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Đăng nhập để theo dõi đặt phòng, Tour & Combo và thanh toán VNPAY.",
                fontSize = 14.sp,
                color = TmMuted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onOpenLogin,
                colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(48.dp)
            ) {
                Text("Đăng nhập ngay", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
        return
    }

    val filteredStays = remember(bookings, selectedFilter) {
        bookings.filter { OrderManagementPolicy.matchesStayFilter(it, selectedFilter) }
    }
    val filteredTrips = remember(tripOrders, selectedFilter) {
        tripOrders.filter { OrderManagementPolicy.matchesTripFilter(it, selectedFilter) }
    }

    MyBookingsContent(
        selectedTab = selectedTab,
        selectedFilter = selectedFilter,
        stays = filteredStays,
        trips = filteredTrips,
        loading = loading,
        actionBusyId = actionBusyId,
        errorMsg = errorMsg,
        noticeMsg = noticeMsg,
        stayListState = stayListState,
        tripListState = tripListState,
        resolveImageUrl = { raw -> ApiClient.resolveImageUrl(sessionManager, raw) },
        onTabSelected = onTabSelected,
        onFilterSelected = onFilterSelected,
        onRefresh = { loadOrders() },
        onOpenBookingDetail = onOpenBookingDetail,
        onOpenTripOrder = onOpenTripOrder,
        onPayBooking = { booking ->
            scope.launch {
                actionBusyId = "STAY_${booking.id}"
                errorMsg = null
                try {
                    val res = api.getVnpayUrl(booking.id)
                    val payUrl = res.data?.get("paymentUrl")
                    val txnRef = res.data?.get("vnpTxnRef") ?: booking.vnpTxnRef.orEmpty()
                    if (res.success && !payUrl.isNullOrBlank()) {
                        onLaunchVnpayForBooking(payUrl, txnRef, booking.id)
                    } else {
                        errorMsg = res.message ?: "Không tạo được liên kết thanh toán VNPAY."
                    }
                } catch (e: Exception) {
                    errorMsg = ApiClient.extractErrorMessage(e, "Không thể kết nối cổng thanh toán VNPAY.")
                } finally {
                    actionBusyId = null
                }
            }
        },
        onPayTripOrder = { order ->
            scope.launch {
                actionBusyId = "TRIP_${order.id}"
                errorMsg = null
                try {
                    val res = api.getTripOrderVnpayUrl(order.id)
                    val payUrl = res.data?.get("paymentUrl")
                    val txnRef = res.data?.get("vnpTxnRef").orEmpty()
                    if (res.success && !payUrl.isNullOrBlank()) {
                        onLaunchVnpayForTripOrder(payUrl, txnRef, order.id)
                    } else {
                        errorMsg = res.message ?: "Không tạo được liên kết thanh toán VNPAY."
                    }
                } catch (e: Exception) {
                    errorMsg = ApiClient.extractErrorMessage(e, "Không thể kết nối cổng thanh toán VNPAY.")
                } finally {
                    actionBusyId = null
                }
            }
        },
        onReviewBooking = { b ->
            reviewError = null
            reviewTargetBooking = b
        },
        onReviewTripOrder = { t ->
            reviewError = null
            reviewTargetTrip = t
        },
        onOpenSearch = onOpenSearch,
        onOpenTours = onOpenTours
    )
}

@Composable
internal fun MyBookingsContent(
    selectedTab: Int,
    selectedFilter: OrderFilterKey,
    stays: List<BookingSummary>,
    trips: List<TripOrderSummaryDto>,
    loading: Boolean,
    actionBusyId: String?,
    errorMsg: String?,
    noticeMsg: String?,
    stayListState: LazyListState,
    tripListState: LazyListState,
    resolveImageUrl: (String?) -> String?,
    onTabSelected: (Int) -> Unit,
    onFilterSelected: (OrderFilterKey) -> Unit,
    onRefresh: () -> Unit,
    onOpenBookingDetail: (Long) -> Unit,
    onOpenTripOrder: (Long) -> Unit,
    onPayBooking: (BookingSummary) -> Unit,
    onPayTripOrder: (TripOrderSummaryDto) -> Unit,
    onReviewBooking: (BookingSummary) -> Unit,
    onReviewTripOrder: (TripOrderSummaryDto) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTours: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TmPageBg)
            .statusBarsPadding()
    ) {
        // Header sạch sẽ: Tiêu đề + nút làm mới (không trùng nút "+ Đặt Tour")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Đơn đặt của tôi",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TmTextPrimary
            )
            IconButton(
                onClick = onRefresh,
                enabled = !loading,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Làm mới danh sách",
                    tint = TmPrimaryButton
                )
            }
        }

        // Segmented Control 2 tab kích thước đồng đều
        Surface(
            color = Color.White,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = TmIceBlue,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OrderSegmentTab(
                            label = "Lưu trú",
                            selected = selectedTab == 0,
                            onClick = { onTabSelected(0) },
                            modifier = Modifier.weight(1f)
                        )
                        OrderSegmentTab(
                            label = "Tour & Combo",
                            selected = selectedTab == 1,
                            onClick = { onTabSelected(1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Filter Chips kéo ngang bằng tiếng Việt
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 6.dp)
                ) {
                    items(OrderFilterKey.entries, key = { it.name }) { filterKey ->
                        val active = selectedFilter == filterKey
                        FilterChip(
                            selected = active,
                            onClick = { onFilterSelected(filterKey) },
                            label = {
                                Text(
                                    text = filterKey.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(
                                1.dp,
                                if (active) TmPrimaryButton else TmBorder
                            ),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White,
                                labelColor = TmTextPrimary,
                                selectedContainerColor = TmPrimaryButton,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = TmBorder)

        if (!noticeMsg.isNullOrBlank()) {
            Surface(
                color = Color(0xFFDCFCE7),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(noticeMsg, color = TmSuccess, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
            }
        }
        if (!errorMsg.isNullOrBlank()) {
            Surface(
                color = Color(0xFFFEE2E2),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = errorMsg,
                        color = TmError,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRefresh) {
                        Text("Thử lại", color = TmError, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        when {
            loading -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(3) {
                        OrderSkeletonCard()
                    }
                }
            }

            selectedTab == 0 -> {
                if (stays.isEmpty()) {
                    OrderEmptyState(
                        title = if (selectedFilter == OrderFilterKey.ALL) {
                            "Chưa có đơn lưu trú nào"
                        } else {
                            "Không có đơn ở trạng thái ${selectedFilter.label}"
                        },
                        subtitle = "Khám phá hàng trăm khách sạn, villa và homestay sẵn sàng đặt ngay.",
                        ctaLabel = "Khám phá lưu trú",
                        onCtaClick = onOpenSearch
                    )
                } else {
                    LazyColumn(
                        state = stayListState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(stays, key = { "STAY_${it.id}" }) { booking ->
                            StayBookingOrderCard(
                                booking = booking,
                                busy = actionBusyId == "STAY_${booking.id}",
                                thumbnailUrl = resolveImageUrl(booking.accommodationThumbnailUrl),
                                onOpenDetail = { onOpenBookingDetail(booking.id) },
                                onPayNow = { onPayBooking(booking) },
                                onReviewNow = { onReviewBooking(booking) }
                            )
                        }
                        item { Spacer(Modifier.height(76.dp)) }
                    }
                }
            }

            else -> {
                if (trips.isEmpty()) {
                    OrderEmptyState(
                        title = if (selectedFilter == OrderFilterKey.ALL) {
                            "Chưa có đơn Tour & Combo nào"
                        } else {
                            "Không có đơn Tour ở trạng thái ${selectedFilter.label}"
                        },
                        subtitle = "Chọn lịch trình Tour hoặc Combo trọn gói phù hợp cho chuyến đi tiếp theo.",
                        ctaLabel = "Khám phá Tour",
                        onCtaClick = { onOpenTours("") }
                    )
                } else {
                    LazyColumn(
                        state = tripListState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(trips, key = { "TRIP_${it.id}" }) { order ->
                            TripSummaryOrderCard(
                                order = order,
                                busy = actionBusyId == "TRIP_${order.id}",
                                thumbnailUrl = resolveImageUrl(order.primaryTourImageUrl),
                                onOpenDetail = { onOpenTripOrder(order.id) },
                                onPayNow = { onPayTripOrder(order) },
                                onReviewNow = { onReviewTripOrder(order) }
                            )
                        }
                        item { Spacer(Modifier.height(76.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderSegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) TmPrimaryButton else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.heightIn(min = 42.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) Color.White else TmNavy,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StayBookingOrderCard(
    booking: BookingSummary,
    busy: Boolean,
    thumbnailUrl: String?,
    onOpenDetail: () -> Unit,
    onPayNow: () -> Unit,
    onReviewNow: () -> Unit
) {
    val badge = OrderManagementPolicy.resolveStayBadge(
        bookingStatus = booking.bookingStatus,
        paymentStatus = booking.paymentStatus,
        expireAt = booking.expireAt
    )
    val canPay = booking.canPay || OrderManagementPolicy.canPayStayBooking(booking)
    val canReview = booking.canReview || OrderManagementPolicy.canReviewStayBooking(booking)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, TmBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OrderStatusBadge(badge)
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Xem chi tiết",
                    tint = TmMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TmIceBlue),
                    contentAlignment = Alignment.Center
                ) {
                    if (!thumbnailUrl.isNullOrBlank()) {
                        SubcomposeAsyncImage(
                            model = thumbnailUrl,
                            contentDescription = booking.accommodationName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            error = {
                                Icon(
                                    imageVector = Icons.Outlined.Hotel,
                                    contentDescription = null,
                                    tint = TmPrimaryButton,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Hotel,
                            contentDescription = null,
                            tint = TmPrimaryButton,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = booking.accommodationName ?: "Cơ sở lưu trú",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${booking.roomName ?: "Phòng tiêu chuẩn"} - ${booking.roomQuantity ?: 1} phòng",
                        fontSize = 13.sp,
                        color = TmMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DateRange,
                            contentDescription = null,
                            tint = TmHeroBlue,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = OrderManagementPolicy.formatDateRangeCompactVn(booking.checkIn, booking.checkOut),
                            fontSize = 12.5.sp,
                            color = TmTextPrimary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = TmBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = OrderManagementPolicy.formatVndCompact(booking.totalAmount),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmPrice
                    )
                    if (booking.paymentOption == "DEPOSIT_30" && !booking.stayIncludedInTourPrice) {
                        Text(
                            text = "Cọc 30% (${OrderManagementPolicy.formatVndCompact(booking.paidAmount)})",
                            fontSize = 11.5.sp,
                            color = TmMuted
                        )
                    }
                }

                if (canReview) {
                    OutlinedButton(
                        onClick = onReviewNow,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TmPrimaryButton),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Text("Đánh giá", color = TmPrimaryButton, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                } else {
                    TextButton(
                        onClick = onOpenDetail,
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Text("Chi tiết", color = TmPrimaryButton, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    }
                }
            }

            if (canPay) {
                Button(
                    onClick = onPayNow,
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = if (busy) "Đang mở VNPAY..." else "Thanh toán ngay",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TripSummaryOrderCard(
    order: TripOrderSummaryDto,
    busy: Boolean,
    thumbnailUrl: String?,
    onOpenDetail: () -> Unit,
    onPayNow: () -> Unit,
    onReviewNow: () -> Unit
) {
    val badge = OrderManagementPolicy.resolveTripOrderBadge(
        orderStatus = order.orderStatus,
        paymentStatus = order.paymentStatus,
        expireAt = order.expireAt
    )
    val canPay = OrderManagementPolicy.canPayTripOrder(order)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, TmBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OrderStatusBadge(badge)
                    Surface(
                        color = TmIceBlue,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = OrderManagementPolicy.resolveTripOrderTypeLabel(order.orderType),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TmNavy,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            maxLines = 1
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Xem chi tiết",
                    tint = TmMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TmIceBlue),
                    contentAlignment = Alignment.Center
                ) {
                    if (!thumbnailUrl.isNullOrBlank()) {
                        SubcomposeAsyncImage(
                            model = thumbnailUrl,
                            contentDescription = order.primaryTourName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            error = {
                                Icon(
                                    imageVector = Icons.Outlined.Explore,
                                    contentDescription = null,
                                    tint = TmPrimaryButton,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Explore,
                            contentDescription = null,
                            tint = TmPrimaryButton,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = order.primaryTourName ?: order.tripCode,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DateRange,
                            contentDescription = null,
                            tint = TmHeroBlue,
                            modifier = Modifier.size(15.dp)
                        )
                        val depDateText = OrderManagementPolicy.formatDateRangeCompactVn(
                            order.departureDate,
                            order.returnDate ?: order.departureDate
                        )
                        Text(
                            text = depDateText.ifBlank { "Chưa cập nhật ngày" },
                            fontSize = 12.5.sp,
                            color = TmTextPrimary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Group,
                            contentDescription = null,
                            tint = TmHeroBlue,
                            modifier = Modifier.size(15.dp)
                        )
                        val stayTag = if (order.roomBookingCount > 0) " - ${order.roomBookingCount} chặng lưu trú" else ""
                        Text(
                            text = "${order.totalGuests} khách$stayTag",
                            fontSize = 12.5.sp,
                            color = TmMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = TmBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = OrderManagementPolicy.formatVndCompact(order.totalAmount),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmPrice
                    )
                    if (order.paymentOption == "DEPOSIT_30") {
                        Text(
                            text = "Cọc 30% (${OrderManagementPolicy.formatVndCompact(order.paidAmount)})",
                            fontSize = 11.5.sp,
                            color = TmMuted
                        )
                    }
                }

                if (order.canReview && !order.reviewed) {
                    OutlinedButton(
                        onClick = onReviewNow,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TmPrimaryButton),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Text("Đánh giá", color = TmPrimaryButton, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                } else {
                    TextButton(
                        onClick = onOpenDetail,
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Text("Chi tiết", color = TmPrimaryButton, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    }
                }
            }

            if (canPay) {
                Button(
                    onClick = onPayNow,
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = if (busy) "Đang mở VNPAY..." else "Thanh toán ngay",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun OrderSkeletonCard() {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, TmBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFF1F5F9))
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF1F5F9))
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth(0.85f).height(18.dp).background(Color(0xFFF1F5F9), RoundedCornerShape(6.dp)))
                    Box(modifier = Modifier.fillMaxWidth(0.65f).height(14.dp).background(Color(0xFFF1F5F9), RoundedCornerShape(6.dp)))
                    Box(modifier = Modifier.fillMaxWidth(0.55f).height(14.dp).background(Color(0xFFF1F5F9), RoundedCornerShape(6.dp)))
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(TmBorder))
            Box(modifier = Modifier.width(100.dp).height(20.dp).background(Color(0xFFF1F5F9), RoundedCornerShape(6.dp)))
        }
    }
}

@Composable
private fun OrderEmptyState(
    title: String,
    subtitle: String,
    ctaLabel: String,
    onCtaClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = TmIceBlue,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Luggage,
                    contentDescription = null,
                    tint = TmPrimaryButton,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TmTextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            fontSize = 13.5.sp,
            color = TmMuted,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onCtaClick,
            colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(48.dp)
        ) {
            Text(ctaLabel, fontWeight = FontWeight.Bold)
        }
    }
}

@Preview(name = "MyBookings_360dp", showBackground = true, widthDp = 360, heightDp = 760)
@Preview(name = "MyBookings_320dp", showBackground = true, widthDp = 320, heightDp = 740)
@Preview(name = "MyBookings_412dp", showBackground = true, widthDp = 412, heightDp = 820)
@Preview(name = "MyBookings_LargeFont", showBackground = true, widthDp = 393, fontScale = 1.3f)
@Composable
private fun MyBookingsScreenPreview() {
    TravelMateTheme {
        MyBookingsContent(
            selectedTab = 0,
            selectedFilter = OrderFilterKey.ALL,
            stays = listOf(
                BookingSummary(
                    id = 479L,
                    bookingCode = "BK-TLP-STD-000479",
                    accommodationId = 4L,
                    accommodationName = "Tulip Hotel 2 Dalat",
                    accommodationCity = "Đà Lạt",
                    roomId = 10L,
                    roomName = "Standard Twin",
                    checkIn = "2026-12-12",
                    checkOut = "2026-12-13",
                    adults = 2,
                    children = 0,
                    roomQuantity = 1,
                    totalAmount = 430000.0,
                    paidAmount = 430000.0,
                    remainingAmount = 0.0,
                    paymentOption = "FULL_PAYMENT",
                    bookingStatus = "PENDING_PAYMENT",
                    paymentStatus = "PENDING_PAYMENT",
                    expireAt = "2099-12-12T22:55:52",
                    canPay = true
                ),
                BookingSummary(
                    id = 496L,
                    bookingCode = "BK-LATA-STD-000496",
                    accommodationId = 1L,
                    accommodationName = "LATA Hotel & Apartments",
                    accommodationCity = "Đà Lạt",
                    roomId = 1L,
                    roomName = "Phòng Tiêu Chuẩn Giường King",
                    checkIn = "2026-12-12",
                    checkOut = "2026-12-13",
                    adults = 2,
                    children = 0,
                    roomQuantity = 1,
                    totalAmount = 650000.0,
                    paidAmount = 650000.0,
                    remainingAmount = 0.0,
                    paymentOption = "FULL_PAYMENT",
                    bookingStatus = "CANCELLED",
                    paymentStatus = "EXPIRED"
                )
            ),
            trips = emptyList(),
            loading = false,
            actionBusyId = null,
            errorMsg = null,
            noticeMsg = null,
            stayListState = LazyListState(),
            tripListState = LazyListState(),
            resolveImageUrl = { null },
            onTabSelected = {},
            onFilterSelected = {},
            onRefresh = {},
            onOpenBookingDetail = {},
            onOpenTripOrder = {},
            onPayBooking = {},
            onPayTripOrder = {},
            onReviewBooking = {},
            onReviewTripOrder = {},
            onOpenSearch = {},
            onOpenTours = {}
        )
    }
}
