package com.travelmate.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.ForgotPasswordRequest
import com.travelmate.android.data.model.LoginRequest
import com.travelmate.android.data.model.RegisterRequest
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.ServerConfigDialog
import com.travelmate.android.ui.components.TravelMateLogo
import com.travelmate.android.ui.components.WorkspaceModal
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmYellow
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onLoginSuccess: () -> Unit,
    onSkip: () -> Unit,
    onServerChanged: () -> Unit
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Login, 1 = Register
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("user@travelmate.vn") }
    var password by remember { mutableStateOf("user123") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TravelMateLogo()
            IconButton(onClick = { showServerDialog = true }) {
                Icon(Icons.Default.Settings, contentDescription = "Cài đặt Server")
            }
        }

        Spacer(Modifier.height(12.dp))

        // Hero card giống lp-img trong auth.css
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(20.dp))
        ) {
            AsyncImage(
                model = ApiClient.resolveImageUrl(sessionManager, "/assets/images/MienBac/MB_HN.jpg"),
                contentDescription = "TravelMate Hero",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x330F1E46), Color(0xE60A1637))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(18.dp)
            ) {
                Text(
                    "✦ NỀN TẢNG BOOKING #1 VIỆT NAM",
                    color = TmYellow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Chào mừng trở lại với TravelMate",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "Hơn 500+ khách sạn, villa & homestay uy tín",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                TabRow(selectedTabIndex = mode) {
                    Tab(selected = mode == 0, onClick = { mode = 0; error = null }, text = { Text("Đăng nhập") })
                    Tab(selected = mode == 1, onClick = { mode = 1; error = null }, text = { Text("Đăng ký") })
                }

                Spacer(Modifier.height(16.dp))

                if (mode == 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { firstName = it },
                            label = { Text("Họ") },
                            leadingIcon = { Icon(Icons.Default.Person, null) },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = lastName,
                            onValueChange = { lastName = it },
                            label = { Text("Tên") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Số điện thoại") },
                        leadingIcon = { Icon(Icons.Default.Phone, null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    leadingIcon = { Icon(Icons.Default.Email, null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Mật khẩu") },
                    leadingIcon = { Icon(Icons.Default.Lock, null) },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                if (mode == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showForgotDialog = true }) {
                            Text("Quên mật khẩu?", fontSize = 12.sp)
                        }
                    }
                }

                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                }

                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        scope.launch {
                            loading = true
                            error = null
                            try {
                                val res = if (mode == 0) {
                                    api.login(LoginRequest(email.trim(), password))
                                } else {
                                    api.register(RegisterRequest(firstName.trim(), lastName.trim(), email.trim(), phone.trim(), password))
                                }
                                if (res.success && res.data != null) {
                                    val role = res.data.user.role.uppercase()
                                    if (role == "PARTNER") {
                                        sessionManager.clearAuth()
                                        error = "Tài khoản này là Đối tác (Partner). Vui lòng mở app TravelMate Partner để quản lý cơ sở & doanh thu."
                                    } else if (role == "ADMIN") {
                                        sessionManager.clearAuth()
                                        error = "Tài khoản Admin vui lòng sử dụng cổng quản trị Web."
                                    } else {
                                        sessionManager.saveSession(res.data.token, res.data.user)
                                        onLoginSuccess()
                                    }
                                } else {
                                    error = res.message ?: "Thao tác thất bại"
                                }
                            } catch (e: Exception) {
                                error = "Không kết nối được ${sessionManager.getServerUrl()}: ${e.message}"
                            } finally {
                                loading = false
                            }
                        }
                    },
                    enabled = !loading,
                    colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(
                        when {
                            loading -> "Đang xử lý..."
                            mode == 0 -> "Đăng nhập"
                            else -> "Tạo tài khoản"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }

                TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
                    Text("Khám phá ngay không cần đăng nhập")
                }
            }
        }
    }

    ServerConfigDialog(
        visible = showServerDialog,
        sessionManager = sessionManager,
        onDismiss = { showServerDialog = false },
        onSaved = {
            showServerDialog = false
            onServerChanged()
        }
    )

    run {
        var resetEmail by remember(showForgotDialog) { mutableStateOf(email) }
        var resetResult by remember(showForgotDialog) { mutableStateOf<String?>(null) }
        WorkspaceModal(
            visible = showForgotDialog,
            title = "Khôi phục mật khẩu",
            subtitle = "Nhập email đã đăng ký để nhận hướng dẫn đặt lại",
            headerIcon = {
                Icon(Icons.Default.Lock, contentDescription = null, tint = TmBlue)
            },
            closeOnOutsideClick = false,
            onDismissRequest = { showForgotDialog = false },
            footer = {
                TextButton(onClick = { showForgotDialog = false }) { Text("Đóng") }
                Button(onClick = {
                    scope.launch {
                        runCatching { api.forgotPassword(ForgotPasswordRequest(resetEmail.trim())) }
                            .onSuccess { resetResult = it.message ?: "Đã gửi hướng dẫn khôi phục." }
                            .onFailure { resetResult = it.message }
                    }
                }) { Text("Gửi yêu cầu") }
            }
        ) {
            OutlinedTextField(
                value = resetEmail,
                onValueChange = { resetEmail = it },
                label = { Text("Email đã đăng ký") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            resetResult?.let { Text(it, fontSize = 13.sp, color = TmBlue) }
        }
    }
}
