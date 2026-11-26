package com.travelmate.android.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.travelmate.android.data.model.CreateBookingRequest
import com.travelmate.android.data.model.VoucherCheckResult
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.formatVnd
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmGreen
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmOrange
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingScreen(
    roomId: Long,
    roomName: String,
    accommodationName: String,
    pricePerNight: Double,
    initialCheckIn: String,
    initialCheckOut: String,
    api: TravelMateApi,
    sessionManager: SessionManager,
    onBack: () -> Unit,
    onBooked: () -> Unit
) {
    val user = sessionManager.getUser()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var checkIn by remember { mutableStateOf(initialCheckIn.ifBlank { LocalDate.now().plusDays(1).toString() }) }
    var checkOut by remember { mutableStateOf(initialCheckOut.ifBlank { LocalDate.now().plusDays(2).toString() }) }
    var customerName by remember { mutableStateOf(user?.fullName ?: "") }
    var customerPhone by remember { mutableStateOf(user?.phone ?: "") }
    var customerEmail by remember { mutableStateOf(user?.email ?: "") }
    var voucherCode by remember { mutableStateOf("") }
    var voucherCheck by remember { mutableStateOf<VoucherCheckResult?>(null) }
    var paymentOption by remember { mutableStateOf("DEPOSIT_30") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    val nights = runCatching {
        maxOf(1L, ChronoUnit.DAYS.between(LocalDate.parse(checkIn), LocalDate.parse(checkOut)))
    }.getOrDefault(1L)
    val baseTotal = (pricePerNight * nights).toLong()
    val discount = if (voucherCheck?.valid == true) voucherCheck?.discountAmount ?: 0L else 0L
    val finalTotal = maxOf(0L, baseTotal - discount)
    val depositAmount = minOf(finalTotal, (baseTotal * 0.3).toLong())
    val payNow = if (paymentOption == "DEPOSIT_30") depositAmount else finalTotal

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Xác nhận đặt phòng") },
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
                .background(Color(0xFFF8FAFC))
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(accommodationName, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    Text(roomName, color = TmBlue, fontWeight = FontWeight.Bold)
                    Text("${formatVnd(pricePerNight)} / đêm • $nights đêm", color = TmMuted, fontSize = 13.sp)
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Thông tin khách nhận phòng", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = checkIn, onValueChange = { checkIn = it }, label = { Text("Check-in") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = checkOut, onValueChange = { checkOut = it }, label = { Text("Check-out") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = customerName, onValueChange = { customerName = it }, label = { Text("Họ tên") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = customerPhone, onValueChange = { customerPhone = it }, label = { Text("Số điện thoại") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = customerEmail, onValueChange = { customerEmail = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mã giảm giá", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = voucherCode,
                            onValueChange = { voucherCode = it },
                            placeholder = { Text("VD: SUMMER10, WELCOME50") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedButton(onClick = {
                            val cleanCode = voucherCode.trim().uppercase()
                            if (cleanCode.isEmpty()) {
                                voucherCheck = VoucherCheckResult(false, errorMsg = "Vui lòng nhập hoặc chọn mã voucher bên dưới.")
                                return@OutlinedButton
                            }
                            scope.launch {
                                runCatching {
                                    api.checkVoucher(cleanCode, roomId, baseTotal)
                                }.onSuccess { voucherCheck = it }
                                    .onFailure { voucherCheck = VoucherCheckResult(false, errorMsg = it.message) }
                            }
                        }) { Text("Kiểm tra") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SUMMER10", "WELCOME50", "TRAVEL15").forEach { code ->
                            FilterChip(
                                selected = voucherCode.equals(code, ignoreCase = true),
                                onClick = { voucherCode = code },
                                label = { Text(code, fontSize = 11.sp) }
                            )
                        }
                    }
                    voucherCheck?.let { vc ->
                        Text(
                            if (vc.valid) (vc.discountDesc ?: "Áp dụng thành công") else (vc.errorMsg ?: "Mã không hợp lệ"),
                            color = if (vc.valid) TmGreen else MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Hình thức thanh toán", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = paymentOption == "DEPOSIT_30",
                            onClick = { paymentOption = "DEPOSIT_30" },
                            label = { Text("Đặt cọc 30%") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TmBlue, selectedLabelColor = Color.White)
                        )
                        FilterChip(
                            selected = paymentOption == "FULL_PAYMENT",
                            onClick = { paymentOption = "FULL_PAYMENT" },
                            label = { Text("Thanh toán 100%") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TmBlue, selectedLabelColor = Color.White)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tổng đơn:")
                        Text(formatVnd(finalTotal.toDouble()), fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Thanh toán ngay:", fontWeight = FontWeight.Bold)
                        Text(formatVnd(payNow.toDouble()), fontWeight = FontWeight.ExtraBold, color = TmOrange, fontSize = 17.sp)
                    }
                }
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    scope.launch {
                        loading = true
                        error = null
                        try {
                            val res = api.createBooking(
                                CreateBookingRequest(
                                    roomId = roomId,
                                    checkIn = checkIn.trim(),
                                    checkOut = checkOut.trim(),
                                    adults = 2,
                                    children = 0,
                                    roomQuantity = 1,
                                    paymentOption = paymentOption,
                                    customerName = customerName.trim(),
                                    customerPhone = customerPhone.trim(),
                                    customerEmail = customerEmail.trim(),
                                    voucherCode = if (voucherCheck?.valid == true) voucherCode.trim().uppercase() else null
                                )
                            )
                            if (res.success && res.data != null) {
                                val vnpayUrl = res.data.vnpayUrl
                                if (!vnpayUrl.isNullOrBlank()) {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(vnpayUrl)))
                                }
                                onBooked()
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
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(if (loading) "Đang tạo đơn..." else "Xác nhận & Thanh toán", fontWeight = FontWeight.Bold)
            }
        }
    }
}
