package com.travelmate.android.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.model.OrderManagementPolicy
import com.travelmate.android.data.model.PaymentVerificationDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.OrderLabelValueRow
import com.travelmate.android.ui.components.auth.rememberReducedMotionEnabled
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmPrice
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmSuccess
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentResultScreen(
    txnRef: String,
    orderType: String,
    bookingId: Long?,
    tripOrderId: Long?,
    initialHintStatus: String?,
    signedVnpParams: Map<String, String> = emptyMap(),
    api: TravelMateApi,
    onRetryVnpayUrl: (paymentUrl: String, newTxnRef: String, targetType: String, targetId: Long) -> Unit,
    onOpenOrderDetail: (targetType: String, targetId: Long) -> Unit,
    onBackToOrders: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()

    BackHandler(onBack = onBackToOrders)

    var verification by remember { mutableStateOf<PaymentVerificationDto?>(null) }
    var checking by remember { mutableStateOf(true) }
    var retryingPay by remember { mutableStateOf(false) }
    var pollAttempts by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    suspend fun verifyNow(useSignedReturn: Boolean, triggerQueryDr: Boolean) {
        checking = true
        errorMsg = null
        try {
            val res = if (useSignedReturn && signedVnpParams.isNotEmpty()) {
                api.verifyVnpayReturn(signedVnpParams)
            } else {
                api.getPaymentStatus(txnRef, queryGateway = triggerQueryDr)
            }
            if (res.success && res.data != null) {
                verification = res.data
            } else {
                errorMsg = res.message ?: "Không xác minh được trạng thái thanh toán."
            }
        } catch (e: Exception) {
            errorMsg = ApiClient.extractErrorMessage(e, "Lỗi kết nối khi kiểm tra thanh toán VNPAY.")
        } finally {
            checking = false
        }
    }

    LaunchedEffect(txnRef, signedVnpParams) {
        if (txnRef.isBlank() && signedVnpParams.isEmpty()) {
            checking = false
            errorMsg = "Thiếu mã tham chiếu giao dịch."
            return@LaunchedEffect
        }
        verifyNow(useSignedReturn = signedVnpParams.isNotEmpty(), triggerQueryDr = true)
        // Đối soát tự động giới hạn khi còn PENDING_PAYMENT để bắt IPN / QueryDR
        var attempts = 0
        while (attempts < 2 && verification?.paymentStatus == "PENDING_PAYMENT") {
            delay((attempts + 1) * 2500L)
            attempts++
            pollAttempts = attempts
            verifyNow(useSignedReturn = false, triggerQueryDr = true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Kết quả thanh toán",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmTextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackToOrders) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Về đơn đặt")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier.height(56.dp)
            )
        },
        containerColor = TmPageBg
    ) { padding ->
        PaymentResultBody(
            txnRef = txnRef,
            initialHintStatus = initialHintStatus,
            verification = verification,
            checking = checking,
            retryingPay = retryingPay,
            errorMessage = errorMsg,
            fallbackOrderType = orderType,
            fallbackBookingId = bookingId,
            fallbackTripOrderId = tripOrderId,
            reducedMotion = reducedMotion,
            contentPadding = padding,
            onRecheckStatus = {
                scope.launch { verifyNow(useSignedReturn = false, triggerQueryDr = true) }
            },
            onRetryPayment = {
                val resolvedType = verification?.orderType ?: orderType
                val resolvedId = if (resolvedType == "TRIP_ORDER") {
                    verification?.tripOrderId ?: tripOrderId ?: 0L
                } else {
                    verification?.bookingId ?: bookingId ?: 0L
                }
                if (resolvedId <= 0L) return@PaymentResultBody
                scope.launch {
                    retryingPay = true
                    errorMsg = null
                    try {
                        val res = if (resolvedType == "TRIP_ORDER") {
                            api.getTripOrderVnpayUrl(resolvedId)
                        } else {
                            api.getVnpayUrl(resolvedId)
                        }
                        val nextUrl = res.data?.get("paymentUrl")
                        val nextRef = res.data?.get("vnpTxnRef") ?: txnRef
                        if (res.success && !nextUrl.isNullOrBlank()) {
                            onRetryVnpayUrl(nextUrl, nextRef, resolvedType, resolvedId)
                        } else {
                            errorMsg = res.message ?: "Không tạo được phiên thanh toán mới."
                        }
                    } catch (e: Exception) {
                        errorMsg = ApiClient.extractErrorMessage(e, "Lỗi tạo phiên thanh toán mới.")
                    } finally {
                        retryingPay = false
                    }
                }
            },
            onOpenDetail = {
                val resolvedType = verification?.orderType ?: orderType
                val resolvedId = if (resolvedType == "TRIP_ORDER") {
                    verification?.tripOrderId ?: tripOrderId ?: 0L
                } else {
                    verification?.bookingId ?: bookingId ?: 0L
                }
                if (resolvedId > 0L) {
                    onOpenOrderDetail(resolvedType, resolvedId)
                } else {
                    onBackToOrders()
                }
            },
            onBackToOrders = onBackToOrders
        )
    }
}

@Composable
internal fun PaymentResultBody(
    txnRef: String,
    initialHintStatus: String?,
    verification: PaymentVerificationDto?,
    checking: Boolean,
    retryingPay: Boolean,
    errorMessage: String?,
    fallbackOrderType: String,
    fallbackBookingId: Long?,
    fallbackTripOrderId: Long?,
    reducedMotion: Boolean,
    contentPadding: PaddingValues,
    onRecheckStatus: () -> Unit,
    onRetryPayment: () -> Unit,
    onOpenDetail: () -> Unit,
    onBackToOrders: () -> Unit
) {
    val paymentStatus = verification?.paymentStatus ?: initialHintStatus ?: "PENDING_PAYMENT"
    val isApproved = paymentStatus == "APPROVED"
    val isRefundPending = paymentStatus == "REFUND_PENDING"
    val isExpired = paymentStatus == "EXPIRED"
    val isCancelled = paymentStatus == "CANCELLED"
    val isFailed = paymentStatus == "FAILED" || (!checking && errorMessage != null && verification == null)

    var animateEntry by remember(isApproved) { mutableStateOf(false) }
    LaunchedEffect(isApproved) {
        animateEntry = true
    }
    val iconScale by animateFloatAsState(
        targetValue = if (animateEntry) 1f else 0.72f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 280),
        label = "payment_icon_scale"
    )

    val (heroBg, heroTint, heroIcon, headline) = when {
        checking -> Quad(TmIceBlue, TmPrimaryButton, Icons.Outlined.Autorenew, "Đang đối soát giao dịch...")
        isApproved -> Quad(Color(0xFFDCFCE7), TmSuccess, Icons.Outlined.CheckCircle, "Thanh toán thành công")
        isRefundPending -> Quad(Color(0xFFF3E8FF), Color(0xFF6D28D9), Icons.Outlined.Autorenew, "Ghi nhận chờ hoàn tiền")
        isExpired -> Quad(Color(0xFFF1F5F9), Color(0xFF475569), Icons.Outlined.Schedule, "Hết thời gian thanh toán")
        isCancelled -> Quad(Color(0xFFFEF3C7), Color(0xFFA16207), Icons.Outlined.Cancel, "Giao dịch đã hủy")
        isFailed -> Quad(Color(0xFFFEE2E2), TmError, Icons.Outlined.ErrorOutline, "Thanh toán chưa hoàn tất")
        else -> Quad(TmIceBlue, TmNavy, Icons.Outlined.Schedule, "Đang chờ xác nhận VNPAY")
    }

    val resolvedType = verification?.orderType ?: fallbackOrderType
    val resolvedId = if (resolvedType == "TRIP_ORDER") {
        verification?.tripOrderId ?: fallbackTripOrderId ?: 0L
    } else {
        verification?.bookingId ?: fallbackBookingId ?: 0L
    }
    val canRetry = (verification?.canRetryPayment == true || (!checking && paymentStatus == "PENDING_PAYMENT")) &&
        resolvedId > 0L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, TmBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = heroBg,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(76.dp)
                        .scale(iconScale)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (checking) {
                            CircularProgressIndicator(
                                color = TmPrimaryButton,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp)
                            )
                        } else {
                            Icon(
                                imageVector = heroIcon,
                                contentDescription = headline,
                                tint = heroTint,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                }

                Text(
                    text = headline,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmTextPrimary,
                    textAlign = TextAlign.Center
                )

                val descText = when {
                    checking -> "Hệ thống đang kiểm tra xác nhận từ VNPAY qua IPN và QueryDR."
                    !verification?.message.isNullOrBlank() -> verification!!.message
                    !errorMessage.isNullOrBlank() -> errorMessage
                    else -> OrderManagementPolicy.friendlyVnpayCodeMessage(verification?.errorCode)
                }
                Text(
                    text = descText,
                    fontSize = 13.5.sp,
                    color = TmMuted,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                if (verification != null && verification.amount > 0.0) {
                    Text(
                        text = OrderManagementPolicy.formatVndCompact(verification.amount),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isApproved) TmSuccess else TmPrice
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, TmBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Thông tin đối soát", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TmTextPrimary)
                HorizontalDivider(color = TmBorder)
                if (!verification?.orderCode.isNullOrBlank()) {
                    OrderLabelValueRow("Mã đơn", verification?.orderCode.orEmpty(), boldValue = true)
                }
                OrderLabelValueRow("Mã tham chiếu", verification?.vnpTxnRef ?: txnRef.ifBlank { "Đang cập nhật" })
                OrderLabelValueRow(
                    "Trạng thái thanh toán",
                    OrderManagementPolicy.resolvePaymentStatusLabel(
                        verification?.paymentStatus ?: initialHintStatus,
                        verification?.paymentOption
                    ),
                    valueColor = heroTint,
                    boldValue = true
                )
                if (!verification?.vnpTransactionNo.isNullOrBlank()) {
                    OrderLabelValueRow("Số giao dịch VNPAY", verification?.vnpTransactionNo.orEmpty())
                }
                if (!verification?.vnpBankCode.isNullOrBlank()) {
                    OrderLabelValueRow("Ngân hàng", verification?.vnpBankCode.orEmpty())
                }
                if (!verification?.vnpPayDate.isNullOrBlank()) {
                    OrderLabelValueRow("Thời gian", OrderManagementPolicy.formatPayDateVn(verification?.vnpPayDate))
                }
                if (verification != null) {
                    val sourceLabel = when (verification.verificationSource) {
                        "QUERYDR" -> "VNPAY QueryDR"
                        "SIGNED_RETURN" -> "VNPAY Return có chữ ký"
                        "LOCAL_DB" -> "Cơ sở dữ liệu TravelMate"
                        "INVALID_SIGNATURE" -> "Chữ ký không hợp lệ"
                        else -> verification.verificationSource
                    }
                    OrderLabelValueRow("Nguồn xác minh", sourceLabel)
                }
            }
        }

        if (isRefundPending) {
            Surface(
                color = Color(0xFFF3E8FF),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Giao dịch được VNPAY xác nhận sau khi đơn đã hết hạn giữ chỗ. Chỗ đã được trả lại hệ thống và giao dịch được chuyển sang hàng đợi hoàn tiền.",
                    color = Color(0xFF5B21B6),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isApproved && paymentStatus == "PENDING_PAYMENT") {
                OutlinedButton(
                    onClick = onRecheckStatus,
                    enabled = !checking && !retryingPay,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Kiểm tra lại với VNPAY", fontWeight = FontWeight.SemiBold)
                }
            }

            if (canRetry) {
                Button(
                    onClick = onRetryPayment,
                    enabled = !checking && !retryingPay,
                    colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(
                        text = if (retryingPay) "Đang tạo giao dịch mới..." else "Thử thanh toán lại",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }

            if (resolvedId > 0L) {
                Button(
                    onClick = onOpenDetail,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (canRetry) Color.White else TmPrimaryButton,
                        contentColor = if (canRetry) TmPrimaryButton else Color.White
                    ),
                    border = if (canRetry) BorderStroke(1.dp, TmPrimaryButton) else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Xem chi tiết đơn đặt", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            TextButton(
                onClick = onBackToOrders,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Về Đơn đặt của tôi", color = TmNavy, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Preview(name = "PaymentResult_Success", showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun PaymentResultSuccessPreview() {
    TravelMateTheme {
        PaymentResultBody(
            txnRef = "TM479RMXK",
            initialHintStatus = "APPROVED",
            verification = PaymentVerificationDto(
                vnpTxnRef = "TM479RMXK",
                orderType = "BOOKING",
                bookingId = 479L,
                orderCode = "BK-TLP-STD-000479",
                orderStatus = "CONFIRMED",
                paymentStatus = "APPROVED",
                paymentOption = "FULL_PAYMENT",
                amount = 430000.0,
                vnpTransactionNo = "14567890",
                vnpBankCode = "NCB",
                vnpPayDate = "20261212224510",
                gatewayConfigured = true,
                verifiedByGateway = true,
                verificationSource = "SIGNED_RETURN",
                message = "Giao dịch được VNPAY xác nhận thành công. Phòng đã được giữ."
            ),
            checking = false,
            retryingPay = false,
            errorMessage = null,
            fallbackOrderType = "BOOKING",
            fallbackBookingId = 479L,
            fallbackTripOrderId = null,
            reducedMotion = true,
            contentPadding = PaddingValues(0.dp),
            onRecheckStatus = {},
            onRetryPayment = {},
            onOpenDetail = {},
            onBackToOrders = {}
        )
    }
}

@Preview(name = "PaymentResult_Error71_LargeFont", showBackground = true, widthDp = 360, fontScale = 1.3f)
@Composable
private fun PaymentResultError71Preview() {
    TravelMateTheme {
        PaymentResultBody(
            txnRef = "TM496ABC",
            initialHintStatus = "FAILED",
            verification = PaymentVerificationDto(
                vnpTxnRef = "TM496ABC",
                orderType = "BOOKING",
                bookingId = 496L,
                orderCode = "BK-LATA-STD-000496",
                orderStatus = "PENDING_PAYMENT",
                paymentStatus = "PENDING_PAYMENT",
                amount = 650000.0,
                errorCode = "71",
                gatewayConfigured = true,
                verifiedByGateway = false,
                verificationSource = "QUERYDR",
                message = "Website/Merchant chưa được phê duyệt trên VNPAY Sandbox (mã 71).",
                canRetryPayment = true
            ),
            checking = false,
            retryingPay = false,
            errorMessage = null,
            fallbackOrderType = "BOOKING",
            fallbackBookingId = 496L,
            fallbackTripOrderId = null,
            reducedMotion = true,
            contentPadding = PaddingValues(0.dp),
            onRecheckStatus = {},
            onRetryPayment = {},
            onOpenDetail = {},
            onBackToOrders = {}
        )
    }
}
