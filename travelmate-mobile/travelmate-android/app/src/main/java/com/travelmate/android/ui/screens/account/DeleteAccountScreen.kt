package com.travelmate.android.ui.screens.account

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.DeleteAccountEligibilityDto
import com.travelmate.android.data.model.DeleteAccountRequest
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.account.AccountTopBar
import com.travelmate.android.ui.components.account.parseApiErrorMessage
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.launch

private val deleteAccountConditions = listOf(
    "Tôi hiểu yêu cầu xóa tài khoản sẽ bị từ chối nếu còn đơn đặt phòng, đơn Tour đang hoạt động hoặc giao dịch thanh toán, hoàn tiền chưa hoàn tất.",
    "Tôi hiểu toàn bộ sở thích du lịch, ảnh đại diện và các phiên đăng nhập hiện tại trên TravelMate sẽ bị xóa hoặc thu hồi vĩnh viễn.",
    "Tôi hiểu thông tin định danh cá nhân sẽ được ẩn danh và tôi không thể đăng nhập lại bằng tài khoản đã xóa.",
    "Tôi hiểu các chứng từ giao dịch và đối soát Partner đã phát sinh trước đây vẫn được hệ thống lưu giữ theo quy định nghiệp vụ.",
    "Tôi đồng ý và xác nhận xóa vĩnh viễn tài khoản TravelMate này."
)

@Composable
fun DeleteAccountScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onOpenSupport: () -> Unit,
    onAccountDeleted: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var eligibility by remember { mutableStateOf<DeleteAccountEligibilityDto?>(null) }

    val checkedStates = remember {
        mutableStateListOf(false, false, false, false, false)
    }

    var showPasswordDialog by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var showPasswordText by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }

    fun loadEligibility() {
        scope.launch {
            loading = true
            loadError = null
            runCatching { api.getDeleteEligibility() }
                .onSuccess { res ->
                    if (res.success && res.data != null) {
                        eligibility = res.data
                    } else {
                        loadError = res.message ?: "Không thể kiểm tra điều kiện xóa tài khoản."
                    }
                }
                .onFailure { ex ->
                    loadError = parseApiErrorMessage(ex, "Không thể kiểm tra điều kiện xóa tài khoản.")
                }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadEligibility()
    }

    DeleteAccountContent(
        loading = loading,
        loadError = loadError,
        eligibility = eligibility,
        checkedStates = checkedStates,
        onToggleCondition = { index ->
            checkedStates[index] = !checkedStates[index]
        },
        onRetry = ::loadEligibility,
        onOpenSupport = onOpenSupport,
        onRequestDelete = {
            passwordInput = ""
            deleteError = null
            showPasswordText = false
            showPasswordDialog = true
        },
        onBack = onBack
    )

    if (showPasswordDialog) {
        AlertDialog(
            onDismissRequest = { if (!deleting) showPasswordDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Xác nhận mật khẩu",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmTextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Nhập mật khẩu hiện tại để hoàn tất xóa tài khoản. Thao tác này không thể hoàn tác.",
                        fontSize = 13.5.sp,
                        color = TmMuted,
                        lineHeight = 19.sp
                    )
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = {
                            passwordInput = it
                            deleteError = null
                        },
                        label = { Text("Mật khẩu hiện tại") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = TmMuted) },
                        trailingIcon = {
                            IconButton(
                                onClick = { showPasswordText = !showPasswordText },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showPasswordText) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPasswordText) "Ẩn mật khẩu" else "Hiện mật khẩu",
                                    tint = TmMuted
                                )
                            }
                        },
                        visualTransformation = if (showPasswordText) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!deleteError.isNullOrBlank()) {
                        Text(deleteError!!, color = TmError, fontSize = 12.5.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (deleting) return@Button
                        if (passwordInput.isEmpty()) {
                            deleteError = "Vui lòng nhập mật khẩu hiện tại."
                            return@Button
                        }
                        scope.launch {
                            deleting = true
                            deleteError = null
                            runCatching {
                                api.deleteAccount(
                                    DeleteAccountRequest(
                                        currentPassword = passwordInput,
                                        agreedAllConditions = checkedStates.all { it }
                                    )
                                )
                            }.onSuccess { res ->
                                if (res.success && res.data?.deleted == true) {
                                    showPasswordDialog = false
                                    sessionManager.clearAuth()
                                    Toast.makeText(
                                        context,
                                        "Tài khoản đã được xóa an toàn",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    onAccountDeleted()
                                } else {
                                    deleteError = res.message ?: "Không thể xóa tài khoản."
                                    loadEligibility()
                                }
                            }.onFailure { ex ->
                                deleteError = parseApiErrorMessage(ex, "Không thể xóa tài khoản.")
                                loadEligibility()
                            }
                            deleting = false
                        }
                    },
                    enabled = !deleting,
                    colors = ButtonDefaults.buttonColors(containerColor = TmError),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        if (deleting) "Đang xử lý..." else "Xác nhận xóa",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPasswordDialog = false },
                    enabled = !deleting,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Hủy", color = TmMuted)
                }
            }
        )
    }
}

@Composable
fun DeleteAccountContent(
    loading: Boolean,
    loadError: String?,
    eligibility: DeleteAccountEligibilityDto?,
    checkedStates: List<Boolean>,
    onToggleCondition: (Int) -> Unit,
    onRetry: () -> Unit,
    onOpenSupport: () -> Unit,
    onRequestDelete: () -> Unit,
    onBack: () -> Unit
) {
    val canDelete = eligibility?.canDelete == true
    val allChecked = checkedStates.all { it }
    val buttonEnabled = canDelete && allChecked

    Scaffold(
        containerColor = TmPageBg,
        topBar = { AccountTopBar(title = "Xóa tài khoản", onBack = onBack) }
    ) { innerPadding ->
        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TmHeroBlue)
                }
            }

            loadError != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(loadError, color = TmError, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Kiểm tra lại")
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Những điều quan trọng bạn nên biết",
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmTextPrimary
                    )
                    Text(
                        text = "Vui lòng đọc kỹ và xác nhận đầy đủ các điều kiện dưới đây trước khi xóa tài khoản TravelMate.",
                        fontSize = 14.sp,
                        color = TmMuted,
                        lineHeight = 20.sp
                    )

                    if (!canDelete && eligibility != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, Color(0xFFFECACA)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WarningAmber,
                                        contentDescription = null,
                                        tint = TmError,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Tài khoản hiện chưa đủ điều kiện xóa",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TmError
                                    )
                                }
                                eligibility.blockingReasons.forEach { reason ->
                                    Text(
                                        text = reason,
                                        fontSize = 13.5.sp,
                                        color = TmTextPrimary,
                                        lineHeight = 19.sp
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onOpenSupport,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, TmPrimaryButton),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.SupportAgent,
                                            contentDescription = null,
                                            tint = TmPrimaryButton,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Trung tâm hỗ trợ",
                                            color = TmPrimaryButton,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onRetry,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, TmBorder),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Kiểm tra lại", color = TmTextPrimary, fontSize = 13.sp)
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
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            deleteAccountConditions.forEachIndexed { index, condition ->
                                val checked = checkedStates.getOrElse(index) { false }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clickable(enabled = canDelete) { onToggleCondition(index) }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = if (canDelete) { _ -> onToggleCondition(index) } else null,
                                        enabled = canDelete,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = TmError,
                                            uncheckedColor = TmMuted
                                        )
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = condition,
                                        fontSize = 14.sp,
                                        color = if (canDelete) TmTextPrimary else TmMuted,
                                        lineHeight = 20.sp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(top = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Button(
                        onClick = onRequestDelete,
                        enabled = buttonEnabled,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TmError,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFFCBD5E1),
                            disabledContentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                    ) {
                        Text(
                            text = "Xóa tài khoản ngay bây giờ",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun DeleteAccountBlockedPreview() {
    TravelMateTheme {
        DeleteAccountContent(
            loading = false,
            loadError = null,
            eligibility = DeleteAccountEligibilityDto(
                canDelete = false,
                activeBookingsCount = 1,
                blockingReasons = listOf("Còn 1 đơn đặt phòng đang hoạt động hoặc chưa hoàn tất lưu trú.")
            ),
            checkedStates = listOf(false, false, false, false, false),
            onToggleCondition = {},
            onRetry = {},
            onOpenSupport = {},
            onRequestDelete = {},
            onBack = {}
        )
    }
}
