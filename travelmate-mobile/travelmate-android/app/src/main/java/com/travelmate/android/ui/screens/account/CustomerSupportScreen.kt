package com.travelmate.android.ui.screens.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.ContactRequest
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.account.AccountTopBar
import com.travelmate.android.ui.components.account.parseApiErrorMessage
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmSuccess
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.launch

data class SupportOrderRefOption(
    val code: String,
    val label: String
)

private val supportCategories = listOf(
    "Lưu trú",
    "Tour & Combo",
    "Thanh toán",
    "Tài khoản",
    "Khác"
)

private val supportPriorities = listOf(
    "Thấp",
    "Trung bình",
    "Cao"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerSupportScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val initialUser = remember { sessionManager.getUser() }
    var nameInput by remember { mutableStateOf(initialUser?.fullName.orEmpty()) }
    var emailInput by remember { mutableStateOf(initialUser?.email.orEmpty()) }
    var phoneInput by remember { mutableStateOf(initialUser?.phone.orEmpty()) }

    var selectedCategory by remember { mutableStateOf(supportCategories.first()) }
    var selectedPriority by remember { mutableStateOf("Trung bình") }
    var orderOptions by remember { mutableStateOf<List<SupportOrderRefOption>>(emptyList()) }
    var selectedOrderCode by remember { mutableStateOf<String?>(null) }

    var subjectInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var sentSuccess by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (sessionManager.getToken() != null) {
            runCatching { api.getMe() }.onSuccess { res ->
                if (res.success && res.data != null) {
                    sessionManager.updateUser(res.data)
                    if (nameInput.isBlank()) nameInput = res.data.fullName
                    if (emailInput.isBlank()) emailInput = res.data.email
                    if (phoneInput.isBlank()) phoneInput = res.data.phone.orEmpty()
                }
            }

            val refs = mutableListOf<SupportOrderRefOption>()
            runCatching { api.getMyTripOrders() }.onSuccess { res ->
                res.data.orEmpty().take(5).forEach { trip ->
                    val label = if (!trip.primaryTourName.isNullOrBlank()) {
                        "${trip.tripCode} (${trip.primaryTourName})"
                    } else {
                        trip.tripCode
                    }
                    refs += SupportOrderRefOption(trip.tripCode, label)
                }
            }
            runCatching { api.getMyBookings() }.onSuccess { res ->
                res.data.orEmpty().take(5).forEach { booking ->
                    val label = if (!booking.accommodationName.isNullOrBlank()) {
                        "${booking.bookingCode} (${booking.accommodationName})"
                    } else {
                        booking.bookingCode
                    }
                    refs += SupportOrderRefOption(booking.bookingCode, label)
                }
            }
            orderOptions = refs
        }
    }

    Scaffold(
        containerColor = TmPageBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { AccountTopBar(title = "Trung tâm hỗ trợ", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TmIceBlue,
                border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Yêu cầu được gửi trực tiếp đến hệ thống hỗ trợ chính thức của TravelMate và đồng bộ với Admin.",
                    color = TmNavy,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }

            if (sentSuccess) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFECFDF5),
                    border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = TmSuccess,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "Đã gửi yêu cầu hỗ trợ",
                            color = TmSuccess,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Bộ phận quản trị đã ghi nhận yêu cầu qua hệ thống TravelMate và sẽ phản hồi qua email tài khoản của bạn.",
                            color = TmTextPrimary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, TmBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Thông tin liên hệ",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmTextPrimary
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Họ và tên") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email nhận phản hồi") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Số điện thoại (tùy chọn)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Chủ đề cần hỗ trợ",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmTextPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    supportCategories.forEach { cat ->
                        val active = cat == selectedCategory
                        Surface(
                            onClick = { selectedCategory = cat },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) TmPrimaryButton else Color.White,
                            border = BorderStroke(1.dp, if (active) TmPrimaryButton else TmBorder),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = cat,
                                    color = if (active) Color.White else TmTextPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            if (orderOptions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Gắn mã đơn liên quan (tùy chọn)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmTextPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val noneSelected = selectedOrderCode == null
                        Surface(
                            onClick = { selectedOrderCode = null },
                            shape = RoundedCornerShape(12.dp),
                            color = if (noneSelected) TmIceBlue else Color.White,
                            border = BorderStroke(1.dp, if (noneSelected) TmPrimaryButton else TmBorder),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Không chọn đơn",
                                    color = if (noneSelected) TmNavy else TmMuted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        orderOptions.forEach { opt ->
                            val active = selectedOrderCode == opt.code
                            Surface(
                                onClick = { selectedOrderCode = opt.code },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) TmIceBlue else Color.White,
                                border = BorderStroke(1.dp, if (active) TmPrimaryButton else TmBorder),
                                modifier = Modifier.heightIn(min = 42.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = opt.label,
                                        color = if (active) TmNavy else TmTextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Mức độ ưu tiên",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmTextPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    supportPriorities.forEach { pri ->
                        val active = pri == selectedPriority
                        Surface(
                            onClick = { selectedPriority = pri },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) TmIceBlue else Color.White,
                            border = BorderStroke(1.dp, if (active) TmPrimaryButton else TmBorder),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = pri,
                                    color = if (active) TmNavy else TmTextPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, TmBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = subjectInput,
                        onValueChange = {
                            subjectInput = it
                            formError = null
                        },
                        label = { Text("Tiêu đề yêu cầu") },
                        placeholder = { Text("Ví dụ: Cần hỗ trợ xác nhận đơn đặt") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = {
                            messageInput = it
                            formError = null
                        },
                        label = { Text("Nội dung chi tiết") },
                        placeholder = { Text("Mô tả vấn đề bạn đang gặp phải...") },
                        minLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (!formError.isNullOrBlank()) {
                Text(formError!!, color = TmError, fontSize = 13.sp)
            }

            Button(
                onClick = {
                    if (submitting) return@Button
                    val trimmedName = nameInput.trim()
                    val trimmedEmail = emailInput.trim()
                    val trimmedSubject = subjectInput.trim()
                    val trimmedMessage = messageInput.trim()
                    when {
                        trimmedName.length < 2 -> {
                            formError = "Vui lòng nhập họ và tên hợp lệ."
                            return@Button
                        }
                        trimmedEmail.isBlank() || !trimmedEmail.contains("@") -> {
                            formError = "Vui lòng nhập email hợp lệ."
                            return@Button
                        }
                        trimmedSubject.length < 3 -> {
                            formError = "Vui lòng nhập tiêu đề tối thiểu 3 ký tự."
                            return@Button
                        }
                        trimmedMessage.length < 10 -> {
                            formError = "Vui lòng mô tả nội dung chi tiết tối thiểu 10 ký tự."
                            return@Button
                        }
                    }

                    val finalSubject = if (!selectedOrderCode.isNullOrBlank()) {
                        "[Mã đơn: $selectedOrderCode] $trimmedSubject"
                    } else {
                        trimmedSubject
                    }

                    scope.launch {
                        submitting = true
                        formError = null
                        sentSuccess = false
                        runCatching {
                            api.submitContact(
                                ContactRequest(
                                    name = trimmedName,
                                    email = trimmedEmail,
                                    phone = phoneInput.trim().ifBlank { null },
                                    category = selectedCategory,
                                    subject = finalSubject,
                                    priority = selectedPriority,
                                    message = trimmedMessage
                                )
                            )
                        }.onSuccess { res ->
                            if (res.success) {
                                sentSuccess = true
                                subjectInput = ""
                                messageInput = ""
                                snackbarHostState.showSnackbar("Đã gửi yêu cầu hỗ trợ thành công")
                            } else {
                                formError = res.message ?: "Không thể gửi yêu cầu hỗ trợ."
                            }
                        }.onFailure { ex ->
                            formError = parseApiErrorMessage(ex, "Không thể gửi yêu cầu hỗ trợ.")
                        }
                        submitting = false
                    }
                },
                enabled = !submitting,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TmPrimaryButton,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                if (submitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = "Gửi yêu cầu hỗ trợ",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun CustomerSupportPreview() {
    TravelMateTheme {
        Surface(color = TmPageBg) {
            AccountTopBar(title = "Trung tâm hỗ trợ", onBack = {})
        }
    }
}
