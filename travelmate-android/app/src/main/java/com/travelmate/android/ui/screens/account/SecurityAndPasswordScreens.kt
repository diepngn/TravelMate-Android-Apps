package com.travelmate.android.ui.screens.account

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.travelmate.android.data.model.ChangePasswordRequest
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.account.AccountMenuGroup
import com.travelmate.android.ui.components.account.AccountMenuItem
import com.travelmate.android.ui.components.account.AccountPolicy
import com.travelmate.android.ui.components.account.AccountTopBar
import com.travelmate.android.ui.components.account.parseApiErrorMessage
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.launch

@Composable
fun SecurityScreen(
    onOpenChangePassword: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = TmPageBg,
        topBar = { AccountTopBar(title = "Bảo mật", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(14.dp),
                color = TmIceBlue,
                border = BorderStroke(1.dp, Color(0xFFBFDBFE))
            ) {
                Text(
                    text = "Mật khẩu được mã hóa an toàn bằng BCrypt. Khi đổi mật khẩu thành công, các phiên đăng nhập cũ sẽ tự động hết hiệu lực.",
                    color = TmNavy,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }

            AccountMenuGroup {
                AccountMenuItem(
                    icon = Icons.Default.Lock,
                    title = "Đổi mật khẩu",
                    onClick = onOpenChangePassword,
                    showDivider = false
                )
            }
        }
    }
}

@Composable
fun ChangePasswordScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onPasswordChanged: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showCurrent by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var submittedOnce by remember { mutableStateOf(false) }
    var serverCurrentError by remember { mutableStateOf<String?>(null) }
    var serverBannerError by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    val validation = remember(currentPassword, newPassword, confirmPassword, submittedOnce, serverCurrentError) {
        if (!submittedOnce) {
            AccountPolicy.validateChangePassword(currentPassword, newPassword, confirmPassword)
                .copy(
                    currentError = serverCurrentError,
                    newError = null,
                    confirmError = null
                )
        } else {
            val base = AccountPolicy.validateChangePassword(currentPassword, newPassword, confirmPassword)
            base.copy(currentError = serverCurrentError ?: base.currentError)
        }
    }

    ChangePasswordContent(
        currentPassword = currentPassword,
        newPassword = newPassword,
        confirmPassword = confirmPassword,
        showCurrent = showCurrent,
        showNew = showNew,
        showConfirm = showConfirm,
        currentError = validation.currentError,
        newError = validation.newError,
        confirmError = validation.confirmError,
        bannerError = serverBannerError,
        submitting = submitting,
        snackbarHostState = snackbarHostState,
        onCurrentChange = {
            currentPassword = it
            serverCurrentError = null
            serverBannerError = null
        },
        onNewChange = {
            newPassword = it
            serverBannerError = null
        },
        onConfirmChange = {
            confirmPassword = it
            serverBannerError = null
        },
        onToggleCurrentVisibility = { showCurrent = !showCurrent },
        onToggleNewVisibility = { showNew = !showNew },
        onToggleConfirmVisibility = { showConfirm = !showConfirm },
        onSubmit = {
            if (submitting) return@ChangePasswordContent
            submittedOnce = true
            serverCurrentError = null
            serverBannerError = null

            val check = AccountPolicy.validateChangePassword(currentPassword, newPassword, confirmPassword)
            if (!check.isValid) return@ChangePasswordContent

            scope.launch {
                submitting = true
                runCatching {
                    api.changePassword(
                        ChangePasswordRequest(
                            currentPassword = currentPassword,
                            newPassword = newPassword,
                            confirmPassword = confirmPassword
                        )
                    )
                }.onSuccess { res ->
                    if (res.success && res.data != null) {
                        sessionManager.saveSession(res.data.token, res.data.user)
                        Toast.makeText(context, "Đổi mật khẩu thành công", Toast.LENGTH_SHORT).show()
                        onPasswordChanged()
                    } else {
                        val msg = res.message ?: "Không thể đổi mật khẩu."
                        if (msg.contains("hiện tại", ignoreCase = true)) {
                            serverCurrentError = msg
                        } else {
                            serverBannerError = msg
                        }
                    }
                }.onFailure { ex ->
                    val msg = parseApiErrorMessage(ex, "Không thể đổi mật khẩu.")
                    if (msg.contains("hiện tại", ignoreCase = true)) {
                        serverCurrentError = msg
                    } else {
                        serverBannerError = msg
                    }
                }
                submitting = false
            }
        },
        onBack = onBack
    )
}

@Composable
fun ChangePasswordContent(
    currentPassword: String,
    newPassword: String,
    confirmPassword: String,
    showCurrent: Boolean,
    showNew: Boolean,
    showConfirm: Boolean,
    currentError: String?,
    newError: String?,
    confirmError: String?,
    bannerError: String?,
    submitting: Boolean,
    snackbarHostState: SnackbarHostState,
    onCurrentChange: (String) -> Unit,
    onNewChange: (String) -> Unit,
    onConfirmChange: (String) -> Unit,
    onToggleCurrentVisibility: () -> Unit,
    onToggleNewVisibility: () -> Unit,
    onToggleConfirmVisibility: () -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = TmPageBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { AccountTopBar(title = "Đổi mật khẩu", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PasswordFieldBlock(
                label = "Mật khẩu hiện tại",
                value = currentPassword,
                onValueChange = onCurrentChange,
                visible = showCurrent,
                onToggleVisibility = onToggleCurrentVisibility,
                errorText = currentError
            )

            PasswordFieldBlock(
                label = "Mật khẩu mới",
                value = newPassword,
                onValueChange = onNewChange,
                visible = showNew,
                onToggleVisibility = onToggleNewVisibility,
                errorText = newError
            )

            PasswordFieldBlock(
                label = "Xác nhận mật khẩu mới",
                value = confirmPassword,
                onValueChange = onConfirmChange,
                visible = showConfirm,
                onToggleVisibility = onToggleConfirmVisibility,
                errorText = confirmError
            )

            Text(
                text = "Tối thiểu 8 ký tự, bao gồm cả chữ cái và chữ số.",
                color = TmMuted,
                fontSize = 12.5.sp
            )

            if (!bannerError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bannerError,
                        color = TmError,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onSubmit,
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
                        text = "Đổi mật khẩu",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PasswordFieldBlock(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    errorText: String?
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = TmTextPrimary
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text("Nhập mật khẩu", color = TmMuted) },
            singleLine = true,
            isError = errorText != null,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = TmMuted
                )
            },
            trailingIcon = {
                IconButton(
                    onClick = onToggleVisibility,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (visible) "Ẩn mật khẩu" else "Hiện mật khẩu",
                        tint = TmMuted
                    )
                }
            },
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
        )
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                color = TmError,
                fontSize = 12.5.sp
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ChangePasswordPreview() {
    TravelMateTheme {
        ChangePasswordContent(
            currentPassword = "",
            newPassword = "",
            confirmPassword = "",
            showCurrent = false,
            showNew = false,
            showConfirm = false,
            currentError = null,
            newError = null,
            confirmError = null,
            bannerError = null,
            submitting = false,
            snackbarHostState = remember { SnackbarHostState() },
            onCurrentChange = {},
            onNewChange = {},
            onConfirmChange = {},
            onToggleCurrentVisibility = {},
            onToggleNewVisibility = {},
            onToggleConfirmVisibility = {},
            onSubmit = {},
            onBack = {}
        )
    }
}
