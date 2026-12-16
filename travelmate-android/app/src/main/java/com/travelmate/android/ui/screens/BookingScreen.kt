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
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Phone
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.BookingVoucherOptionsResponse
import com.travelmate.android.data.model.CreateBookingRequest
import com.travelmate.android.data.model.StackedVoucherCheckResult
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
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
    onLaunchVnpay: ((paymentUrl: String, txnRef: String, bookingId: Long) -> Unit)? = null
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

    val nights = maxOf(1L, ChronoUnit.DAYS.between(checkInDate, checkOutDate))
    val baseTotal = (pricePerNight * nights).toLong()

    val resolvedPropertyType = voucherOptions?.propertyType ?: accommodationPropertyType
    val resolvedAccommodationName = voucherOptions?.accommodationName?.takeIf { it.isNotBlank() }
        ?: accommodationName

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
    val totalDiscount = partnerDiscount + systemDiscount
    val finalTotal = if (stackedCheck?.valid == true && (selectedPartnerVoucherCode != null || selectedSystemVoucherCode != null)) {
        stackedCheck?.newTotal ?: maxOf(0L, baseTotal - totalDiscount)
    } else {
        maxOf(0L, baseTotal - totalDiscount)
    }
    val depositAllowed = stackedCheck?.depositAllowed ?: (selectedPartnerOption?.depositAllowed ?: true)
    val depositBlockMessage = stackedCheck?.depositBlockMessage
        ?: if (selectedPartnerOption?.depositAllowed == false) selectedPartnerOption.depositBlockMessage else null

    val depositAmount = if (stackedCheck?.valid == true) {
        stackedCheck?.newDeposit ?: minOf(finalTotal, (baseTotal * 0.3).toLong())
    } else {
        minOf(finalTotal, (baseTotal * 0.3).toLong())
    }
    val payNow = if (paymentOption == "DEPOSIT_30") depositAmount else finalTotal
    val remainingOnsite = maxOf(0L, finalTotal - payNow)

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Xác nhận đặt phòng", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                        }
                    }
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

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tiền phòng:", color = TmMuted, fontSize = 13.sp)
                        Text(formatVnd(baseTotal.toDouble()), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    if (partnerDiscount > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${propertyVoucherLabel(resolvedPropertyType)}:", color = TmMuted, fontSize = 13.sp)
                            Text("-${formatVnd(partnerDiscount.toDouble())}", color = TmGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    if (systemDiscount > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("TravelMate Voucher:", color = TmMuted, fontSize = 13.sp)
                            Text("-${formatVnd(systemDiscount.toDouble())}", color = TmGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tổng đơn:", fontWeight = FontWeight.SemiBold)
                        Text(formatVnd(finalTotal.toDouble()), fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Thanh toán ngay:", fontWeight = FontWeight.Bold)
                        Text(formatVnd(payNow.toDouble()), fontWeight = FontWeight.ExtraBold, color = TmOrange, fontSize = 17.sp)
                    }
                    if (paymentOption == "DEPOSIT_30" && remainingOnsite > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Thanh toán sau:", color = TmMuted, fontSize = 12.sp)
                            Text(formatVnd(remainingOnsite.toDouble()), color = TmMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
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
                                    adults = 2,
                                    children = 0,
                                    roomQuantity = 1,
                                    paymentOption = paymentOption,
                                    customerName = finalCustomerName,
                                    customerPhone = finalCustomerPhone,
                                    customerEmail = finalCustomerEmail,
                                    voucherCode = selectedSystemVoucherCode,
                                    partnerVoucherCode = selectedPartnerVoucherCode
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
                            }
                        } catch (e: Exception) {
                            error = ApiClient.extractErrorMessage(e, "Lỗi kết nối máy chủ")
                        } finally {
                            loading = false
                        }
                    }
                },
                enabled = !loading,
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
