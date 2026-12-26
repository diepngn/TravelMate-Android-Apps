package com.travelmate.android.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.BuildConfig
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.UserSummary
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.TravelMateLogo
import com.travelmate.android.ui.components.account.AccountMenuGroup
import com.travelmate.android.ui.components.account.AccountMenuItem
import com.travelmate.android.ui.components.account.AccountProfileHeader
import com.travelmate.android.ui.components.account.AccountTopBar
import com.travelmate.android.ui.components.account.AvatarImageHelper
import com.travelmate.android.ui.components.account.AvatarPickerPreviewDialog
import com.travelmate.android.ui.components.account.LogoutConfirmationDialog
import com.travelmate.android.ui.components.account.PreparedAvatarUpload
import com.travelmate.android.ui.components.auth.GoogleMobileAuthHelper
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onOpenLogin: () -> Unit,
    onLoggedOut: () -> Unit,
    onBack: () -> Unit,
    userRefreshKey: Int = 0,
    onOpenPersonalProfile: () -> Unit = {},
    onOpenTravelPreferences: () -> Unit = {},
    onOpenVoucherWallet: () -> Unit = {},
    onOpenSecurity: () -> Unit = {},
    onOpenSupport: () -> Unit = {},
    onOpenPolicies: () -> Unit = {},
    onOpenDeleteAccount: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(sessionManager.getUser()) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showVersionDialog by remember { mutableStateOf(false) }
    var showAvatarModal by remember { mutableStateOf(false) }
    var preparedAvatar by remember { mutableStateOf<PreparedAvatarUpload?>(null) }
    var uploadingAvatar by remember { mutableStateOf(false) }
    var avatarError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(userRefreshKey) {
        user = sessionManager.getUser()
        if (sessionManager.getToken() != null) {
            runCatching { api.getMe() }
                .onSuccess { res ->
                    if (res.success && res.data != null) {
                        user = res.data
                        sessionManager.updateUser(res.data)
                    }
                }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            AvatarImageHelper.prepareSquareAvatar(context, uri)
                .onSuccess { prep ->
                    preparedAvatar = prep
                    avatarError = null
                    showAvatarModal = true
                }
                .onFailure { ex ->
                    Toast.makeText(
                        context,
                        ex.message ?: "Không thể xử lý ảnh đã chọn.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        }
    }

    AccountHomeContent(
        user = user,
        sessionManager = sessionManager,
        appVersionLabel = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        onBack = onBack,
        onOpenLogin = onOpenLogin,
        onAvatarClick = {
            avatarError = null
            if (!user?.avatarUrl.isNullOrBlank()) {
                preparedAvatar = null
                showAvatarModal = true
            } else {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        },
        onOpenPersonalProfile = {
            if (user == null) onOpenLogin() else onOpenPersonalProfile()
        },
        onOpenTravelPreferences = {
            if (user == null) onOpenLogin() else onOpenTravelPreferences()
        },
        onOpenVoucherWallet = onOpenVoucherWallet,
        onOpenSecurity = {
            if (user == null) onOpenLogin() else onOpenSecurity()
        },
        onOpenSupport = onOpenSupport,
        onOpenPolicies = onOpenPolicies,
        onOpenAppVersion = { showVersionDialog = true },
        onOpenDeleteAccount = {
            if (user == null) onOpenLogin() else onOpenDeleteAccount()
        },
        onRequestLogout = { showLogoutDialog = true }
    )

    if (showAvatarModal && user != null) {
        AvatarPickerPreviewDialog(
            previewBitmap = preparedAvatar?.previewBitmap,
            hasExistingAvatar = !user?.avatarUrl.isNullOrBlank(),
            uploading = uploadingAvatar,
            errorMessage = avatarError,
            onPickAnother = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onConfirmUpload = {
                val part = preparedAvatar?.multipartPart ?: return@AvatarPickerPreviewDialog
                scope.launch {
                    uploadingAvatar = true
                    avatarError = null
                    runCatching { api.uploadAvatar(part) }
                        .onSuccess { res ->
                            val updatedUser = res.data
                            if (res.success && updatedUser != null) {
                                user = updatedUser
                                sessionManager.updateUser(updatedUser)
                                showAvatarModal = false
                                preparedAvatar = null
                                Toast.makeText(context, "Đã cập nhật ảnh đại diện", Toast.LENGTH_SHORT).show()
                            } else {
                                avatarError = res.message ?: "Không thể lưu ảnh đại diện."
                            }
                        }
                        .onFailure { ex ->
                            avatarError = ApiClient.extractErrorMessage(ex, "Upload ảnh thất bại.")
                        }
                    uploadingAvatar = false
                }
            },
            onRemoveExisting = {
                scope.launch {
                    uploadingAvatar = true
                    avatarError = null
                    runCatching { api.deleteAvatar() }
                        .onSuccess { res ->
                            val updatedUser = res.data
                            if (res.success && updatedUser != null) {
                                user = updatedUser
                                sessionManager.updateUser(updatedUser)
                                showAvatarModal = false
                                Toast.makeText(context, "Đã gỡ ảnh đại diện", Toast.LENGTH_SHORT).show()
                            } else {
                                avatarError = res.message ?: "Không thể gỡ ảnh đại diện."
                            }
                        }
                        .onFailure { ex ->
                            avatarError = ApiClient.extractErrorMessage(ex, "Không thể gỡ ảnh đại diện.")
                        }
                    uploadingAvatar = false
                }
            },
            onDismiss = {
                showAvatarModal = false
                preparedAvatar = null
                avatarError = null
            }
        )
    }

    if (showLogoutDialog) {
        LogoutConfirmationDialog(
            onConfirm = {
                showLogoutDialog = false
                GoogleMobileAuthHelper.signOutSilently(context)
                sessionManager.clearAuth()
                onLoggedOut()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }

    if (showVersionDialog) {
        AlertDialog(
            onDismissRequest = { showVersionDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Phiên bản ứng dụng",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmTextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "TravelMate Customer App",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TmTextPrimary
                    )
                    Text(
                        text = "Phiên bản: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        fontSize = 14.sp,
                        color = TmMuted
                    )
                    Text(
                        text = "Mã ứng dụng: ${BuildConfig.APPLICATION_ID}",
                        fontSize = 13.sp,
                        color = TmMuted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showVersionDialog = false }) {
                    Text("Đóng", color = TmPrimaryButton, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
internal fun AccountHomeContent(
    user: UserSummary?,
    sessionManager: SessionManager?,
    appVersionLabel: String,
    onBack: () -> Unit,
    onOpenLogin: () -> Unit,
    onAvatarClick: () -> Unit,
    onOpenPersonalProfile: () -> Unit,
    onOpenTravelPreferences: () -> Unit,
    onOpenVoucherWallet: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenPolicies: () -> Unit,
    onOpenAppVersion: () -> Unit,
    onOpenDeleteAccount: () -> Unit,
    onRequestLogout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TmPageBg)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (user != null) {
            AccountProfileHeader(
                user = user,
                sessionManager = sessionManager,
                onBack = onBack,
                onAvatarClick = onAvatarClick
            )
        } else {
            AccountTopBar(title = "Tài khoản", onBack = onBack)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, TmBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Đăng nhập để quản lý hồ sơ",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmTextPrimary
                    )
                    Text(
                        text = "Đồng bộ đơn đặt phòng, Tour, voucher và sở thích du lịch trên toàn hệ sinh thái TravelMate.",
                        fontSize = 13.sp,
                        color = TmMuted,
                        lineHeight = 19.sp
                    )
                    Button(
                        onClick = onOpenLogin,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Đăng nhập / Đăng ký",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        AccountMenuGroup {
            AccountMenuItem(
                icon = Icons.Default.PersonOutline,
                title = "Hồ sơ của tôi",
                onClick = onOpenPersonalProfile
            )
            AccountMenuItem(
                icon = Icons.Default.FavoriteBorder,
                title = "Sở thích du lịch",
                onClick = onOpenTravelPreferences
            )
            AccountMenuItem(
                icon = Icons.Default.ConfirmationNumber,
                title = "Kho voucher",
                onClick = onOpenVoucherWallet,
                showDivider = false
            )
        }

        AccountMenuGroup {
            AccountMenuItem(
                icon = Icons.Default.Shield,
                title = "Bảo mật",
                onClick = onOpenSecurity
            )
            AccountMenuItem(
                icon = Icons.Default.SupportAgent,
                title = "Trung tâm hỗ trợ",
                onClick = onOpenSupport,
                showDivider = false
            )
        }

        AccountMenuGroup {
            AccountMenuItem(
                icon = Icons.Default.Description,
                title = "Điều khoản & Chính sách",
                onClick = onOpenPolicies
            )
            AccountMenuItem(
                icon = Icons.Default.Info,
                title = "Phiên bản ứng dụng",
                trailingText = appVersionLabel,
                onClick = onOpenAppVersion
            )
            AccountMenuItem(
                icon = Icons.Default.PersonRemove,
                title = "Xóa tài khoản",
                isDanger = true,
                onClick = onOpenDeleteAccount,
                showDivider = false
            )
        }

        if (user != null) {
            OutlinedButton(
                onClick = onRequestLogout,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .heightIn(min = 50.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = TmError,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Đăng xuất",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmError
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TravelMateLogo(compact = true)
            Text(
                text = "Khởi đầu mọi hành trình",
                fontSize = 12.sp,
                color = TmMuted
            )
        }
    }
}

@Preview(name = "Account 320dp", widthDp = 320, showBackground = true)
@Preview(name = "Account 360dp", widthDp = 360, showBackground = true)
@Preview(name = "Account 393dp", widthDp = 393, showBackground = true)
@Preview(name = "Account 412dp", widthDp = 412, showBackground = true)
@Preview(name = "Account 320dp LargeFont", widthDp = 320, fontScale = 1.4f, showBackground = true)
@Composable
private fun AccountHomeResponsivePreview() {
    TravelMateTheme {
        AccountHomeContent(
            user = UserSummary(
                id = 1L,
                email = "user@travelmate.vn",
                fullName = "Nguyễn Văn An",
                phone = "0912345678",
                avatarUrl = null,
                role = "USER",
                status = "ACTIVE"
            ),
            sessionManager = null,
            appVersionLabel = "v1.0 (1)",
            onBack = {},
            onOpenLogin = {},
            onAvatarClick = {},
            onOpenPersonalProfile = {},
            onOpenTravelPreferences = {},
            onOpenVoucherWallet = {},
            onOpenSecurity = {},
            onOpenSupport = {},
            onOpenPolicies = {},
            onOpenAppVersion = {},
            onOpenDeleteAccount = {},
            onRequestLogout = {}
        )
    }
}
