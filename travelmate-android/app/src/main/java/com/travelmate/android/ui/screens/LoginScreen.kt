package com.travelmate.android.ui.screens

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.GoogleLoginRequest
import com.travelmate.android.data.model.LoginRequest
import com.travelmate.android.data.model.RegisterRequest
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.auth.AuthHeroHeader
import com.travelmate.android.ui.components.auth.AuthMode
import com.travelmate.android.ui.components.auth.AuthModeSwitcher
import com.travelmate.android.ui.components.auth.AuthPolicy
import com.travelmate.android.ui.components.auth.AuthSubmitState
import com.travelmate.android.ui.components.auth.GoogleMobileAuthHelper
import com.travelmate.android.ui.components.auth.GoogleSignInExtractResult
import com.travelmate.android.ui.components.auth.LoginForm
import com.travelmate.android.ui.components.auth.LoginValidationResult
import com.travelmate.android.ui.components.auth.RegisterForm
import com.travelmate.android.ui.components.auth.RegisterValidationResult
import com.travelmate.android.ui.components.auth.rememberReducedMotionEnabled
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onLoginSuccess: () -> Unit,
    onSkip: () -> Unit,
    onOpenForgotPassword: (String) -> Unit = {},
    onOpenTerms: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    brandIntroReady: Boolean = true
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotionEnabled()

    var authModeName by rememberSaveable { mutableStateOf(AuthMode.LOGIN.name) }
    val authMode = remember(authModeName) {
        runCatching { AuthMode.valueOf(authModeName) }.getOrDefault(AuthMode.LOGIN)
    }
    var brandIntroPlayed by rememberSaveable { mutableStateOf(false) }

    // Trạng thái Đăng nhập (không điền sẵn thông tin demo)
    var loginEmail by rememberSaveable { mutableStateOf("") }
    var loginPassword by rememberSaveable { mutableStateOf("") }
    var loginPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var loginSubmittedOnce by rememberSaveable { mutableStateOf(false) }
    var loginServerError by rememberSaveable { mutableStateOf<String?>(null) }

    // Trạng thái Đăng ký (tách riêng mật khẩu với tab Đăng nhập; bảo lưu khi xem Điều khoản/xoay màn hình)
    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var registerPhone by rememberSaveable { mutableStateOf("") }
    var registerEmail by rememberSaveable { mutableStateOf("") }
    var registerPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var regPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var regConfirmVisible by rememberSaveable { mutableStateOf(false) }
    var agreedTerms by rememberSaveable { mutableStateOf(false) }
    var registerSubmittedOnce by rememberSaveable { mutableStateOf(false) }
    var registerServerError by rememberSaveable { mutableStateOf<String?>(null) }

    var submitState by remember { mutableStateOf(AuthSubmitState.IDLE) }
    var googleLoading by remember { mutableStateOf(false) }
    var googleServerClientId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(api) {
        runCatching { api.getGoogleAuthConfig() }.onSuccess { res ->
            if (res.success && res.data?.enabled == true && !res.data.serverClientId.isNullOrBlank()) {
                googleServerClientId = res.data.serverClientId
            }
        }
    }

    fun setGoogleAuthError(message: String) {
        if (authMode == AuthMode.REGISTER) {
            registerServerError = message
        } else {
            loginServerError = message
        }
    }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        when (val extracted = GoogleMobileAuthHelper.extractResult(context, activityResult.resultCode, activityResult.data)) {
            GoogleSignInExtractResult.Cancelled -> {
                googleLoading = false
            }
            is GoogleSignInExtractResult.Error -> {
                setGoogleAuthError(extracted.message)
                googleLoading = false
            }
            is GoogleSignInExtractResult.Success -> {
                scope.launch {
                    runCatching { api.googleLogin(GoogleLoginRequest(extracted.idToken, portal = "CUSTOMER")) }
                        .onSuccess { res ->
                            if (res.success && res.data != null) {
                                when (res.data.user.role.uppercase()) {
                                    "PARTNER" -> {
                                        sessionManager.clearAuth()
                                        setGoogleAuthError("Tài khoản Đối tác vui lòng sử dụng ứng dụng TravelMate Partner.")
                                        googleLoading = false
                                    }
                                    "ADMIN" -> {
                                        sessionManager.clearAuth()
                                        setGoogleAuthError("Tài khoản Quản trị vui lòng sử dụng cổng quản trị Web.")
                                        googleLoading = false
                                    }
                                    else -> {
                                        sessionManager.saveSession(res.data.token, res.data.user)
                                        googleLoading = false
                                        submitState = AuthSubmitState.SUCCESS
                                        if (!reducedMotion) delay(220)
                                        onLoginSuccess()
                                    }
                                }
                            } else {
                                setGoogleAuthError(AuthPolicy.sanitizeAuthError(res.message, "Đăng nhập Google không thành công."))
                                googleLoading = false
                            }
                        }
                        .onFailure { ex ->
                            setGoogleAuthError(AuthPolicy.sanitizeAuthError(ApiClient.extractErrorMessage(ex)))
                            googleLoading = false
                        }
                }
            }
        }
    }

    fun triggerGoogleSignIn() {
        if (googleLoading || !AuthPolicy.isActionClickable(submitState)) return
        loginServerError = null
        registerServerError = null
        scope.launch {
            googleLoading = true
            var resolvedClientId = googleServerClientId
            if (resolvedClientId.isNullOrBlank()) {
                val configResult = runCatching { api.getGoogleAuthConfig() }
                if (configResult.isFailure) {
                    setGoogleAuthError(
                        AuthPolicy.sanitizeAuthError(
                            ApiClient.extractErrorMessage(
                                configResult.exceptionOrNull() ?: IllegalStateException(),
                                "Không thể kết nối máy chủ TravelMate. Vui lòng kiểm tra kết nối mạng và thử lại."
                            )
                        )
                    )
                    googleLoading = false
                    return@launch
                }
                val res = configResult.getOrNull()
                val fetchedId = if (res?.success == true && res.data?.enabled == true) {
                    res.data.serverClientId?.trim()
                } else {
                    null
                }
                if (!fetchedId.isNullOrBlank()) {
                    googleServerClientId = fetchedId
                    resolvedClientId = fetchedId
                }
            }

            if (resolvedClientId.isNullOrBlank()) {
                setGoogleAuthError("Google Login chưa được bật cấu hình Client ID trên máy chủ.")
                googleLoading = false
                return@launch
            }

            GoogleMobileAuthHelper.requestSignInIntent(
                context = context,
                serverClientId = resolvedClientId,
                onReady = { intentSenderRequest ->
                    googleSignInLauncher.launch(intentSenderRequest)
                },
                onError = { errMsg ->
                    setGoogleAuthError(errMsg)
                    googleLoading = false
                }
            )
        }
    }

    val loginValidation = remember(loginEmail, loginPassword, loginSubmittedOnce) {
        if (loginSubmittedOnce) AuthPolicy.validateLogin(loginEmail, loginPassword)
        else LoginValidationResult()
    }
    val registerValidation = remember(
        firstName, lastName, registerPhone, registerEmail,
        registerPassword, confirmPassword, agreedTerms, registerSubmittedOnce
    ) {
        if (registerSubmittedOnce) {
            AuthPolicy.validateRegister(
                firstName = firstName,
                lastName = lastName,
                phone = registerPhone,
                email = registerEmail,
                password = registerPassword,
                confirmPassword = confirmPassword,
                agreedTerms = agreedTerms
            )
        } else {
            RegisterValidationResult()
        }
    }

    fun submitLogin() {
        if (!AuthPolicy.isActionClickable(submitState)) return
        loginSubmittedOnce = true
        loginServerError = null
        val check = AuthPolicy.validateLogin(loginEmail, loginPassword)
        if (!check.isValid) return

        scope.launch {
            submitState = AuthSubmitState.LOADING
            runCatching { api.login(LoginRequest(loginEmail.trim(), loginPassword)) }
                .onSuccess { res ->
                    if (res.success && res.data != null) {
                        val role = res.data.user.role.uppercase()
                        when (role) {
                            "PARTNER" -> {
                                sessionManager.clearAuth()
                                loginServerError = "Tài khoản Đối tác vui lòng sử dụng ứng dụng TravelMate Partner."
                                submitState = AuthSubmitState.IDLE
                            }
                            "ADMIN" -> {
                                sessionManager.clearAuth()
                                loginServerError = "Tài khoản Quản trị vui lòng sử dụng cổng quản trị Web."
                                submitState = AuthSubmitState.IDLE
                            }
                            else -> {
                                sessionManager.saveSession(res.data.token, res.data.user)
                                submitState = AuthSubmitState.SUCCESS
                                if (!reducedMotion) delay(220)
                                onLoginSuccess()
                            }
                        }
                    } else {
                        loginServerError = AuthPolicy.sanitizeAuthError(res.message, "Đăng nhập không thành công.")
                        submitState = AuthSubmitState.IDLE
                    }
                }
                .onFailure { ex ->
                    loginServerError = AuthPolicy.sanitizeAuthError(ApiClient.extractErrorMessage(ex))
                    submitState = AuthSubmitState.IDLE
                }
        }
    }

    fun submitRegister() {
        if (!AuthPolicy.isActionClickable(submitState)) return
        registerSubmittedOnce = true
        registerServerError = null
        val check = AuthPolicy.validateRegister(
            firstName = firstName,
            lastName = lastName,
            phone = registerPhone,
            email = registerEmail,
            password = registerPassword,
            confirmPassword = confirmPassword,
            agreedTerms = agreedTerms
        )
        if (!check.isValid) return

        scope.launch {
            submitState = AuthSubmitState.LOADING
            runCatching {
                api.register(
                    RegisterRequest(
                        firstName = firstName.trim(),
                        lastName = lastName.trim(),
                        email = registerEmail.trim(),
                        phone = registerPhone.trim().ifBlank { null },
                        password = registerPassword
                    )
                )
            }.onSuccess { res ->
                if (res.success && res.data != null) {
                    sessionManager.saveSession(res.data.token, res.data.user)
                    submitState = AuthSubmitState.SUCCESS
                    if (!reducedMotion) delay(220)
                    onLoginSuccess()
                } else {
                    registerServerError = AuthPolicy.sanitizeAuthError(res.message, "Đăng ký không thành công.")
                    submitState = AuthSubmitState.IDLE
                }
            }.onFailure { ex ->
                registerServerError = AuthPolicy.sanitizeAuthError(ApiClient.extractErrorMessage(ex))
                submitState = AuthSubmitState.IDLE
            }
        }
    }

    // Bảo đảm đánh dấu intro đã chạy một lần duy nhất
    LaunchedEffect(brandIntroReady) {
        if (brandIntroReady && reducedMotion) {
            brandIntroPlayed = true
        }
    }

    AuthenticationScreenContent(
        mode = authMode,
        sessionManager = sessionManager,
        playBrandIntro = brandIntroReady && !brandIntroPlayed,
        onBrandIntroFinished = { brandIntroPlayed = true },
        reducedMotion = reducedMotion,
        submitState = submitState,
        onSelectMode = { next ->
            if (submitState == AuthSubmitState.IDLE) {
                authModeName = next.name
                loginServerError = null
                registerServerError = null
            }
        },
        loginEmail = loginEmail,
        loginPassword = loginPassword,
        loginPasswordVisible = loginPasswordVisible,
        loginValidation = loginValidation,
        loginServerError = loginServerError,
        onLoginEmailChange = { loginEmail = it; loginServerError = null },
        onLoginPasswordChange = { loginPassword = it; loginServerError = null },
        onToggleLoginPasswordVisibility = { loginPasswordVisible = !loginPasswordVisible },
        onForgotPassword = { onOpenForgotPassword(loginEmail.trim()) },
        onSubmitLogin = ::submitLogin,
        onSkip = onSkip,
        firstName = firstName,
        lastName = lastName,
        registerPhone = registerPhone,
        registerEmail = registerEmail,
        registerPassword = registerPassword,
        confirmPassword = confirmPassword,
        regPasswordVisible = regPasswordVisible,
        regConfirmVisible = regConfirmVisible,
        agreedTerms = agreedTerms,
        registerValidation = registerValidation,
        registerServerError = registerServerError,
        onFirstNameChange = { firstName = it; registerServerError = null },
        onLastNameChange = { lastName = it; registerServerError = null },
        onRegisterPhoneChange = { registerPhone = it; registerServerError = null },
        onRegisterEmailChange = { registerEmail = it; registerServerError = null },
        onRegisterPasswordChange = { registerPassword = it; registerServerError = null },
        onConfirmPasswordChange = { confirmPassword = it; registerServerError = null },
        onToggleRegPasswordVisibility = { regPasswordVisible = !regPasswordVisible },
        onToggleRegConfirmVisibility = { regConfirmVisible = !regConfirmVisible },
        onAgreedTermsChange = { agreedTerms = it },
        onOpenTerms = onOpenTerms,
        onOpenPrivacyPolicy = onOpenPrivacyPolicy,
        onSubmitRegister = ::submitRegister,
        googleLoading = googleLoading,
        onGoogleClick = ::triggerGoogleSignIn
    )
}

@Composable
fun AuthenticationScreenContent(
    mode: AuthMode,
    sessionManager: SessionManager?,
    playBrandIntro: Boolean,
    onBrandIntroFinished: () -> Unit,
    reducedMotion: Boolean,
    submitState: AuthSubmitState,
    onSelectMode: (AuthMode) -> Unit,
    loginEmail: String,
    loginPassword: String,
    loginPasswordVisible: Boolean,
    loginValidation: LoginValidationResult,
    loginServerError: String?,
    onLoginEmailChange: (String) -> Unit,
    onLoginPasswordChange: (String) -> Unit,
    onToggleLoginPasswordVisibility: () -> Unit,
    onForgotPassword: () -> Unit,
    onSubmitLogin: () -> Unit,
    onSkip: () -> Unit,
    firstName: String,
    lastName: String,
    registerPhone: String,
    registerEmail: String,
    registerPassword: String,
    confirmPassword: String,
    regPasswordVisible: Boolean,
    regConfirmVisible: Boolean,
    agreedTerms: Boolean,
    registerValidation: RegisterValidationResult,
    registerServerError: String?,
    onFirstNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onRegisterPhoneChange: (String) -> Unit,
    onRegisterEmailChange: (String) -> Unit,
    onRegisterPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onToggleRegPasswordVisibility: () -> Unit,
    onToggleRegConfirmVisibility: () -> Unit,
    onAgreedTermsChange: (Boolean) -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onSubmitRegister: () -> Unit,
    googleLoading: Boolean = false,
    onGoogleClick: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        AuthHeroHeader(
            mode = mode,
            sessionManager = sessionManager,
            playBrandIntro = playBrandIntro,
            onBrandIntroFinished = onBrandIntroFinished,
            isImeVisible = isImeVisible,
            reducedMotion = reducedMotion
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-18).dp),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                AuthModeSwitcher(
                    selectedMode = mode,
                    onSelectMode = onSelectMode,
                    reducedMotion = reducedMotion
                )

                Spacer(Modifier.height(18.dp))

                AnimatedContent(
                    targetState = mode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(
                            animationSpec = tween(durationMillis = if (reducedMotion) 0 else 280)
                        ),
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val forward = targetState == AuthMode.REGISTER
                            val duration = 300
                            (fadeIn(tween(duration)) + slideInHorizontally(tween(duration)) { w ->
                                if (forward) w / 6 else -w / 6
                            }) togetherWith (fadeOut(tween(duration / 2)) + slideOutHorizontally(tween(duration)) { w ->
                                if (forward) -w / 6 else w / 6
                            })
                        }
                    },
                    label = "authFormTransition"
                ) { activeMode ->
                    when (activeMode) {
                        AuthMode.LOGIN -> {
                            LoginForm(
                                email = loginEmail,
                                password = loginPassword,
                                passwordVisible = loginPasswordVisible,
                                validation = loginValidation,
                                serverError = loginServerError,
                                submitState = submitState,
                                reducedMotion = reducedMotion,
                                onEmailChange = onLoginEmailChange,
                                onPasswordChange = onLoginPasswordChange,
                                onTogglePasswordVisibility = onToggleLoginPasswordVisibility,
                                onForgotPassword = onForgotPassword,
                                onSubmit = onSubmitLogin,
                                onSkip = onSkip,
                                googleLoading = googleLoading,
                                onGoogleClick = onGoogleClick
                            )
                        }

                        AuthMode.REGISTER -> {
                            RegisterForm(
                                firstName = firstName,
                                lastName = lastName,
                                phone = registerPhone,
                                email = registerEmail,
                                password = registerPassword,
                                confirmPassword = confirmPassword,
                                passwordVisible = regPasswordVisible,
                                confirmPasswordVisible = regConfirmVisible,
                                agreedTerms = agreedTerms,
                                validation = registerValidation,
                                serverError = registerServerError,
                                submitState = submitState,
                                reducedMotion = reducedMotion,
                                onFirstNameChange = onFirstNameChange,
                                onLastNameChange = onLastNameChange,
                                onPhoneChange = onRegisterPhoneChange,
                                onEmailChange = onRegisterEmailChange,
                                onPasswordChange = onRegisterPasswordChange,
                                onConfirmPasswordChange = onConfirmPasswordChange,
                                onTogglePasswordVisibility = onToggleRegPasswordVisibility,
                                onToggleConfirmVisibility = onToggleRegConfirmVisibility,
                                onAgreedTermsChange = onAgreedTermsChange,
                                onOpenTerms = onOpenTerms,
                                onOpenPrivacyPolicy = onOpenPrivacyPolicy,
                                onSubmit = onSubmitRegister,
                                googleLoading = googleLoading,
                                onGoogleClick = onGoogleClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Login 320dp", showBackground = true, widthDp = 320, heightDp = 640)
@Preview(name = "Login 360dp", showBackground = true, widthDp = 360, heightDp = 760)
@Preview(name = "Login 393dp", showBackground = true, widthDp = 393, heightDp = 851)
@Preview(name = "Login 412dp", showBackground = true, widthDp = 412, heightDp = 915)
@Preview(name = "Login FontScale 1.3", showBackground = true, widthDp = 360, fontScale = 1.3f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun AuthLoginScreenPreview() {
    TravelMateTheme {
        AuthenticationScreenContent(
            mode = AuthMode.LOGIN,
            sessionManager = null,
            playBrandIntro = false,
            onBrandIntroFinished = {},
            reducedMotion = true,
            submitState = AuthSubmitState.IDLE,
            onSelectMode = {},
            loginEmail = "",
            loginPassword = "",
            loginPasswordVisible = false,
            loginValidation = LoginValidationResult(),
            loginServerError = null,
            onLoginEmailChange = {},
            onLoginPasswordChange = {},
            onToggleLoginPasswordVisibility = {},
            onForgotPassword = {},
            onSubmitLogin = {},
            onSkip = {},
            firstName = "",
            lastName = "",
            registerPhone = "",
            registerEmail = "",
            registerPassword = "",
            confirmPassword = "",
            regPasswordVisible = false,
            regConfirmVisible = false,
            agreedTerms = false,
            registerValidation = RegisterValidationResult(),
            registerServerError = null,
            onFirstNameChange = {},
            onLastNameChange = {},
            onRegisterPhoneChange = {},
            onRegisterEmailChange = {},
            onRegisterPasswordChange = {},
            onConfirmPasswordChange = {},
            onToggleRegPasswordVisibility = {},
            onToggleRegConfirmVisibility = {},
            onAgreedTermsChange = {},
            onOpenTerms = {},
            onOpenPrivacyPolicy = {},
            onSubmitRegister = {}
        )
    }
}

@Preview(name = "Register 360dp", showBackground = true, widthDp = 360, heightDp = 860)
@Composable
private fun AuthRegisterScreenPreview() {
    TravelMateTheme {
        AuthenticationScreenContent(
            mode = AuthMode.REGISTER,
            sessionManager = null,
            playBrandIntro = false,
            onBrandIntroFinished = {},
            reducedMotion = true,
            submitState = AuthSubmitState.IDLE,
            onSelectMode = {},
            loginEmail = "",
            loginPassword = "",
            loginPasswordVisible = false,
            loginValidation = LoginValidationResult(),
            loginServerError = null,
            onLoginEmailChange = {},
            onLoginPasswordChange = {},
            onToggleLoginPasswordVisibility = {},
            onForgotPassword = {},
            onSubmitLogin = {},
            onSkip = {},
            firstName = "Nguyễn",
            lastName = "Văn An",
            registerPhone = "0912345678",
            registerEmail = "an@travelmate.vn",
            registerPassword = "",
            confirmPassword = "",
            regPasswordVisible = false,
            regConfirmVisible = false,
            agreedTerms = false,
            registerValidation = RegisterValidationResult(),
            registerServerError = null,
            onFirstNameChange = {},
            onLastNameChange = {},
            onRegisterPhoneChange = {},
            onRegisterEmailChange = {},
            onRegisterPasswordChange = {},
            onConfirmPasswordChange = {},
            onToggleRegPasswordVisibility = {},
            onToggleRegConfirmVisibility = {},
            onAgreedTermsChange = {},
            onOpenTerms = {},
            onOpenPrivacyPolicy = {},
            onSubmitRegister = {}
        )
    }
}
