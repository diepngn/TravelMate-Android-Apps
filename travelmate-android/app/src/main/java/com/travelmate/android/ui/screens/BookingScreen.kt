package com.travelmate.android.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.BookingQuoteRequest
import com.travelmate.android.data.model.BookingQuoteResponse
import com.travelmate.android.data.model.BookingVoucherOptionsResponse
import com.travelmate.android.data.model.CreateBookingRequest
import com.travelmate.android.data.model.StackedVoucherCheckResult
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.home.HomeGuestPolicy
import com.travelmate.android.ui.components.BookingCalendarDialog
import com.travelmate.android.ui.components.CalendarGridIcon
import com.travelmate.android.ui.components.VoucherTicketBadge
import com.travelmate.android.ui.components.VoucherWarehouseDialog
import com.travelmate.android.ui.components.formatDateShortVn
import com.travelmate.android.ui.components.formatDiscountTicketText
import com.travelmate.android.ui.components.formatPhonePlus84Display
import com.travelmate.android.ui.components.formatVnd
import com.travelmate.android.ui.components.normalizePhoneForBackend
import com.travelmate.android.ui.components.propertyTypeDisplayName
import com.travelmate.android.ui.components.propertyVoucherLabel
import com.travelmate.android.ui.components.vietnameseWeekdayLabel
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmGreen
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmOrange
import com.travelmate.android.ui.theme.TmSlate
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private enum class CalendarTarget { CHECK_IN, CHECK_OUT }
private enum class VoucherSheetTarget { PROPERTY, SYSTEM }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingScreen(
    roomId: Long,
    roomName: String,
    accommodationName: String,
    accommodationPropertyType: String = "HOTEL",
    pricePerNight: Double,
    initialCheckIn: String,
    initialCheckOut: String,
    api: TravelMateApi,
    sessionManager: SessionManager,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onBooked: () -> Unit,
    onLaunchVnpay: ((paymentUrl: String, txnRef: String, bookingId: Long) -> Unit)? = null,
    initialAdults: Int = 2,
    initialChildren: Int = 0,
    initialRooms: Int = 1,
    initialChildAges: List<Int> = emptyList()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }

    var currentUser by remember { mutableStateOf(sessionManager.getUser()) }
    LaunchedEffect(Unit) {
        if (sessionManager.getToken() != null) {
            runCatching { api.getMe() }
                .onSuccess { res ->
                    if (res.success && res.data != null) {
                        currentUser = res.data
                        sessionManager.updateUser(res.data)
                    }
                }
        }
    }

    val initialParsedCheckIn = remember(initialCheckIn, today) {
        val parsed = runCatching { LocalDate.parse(initialCheckIn.trim()) }.getOrNull()
        if (parsed == null || parsed.isBefore(today)) today.plusDays(1) else parsed
    }
    val initialParsedCheckOut = remember(initialCheckOut, initialParsedCheckIn) {
        val parsed = runCatching { LocalDate.parse(initialCheckOut.trim()) }.getOrNull()
        if (parsed == null || !parsed.isAfter(initialParsedCheckIn)) initialParsedCheckIn.plusDays(1) else parsed
    }

    var checkInDate by remember { mutableStateOf(initialParsedCheckIn) }
    var checkOutDate by remember { mutableStateOf(initialParsedCheckOut) }
    var calendarTarget by remember { mutableStateOf<CalendarTarget?>(null) }

    var adults by remember { mutableIntStateOf(initialAdults.coerceIn(1, 20)) }
    var children by remember { mutableIntStateOf(initialChildren.coerceIn(0, 10)) }
    var childAges by remember {
        mutableStateOf(HomeGuestPolicy.normalizedChildAges(initialChildren.coerceIn(0, 10), initialChildAges))
    }
    var roomQuantity by remember { mutableIntStateOf(initialRooms.coerceIn(1, 20)) }
    var extraBedCount by remember { mutableIntStateOf(0) }
    var liveQuote by remember { mutableStateOf<BookingQuoteResponse?>(null) }
    var quoteLoading by remember { mutableStateOf(false) }
    var quoteRefreshTick by remember { mutableIntStateOf(0) }

    // Đặt hộ (nhập tên + SĐT người nhận phòng)
    var isBookingForOther by remember { mutableStateOf(false) }
    var proxyGuestName by remember { mutableStateOf("") }
    var proxyGuestPhone by remember { mutableStateOf("") }

    // Kho voucher tách biệt: Nơi lưu trú (PARTNER_ROOM) & TravelMate Hệ thống (USER_GLOBAL)
    var voucherOptions by remember { mutableStateOf<BookingVoucherOptionsResponse?>(null) }
    var selectedPartnerVoucherCode by remember { mutableStateOf<String?>(null) }
    var selectedSystemVoucherCode by remember { mutableStateOf<String?>(null) }
    var voucherSheetTarget by remember { mutableStateOf<VoucherSheetTarget?>(null) }
    var stackedCheck by remember { mutableStateOf<StackedVoucherCheckResult?>(null) }

    var paymentOption by remember { mutableStateOf("DEPOSIT_30") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    val nights = liveQuote?.nights?.toLong() ?: maxOf(1L, ChronoUnit.DAYS.between(checkInDate, checkOutDate))
    val baseTotal = liveQuote?.totalBeforeDiscount?.toLong() ?: (pricePerNight * nights * roomQuantity).toLong()

    val resolvedPropertyType = voucherOptions?.propertyType ?: accommodationPropertyType
    val resolvedAccommodationName = voucherOptions?.accommodationName?.takeIf { it.isNotBlank() }
        ?: accommodationName

    LaunchedEffect(
        roomId,
        checkInDate,
        checkOutDate,
        adults,
        children,
        childAges,
        roomQuantity,
        extraBedCount,
        paymentOption,
        selectedPartnerVoucherCode,
        selectedSystemVoucherCode,
        quoteRefreshTick
    ) {
        quoteLoading = true
        runCatching {
            api.quoteBooking(
                BookingQuoteRequest(
                    roomId = roomId,
                    checkIn = checkInDate.toString(),
                    checkOut = checkOutDate.toString(),
                    adults = adults,
                    children = children,
                    childrenAges = emptyList(),
                    roomQuantity = roomQuantity,
                    extraBedCount = extraBedCount,
                    paymentOption = paymentOption,
                    voucherCode = selectedSystemVoucherCode,
                    partnerVoucherCode = selectedPartnerVoucherCode,
                    requireExplicitAges = false
                )
            )
        }.onSuccess { res ->
            if (res.success && res.data != null) {
                liveQuote = res.data
                if (!res.data.depositAllowed && paymentOption == "DEPOSIT_30") {
                    paymentOption = "FULL_PAYMENT"
                }
            }
        }.also {
            quoteLoading = false
        }
    }

    // Tải lại danh sách voucher phù hợp khi đổi roomId hoặc số đêm / tổng đơn
    LaunchedEffect(roomId, baseTotal) {
        runCatching { api.getBookingVoucherOptions(roomId, baseTotal) }
            .onSuccess { opts ->
                voucherOptions = opts
                if (selectedPartnerVoucherCode != null) {
                    val stillEligible = opts.accommodationVouchers.any {
                        it.code.equals(selectedPartnerVoucherCode, ignoreCase = true) && it.eligible
                    }
                    if (!stillEligible) selectedPartnerVoucherCode = null
                }
                if (selectedSystemVoucherCode != null) {
                    val stillEligible = opts.systemVouchers.any {
                        it.code.equals(selectedSystemVoucherCode, ignoreCase = true) && it.eligible
                    }
                    if (!stillEligible) selectedSystemVoucherCode = null
                }
            }
    }

    // Kiểm tra tổng hợp mức giảm khi có chọn ít nhất 1 voucher
    LaunchedEffect(roomId, baseTotal, selectedPartnerVoucherCode, selectedSystemVoucherCode) {
        if (selectedPartnerVoucherCode == null && selectedSystemVoucherCode == null) {
            stackedCheck = null
            return@LaunchedEffect
        }
        runCatching {
            api.checkStackedVouchers(
                roomId = roomId,
                totalAmount = baseTotal,
                partnerCode = selectedPartnerVoucherCode,
                systemCode = selectedSystemVoucherCode
            )
        }.onSuccess { res ->
            stackedCheck = res
            if (res.valid && !res.depositAllowed && paymentOption == "DEPOSIT_30") {
                paymentOption = "FULL_PAYMENT"
            }
        }
    }

    val selectedPartnerOption = voucherOptions?.accommodationVouchers?.firstOrNull {
        it.code.equals(selectedPartnerVoucherCode, ignoreCase = true)
    }
    val selectedSystemOption = voucherOptions?.systemVouchers?.firstOrNull {
        it.code.equals(selectedSystemVoucherCode, ignoreCase = true)
    }

    val partnerDiscount = when {
        selectedPartnerVoucherCode == null -> 0L
        stackedCheck?.valid == true -> stackedCheck?.partnerDiscount ?: 0L
        else -> selectedPartnerOption?.estimatedDiscount ?: 0L
    }
    val systemDiscount = when {
        selectedSystemVoucherCode == null -> 0L
        stackedCheck?.valid == true -> stackedCheck?.systemDiscount ?: 0L
        else -> selectedSystemOption?.estimatedDiscount ?: 0L
    }
    val totalDiscount = liveQuote?.discountAmount?.toLong() ?: (partnerDiscount + systemDiscount)
    val finalTotal = liveQuote?.totalAmount?.toLong()
        ?: if (stackedCheck?.valid == true && (selectedPartnerVoucherCode != null || selectedSystemVoucherCode != null)) {
            stackedCheck?.newTotal ?: maxOf(0L, baseTotal - totalDiscount)
        } else {
            maxOf(0L, baseTotal - totalDiscount)
        }
    val depositAllowed = (liveQuote?.depositAllowed ?: true) &&
        (stackedCheck?.depositAllowed ?: (selectedPartnerOption?.depositAllowed ?: true))
    val depositBlockMessage = liveQuote?.depositRejectedReason?.takeIf { !liveQuote!!.depositAllowed }
        ?: stackedCheck?.depositBlockMessage
        ?: if (selectedPartnerOption?.depositAllowed == false) selectedPartnerOption.depositBlockMessage else null

    val depositAmount = liveQuote?.depositAmount?.toLong() ?: if (stackedCheck?.valid == true) {
        stackedCheck?.newDeposit ?: minOf(finalTotal, (baseTotal * 0.3).toLong())
    } else {
        minOf(finalTotal, (baseTotal * 0.3).toLong())
    }
    val payNow = liveQuote?.paidAmount?.toLong() ?: if (paymentOption == "DEPOSIT_30") depositAmount else finalTotal
    val remainingOnsite = liveQuote?.remainingAmount?.toLong() ?: maxOf(0L, finalTotal - payNow)

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = { Text("Xác nhận đặt phòng", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    modifier = Modifier.height(56.dp)
                )
            }
        ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF4F6F9))
                .padding(padding)
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Thông tin Khách sạn & Giá phòng
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = Color(0xFFEFF6FF),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                propertyTypeDisplayName(resolvedPropertyType),
                                color = TmBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            resolvedAccommodationName,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = TmSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Hotel, null, tint = TmBlue, modifier = Modifier.size(16.dp))
                        Text(roomName, color = TmBlue, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Text(
                        "${formatVnd(pricePerNight)} / đêm - $nights đêm",
                        color = TmMuted,
                        fontSize = 13.sp
                    )
                }
            }

            // 2. Phía dưới Thông tin Khách sạn: Voucher của Nơi lưu trú (VD: Voucher của khách sạn)
            VoucherSelectorRowCard(
                icon = Icons.Default.Storefront,
                iconTint = Color(0xFFEE4D2D),
                title = propertyVoucherLabel(resolvedPropertyType),
                selectedCode = selectedPartnerVoucherCode,
                discountAmount = partnerDiscount,
                availableCount = voucherOptions?.accommodationVouchers?.count { it.eligible } ?: 0,
                onClick = { voucherSheetTarget = VoucherSheetTarget.PROPERTY }
            )

            // 3. Khối riêng: Thời gian nhận & trả phòng với Icon lịch + bảng lịch chọn bằng tay
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Thời gian lưu trú", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TmSlate)
                        Surface(
                            color = Color(0xFFEFF6FF),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                "$nights đêm",
                                color = TmBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DatePickerFieldBox(
                            label = "Ngày nhận",
                            date = checkInDate,
                            modifier = Modifier.weight(1f),
                            onClick = { calendarTarget = CalendarTarget.CHECK_IN }
                        )
                        DatePickerFieldBox(
                            label = "Ngày trả",
                            date = checkOutDate,
                            modifier = Modifier.weight(1f),
                            onClick = { calendarTarget = CalendarTarget.CHECK_OUT }
                        )
                    }
                }
            }

            // 3B. Khách, độ tuổi trẻ em & giường phụ
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Khách lưu trú & Phòng", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TmSlate)
                    BookingStepperRow(
                        title = "Người lớn",
                        subtitle = HomeGuestPolicy.ADULT_AGE_DESC,
                        value = adults,
                        min = 1,
                        max = 20,
                        onDec = { if (adults > 1) adults-- },
                        onInc = { if (adults < 20) adults++ }
                    )
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    BookingStepperRow(
                        title = "Trẻ em",
                        subtitle = HomeGuestPolicy.CHILD_AGE_DESC,
                        value = children,
                        min = 0,
                        max = 10,
                        onDec = {
                            if (children > 0) {
                                children--
                                childAges = emptyList()
                            }
                        },
                        onInc = {
                            if (children < 10) {
                                children++
                                childAges = emptyList()
                            }
                        }
                    )
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    BookingStepperRow(
                        title = "Số phòng",
                        subtitle = null,
                        value = roomQuantity,
                        min = 1,
                        max = 20,
                        onDec = { if (roomQuantity > 1) roomQuantity-- },
                        onInc = { if (roomQuantity < 20) roomQuantity++ }
                    )
                    if (liveQuote?.childPolicy?.extraBedAvailable == true) {
                        HorizontalDivider(color = Color(0xFFF1F5F9))
                        BookingStepperRow(
                            title = "Giường phụ",
                            subtitle = "${formatVnd(liveQuote!!.childPolicy!!.extraBedFee)} / giường / đêm",
                            value = extraBedCount,
                            min = 0,
                            max = 5,
                            onDec = { if (extraBedCount > 0) extraBedCount-- },
                            onInc = { if (extraBedCount < 5) extraBedCount++ }
                        )
                    }
                    liveQuote?.pricingPolicySummary?.takeIf { it.isNotBlank() }?.let { summary ->
                        Surface(
                            color = Color(0xFFEAF4FF),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                summary,
                                fontSize = 12.sp,
                                color = Color(0xFF0F3D75),
                                lineHeight = 17.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (liveQuote?.bookable == false && !liveQuote?.rejectionReason.isNullOrBlank()) {
                        Surface(
                            color = Color(0xFFFEF2F2),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                liveQuote!!.rejectionReason!!,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            // 4. Thông tin khách hàng (Chỉ hiển thị từ tài khoản, số điện thoại dạng (+84)...)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Thông tin khách hàng", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TmSlate)
                        TextButton(
                            onClick = onOpenProfile,
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Sửa ở Tài khoản", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = TmBlue)
                        }
                    }

                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Person, null, tint = TmBlue, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("Tên khách hàng", fontSize = 11.sp, color = TmMuted)
                                    Text(
                                        currentUser?.fullName?.takeIf { it.isNotBlank() } ?: "Chưa cập nhật",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TmSlate
                                    )
                                }
                            }
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Phone, null, tint = TmGreen, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("Số điện thoại", fontSize = 11.sp, color = TmMuted)
                                    Text(
                                        formatPhonePlus84Display(currentUser?.phone),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TmSlate
                                    )
                                }
                            }
                            if (!currentUser?.email.isNullOrBlank()) {
                                HorizontalDivider(color = Color(0xFFE2E8F0))
                                Text(
                                    "Email: ${currentUser?.email}",
                                    fontSize = 12.sp,
                                    color = TmMuted
                                )
                            }
                        }
                    }

                    // Nút 'Đặt hộ' nằm bên dưới phần Thông tin khách hàng
                    OutlinedButton(
                        onClick = { isBookingForOther = !isBookingForOther },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, if (isBookingForOther) TmBlue else Color(0xFFCBD5E1)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isBookingForOther) Color(0xFFEFF6FF) else Color.White,
                            contentColor = if (isBookingForOther) TmBlue else TmSlate
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PersonAddAlt1, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isBookingForOther) "Đặt hộ" else "Đặt hộ",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    AnimatedVisibility(visible = isBookingForOther) {
                        Surface(
                            color = Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Thông tin người nhận phòng",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = TmBlue
                                )
                                OutlinedTextField(
                                    value = proxyGuestName,
                                    onValueChange = { proxyGuestName = it },
                                    label = { Text("Tên người nhận phòng") },
                                    placeholder = { Text("VD: Nguyễn Văn A") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = proxyGuestPhone,
                                    onValueChange = { proxyGuestPhone = it },
                                    label = { Text("Số điện thoại người nhận phòng") },
                                    placeholder = { Text("VD: (+84)912345678") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                            }
                        }
                    }
                }
            }

            // 5. TravelMate Voucher (kế thừa UI hàng voucher bên trái, ticket giảm giá bên phải)
            VoucherSelectorRowCard(
                icon = Icons.Default.ConfirmationNumber,
                iconTint = TmBlue,
                title = "TravelMate Voucher",
                selectedCode = selectedSystemVoucherCode,
                discountAmount = systemDiscount,
                availableCount = voucherOptions?.systemVouchers?.count { it.eligible } ?: 0,
                onClick = { voucherSheetTarget = VoucherSheetTarget.SYSTEM }
            )

            // 6. Hình thức thanh toán & Tóm tắt đơn
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Hình thức thanh toán", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TmSlate)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = paymentOption == "DEPOSIT_30",
                            onClick = {
                                if (depositAllowed) {
                                    paymentOption = "DEPOSIT_30"
                                }
                            },
                            enabled = depositAllowed,
                            label = { Text("Đặt cọc 30%") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TmBlue,
                                selectedLabelColor = Color.White
                            )
                        )
                        FilterChip(
                            selected = paymentOption == "FULL_PAYMENT",
                            onClick = { paymentOption = "FULL_PAYMENT" },
                            label = { Text("Thanh toán 100%") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TmBlue,
                                selectedLabelColor = Color.White
                            )
                        )
                    }

                    if (!depositAllowed && !depositBlockMessage.isNullOrBlank()) {
                        Text(
                            depositBlockMessage,
                            color = TmOrange,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    BookingSummaryRow(
                        label = "Tiền phòng (${nights}đ × $roomQuantity p):",
                        value = formatVnd(liveQuote?.roomBaseSubtotal ?: (pricePerNight * nights * roomQuantity)),
                        labelColor = TmMuted
                    )
                    if ((liveQuote?.extraAdultFeeSubtotal ?: 0.0) > 0.0) {
                        BookingSummaryRow(
                            label = "Phụ thu thêm người lớn (${liveQuote?.extraAdultCount ?: 0}):",
                            value = "+${formatVnd(liveQuote!!.extraAdultFeeSubtotal)}",
                            labelColor = Color(0xFF0F3D75),
                            valueColor = Color(0xFF0F3D75)
                        )
                    }
                    if ((liveQuote?.childSurchargeSubtotal ?: 0.0) > 0.0) {
                        BookingSummaryRow(
                            label = "Phụ thu trẻ em (${liveQuote?.chargedChildrenCount ?: 0}):",
                            value = "+${formatVnd(liveQuote!!.childSurchargeSubtotal)}",
                            labelColor = Color(0xFF0F3D75),
                            valueColor = Color(0xFF0F3D75)
                        )
                    }
                    if ((liveQuote?.extraBedFeeSubtotal ?: 0.0) > 0.0) {
                        BookingSummaryRow(
                            label = "Phụ thu giường phụ (${liveQuote?.extraBedCount ?: 0}):",
                            value = "+${formatVnd(liveQuote!!.extraBedFeeSubtotal)}",
                            labelColor = Color(0xFF0F3D75),
                            valueColor = Color(0xFF0F3D75)
                        )
                    }
                    if (partnerDiscount > 0) {
                        BookingSummaryRow(
                            label = "${propertyVoucherLabel(resolvedPropertyType)}:",
                            value = "-${formatVnd(partnerDiscount.toDouble())}",
                            labelColor = TmMuted,
                            valueColor = TmGreen,
                            valueWeight = FontWeight.Bold
                        )
                    }
                    if (systemDiscount > 0) {
                        BookingSummaryRow(
                            label = "TravelMate Voucher:",
                            value = "-${formatVnd(systemDiscount.toDouble())}",
                            labelColor = TmMuted,
                            valueColor = TmGreen,
                            valueWeight = FontWeight.Bold
                        )
                    }
                    BookingSummaryRow(
                        label = "Tổng đơn:",
                        value = formatVnd(finalTotal.toDouble()),
                        labelWeight = FontWeight.SemiBold,
                        valueWeight = FontWeight.Bold
                    )
                    BookingSummaryRow(
                        label = "Thanh toán ngay:",
                        value = formatVnd(payNow.toDouble()),
                        labelWeight = FontWeight.Bold,
                        valueColor = TmOrange,
                        valueSize = 17.sp,
                        valueWeight = FontWeight.ExtraBold
                    )
                    if (paymentOption == "DEPOSIT_30" && remainingOnsite > 0) {
                        BookingSummaryRow(
                            label = "Thanh toán sau:",
                            value = formatVnd(remainingOnsite.toDouble()),
                            labelColor = TmMuted,
                            valueColor = TmMuted,
                            fontSize = 12.sp,
                            valueSize = 12.sp
                        )
                    }
                }
            }

            error?.let {
                Surface(
                    color = Color(0xFFFEF2F2),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            Button(
                onClick = {
                    val userSnapshot = currentUser
                    if (userSnapshot == null) {
                        error = "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại."
                        return@Button
                    }
                    val finalCustomerName = if (isBookingForOther) proxyGuestName.trim() else userSnapshot.fullName.trim()
                    val rawPhone = if (isBookingForOther) proxyGuestPhone else userSnapshot.phone
                    val finalCustomerPhone = normalizePhoneForBackend(rawPhone)
                    val finalCustomerEmail = userSnapshot.email.trim()

                    if (finalCustomerName.isBlank()) {
                        error = if (isBookingForOther) {
                            "Vui lòng nhập Tên người nhận phòng."
                        } else {
                            "Tài khoản chưa có họ tên. Vui lòng cập nhật trong trang Tài khoản."
                        }
                        return@Button
                    }
                    if (!finalCustomerPhone.matches(Regex("^(\\+84|0)[0-9]{8,10}$"))) {
                        error = if (isBookingForOther) {
                            "Số điện thoại người nhận phòng chưa đúng định dạng Việt Nam."
                        } else {
                            "Tài khoản chưa có số điện thoại hợp lệ. Vui lòng cập nhật ở trang Tài khoản hoặc dùng Đặt hộ."
                        }
                        return@Button
                    }
                    if (!checkOutDate.isAfter(checkInDate)) {
                        error = "Ngày trả phòng phải sau ngày nhận phòng ít nhất 1 ngày."
                        return@Button
                    }

                    scope.launch {
                        loading = true
                        error = null
                        try {
                            val res = api.createBooking(
                                CreateBookingRequest(
                                    roomId = roomId,
                                    checkIn = checkInDate.toString(),
                                    checkOut = checkOutDate.toString(),
                                    adults = adults,
                                    children = children,
                                    roomQuantity = roomQuantity,
                                    paymentOption = paymentOption,
                                    customerName = finalCustomerName,
                                    customerPhone = finalCustomerPhone,
                                    customerEmail = finalCustomerEmail,
                                    voucherCode = selectedSystemVoucherCode,
                                    partnerVoucherCode = selectedPartnerVoucherCode,
                                    childrenAges = emptyList(),
                                    extraBedCount = extraBedCount,
                                    expectedTotalAmount = liveQuote?.totalAmount,
                                    quoteSignature = liveQuote?.quoteSignature,
                                    requireExplicitAges = false
                                )
                            )
                            if (res.success && res.data != null) {
                                val vnpayUrl = res.data.vnpayUrl
                                val txnRef = res.data.vnpTxnRef ?: res.data.booking.vnpTxnRef.orEmpty()
                                onBooked()
                                if (!vnpayUrl.isNullOrBlank()) {
                                    if (onLaunchVnpay != null) {
                                        onLaunchVnpay(vnpayUrl, txnRef, res.data.booking.id)
                                    } else {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, vnpayUrl.toUri()))
                                    }
                                }
                            } else {
                                error = res.message ?: "Đặt phòng thất bại"
                                quoteRefreshTick++
                            }
                        } catch (e: Exception) {
                            error = ApiClient.extractErrorMessage(e, "Lỗi kết nối máy chủ")
                            quoteRefreshTick++
                        } finally {
                            loading = false
                        }
                    }
                },
                enabled = !loading && !quoteLoading && (liveQuote?.bookable != false),
                colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    if (loading) "Đang tạo đơn..." else "Xác nhận & Thanh toán",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    // Lịch chọn ngày Check-in / Check-out (giữ target cuối để giữ nguyên nội dung trong lúc fade-out 150ms)
    var lastCalendarTarget by remember { mutableStateOf(CalendarTarget.CHECK_IN) }
    calendarTarget?.let { lastCalendarTarget = it }
    if (lastCalendarTarget == CalendarTarget.CHECK_IN) {
        BookingCalendarDialog(
            visible = calendarTarget != null,
            title = "Chọn ngày nhận phòng",
            initialDate = checkInDate,
            minDate = today,
            checkInReference = null,
            constraintHint = null,
            onDismiss = { calendarTarget = null },
            onConfirmDate = { picked ->
                checkInDate = picked
                if (!checkOutDate.isAfter(picked)) {
                    checkOutDate = picked.plusDays(1)
                }
                calendarTarget = null
            }
        )
    } else {
        val minOut = checkInDate.plusDays(1)
        BookingCalendarDialog(
            visible = calendarTarget != null,
            title = "Chọn ngày trả phòng",
            initialDate = checkOutDate,
            minDate = minOut,
            checkInReference = checkInDate,
            constraintHint = "Ngày trả phòng phải cách ngày nhận phòng ít nhất 1 ngày (từ ${formatDateShortVn(minOut)} trở đi).",
            onDismiss = { calendarTarget = null },
            onConfirmDate = { picked ->
                if (picked.isAfter(checkInDate)) {
                    checkOutDate = picked
                }
                calendarTarget = null
            }
        )
    }

    // Trang Kho Voucher (Nơi lưu trú vs TravelMate hệ thống — Backdrop Blur + Exit 150ms mượt)
    var lastVoucherSheetTarget by remember { mutableStateOf(VoucherSheetTarget.PROPERTY) }
    voucherSheetTarget?.let { lastVoucherSheetTarget = it }
    if (lastVoucherSheetTarget == VoucherSheetTarget.PROPERTY) {
        VoucherWarehouseDialog(
            visible = voucherSheetTarget != null,
            headerTitle = resolvedAccommodationName,
            subtitleLabel = propertyVoucherLabel(resolvedPropertyType),
            accentColor = Color(0xFFEE4D2D),
            vouchers = voucherOptions?.accommodationVouchers ?: emptyList(),
            initialSelectedCode = selectedPartnerVoucherCode,
            resolveImageUrl = { raw -> ApiClient.resolveImageUrl(sessionManager, raw) },
            onValidateExternalCode = { enteredCode ->
                val isSystemCode = voucherOptions?.systemVouchers?.any {
                    it.code.equals(enteredCode, ignoreCase = true)
                } == true
                if (isSystemCode) {
                    "Mã '$enteredCode' là TravelMate Voucher hệ thống, vui lòng nhập ở mục TravelMate Voucher."
                } else {
                    runCatching { api.checkVoucher(enteredCode, roomId, baseTotal) }
                        .map { res ->
                            res.errorMsg
                                ?: "Mã '$enteredCode' không thuộc ${propertyVoucherLabel(resolvedPropertyType).lowercase()}."
                        }
                        .getOrElse { ApiClient.extractErrorMessage(it, "Không thể kiểm tra mã voucher.") }
                }
            },
            onDismiss = { voucherSheetTarget = null },
            onConfirm = { chosen ->
                selectedPartnerVoucherCode = chosen
                voucherSheetTarget = null
            }
        )
    } else {
        VoucherWarehouseDialog(
            visible = voucherSheetTarget != null,
            headerTitle = "TravelMate Voucher",
            subtitleLabel = null,
            accentColor = TmBlue,
            vouchers = voucherOptions?.systemVouchers ?: emptyList(),
            initialSelectedCode = selectedSystemVoucherCode,
            resolveImageUrl = { raw -> ApiClient.resolveImageUrl(sessionManager, raw) },
            onValidateExternalCode = { enteredCode ->
                val isPropertyCode = voucherOptions?.accommodationVouchers?.any {
                    it.code.equals(enteredCode, ignoreCase = true)
                } == true
                if (isPropertyCode) {
                    "Mã '$enteredCode' thuộc ${propertyVoucherLabel(resolvedPropertyType)}, vui lòng nhập ở mục phía trên."
                } else {
                    runCatching { api.checkVoucher(enteredCode, roomId, baseTotal) }
                        .map { res ->
                            res.errorMsg ?: "Mã '$enteredCode' không phải TravelMate Voucher hợp lệ."
                        }
                        .getOrElse { ApiClient.extractErrorMessage(it, "Không thể kiểm tra mã voucher.") }
                }
            },
            onDismiss = { voucherSheetTarget = null },
            onConfirm = { chosen ->
                selectedSystemVoucherCode = chosen
                voucherSheetTarget = null
            }
        )
    }
    }
}

@Composable
private fun DatePickerFieldBox(
    label: String,
    date: LocalDate,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 12.sp, color = TmMuted, fontWeight = FontWeight.Medium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(1.2.dp, Color(0xFFCBD5E1), RoundedCornerShape(12.dp))
                .background(Color(0xFFF8FAFC))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    formatDateShortVn(date),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TmSlate
                )
                Text(
                    vietnameseWeekdayLabel(date),
                    fontSize = 11.sp,
                    color = TmBlue,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClick)
                    .padding(4.dp)
            ) {
                CalendarGridIcon(tint = TmSlate)
            }
        }
    }
}

@Composable
private fun VoucherSelectorRowCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    selectedCode: String?,
    discountAmount: Long,
    availableCount: Int,
    onClick: () -> Unit
) {
    val hasDiscount = !selectedCode.isNullOrBlank() && discountAmount > 0L
    val badgeText = when {
        hasDiscount -> formatDiscountTicketText(discountAmount)
        availableCount > 0 -> "Chọn ($availableCount)"
        else -> "Chọn mã"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = TmSlate
                    )
                    if (!selectedCode.isNullOrBlank()) {
                        Text(
                            "Đang áp dụng: $selectedCode",
                            fontSize = 11.sp,
                            color = TmGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VoucherTicketBadge(text = badgeText, active = hasDiscount)
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = TmMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun BookingStepperRow(
    title: String,
    subtitle: String?,
    value: Int,
    min: Int,
    max: Int,
    onDec: () -> Unit,
    onInc: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TmSlate)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, fontSize = 11.5.sp, color = TmMuted)
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onDec,
                enabled = value > min,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Giảm", modifier = Modifier.size(18.dp))
            }
            Text(
                "$value",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TmSlate,
                modifier = Modifier.width(24.dp)
            )
            IconButton(
                onClick = onInc,
                enabled = value < max,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tăng", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun BookingSummaryRow(
    label: String,
    value: String,
    labelColor: Color = TmSlate,
    valueColor: Color = TmSlate,
    fontSize: androidx.compose.ui.unit.TextUnit = 13.sp,
    valueSize: androidx.compose.ui.unit.TextUnit = fontSize,
    labelWeight: FontWeight = FontWeight.Normal,
    valueWeight: FontWeight = FontWeight.SemiBold
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = labelColor,
            fontSize = fontSize,
            fontWeight = labelWeight,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = valueSize,
            fontWeight = valueWeight,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false
        )
    }
}
