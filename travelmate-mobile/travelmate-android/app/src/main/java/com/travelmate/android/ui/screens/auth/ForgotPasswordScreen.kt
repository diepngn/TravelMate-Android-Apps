package com.travelmate.android.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.model.ForgotPasswordRequest
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.account.AccountTopBar
import com.travelmate.android.ui.components.auth.AuthLoadingButton
import com.travelmate.android.ui.components.auth.AuthPolicy
import com.travelmate.android.ui.components.auth.AuthSubmitState
import com.travelmate.android.ui.components.auth.AuthTextField
import com.travelmate.android.ui.components.auth.rememberReducedMotionEnabled
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmSuccess
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ForgotPasswordScreen(
    api: TravelMateApi,
    initialEmail: String = "",
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val reducedMotion = rememberReducedMotionEnabled()

    var emailInput by rememberSaveable { mutableStateOf(initialEmail) }
    var submittedOnce by rememberSaveable { mutableStateOf(false) }
    var submitState by remember { mutableStateOf(AuthSubmitState.IDLE) }
    var feedbackMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var feedbackSuccess by rememberSaveable { mutableStateOf(false) }
    var cooldownSeconds by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000)
            cooldownSeconds--
        }
    }

    val emailError = if (submittedOnce) AuthPolicy.validateEmail(emailInput) else null

    fun submitRequest() {
        if (submitState != AuthSubmitState.IDLE || cooldownSeconds > 0) return
        submittedOnce = true
        feedbackMessage = null
        val err = AuthPolicy.validateEmail(emailInput)
        if (err != null) return

        keyboardController?.hide()
        scope.launch {
            submitState = AuthSubmitState.LOADING
            runCatching { api.forgotPassword(ForgotPasswordRequest(emailInput.trim())) }
                .onSuccess { res ->
                    val status = res.data?.get("deliveryStatus")
                    val (msg, isOk) = AuthPolicy.formatForgotPasswordNotice(status, res.message)
                    feedbackMessage = msg
                    feedbackSuccess = res.success && isOk
                    if (feedbackSuccess) {
                        cooldownSeconds = AuthPolicy.FORGOT_PASSWORD_COOLDOWN_SECONDS
                    }
                    submitState = AuthSubmitState.IDLE
                }
                .onFailure { ex ->
                    feedbackMessage = AuthPolicy.sanitizeAuthError(
                        ApiClient.extractErrorMessage(ex),
                        "Không thể gửi yêu cầu khôi phục mật khẩu lúc này. Vui lòng thử lại."
                    )
                    feedbackSuccess = false
                    submitState = AuthSubmitState.IDLE
                }
        }
    }

    ForgotPasswordContent(
        emailInput = emailInput,
        emailError = emailError,
        submitState = submitState,
        cooldownSeconds = cooldownSeconds,
        feedbackMessage = feedbackMessage,
        feedbackSuccess = feedbackSuccess,
        reducedMotion = reducedMotion,
        onEmailChange = {
            emailInput = it
            feedbackMessage = null
        },
        onSubmit = ::submitRequest,
        onBack = onBack
    )
}

@Composable
fun ForgotPasswordContent(
    emailInput: String,
    emailError: String?,
    submitState: AuthSubmitState,
    cooldownSeconds: Int,
    feedbackMessage: String?,
    feedbackSuccess: Boolean,
    reducedMotion: Boolean,
    onEmailChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = TmPageBg,
        topBar = { AccountTopBar(title = "Quên mật khẩu?", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.dp, TmBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(TmIceBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockReset,
                            contentDescription = null,
                            tint = TmHeroBlue,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Text(
                        text = "Khôi phục quyền truy cập",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmTextPrimary
                    )

                    Text(
                        text = "Nhập email đã đăng ký tài khoản TravelMate. Hệ thống sử dụng liên kết đặt lại mật khẩu gửi qua email (không cấp mã OTP trong ứng dụng).",
                        fontSize = 13.5.sp,
                        color = TmMuted,
                        lineHeight = 20.sp
                    )

                    AuthTextField(
                        value = emailInput,
                        onValueChange = onEmailChange,
                        label = "Email đã đăng ký",
                        placeholder = "nhap@email.com",
                        leadingIcon = Icons.Default.Email,
                        errorText = emailError,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                        enabled = submitState == AuthSubmitState.IDLE
                    )

                    if (!feedbackMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (feedbackSuccess) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
                            border = BorderStroke(
                                1.dp,
                                if (feedbackSuccess) Color(0xFFA7F3D0) else Color(0xFFFECACA)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (feedbackSuccess) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = TmSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = feedbackMessage,
                                    color = if (feedbackSuccess) TmTextPrimary else TmError,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(2.dp))

                    val buttonLabel = if (cooldownSeconds > 0) {
                        "Gửi lại sau ${cooldownSeconds}s"
                    } else {
                        "Gửi yêu cầu"
                    }

                    AuthLoadingButton(
                        text = buttonLabel,
                        submitState = submitState,
                        reducedMotion = reducedMotion,
                        enabled = cooldownSeconds == 0,
                        onClick = onSubmit
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ForgotPasswordPreview() {
    TravelMateTheme {
        ForgotPasswordContent(
            emailInput = "khach@travelmate.vn",
            emailError = null,
            submitState = AuthSubmitState.IDLE,
            cooldownSeconds = 0,
            feedbackMessage = null,
            feedbackSuccess = false,
            reducedMotion = true,
            onEmailChange = {},
            onSubmit = {},
            onBack = {}
        )
    }
}
