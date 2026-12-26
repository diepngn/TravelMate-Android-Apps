package com.travelmate.android.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.CreateTourReviewRequest
import com.travelmate.android.data.model.OrderManagementPolicy
import com.travelmate.android.data.model.OrderSemanticTone
import com.travelmate.android.data.model.SegmentStayBookingDto
import com.travelmate.android.data.model.TourBookingSummaryDto
import com.travelmate.android.data.model.TripOrderDetailDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.OrderAccordionCard
import com.travelmate.android.ui.components.OrderLabelValueRow
import com.travelmate.android.ui.components.OrderStatusBadge
import com.travelmate.android.ui.components.ReviewBottomSheet
import com.travelmate.android.ui.components.StaySegmentDetailSheet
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
import com.travelmate.arnav.domain.model.ArDestination
import com.travelmate.arnav.domain.model.ArDestinationCategory
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripOrderDetailScreen(
    tripOrderId: Long,
    api: TravelMateApi,
    sessionManager: SessionManager,
    onBack: () -> Unit,
    onLaunchVnpay: (paymentUrl: String, txnRef: String, tripOrderId: Long) -> Unit,
    onOpenArDestination: (ArDestination) -> Unit,
    onOpenSupport: () -> Unit,
    onOpenChatbot: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var order by remember { mutableStateOf<TripOrderDetailDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var actionBusy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                val res = api.getTripOrderDetail(tripOrderId)
                if (res.success && res.data != null) {
                    order = res.data
                } else {
                    error = res.message ?: "Không tải được chi tiết đơn Tour."
                }
            } catch (e: Exception) {
                error = ApiClient.extractErrorMessage(e, "Lỗi tải chi tiết đơn du lịch.")
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(tripOrderId) { load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Chi tiết Tour & Combo",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmTextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = TmTextPrimary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { load() }, enabled = !loading && !actionBusy) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Làm mới",
                            tint = TmPrimaryButton
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier.height(56.dp)
            )
        },
        containerColor = TmPageBg
    ) { padding ->
        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TmPrimaryButton)
                }
            }

            order == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(error ?: "Không tìm thấy đơn Tour & Combo.", color = TmError, fontSize = 14.sp)
                        Button(
                            onClick = { load() },
                            colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Thử lại", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            else -> {
                val d = order!!
                TripOrderDetailContent(
                    order = d,
                    resolveImageUrl = { raw -> ApiClient.resolveImageUrl(sessionManager, raw) },
                    actionBusy = actionBusy,
                    bannerMessage = message,
                    bannerError = error,
                    contentPadding = padding,
                    onPayVnpay = {
                        scope.launch {
                            actionBusy = true
                            error = null
                            try {
                                val res = api.getTripOrderVnpayUrl(d.id)
                                val payUrl = res.data?.get("paymentUrl")
                                val txnRef = res.data?.get("vnpTxnRef") ?: d.vnpTxnRef.orEmpty()
                                if (res.success && !payUrl.isNullOrBlank()) {
                                    onLaunchVnpay(payUrl, txnRef, d.id)
                                } else {
                                    error = res.message ?: "Không tạo được liên kết thanh toán VNPAY."
                                }
                            } catch (e: Exception) {
                                error = ApiClient.extractErrorMessage(e, "Không thể kết nối VNPAY.")
                            } finally {
                                actionBusy = false
                            }
                        }
                    },
                    onConfirmCancel = {
                        scope.launch {
                            actionBusy = true
                            error = null
                            try {
                                val res = api.cancelTripOrder(d.id)
                                if (res.success && res.data != null) {
                                    order = res.data
                                    message = "Đã cập nhật hủy đơn Tour & các chặng liên kết."
                                } else {
                                    error = res.message ?: "Không thể hủy đơn Tour."
                                }
                            } catch (e: Exception) {
                                error = ApiClient.extractErrorMessage(e, "Lỗi hủy đơn Tour.")
                            } finally {
                                actionBusy = false
                            }
                        }
                    },
                    onQueryGatewayStatus = { txnRef ->
                        scope.launch {
                            actionBusy = true
                            error = null
                            try {
                                val res = api.triggerQueryDr(txnRef)
                                if (res.success && res.data != null) {
                                    message = res.data.message
                                    load()
                                } else {
                                    error = res.message ?: "Chưa đối soát được giao dịch."
                                }
                            } catch (e: Exception) {
                                error = ApiClient.extractErrorMessage(e, "Lỗi đối soát VNPAY.")
                            } finally {
                                actionBusy = false
                            }
                        }
                    },
                    onSubmitReview = { stars, comment, onDone ->
                        scope.launch {
                            actionBusy = true
                            error = null
                            try {
                                val res = api.reviewTripOrder(d.id, CreateTourReviewRequest(stars, comment))
                                if (res.success) {
                                    message = "Cảm ơn bạn đã đánh giá chuyến Tour!"
                                    onDone(true, null)
                                    load()
                                } else {
                                    onDone(false, res.message ?: "Không gửi được đánh giá.")
                                }
                            } catch (e: Exception) {
                                onDone(false, ApiClient.extractErrorMessage(e, "Lỗi gửi đánh giá."))
                            } finally {
                                actionBusy = false
                            }
                        }
                    },
                    onOpenArDestination = onOpenArDestination,
                    onOpenSupport = onOpenSupport,
                    onOpenChatbot = onOpenChatbot
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TripOrderDetailContent(
    order: TripOrderDetailDto,
    resolveImageUrl: (String?) -> String?,
    actionBusy: Boolean,
    bannerMessage: String?,
    bannerError: String?,
    contentPadding: PaddingValues,
    onPayVnpay: () -> Unit,
    onConfirmCancel: () -> Unit,
    onQueryGatewayStatus: (String) -> Unit,
    onSubmitReview: (stars: Int, comment: String, onDone: (Boolean, String?) -> Unit) -> Unit,
    onOpenArDestination: (ArDestination) -> Unit,
    onOpenSupport: () -> Unit,
    onOpenChatbot: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var expandItinerary by remember { mutableStateOf(false) }
    var expandPassengers by remember { mutableStateOf(false) }
    var expandFinance by remember { mutableStateOf(false) }
    var expandPolicy by remember { mutableStateOf(false) }
    var selectedSegment by remember { mutableStateOf<SegmentStayBookingDto?>(null) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var showReviewSheet by remember { mutableStateOf(false) }
    var reviewError by remember { mutableStateOf<String?>(null) }

    val badge = remember(order) {
        OrderManagementPolicy.resolveTripOrderBadge(order.orderStatus, order.paymentStatus, order.expireAt)
    }
    val canPay = remember(order) { OrderManagementPolicy.canPayTripOrder(order) }
    val primaryTb = order.tourBookings.firstOrNull()

    StaySegmentDetailSheet(
        segment = selectedSegment,
        tripCode = order.tripCode,
        resolveImageUrl = resolveImageUrl,
        onDismiss = { selectedSegment = null },
        onOpenAr = onOpenArDestination
    )

    if (showCancelDialog) {
        val preview = remember(order) { OrderManagementPolicy.computeTripCancellationPreview(order) }
        AlertDialog(
            onDismissRequest = { if (!actionBusy) showCancelDialog = false },
            title = { Text(preview.title, fontWeight = FontWeight.Bold, color = TmTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(preview.summary, fontSize = 13.5.sp, color = TmTextPrimary)
                    if (preview.estimatedFee > 0.0 || preview.estimatedRefund > 0.0) {
                        Surface(
                            color = TmPageBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, TmBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                OrderLabelValueRow("Phí hủy giữ lại", OrderManagementPolicy.formatVndCompact(preview.estimatedFee), TmError)
                                OrderLabelValueRow("Dự kiến hoàn lại", OrderManagementPolicy.formatVndCompact(preview.estimatedRefund), TmSuccess, boldValue = true)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelDialog = false
                        onConfirmCancel()
                    },
                    enabled = !actionBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = TmError),
                    modifier = Modifier.height(44.dp)
                ) {
                    Text("Xác nhận hủy", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }, enabled = !actionBusy) {
                    Text("Giữ lại đơn")
                }
            }
        )
    }

    ReviewBottomSheet(
        visible = showReviewSheet,
        title = primaryTb?.tourName ?: order.tripCode,
        usageSubtitle = "Khởi hành ${OrderManagementPolicy.formatDateVn(primaryTb?.departureDate)} (${primaryTb?.totalGuests ?: 1} khách)",
        submitting = actionBusy,
        errorMessage = reviewError,
        onDismiss = {
            showReviewSheet = false
            reviewError = null
        },
        onSubmit = { stars, comment ->
            reviewError = null
            onSubmitReview(stars, comment) { ok, err ->
                if (ok) showReviewSheet = false else reviewError = err
            }
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!bannerMessage.isNullOrBlank()) {
                item {
                    Surface(color = Color(0xFFDCFCE7), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(bannerMessage, color = TmSuccess, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            if (!bannerError.isNullOrBlank()) {
                item {
                    Surface(color = Color(0xFFFEE2E2), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(bannerError, color = TmError, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            // Header trạng thái + TripCode
            item {
                val statusTint = when (badge.tone) {
                    OrderSemanticTone.PENDING -> TmIceBlue
                    OrderSemanticTone.CONFIRMED, OrderSemanticTone.COMPLETED, OrderSemanticTone.REFUNDED -> Color(0xFFECFDF5)
                    OrderSemanticTone.CANCELLED -> Color(0xFFFEF2F2)
                    OrderSemanticTone.REFUND_PENDING -> Color(0xFFF5F3FF)
                    else -> Color(0xFFF1F5F9)
                }
                Surface(
                    color = statusTint,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, TmBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OrderStatusBadge(badge)
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, TmBorder),
                                modifier = Modifier.heightIn(min = 28.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = OrderManagementPolicy.resolveTripOrderTypeLabel(order.orderType),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TmNavy,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (order.expireAt != null && badge.tone == OrderSemanticTone.PENDING) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = TmMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Giữ đến ${OrderManagementPolicy.formatDateTimeVn(order.expireAt)}",
                                    fontSize = 12.sp,
                                    color = TmMuted,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = order.tripCode,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TmTextPrimary
                            )
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(order.tripCode))
                                    Toast.makeText(context, "Đã sao chép mã đơn", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Sao chép mã đơn",
                                    tint = TmPrimaryButton,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Hero Tour & Điểm tập trung
            order.tourBookings.forEach { tb ->
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, TmBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val coverUrl = resolveImageUrl(order.primaryTourImageUrl)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(TmIceBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!coverUrl.isNullOrBlank()) {
                                    SubcomposeAsyncImage(
                                        model = coverUrl,
                                        contentDescription = tb.tourName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                        error = {
                                            Icon(Icons.Outlined.Explore, contentDescription = null, tint = TmPrimaryButton, modifier = Modifier.size(44.dp))
                                        }
                                    )
                                } else {
                                    Icon(Icons.Outlined.Explore, contentDescription = null, tint = TmPrimaryButton, modifier = Modifier.size(44.dp))
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = tb.tourName ?: "Chuyến du lịch TravelMate",
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TmTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!tb.durationLabel.isNullOrBlank() || !tb.destinationSummary.isNullOrBlank()) {
                                    val sub = listOfNotNull(
                                        tb.durationLabel?.takeIf { it.isNotBlank() },
                                        tb.destinationSummary?.takeIf { it.isNotBlank() }
                                    ).joinToString(" - ")
                                    Text(sub, fontSize = 13.sp, color = TmMuted)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = TmPageBg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, TmBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("Khởi hành", fontSize = 11.5.sp, color = TmMuted)
                                        Text(OrderManagementPolicy.formatDateVn(tb.departureDate), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TmTextPrimary)
                                    }
                                }
                                Surface(
                                    color = TmPageBg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, TmBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("Kết thúc", fontSize = 11.5.sp, color = TmMuted)
                                        Text(OrderManagementPolicy.formatDateVn(tb.returnDate ?: tb.departureDate), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TmTextPrimary)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.Group, contentDescription = null, tint = TmHeroBlue, modifier = Modifier.size(17.dp))
                                    val totalCh = tb.children + tb.infants
                                    val guestsText = buildList {
                                        add("${tb.adults} người lớn")
                                        if (totalCh > 0) add("$totalCh trẻ em")
                                    }.joinToString(", ")
                                    Text(guestsText, fontSize = 13.sp, color = TmTextPrimary, fontWeight = FontWeight.Medium)
                                }
                                if (!tb.departureTime.isNullOrBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Icon(Icons.Outlined.DateRange, contentDescription = null, tint = TmHeroBlue, modifier = Modifier.size(16.dp))
                                        Text(tb.departureTime, fontSize = 13.sp, color = TmNavy, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            if (!tb.meetingPoint.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = TmHeroBlue, modifier = Modifier.size(17.dp))
                                    Text("Điểm tập trung: ${tb.meetingPoint}", fontSize = 13.sp, color = TmTextPrimary)
                                }
                            }

                            if (tb.hasVerifiedMeetingCoordinates() && tb.departureId != null) {
                                OutlinedButton(
                                    onClick = {
                                        onOpenArDestination(
                                            ArDestination(
                                                destinationType = "TOUR_MEETING_POINT",
                                                destinationId = tb.departureId,
                                                name = "${tb.tourCode ?: "Tour"}: ${tb.meetingPoint ?: tb.tourName ?: ""}",
                                                subtitle = "Điểm đón chuyến đi ${order.tripCode}",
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
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, TmHeroBlue),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.Explore, contentDescription = null, tint = TmPrimaryButton, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Dẫn đường AR tới điểm tập trung Tour", color = TmPrimaryButton, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // Các chặng lưu trú liên kết (tapping mở Bottom Sheet chi tiết + AR)
            if (order.roomBookings.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, TmBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Chặng lưu trú đã chọn (${order.roomBookings.size})",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TmTextPrimary
                            )
                            order.roomBookings.forEach { seg ->
                                val stayBadge = OrderManagementPolicy.resolveStayBadge(seg.bookingStatus, seg.paymentStatus)
                                val segImg = resolveImageUrl(seg.accommodationThumbnailUrl)
                                Surface(
                                    color = TmPageBg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, TmBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedSegment = seg }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(TmIceBlue),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (!segImg.isNullOrBlank()) {
                                                SubcomposeAsyncImage(
                                                    model = segImg,
                                                    contentDescription = seg.accommodationName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(Icons.Outlined.Hotel, contentDescription = null, tint = TmPrimaryButton)
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = seg.accommodationName ?: "Cơ sở lưu trú",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TmTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${seg.roomName ?: "Phòng tiêu chuẩn"} - ${seg.roomQuantity} phòng",
                                                fontSize = 12.sp,
                                                color = TmMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${OrderManagementPolicy.formatDateRangeCompactVn(seg.checkIn, seg.checkOut)} (${seg.nights} đêm)",
                                                fontSize = 12.sp,
                                                color = TmTextPrimary
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = if (seg.stayIncludedInTourPrice) "Gồm trong Tour" else OrderManagementPolicy.formatVndCompact(seg.totalAmount),
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (seg.stayIncludedInTourPrice) TmSuccess else TmPrice,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(end = 8.dp)
                                                )
                                                Text(
                                                    text = stayBadge.label,
                                                    fontSize = 11.5.sp,
                                                    color = TmNavy,
                                                    fontWeight = FontWeight.SemiBold,
                                                    textAlign = TextAlign.End,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "Chi tiết chặng",
                                            tint = TmMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Accordion 1: Lịch trình đã chốt
            if (primaryTb != null && primaryTb.itinerarySnapshot.isNotEmpty()) {
                item {
                    OrderAccordionCard(
                        title = "Lịch trình đã chốt",
                        icon = Icons.Outlined.Explore,
                        expanded = expandItinerary,
                        subtitle = "${primaryTb.itinerarySnapshot.size} ngày",
                        onToggle = { expandItinerary = !expandItinerary }
                    ) {
                        primaryTb.itinerarySnapshot.forEachIndexed { idx, day ->
                            if (idx > 0) HorizontalDivider(color = TmBorder)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Ngày ${day.dayNumber}: ${day.title}",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TmTextPrimary
                                )
                                if (!day.description.isNullOrBlank()) {
                                    Text(day.description, fontSize = 12.5.sp, color = TmMuted, lineHeight = 18.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Accordion 2: Thông tin liên hệ & Hành khách
            item {
                val passengerCount = primaryTb?.passengers?.size ?: (primaryTb?.totalGuests ?: 1)
                OrderAccordionCard(
                    title = "Liên hệ & Hành khách",
                    icon = Icons.Outlined.Group,
                    expanded = expandPassengers,
                    subtitle = "$passengerCount hành khách",
                    onToggle = { expandPassengers = !expandPassengers }
                ) {
                    OrderLabelValueRow("Người đặt", order.customerName ?: "Khách hàng")
                    OrderLabelValueRow("Điện thoại", order.customerPhone ?: "Chưa cập nhật")
                    OrderLabelValueRow("Email", order.customerEmail ?: "Chưa cập nhật")
                    if (!order.note.isNullOrBlank()) {
                        OrderLabelValueRow("Ghi chú", order.note)
                    }
                    if (primaryTb != null && primaryTb.passengers.isNotEmpty()) {
                        HorizontalDivider(color = TmBorder)
                        primaryTb.passengers.forEachIndexed { idx, p ->
                            val typeLabel = if (p.passengerType.equals("CHILD", ignoreCase = true)) "Trẻ em" else "Người lớn"
                            OrderLabelValueRow("Hành khách ${idx + 1}", "${p.fullName} ($typeLabel)")
                        }
                    }
                }
            }

            // Accordion 3: Chi tiết giá và giao dịch VNPAY
            item {
                val paymentStatusLabel = OrderManagementPolicy.resolvePaymentStatusLabel(order.paymentStatus, order.paymentOption)
                OrderAccordionCard(
                    title = "Chi tiết giá và giao dịch",
                    icon = Icons.Outlined.ReceiptLong,
                    expanded = expandFinance,
                    subtitle = paymentStatusLabel,
                    onToggle = { expandFinance = !expandFinance }
                ) {
                    OrderLabelValueRow("Chi phí Tour", OrderManagementPolicy.formatVndCompact(order.tourSubtotal))
                    primaryTb?.pricingPolicySummary?.takeIf { it.isNotBlank() }?.let { summary ->
                        OrderLabelValueRow("Quy tắc giá Tour", summary, valueColor = TmNavy)
                    }
                    if ((primaryTb?.adultSubtotal ?: 0.0) > 0.0) {
                        OrderLabelValueRow("Vé người lớn (${primaryTb?.adults ?: 0})", OrderManagementPolicy.formatVndCompact(primaryTb!!.adultSubtotal))
                    }
                    val mergedChildren = (primaryTb?.children ?: 0) + (primaryTb?.infants ?: 0)
                    val mergedChildSubtotal = (primaryTb?.childSubtotal ?: 0.0) + (primaryTb?.infantSubtotal ?: 0.0)
                    if (mergedChildren > 0) {
                        OrderLabelValueRow(
                            "Vé trẻ em ($mergedChildren)",
                            if (mergedChildSubtotal <= 0.0) "Miễn phí" else OrderManagementPolicy.formatVndCompact(mergedChildSubtotal),
                            valueColor = if (mergedChildSubtotal <= 0.0) TmSuccess else TmTextPrimary
                        )
                    }
                    OrderLabelValueRow("Chi phí lưu trú thêm", OrderManagementPolicy.formatVndCompact(order.accommodationSubtotal))
                    if (order.discountAmount > 0.0) {
                        OrderLabelValueRow(
                            "Giảm voucher (${order.voucherCode.orEmpty()})",
                            "-${OrderManagementPolicy.formatVndCompact(order.discountAmount)}",
                            valueColor = TmSuccess
                        )
                    }
                    OrderLabelValueRow("Tổng giá trị đơn", OrderManagementPolicy.formatVndCompact(order.totalAmount), TmPrice, boldValue = true)
                    OrderLabelValueRow("Hình thức", OrderManagementPolicy.resolvePaymentOptionLabel(order.paymentOption))
                    OrderLabelValueRow("Đã thanh toán VNPAY", OrderManagementPolicy.formatVndCompact(order.paidAmount), TmSuccess)
                    if (order.remainingAmount > 0.0) {
                        OrderLabelValueRow("Còn lại thanh toán tại cơ sở", OrderManagementPolicy.formatVndCompact(order.remainingAmount), TmNavy)
                    }
                    if (order.refundAmount > 0.0 || order.cancellationFee > 0.0) {
                        HorizontalDivider(color = TmBorder)
                        if (order.cancellationFee > 0.0) {
                            OrderLabelValueRow("Phí hủy giữ lại", OrderManagementPolicy.formatVndCompact(order.cancellationFee), TmError)
                        }
                        if (order.refundAmount > 0.0) {
                            OrderLabelValueRow("Số tiền hoàn", OrderManagementPolicy.formatVndCompact(order.refundAmount), TmSuccess, boldValue = true)
                        }
                    }
                    val payInfo = order.latestPayment
                    val shownRef = order.vnpTxnRef ?: payInfo?.vnpTxnRef
                    if (!shownRef.isNullOrBlank()) {
                        HorizontalDivider(color = TmBorder)
                        OrderLabelValueRow("Mã giao dịch", shownRef)
                    }
                    if (!payInfo?.vnpTransactionNo.isNullOrBlank()) {
                        OrderLabelValueRow("Mã VNPAY", payInfo?.vnpTransactionNo.orEmpty())
                    }
                    if (!payInfo?.vnpBankCode.isNullOrBlank()) {
                        OrderLabelValueRow("Ngân hàng", payInfo?.vnpBankCode.orEmpty())
                    }
                    if (!payInfo?.vnpPayDate.isNullOrBlank()) {
                        OrderLabelValueRow("Thời gian thanh toán", OrderManagementPolicy.formatPayDateVn(payInfo?.vnpPayDate))
                    }
                }
            }

            // Accordion 4: Chính sách & Hỗ trợ
            item {
                OrderAccordionCard(
                    title = "Chính sách hủy & Hỗ trợ",
                    icon = Icons.Outlined.VerifiedUser,
                    expanded = expandPolicy,
                    onToggle = { expandPolicy = !expandPolicy }
                ) {
                    val policyText = order.cancellationPolicy?.takeIf { it.isNotBlank() }
                        ?: primaryTb?.cancellationPolicy?.takeIf { it.isNotBlank() }
                        ?: "Miễn phí hủy trước ${order.freeCancelHoursBefore ?: 72} giờ khởi hành (đối soát hoàn tiền theo giao dịch VNPAY). Hủy sát giờ áp dụng phí giữ chỗ theo chính sách đơn."
                    Text(policyText, fontSize = 13.sp, color = TmTextPrimary, lineHeight = 19.sp)
                    val shownRef = order.vnpTxnRef ?: order.latestPayment?.vnpTxnRef
                    if (!shownRef.isNullOrBlank() && order.orderStatus != "COMPLETED") {
                        OutlinedButton(
                            onClick = { onQueryGatewayStatus(shownRef) },
                            enabled = !actionBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Đối soát trạng thái VNPAY (QueryDR)", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenChatbot,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Trợ lý AI", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onOpenSupport,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Hỗ trợ", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }

        // Bottom Bar cố định
        Surface(
            color = Color.White,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Tổng giá trị đơn", fontSize = 12.5.sp, color = TmMuted)
                        Text(
                            text = OrderManagementPolicy.formatVndCompact(order.totalAmount),
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = TmPrice,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (order.paymentOption == "DEPOSIT_30") {
                        Text(
                            text = "Cọc 30%: ${OrderManagementPolicy.formatVndCompact(order.paidAmount)}",
                            fontSize = 12.sp,
                            color = TmNavy,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (canPay) {
                    Button(
                        onClick = onPayVnpay,
                        enabled = !actionBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text(
                            text = if (actionBusy) "Đang kết nối VNPAY..." else "Thanh toán VNPay",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (order.canReview && !order.reviewed) {
                    Button(
                        onClick = { showReviewSheet = true },
                        enabled = !actionBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(Icons.Outlined.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Đánh giá chuyến Tour", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (order.canCancel) {
                    TextButton(
                        onClick = { showCancelDialog = true },
                        enabled = !actionBusy,
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Text("Hủy đơn đồng bộ", color = TmError, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Preview(name = "TripOrderDetail_360dp", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun TripOrderDetailPreview() {
    TravelMateTheme {
        TripOrderDetailContent(
            order = TripOrderDetailDto(
                id = 176L,
                tripCode = "TRP-DL3N2D-642CB8",
                orderType = "COMBO_TOUR_STAY",
                orderStatus = "CONFIRMED",
                paymentStatus = "APPROVED",
                paymentOption = "FULL_PAYMENT",
                customerName = "Nguyễn Văn An",
                customerPhone = "0912345678",
                customerEmail = "user@travelmate.vn",
                tourSubtotal = 3400000.0,
                accommodationSubtotal = 1672000.0,
                totalAmount = 5072000.0,
                paidAmount = 5072000.0,
                canCancel = true,
                tourBookings = listOf(
                    TourBookingSummaryDto(
                        id = 1L,
                        tourBookingCode = "TB-176",
                        tourName = "Đà Lạt Mơ Màng 3 Ngày 2 Đêm",
                        departureDate = "2026-12-18",
                        returnDate = "2026-12-20",
                        adults = 2,
                        children = 0,
                        durationLabel = "3N2Đ",
                        destinationSummary = "Đà Lạt",
                        meetingPoint = "Quảng trường Lâm Viên",
                        departureTime = "07:30"
                    )
                ),
                roomBookings = listOf(
                    SegmentStayBookingDto(
                        bookingId = 429L,
                        bookingCode = "BK-TMNDFAM-5BC0A5",
                        segmentTitle = "Chặng 1: Đà Lạt",
                        accommodationName = "Mộc Nhiên Garden Homestay",
                        roomName = "Phòng Gia Đình Vườn Hoa",
                        checkIn = "2026-12-18",
                        checkOut = "2026-12-20",
                        nights = 2,
                        roomQuantity = 1,
                        totalAmount = 1672000.0,
                        bookingStatus = "CONFIRMED",
                        paymentStatus = "APPROVED",
                        partnerStatusLabel = "Đối tác đã giữ phòng"
                    )
                )
            ),
            resolveImageUrl = { null },
            actionBusy = false,
            bannerMessage = null,
            bannerError = null,
            contentPadding = PaddingValues(0.dp),
            onPayVnpay = {},
            onConfirmCancel = {},
            onQueryGatewayStatus = {},
            onSubmitReview = { _, _, done -> done(true, null) },
            onOpenArDestination = {},
            onOpenSupport = {},
            onOpenChatbot = {}
        )
    }
}
