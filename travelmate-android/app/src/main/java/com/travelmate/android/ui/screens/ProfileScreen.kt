package com.travelmate.android.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.ContactRequest
import com.travelmate.android.data.model.UpdateProfileRequest
import com.travelmate.android.data.model.VoucherDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.ServerConfigDialog
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmGreen
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmYellow
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onOpenLogin: () -> Unit,
    onLoggedOut: () -> Unit,
    onServerChanged: () -> Unit
) {
    val user = sessionManager.getUser()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var fullName by remember(user?.id) { mutableStateOf(user?.fullName ?: "") }
    var phone by remember(user?.id) { mutableStateOf(user?.phone ?: "") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    var showServerDialog by remember { mutableStateOf(false) }
    var showVouchersDialog by remember { mutableStateOf(false) }
    var vouchers by remember { mutableStateOf<List<VoucherDto>>(emptyList()) }
    var showSupportDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Tài khoản & Tiện ích", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)

        if (user == null) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Bạn chưa đăng nhập", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Đăng nhập để đồng bộ đơn đặt phòng, đánh giá và hồ sơ với Web React.", color = TmMuted, fontSize = 13.sp)
                    Button(
                        onClick = onOpenLogin,
                        colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Đăng nhập / Đăng ký") }
                }
            }
        } else {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(56.dp).clip(CircleShape).background(TmBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!user.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ApiClient.resolveImageUrl(sessionManager, user.avatarUrl),
                                    contentDescription = user.fullName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    user.fullName.firstOrNull()?.uppercase() ?: "U",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 22.sp
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(user.fullName, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(user.email, color = TmMuted, fontSize = 13.sp)
                        }
                    }

                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Họ và tên") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Số điện thoại") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

                    statusMsg?.let { Text(it, color = TmGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

                    Button(
                        onClick = {
                            scope.launch {
                                runCatching { api.updateProfile(UpdateProfileRequest(fullName.trim(), phone.trim())) }
                                    .onSuccess { res ->
                                        res.data?.let { sessionManager.updateUser(it) }
                                        statusMsg = "Cập nhật hồ sơ thành công!"
                                    }
                                    .onFailure { statusMsg = it.message }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Lưu thông tin") }
                }
            }
        }

        // Quick menu cards
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showVouchersDialog = true
                            scope.launch {
                                runCatching { api.getVouchers() }.onSuccess { vouchers = it.data ?: emptyList() }
                            }
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ConfirmationNumber, null, tint = TmYellow)
                    Spacer(Modifier.width(12.dp))
                    Text("Kho Voucher TravelMate", fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { showSupportDialog = true }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.SupportAgent, null, tint = TmBlue)
                    Spacer(Modifier.width(12.dp))
                    Text("Liên hệ & Gửi yêu cầu hỗ trợ", fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { showServerDialog = true }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Settings, null, tint = TmMuted)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Cài đặt kết nối Backend", fontWeight = FontWeight.SemiBold)
                        Text(sessionManager.getServerUrl(), fontSize = 12.sp, color = TmMuted)
                    }
                }
            }
        }

        if (user != null) {
            OutlinedButton(
                onClick = {
                    sessionManager.clearAuth()
                    onLoggedOut()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Đăng xuất", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showServerDialog) {
        ServerConfigDialog(
            sessionManager = sessionManager,
            onDismiss = { showServerDialog = false },
            onSaved = {
                showServerDialog = false
                onServerChanged()
            }
        )
    }

    if (showVouchersDialog) {
        AlertDialog(
            onDismissRequest = { showVouchersDialog = false },
            title = { Text("Kho Voucher TravelMate") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(vouchers) { v ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(v.code, fontWeight = FontWeight.ExtraBold, color = TmBlue)
                                Text(v.name ?: "", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(v.description ?: "", fontSize = 12.sp, color = TmMuted)
                                TextButton(onClick = {
                                    clipboard.setText(AnnotatedString(v.code))
                                    Toast.makeText(context, "Đã copy ${v.code}", Toast.LENGTH_SHORT).show()
                                }) { Text("Copy mã") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVouchersDialog = false }) { Text("Đóng") }
            }
        )
    }

    if (showSupportDialog) {
        var name by remember { mutableStateOf(user?.fullName ?: "") }
        var email by remember { mutableStateOf(user?.email ?: "") }
        var subject by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var feedback by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showSupportDialog = false },
            title = { Text("Gửi hỗ trợ TravelMate") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Họ tên") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Tiêu đề") }, singleLine = true)
                    OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Nội dung") }, minLines = 3)
                    feedback?.let { Text(it, color = TmGreen, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        runCatching {
                            api.submitContact(
                                ContactRequest(name, email, user?.phone ?: "", "Hỗ trợ đặt phòng", subject, "Trung bình", content)
                            )
                        }.onSuccess {
                            feedback = "Gửi yêu cầu thành công!"
                            subject = ""
                            content = ""
                        }.onFailure { feedback = it.message }
                    }
                }) { Text("Gửi") }
            },
            dismissButton = {
                TextButton(onClick = { showSupportDialog = false }) { Text("Đóng") }
            }
        )
    }
}
