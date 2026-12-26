package com.travelmate.android.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SupportAgent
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.BookingSummary
import com.travelmate.android.data.model.CreateReviewRequest
import com.travelmate.android.data.model.OrderManagementPolicy
import com.travelmate.android.data.model.OrderSemanticTone
import com.travelmate.android.data.model.PaymentSummaryDto
import com.travelmate.android.data.model.RebookDraftDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.OrderAccordionCard
import com.travelmate.android.ui.components.OrderLabelValueRow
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
import com.travelmate.arnav.domain.model.ArDestination
import com.travelmate.arnav.domain.model.ArDestinationCategory
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingDetailScreen(
    bookingId: Long,
    api: TravelMateApi,
    sessionManager: SessionManager,
    onBack: () -> Unit,
    onLaunchVnpay: (paymentUrl: String, txnRef: String, bookingId: Long) -> Unit,
    onRebook: (BookingSummary, RebookDraftDto) -> Unit,
    onOpenArDestination: (ArDestination) -> Unit,
    onOpenTripOrder: (Long) -> Unit,
    onOpenSupport: () -> Unit,
    onOpenChatbot: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var booking by remember { mutableStateOf<BookingSummary?>(null) }
    var loading by remember { mutableStateOf(true) }
    var actionBusy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    fun loadDetail() {
        scope.launch {
            loading = true
            errorMsg = null
            try {
                val res = api.getBookingDetail(bookingId)
                if (res.success && res.data != null) {
                    booking = res.data
                } else {
                    errorMsg = res.message ?: "Không tải được chi tiết đơn đặt phòng."
                }
            } catch (e: Exception) {
                errorMsg = ApiClient.extractErrorMessage(e, "Không thể kết nối máy chủ.")
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(bookingId) { loadDetail() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Chi tiết đơn đặt",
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
                    IconButton(onClick = { loadDetail() }, enabled = !loading && !actionBusy) {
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

            booking == null -> {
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
                        Text(
                            text = errorMsg ?: "Không tìm thấy thông tin đơn đặt.",
                            color = TmError,
                            fontSize = 14.sp
                        )
                        Button(
                            onClick = { loadDetail() },
                            colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Thử lại", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            else -> {
                val b = booking!!
                BookingDetailContent(
                    booking = b,
                    resolveImageUrl = { raw -> ApiClient.resolveImageUrl(sessionManager, raw) },
                    actionBusy = actionBusy,
                    bannerNotice = statusNotice,
                    bannerError = errorMsg,
                    contentPadding = padding,
                    onPayVnpay = {
                        scope.launch {
                            actionBusy = true
                            errorMsg = null
                            try {
                                val res = api.getVnpayUrl(b.id)
                                val url = res.data?.get("paymentUrl")
                                val txnRef = res.data?.get("vnpTxnRef") ?: b.vnpTxnRef.orEmpty()
                                if (res.success && !url.isNullOrBlank()) {
                                    onLaunchVnpay(url, txnRef, b.id)
                                } else {
                                    errorMsg = res.message ?: "Không tạo được liên kết thanh toán VNPAY."
                                }
                            } catch (e: Exception) {
                                errorMsg = ApiClient.extractErrorMessage(e, "Không thể kết nối cổng thanh toán VNPAY.")
                            } finally {
                                actionBusy = false
                            }
                        }
                    },
                    onConfirmCancel = {
                        scope.launch {
                            actionBusy = true
                            errorMsg = null
                            try {
                                val res = api.cancelBooking(b.id)
                                if (res.success && res.data != null) {
                                    booking = res.data
                                    statusNotice = "Đã cập nhật hủy đơn theo chính sách áp dụng."
                                } else {
                                    errorMsg = res.message ?: "Không thể hủy đơn đặt."
                                }
                            } catch (e: Exception) {
                                errorMsg = ApiClient.extractErrorMessage(e, "Lỗi hủy đơn đặt.")
                            } finally {
                                actionBusy = false
                            }
                        }
                    },
                    onQueryGatewayStatus = { txnRef ->
                        scope.launch {
                            actionBusy = true
                            errorMsg = null
                            try {
                                val res = api.triggerQueryDr(txnRef)
                                if (res.success && res.data != null) {
                                    statusNotice = res.data.message
                                    loadDetail()
                                } else {
                                    errorMsg = res.message ?: "Chưa đối soát được giao dịch."
                                }
                            } catch (e: Exception) {
                                errorMsg = ApiClient.extractErrorMessage(e, "Lỗi đối soát giao dịch VNPAY.")
                            } finally {
                                actionBusy = false
                            }
                        }
                    },
                    onSubmitReview = { stars, comment, onDone ->
                        scope.launch {
                            actionBusy = true
                            errorMsg = null
                            try {
                                val res = api.createReview(b.id, CreateReviewRequest(stars, comment))
                                if (res.success) {
                                    statusNotice = "Cảm ơn bạn đã gửi đánh giá trải nghiệm."
                                    onDone(true, null)
                                    loadDetail()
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
                    onRebookClick = {
                        scope.launch {
                            actionBusy = true
                            errorMsg = null
                            try {
                                val res = api.rebookBooking(b.id)
                                if (res.success && res.data != null) {
                                    onRebook(b, res.data)
                                } else {
                                    errorMsg = res.message ?: "Không thể tạo nháp đặt lại."
                                }
                            } catch (e: Exception) {
                                errorMsg = ApiClient.extractErrorMessage(e, "Lỗi tải thông tin đặt lại.")
                            } finally {
                                actionBusy = false
                            }
                        }
                    },
                    onOpenArDestination = onOpenArDestination,
                    onOpenTripOrder = onOpenTripOrder,
                    onOpenSupport = onOpenSupport,
                    onOpenChatbot = onOpenChatbot
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BookingDetailContent(
    booking: BookingSummary,
    resolveImageUrl: (String?) -> String?,
    actionBusy: Boolean,
    bannerNotice: String?,
    bannerError: String?,
    contentPadding: PaddingValues,
    onPayVnpay: () -> Unit,
    onConfirmCancel: () -> Unit,
    onQueryGatewayStatus: (String) -> Unit,
    onSubmitReview: (stars: Int, comment: String, onDone: (Boolean, String?) -> Unit) -> Unit,
    onRebookClick: () -> Unit,
    onOpenArDestination: (ArDestination) -> Unit,
    onOpenTripOrder: (Long) -> Unit,
    onOpenSupport: () -> Unit,
    onOpenChatbot: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var expandCustomer by remember { mutableStateOf(false) }
    var expandPrice by remember { mutableStateOf(false) }
    var expandPolicy by remember { mutableStateOf(false) }
    var expandSupport by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var showReviewSheet by remember { mutableStateOf(false) }
    var reviewError by remember { mutableStateOf<String?>(null) }

    val badge = remember(booking) {
        OrderManagementPolicy.resolveStayBadge(booking.bookingStatus, booking.paymentStatus, booking.expireAt)
    }
    val canPay = remember(booking) {
        booking.canPay || OrderManagementPolicy.canPayStayBooking(booking)
    }
    val canCancel = remember(booking) {
        booking.canCancel || OrderManagementPolicy.canCancelStayBooking(booking)
    }
    val canReview = remember(booking) {
        booking.canReview || OrderManagementPolicy.canReviewStayBooking(booking)
    }
    val nightsCount = booking.nights ?: 1

    if (showCancelDialog) {
        val preview = remember(booking) { OrderManagementPolicy.computeStayCancellationPreview(booking) }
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
        title = booking.accommodationName ?: "Cơ sở lưu trú",
        usageSubtitle = "${booking.roomName ?: "Phòng lưu trú"} (${OrderManagementPolicy.formatDateRangeCompactVn(booking.checkIn, booking.checkOut)})",
        submitting = actionBusy,
        errorMessage = reviewError,
        onDismiss = {
            showReviewSheet = false
            reviewError = null
        },
        onSubmit = { stars, comment ->
            reviewError = null
            onSubmitReview(stars, comment) { ok, err ->
                if (ok) {
                    showReviewSheet = false
                } else {
                    reviewError = err
                }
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
            if (!bannerNotice.isNullOrBlank()) {
                item {
                    Surface(
                        color = Color(0xFFDCFCE7),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(bannerNotice, color = TmSuccess, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            if (!bannerError.isNullOrBlank()) {
                item {
                    Surface(
                        color = Color(0xFFFEE2E2),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(bannerError, color = TmError, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            // Card trạng thái + Mã đơn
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OrderStatusBadge(badge)
                            if (booking.expireAt != null && badge.tone == OrderSemanticTone.PENDING) {
                                Text(
                                    text = "Giữ đến ${OrderManagementPolicy.formatDateTimeVn(booking.expireAt)}",
                                    fontSize = 11.5.sp,
                                    color = TmMuted,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = booking.bookingCode,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TmTextPrimary
                            )
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(booking.bookingCode))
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
                        if (booking.tripOrderId != null) {
                            OutlinedButton(
                                onClick = { onOpenTripOrder(booking.tripOrderId) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(44.dp)
                            ) {
                                Text(
                                    text = "Thuộc đơn Tour ${booking.tripCode.orEmpty()} - Xem đơn tổng",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Ảnh cơ sở lưu trú + thông tin chính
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
                        val imageUrl = resolveImageUrl(booking.accommodationThumbnailUrl)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(TmIceBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!imageUrl.isNullOrBlank()) {
                                SubcomposeAsyncImage(
                                    model = imageUrl,
                                    contentDescription = booking.accommodationName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                    error = {
                                        Icon(
                                            imageVector = Icons.Outlined.Hotel,
                                            contentDescription = null,
                                            tint = TmPrimaryButton,
                                            modifier = Modifier.size(44.dp)
                                        )
                                    }
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Hotel,
                                    contentDescription = null,
                                    tint = TmPrimaryButton,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = booking.accommodationNameSnapshot ?: booking.accommodationName ?: "Cơ sở lưu trú",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = TmTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = booking.roomNameSnapshot ?: booking.roomName ?: "Phòng tiêu chuẩn",
                                fontSize = 14.sp,
                                color = TmMuted,
                                fontWeight = FontWeight.Medium
                            )
                            val locationLine = listOfNotNull(
                                booking.accommodationAddress?.takeIf { it.isNotBlank() },
                                booking.accommodationCity?.takeIf { it.isNotBlank() }
                            ).distinct().joinToString(", ")
                            if (locationLine.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LocationOn,
                                        contentDescription = null,
                                        tint = TmHeroBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = locationLine,
                                        fontSize = 12.5.sp,
                                        color = TmMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Hai ô Nhận phòng | Trả phòng đúng bố cục tham chiếu
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DateBoxCell(
                                label = "Nhận phòng",
                                value = OrderManagementPolicy.formatDateVn(booking.checkIn),
                                modifier = Modifier.weight(1f)
                            )
                            DateBoxCell(
                                label = "Trả phòng",
                                value = OrderManagementPolicy.formatDateVn(booking.checkOut),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Hàng thông số 1 đêm - 1 phòng - Số khách (Icon thay cho dấu chấm tròn)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.NightsStay, contentDescription = null, tint = TmHeroBlue, modifier = Modifier.size(17.dp))
                                Text("$nightsCount đêm", fontSize = 13.sp, color = TmTextPrimary, fontWeight = FontWeight.Medium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.Person, contentDescription = null, tint = TmHeroBlue, modifier = Modifier.size(17.dp))
                                val chCount = (booking.children ?: 0) + (booking.infants ?: 0)
                                val guestText = buildList {
                                    add("${booking.adults ?: 2} NL")
                                    if (chCount > 0) add("$chCount TE")
                                }.joinToString(", ")
                                Text(guestText, fontSize = 13.sp, color = TmTextPrimary, fontWeight = FontWeight.Medium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.Bed, contentDescription = null, tint = TmHeroBlue, modifier = Modifier.size(17.dp))
                                val extraBeds = booking.requestedExtraBeds ?: 0
                                Text(
                                    if (extraBeds > 0) "${booking.roomQuantity ?: 1} phòng + $extraBeds gp" else "${booking.roomQuantity ?: 1} phòng",
                                    fontSize = 13.sp,
                                    color = TmTextPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        if (booking.hasVerifiedAccommodationCoordinates() && booking.accommodationId != null) {
                            OutlinedButton(
                                onClick = {
                                    onOpenArDestination(
                                        ArDestination(
                                            destinationType = "ACCOMMODATION",
                                            destinationId = booking.accommodationId,
                                            name = booking.accommodationName ?: "Cơ sở lưu trú",
                                            subtitle = booking.bookingCode,
                                            city = booking.accommodationCity,
                                            address = booking.accommodationAddress,
                                            latitude = booking.resolveAccommodationNavigationLatitude(),
                                            longitude = booking.resolveAccommodationNavigationLongitude(),
                                            isEntrancePin = booking.accommodationEntranceLatitude != null,
                                            coordinateVerified = booking.accommodationCoordinateVerified,
                                            category = ArDestinationCategory.ACCOMMODATION,
                                            badgeLabel = "Điểm lưu trú đã đặt"
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, TmHeroBlue),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Explore, contentDescription = null, tint = TmPrimaryButton, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Dẫn đường AR tới nơi lưu trú", color = TmPrimaryButton, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Accordion 1: Thông tin khách hàng (mặc định thu gọn)
            item {
                OrderAccordionCard(
                    title = "Thông tin khách hàng",
                    icon = Icons.Outlined.Person,
                    expanded = expandCustomer,
                    subtitle = booking.customerName,
                    onToggle = { expandCustomer = !expandCustomer }
                ) {
                    OrderLabelValueRow("Họ và tên", booking.customerName ?: "Khách hàng")
                    OrderLabelValueRow("Số điện thoại", booking.customerPhone ?: "Chưa cập nhật")
                    OrderLabelValueRow("Email", booking.customerEmail ?: "Chưa cập nhật")
                    OrderLabelValueRow(
                        "Xác nhận cơ sở",
                        OrderManagementPolicy.resolvePartnerStatusLabel(booking.partnerStatus)
                    )
                    if (!booking.note.isNullOrBlank()) {
                        OrderLabelValueRow("Ghi chú", booking.note)
                    }
                }
            }

            // Accordion 2: Chi tiết giá và thanh toán (mặc định thu gọn)
            item {
                val paymentStatusLabel = OrderManagementPolicy.resolvePaymentStatusLabel(
                    booking.paymentStatus,
                    booking.paymentOption,
                    booking.stayIncludedInTourPrice
                )
                OrderAccordionCard(
                    title = "Chi tiết giá và thanh toán",
                    icon = Icons.Outlined.ReceiptLong,
                    expanded = expandPrice,
                    subtitle = paymentStatusLabel,
                    onToggle = { expandPrice = !expandPrice }
                ) {
                    if (!booking.pricingPolicySummarySnapshot.isNullOrBlank()) {
                        OrderLabelValueRow("Chính sách đã chốt", booking.pricingPolicySummarySnapshot, valueColor = TmNavy)
                    }
                    if ((booking.roomBaseSubtotalSnapshot ?: 0.0) > 0.0) {
                        OrderLabelValueRow("Tiền phòng gốc", OrderManagementPolicy.formatVndCompact(booking.roomBaseSubtotalSnapshot))
                    } else if ((booking.totalBeforeDiscount ?: 0.0) > (booking.totalAmount ?: 0.0)) {
                        OrderLabelValueRow("Giá phòng gốc", OrderManagementPolicy.formatVndCompact(booking.totalBeforeDiscount))
                    }
                    if ((booking.extraAdultFeeSnapshot ?: 0.0) > 0.0) {
                        OrderLabelValueRow("Phụ thu người lớn", "+${OrderManagementPolicy.formatVndCompact(booking.extraAdultFeeSnapshot)}", valueColor = TmNavy)
                    }
                    if ((booking.childSurchargeSnapshot ?: 0.0) > 0.0) {
                        OrderLabelValueRow("Phụ thu trẻ em", "+${OrderManagementPolicy.formatVndCompact(booking.childSurchargeSnapshot)}", valueColor = TmNavy)
                    }
                    if ((booking.extraBedFeeSnapshot ?: 0.0) > 0.0) {
                        OrderLabelValueRow("Phụ thu giường phụ", "+${OrderManagementPolicy.formatVndCompact(booking.extraBedFeeSnapshot)}", valueColor = TmNavy)
                    }
                    if ((booking.discountAmount ?: 0.0) > 0.0) {
                        val codes = listOfNotNull(booking.voucherCode, booking.partnerVoucherCode)
                            .filter { it.isNotBlank() }
                            .joinToString(", ")
                        OrderLabelValueRow(
                            if (codes.isNotBlank()) "Ưu đãi ($codes)" else "Giảm giá ưu đãi",
                            "-${OrderManagementPolicy.formatVndCompact(booking.discountAmount)}",
                            valueColor = TmSuccess
                        )
                    }
                    OrderLabelValueRow("Tổng giá trị đơn", OrderManagementPolicy.formatVndCompact(booking.totalAmount), valueColor = TmPrice, boldValue = true)
                    OrderLabelValueRow("Hình thức", OrderManagementPolicy.resolvePaymentOptionLabel(booking.paymentOption))
                    OrderLabelValueRow("Trạng thái thanh toán", paymentStatusLabel)
                    if (!booking.stayIncludedInTourPrice) {
                        OrderLabelValueRow("Số tiền thanh toán online", OrderManagementPolicy.formatVndCompact(booking.paidAmount))
                        if ((booking.remainingAmount ?: 0.0) > 0.0) {
                            OrderLabelValueRow(
                                "Phần còn lại",
                                OrderManagementPolicy.resolveRemainingPaymentLabel(booking.remainingPaymentStatus, booking.remainingAmount),
                                valueColor = TmNavy
                            )
                        }
                    }
                    if ((booking.refundAmount ?: 0.0) > 0.0 || (booking.cancellationFee ?: 0.0) > 0.0) {
                        HorizontalDivider(color = TmBorder)
                        if ((booking.cancellationFee ?: 0.0) > 0.0) {
                            OrderLabelValueRow("Phí hủy giữ lại", OrderManagementPolicy.formatVndCompact(booking.cancellationFee), TmError)
                        }
                        if ((booking.refundAmount ?: 0.0) > 0.0) {
                            OrderLabelValueRow("Số tiền hoàn", OrderManagementPolicy.formatVndCompact(booking.refundAmount), TmSuccess, boldValue = true)
                        }
                    }
                    val payInfo = booking.latestPayment
                    val shownTxnRef = booking.vnpTxnRef ?: payInfo?.vnpTxnRef
                    if (!shownTxnRef.isNullOrBlank()) {
                        HorizontalDivider(color = TmBorder)
                        OrderLabelValueRow("Mã giao dịch", shownTxnRef)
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
                    if (!payInfo?.refundNote.isNullOrBlank()) {
                        OrderLabelValueRow("Ghi chú hoàn tiền", payInfo?.refundNote.orEmpty())
                    }
                }
            }

            // Accordion 3: Chính sách hủy phòng (mặc định thu gọn)
            item {
                OrderAccordionCard(
                    title = "Chính sách hủy phòng",
                    icon = Icons.Outlined.VerifiedUser,
                    expanded = expandPolicy,
                    onToggle = { expandPolicy = !expandPolicy }
                ) {
                    val policyText = booking.cancellationPolicy?.takeIf { it.isNotBlank() }
                        ?: if (booking.paymentOption == "DEPOSIT_30") {
                            "Đơn cọc 30%: hủy trước khi nhận phòng sẽ không hoàn lại khoản cọc 30%. Vui lòng kiểm tra lịch trình trước khi thanh toán."
                        } else {
                            "Đơn thanh toán 100%: hủy trước khi nhận phòng được hoàn 70% giá trị đã thanh toán và giữ lại 30% phí xử lý."
                        }
                    Text(policyText, fontSize = 13.sp, color = TmTextPrimary, lineHeight = 19.sp)
                }
            }

            // Accordion 4: Hỗ trợ đơn đặt (mặc định thu gọn)
            item {
                OrderAccordionCard(
                    title = "Hỗ trợ đơn đặt",
                    icon = Icons.Outlined.SupportAgent,
                    expanded = expandSupport,
                    onToggle = { expandSupport = !expandSupport }
                ) {
                    val txnRef = booking.vnpTxnRef ?: booking.latestPayment?.vnpTxnRef
                    if (!txnRef.isNullOrBlank() && booking.bookingStatus != "COMPLETED") {
                        OutlinedButton(
                            onClick = { onQueryGatewayStatus(txnRef) },
                            enabled = !actionBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Đối soát trạng thái VNPAY (QueryDR)", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenChatbot,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Trợ lý AI", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenSupport,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Trung tâm hỗ trợ", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }

        // Vùng thanh toán & thao tác cố định phía dưới (đúng bố cục tham chiếu)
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
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        Text("Tổng giá trị đơn", fontSize = 12.5.sp, color = TmMuted)
                        Text(
                            text = OrderManagementPolicy.formatVndCompact(booking.totalAmount),
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = TmPrice,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (booking.paymentOption == "DEPOSIT_30" && !booking.stayIncludedInTourPrice) {
                        Text(
                            text = "Cọc 30%: ${OrderManagementPolicy.formatVndCompact(booking.paidAmount)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TmNavy,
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = if (actionBusy) "Đang kết nối VNPAY..." else "Thanh toán VNPay",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (canReview) {
                    Button(
                        onClick = { showReviewSheet = true },
                        enabled = !actionBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(Icons.Outlined.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Đánh giá trải nghiệm", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (!canPay && booking.tripOrderId == null && (booking.roomId ?: 0L) > 0L) {
                    OutlinedButton(
                        onClick = onRebookClick,
                        enabled = !actionBusy,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, TmPrimaryButton),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Đặt lại phòng này", color = TmPrimaryButton, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (canCancel) {
                    TextButton(
                        onClick = { showCancelDialog = true },
                        enabled = !actionBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text(
                            text = "Hủy đơn đặt",
                            color = TmError,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DateBoxCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = TmPageBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TmBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(label, fontSize = 11.5.sp, color = TmMuted)
            Text(value, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = TmTextPrimary)
        }
    }
}

private fun sampleBookingForPreview(): BookingSummary = BookingSummary(
    id = 479L,
    bookingCode = "BK-TLP-STD-000479",
    accommodationId = 4L,
    accommodationName = "Tulip Hotel 2 Dalat",
    accommodationCity = "Đà Lạt",
    accommodationThumbnailUrl = null,
    roomId = 10L,
    roomName = "Phòng Standard Twin",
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
    partnerStatus = "PENDING_PARTNER_CONFIRMATION",
    expireAt = "2026-12-12T22:55:52",
    accommodationAddress = "26 Nguyễn Chí Thanh, Phường 1, Đà Lạt",
    nights = 1,
    customerName = "Nguyễn Văn An",
    customerPhone = "0912345678",
    customerEmail = "user@travelmate.vn",
    canPay = true,
    canCancel = true,
    vnpTxnRef = "TM479PREVIEW",
    latestPayment = PaymentSummaryDto(vnpTxnRef = "TM479PREVIEW", paymentStatus = "PENDING_PAYMENT")
)

@Preview(name = "BookingDetail_360dp", showBackground = true, widthDp = 360, heightDp = 780)
@Preview(name = "BookingDetail_320dp", showBackground = true, widthDp = 320, heightDp = 740)
@Preview(name = "BookingDetail_LargeFont", showBackground = true, widthDp = 393, fontScale = 1.3f)
@Composable
private fun BookingDetailScreenPreview() {
    TravelMateTheme {
        BookingDetailContent(
            booking = sampleBookingForPreview(),
            resolveImageUrl = { null },
            actionBusy = false,
            bannerNotice = null,
            bannerError = null,
            contentPadding = PaddingValues(0.dp),
            onPayVnpay = {},
            onConfirmCancel = {},
            onQueryGatewayStatus = {},
            onSubmitReview = { _, _, done -> done(true, null) },
            onRebookClick = {},
            onOpenArDestination = {},
            onOpenTripOrder = {},
            onOpenSupport = {},
            onOpenChatbot = {}
        )
    }
}
