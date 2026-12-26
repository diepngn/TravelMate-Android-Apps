package com.travelmate.partner.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.partner.data.local.SessionManager
import com.travelmate.partner.data.model.ForgotPasswordRequest
import com.travelmate.partner.data.model.GoogleLoginRequest
import com.travelmate.partner.data.model.LoginRequest
import com.travelmate.partner.data.remote.ApiClient
import com.travelmate.partner.data.remote.PartnerApi
import com.travelmate.partner.ui.components.PartnerAuthDivider
import com.travelmate.partner.ui.components.PartnerGoogleAuthHelper
import com.travelmate.partner.ui.components.PartnerGoogleSignInButton
import com.travelmate.partner.ui.components.PartnerGoogleSignInResult
import com.travelmate.partner.ui.components.ServerConfigDialog
import com.travelmate.partner.ui.components.TravelMatePartnerLogo
import com.travelmate.partner.ui.components.shimmerEffect
import com.travelmate.partner.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PartnerLoginScreen(
    api: PartnerApi,
    sessionManager: SessionManager,
    onLoginSuccess: () -> Unit,
    onServerChanged: () -> Unit
) {
    var email by remember { mutableStateOf("partner@travelmate.vn") }
    var password by remember { mutableStateOf("partner123") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var googleLoading by remember { mutableStateOf(false) }
    var googleServerClientId by remember { mutableStateOf<String?>(null) }
    var showServerDialog by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(api) {
        runCatching { api.getGoogleAuthConfig() }.onSuccess { res ->
            if (res.success && res.data?.enabled == true && !res.data.serverClientId.isNullOrBlank()) {
                googleServerClientId = res.data.serverClientId
            }
        }
    }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        when (val extracted = PartnerGoogleAuthHelper.extractResult(context, activityResult.resultCode, activityResult.data)) {
            PartnerGoogleSignInResult.Cancelled -> {
                googleLoading = false
            }
            is PartnerGoogleSignInResult.Error -> {
                error = extracted.message
                googleLoading = false
            }
            is PartnerGoogleSignInResult.Success -> {
                scope.launch {
                    try {
                        val res = api.googleLogin(GoogleLoginRequest(extracted.idToken, portal = "PARTNER"))
                        if (res.success && res.data != null) {
                            val role = res.data.user.role.uppercase()
                            if (role != "PARTNER") {
                                sessionManager.clearAuth()
                                error = if (role == "USER") {
                                    "Tài khoản này là Khách hàng (USER). Vui lòng mở app TravelMate bản Khách hàng!"
                                } else {
                                    "App này chỉ dành cho tài khoản PARTNER (role hiện tại: $role)."
                                }
                            } else {
                                sessionManager.saveSession(res.data.token, res.data.user)
                                onLoginSuccess()
                            }
                        } else {
                            error = res.message ?: "Đăng nhập Google thất bại"
                        }
                    } catch (e: Exception) {
                        error = ApiClient.extractErrorMessage(
                            e,
                            "Không kết nối được ${sessionManager.getServerUrl()}"
                        )
                    } finally {
                        googleLoading = false
                    }
                }
            }
        }
    }

    fun triggerGoogleSignIn() {
        if (loading || googleLoading) return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        error = null
        scope.launch {
            googleLoading = true
            var resolvedClientId = googleServerClientId
            if (resolvedClientId.isNullOrBlank()) {
                val configResult = runCatching { api.getGoogleAuthConfig() }
                if (configResult.isFailure) {
                    error = ApiClient.extractErrorMessage(
                        configResult.exceptionOrNull() ?: IllegalStateException(),
                        "Không kết nối được ${sessionManager.getServerUrl()}"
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
                error = "Máy chủ chưa bật cấu hình Google Client ID."
                googleLoading = false
                return@launch
            }

            PartnerGoogleAuthHelper.requestSignInIntent(
                context = context,
                serverClientId = resolvedClientId,
                onReady = { intentSenderRequest ->
                    googleSignInLauncher.launch(intentSenderRequest)
                },
                onError = { errMsg ->
                    error = errMsg
                    googleLoading = false
                }
            )
        }
    }

    val demoPartners = listOf(
        Triple("HOTEL", "partner@travelmate.vn", "partner123"),
        Triple("RESORT", "partner2@travelmate.vn", "partner123"),
        Triple("VILLA", "partner3@travelmate.vn", "partner123"),
        Triple("HOMESTAY", "partner4@travelmate.vn", "partner123")
    )

    // ── Staggered entrance states ──
    var heroVisible by remember { mutableStateOf(false) }
    var loginCardVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(150)
        heroVisible = true
        delay(200)
        loginCardVisible = true
    }

    // ── Login button press scale ──
    val loginInteractionSource = remember { MutableInteractionSource() }
    val loginPressed by loginInteractionSource.collectIsPressedAsState()
    val loginScale by animateFloatAsState(
        targetValue = if (loginPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "loginBtnScale"
    )

    // ── Parallax gradient shimmer for hero ──
    val infiniteTransition = rememberInfiniteTransition(label = "heroParallax")
    val parallaxOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 300f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "parallaxShift"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TmBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // ── Top bar ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TravelMatePartnerLogo()
            IconButton(onClick = { showServerDialog = true }) {
                Icon(Icons.Default.Settings, contentDescription = "Cài đặt Server")
            }
        }

        Spacer(Modifier.height(12.dp))

        // ══════════ HERO CARD with AnimatedVisibility + parallax gradient ══════════
        AnimatedVisibility(
            visible = heroVisible,
            enter = fadeIn(tween(500)) + slideInVertically(
                tween(500, easing = EaseOutCubic)
            ) { it / 3 }
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(185.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    AsyncImage(
                        model = ApiClient.resolveImageUrl(sessionManager, "/media/destinations/demo/mienbac-mb_hn.jpg"),
                        contentDescription = "TravelMate Partner Hero",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    // Subtle parallax gradient overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0x330F1E46),
                                        Color(0x880F4C81),
                                        Color(0xEE0A1637)
                                    ),
                                    startY = parallaxOffset,
                                    endY = parallaxOffset + 600f
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Text(
                            "✦ TRAVELMATE MERCHANT / PARTNER",
                            color = TmYellow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Cổng quản lý Đối tác lưu trú",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "Quản lý cơ sở, loại phòng, đơn đặt & tiền quyết toán từ Admin",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ══════════ LOGIN CARD with staggered AnimatedVisibility ══════════
        AnimatedVisibility(
            visible = loginCardVisible,
            enter = fadeIn(tween(500, delayMillis = 100)) + slideInVertically(
                tween(500, delayMillis = 100, easing = EaseOutCubic)
            ) { it / 4 }
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        "Đăng nhập Đối tác",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = TmSlate
                    )
                    Text(
                        "Chỉ dành cho tài khoản PARTNER. Khách hàng vui lòng dùng app TravelMate.",
                        fontSize = 12.sp,
                        color = TmMuted
                    )

                    Spacer(Modifier.height(14.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Đối tác") },
                        leadingIcon = { Icon(Icons.Default.Email, null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Mật khẩu") },
                        leadingIcon = { Icon(Icons.Default.Lock, null) },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showForgotDialog = true }) {
                            Text("Quên mật khẩu?", fontSize = 12.sp)
                        }
                    }

                    // ── Error banner with AnimatedVisibility fade+expand ──
                    AnimatedVisibility(
                        visible = error != null,
                        enter = fadeIn(tween(250)) + expandVertically(tween(300)),
                        exit = fadeOut(tween(200)) + shrinkVertically(tween(250))
                    ) {
                        error?.let { errorText ->
                            Surface(
                                color = Color(0xFFFEF2F2),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = TmRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        errorText,
                                        color = TmRed,
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // ── Login button with scale animation + shimmer loading + haptic ──
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                loading = true
                                error = null
                                try {
                                    val res = api.login(LoginRequest(email.trim(), password))
                                    if (res.success && res.data != null) {
                                        val role = res.data.user.role.uppercase()
                                        if (role != "PARTNER") {
                                            sessionManager.clearAuth()
                                            error = if (role == "USER") {
                                                "Tài khoản này là Khách hàng (USER). Vui lòng mở app TravelMate bản Khách hàng!"
                                            } else {
                                                "App này chỉ dành cho tài khoản PARTNER (role hiện tại: $role)."
                                            }
                                        } else {
                                            sessionManager.saveSession(res.data.token, res.data.user)
                                            onLoginSuccess()
                                        }
                                    } else {
                                        error = res.message ?: "Đăng nhập thất bại"
                                    }
                                } catch (e: Exception) {
                                    error = ApiClient.extractErrorMessage(
                                        e,
                                        "Không kết nối được ${sessionManager.getServerUrl()}"
                                    )
                                } finally {
                                    loading = false
                                }
                            }
                        },
                        enabled = !loading && !googleLoading,
                        interactionSource = loginInteractionSource,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TmBlue,
                            disabledContainerColor = TmBlue.copy(alpha = 0.7f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .graphicsLayer {
                                scaleX = loginScale
                                scaleY = loginScale
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (loading) {
                                // Shimmer loading state
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.6f)
                                        .height(16.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .shimmerEffect()
                                )
                            } else {
                                Text(
                                    "Đăng nhập Partner",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    PartnerAuthDivider()
                    Spacer(Modifier.height(12.dp))
                    PartnerGoogleSignInButton(
                        loading = googleLoading,
                        enabled = !loading,
                        onClick = ::triggerGoogleSignIn
                    )

                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Chọn nhanh tài khoản Partner mẫu:",
                        fontSize = 11.sp,
                        color = TmMuted,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))

                    // ── Demo partner buttons with animated press effect ──
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        demoPartners.forEach { (typeLabel, demoEmail, demoPass) ->
                            val demoInteraction = remember { MutableInteractionSource() }
                            val demoPressed by demoInteraction.collectIsPressedAsState()
                            val demoScale by animateFloatAsState(
                                targetValue = if (demoPressed) 0.90f else 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.55f,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "demo_${typeLabel}_scale"
                            )
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    email = demoEmail
                                    password = demoPass
                                    error = null
                                },
                                interactionSource = demoInteraction,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    Brush.horizontalGradient(
                                        listOf(TmGradientStart.copy(alpha = 0.4f), TmGradientEnd.copy(alpha = 0.4f))
                                    )
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer {
                                        scaleX = demoScale
                                        scaleY = demoScale
                                    }
                            ) {
                                Text(
                                    typeLabel,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    fontWeight = FontWeight.Bold,
                                    color = TmBlueDark
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ══════════ SERVER CONFIG DIALOG ══════════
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

    // ══════════ FORGOT PASSWORD DIALOG ══════════
    if (showForgotDialog) {
        var fpEmail by remember { mutableStateOf(email) }
        var fpMsg by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text("Khôi phục mật khẩu Partner") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nhập email Partner để nhận link đặt lại mật khẩu:", fontSize = 13.sp)
                    OutlinedTextField(
                        value = fpEmail,
                        onValueChange = { fpEmail = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    fpMsg?.let { Text(it, fontSize = 12.sp, color = TmBlueDark) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        fpMsg = try {
                            val r = api.forgotPassword(ForgotPasswordRequest(fpEmail.trim()))
                            r.message ?: "Đã gửi email đặt lại mật khẩu."
                        } catch (e: Exception) {
                            ApiClient.extractErrorMessage(e)
                        }
                    }
                }) { Text("Gửi yêu cầu") }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text("Đóng") }
            }
        )
    }
}
