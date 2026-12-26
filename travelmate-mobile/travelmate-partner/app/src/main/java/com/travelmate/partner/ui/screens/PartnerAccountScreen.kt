package com.travelmate.partner.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.partner.data.local.SessionManager
import com.travelmate.partner.data.model.*
import com.travelmate.partner.data.remote.ApiClient
import com.travelmate.partner.data.remote.PartnerApi
import com.travelmate.partner.ui.components.*
import com.travelmate.partner.ui.theme.*
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

private fun formatPartnerStar5(rating: Number?): String {
    val raw = (rating?.toDouble() ?: 0.0).coerceIn(0.0, 5.0)
    return BigDecimal.valueOf(raw)
        .setScale(1, RoundingMode.HALF_UP)
        .toPlainString()
}

@Composable
fun PartnerAccountScreen(
    api: PartnerApi,
    sessionManager: SessionManager,
    onLoggedOut: () -> Unit,
    onServerChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<PartnerProfileDto?>(null) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var showEditProfile by remember { mutableStateOf(false) }
    var showVouchers by remember { mutableStateOf(false) }
    var showReviews by remember { mutableStateOf(false) }
    var showSupport by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var logoutPressed by remember { mutableStateOf(false) }
    val logoutScale by animateFloatAsState(
        targetValue = if (logoutPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.6f),
        label = "logoutScale"
    )

    fun loadProfile() {
        scope.launch {
            try {
                val res = api.getProfile()
                if (res.success && res.data != null) profile = res.data
            } catch (e: Exception) {
                feedback = false to ApiClient.extractErrorMessage(e)
            }
        }
    }

    LaunchedEffect(Unit) { loadProfile() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TmBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ── Header ──
        AnimatedListItem(index = 0) {
            Text(
                "Tài khoản & Tiện ích Partner",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 19.sp,
                color = TmSlate
            )
        }

        // ── Feedback Banner ──
        FeedbackBanner(
            feedback = feedback,
            onDismiss = { feedback = null }
        )

        // ── Profile Card ──
        AnimatedListItem(index = 1) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar placeholder – circular gradient icon
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(TmGradientStart, TmGradientEnd),
                                        start = Offset(0f, 0f),
                                        end = Offset(100f, 100f)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Column(Modifier.weight(1f)) {
                            Text(
                                profile?.fullName
                                    ?: sessionManager.getUser()?.fullName
                                    ?: "Đối tác",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                color = TmSlate
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Email,
                                    contentDescription = null,
                                    tint = TmMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    profile?.email
                                        ?: sessionManager.getUser()?.email
                                        ?: "",
                                    fontSize = 12.sp,
                                    color = TmMuted
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Phone,
                                    contentDescription = null,
                                    tint = TmMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    profile?.phone ?: "Chưa cập nhật",
                                    fontSize = 12.sp,
                                    color = TmMuted
                                )
                            }
                        }

                        StatusBadge(
                            propertyTypeLabel(
                                profile?.partnerPropertyType
                                    ?: sessionManager.getUser()?.partnerPropertyType
                            ),
                            Color(0xFFE0F2FE),
                            TmBlueDark
                        )
                    }

                    // Bank info
                    AnimatedVisibility(
                        visible = !profile?.bankName.isNullOrBlank(),
                        enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                        exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
                    ) {
                        Surface(
                            color = Color(0xFFECFDF5),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = TmGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    "Ngân hàng nhận quyết toán: ${profile?.bankName} (${profile?.bankAccountNumber ?: ""})",
                                    fontSize = 11.sp,
                                    color = TmGreen,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Edit button
                    OutlinedButton(
                        onClick = { showEditProfile = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = TmBlue
                        )
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Cập nhật hồ sơ Partner", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // ── Menu Items with staggered entrance ──
        AnimatedListItem(index = 2) {
            AccountMenuItem(
                icon = Icons.Default.ConfirmationNumber,
                tint = TmOrange,
                title = "Voucher phòng từ Admin",
                subtitle = "Gắn hoặc gỡ mã ưu đãi Admin cấp vào từng loại phòng",
                onClick = { showVouchers = true }
            )
        }
        AnimatedListItem(index = 3) {
            AccountMenuItem(
                icon = Icons.Default.Star,
                tint = TmYellow,
                title = "Đánh giá của khách hàng",
                subtitle = "Xem điểm số trung bình và nhận xét theo cơ sở lưu trú",
                onClick = { showReviews = true }
            )
        }
        AnimatedListItem(index = 4) {
            AccountMenuItem(
                icon = Icons.Default.SupportAgent,
                tint = TmBlue,
                title = "Hỗ trợ & Yêu cầu Admin",
                subtitle = "Gửi ticket chỉnh sửa cơ sở đã duyệt hoặc báo sự cố",
                onClick = { showSupport = true }
            )
        }
        AnimatedListItem(index = 5) {
            AccountMenuItem(
                icon = Icons.Default.Settings,
                tint = TmBlueDark,
                title = "Cấu hình Server Backend",
                subtitle = sessionManager.getServerUrl(),
                onClick = { showServerDialog = true }
            )
        }

        Spacer(Modifier.height(6.dp))

        // ── Logout Button with press scale + haptic ──
        AnimatedListItem(index = 6) {
            Button(
                onClick = {
                    logoutPressed = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    PartnerGoogleAuthHelper.signOutSilently(context)
                    sessionManager.clearAuth()
                    onLoggedOut()
                },
                colors = ButtonDefaults.buttonColors(containerColor = TmRed),
                shape = RoundedCornerShape(14.dp),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 2.dp,
                    pressedElevation = 6.dp
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .graphicsLayer {
                        scaleX = logoutScale
                        scaleY = logoutScale
                    }
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Đăng xuất Partner", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }

    // ── Dialogs ──
    if (showEditProfile && profile != null) {
        EditPartnerProfileDialog(
            profile = profile!!,
            api = api,
            onDismiss = { showEditProfile = false },
            onSaved = { updated ->
                profile = updated
                showEditProfile = false
                feedback = true to "Đã cập nhật hồ sơ Partner."
            }
        )
    }

    if (showVouchers) {
        PartnerVouchersDialog(api = api, onDismiss = { showVouchers = false })
    }
    if (showReviews) {
        PartnerReviewsDialog(api = api, onDismiss = { showReviews = false })
    }
    if (showSupport) {
        PartnerSupportDialog(api = api, onDismiss = { showSupport = false })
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
}

@Composable
private fun AccountMenuItem(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Icon with subtle gradient background
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                tint.copy(alpha = 0.15f),
                                tint.copy(alpha = 0.06f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TmSlate)
                Spacer(Modifier.height(1.dp))
                Text(subtitle, fontSize = 11.sp, color = TmMuted, maxLines = 2)
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = TmMuted.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// ════════════════════════════ EDIT PROFILE DIALOG ════════════════════════════

@Composable
private fun EditPartnerProfileDialog(
    profile: PartnerProfileDto,
    api: PartnerApi,
    onDismiss: () -> Unit,
    onSaved: (PartnerProfileDto) -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(profile.fullName) }
    var phone by remember { mutableStateOf(profile.phone ?: "") }
    var saving by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(TmBlue.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = TmBlue)
            }
        },
        title = {
            Text(
                "Sửa hồ sơ Partner",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên đối tác") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(Icons.Default.Person, null, modifier = Modifier.size(18.dp))
                    }
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Số điện thoại") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(Icons.Default.Phone, null, modifier = Modifier.size(18.dp))
                    }
                )
                AnimatedVisibility(
                    visible = err != null,
                    enter = fadeIn(tween(200)) + expandVertically(tween(200))
                ) {
                    err?.let {
                        Surface(
                            color = Color(0xFFFEF2F2),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Error,
                                    null,
                                    tint = TmRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(it, color = TmRed, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && name.isNotBlank(),
                onClick = {
                    scope.launch {
                        saving = true
                        err = null
                        try {
                            val res = api.updateProfile(
                                UpdatePartnerProfileRequest(
                                    fullName = name.trim(),
                                    phone = phone.trim(),
                                    bankName = null,
                                    bankAccountNumber = null,
                                    bankAccountHolder = null,
                                    bankBranch = null
                                )
                            )
                            if (res.success && res.data != null) onSaved(res.data)
                            else err = res.message ?: "Lỗi cập nhật"
                        } catch (e: Exception) {
                            err = ApiClient.extractErrorMessage(e)
                        } finally {
                            saving = false
                        }
                    }
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

// ════════════════════════════ VOUCHERS DIALOG ════════════════════════════

@Composable
private fun PartnerVouchersDialog(api: PartnerApi, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<PartnerVouchersResponse?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    var selectedVoucherIdx by remember { mutableIntStateOf(0) }
    var selectedRoomIdx by remember { mutableIntStateOf(0) }

    fun load() {
        scope.launch {
            runCatching { api.getVouchers() }.onSuccess { if (it.success) data = it.data }
        }
    }
    LaunchedEffect(Unit) { load() }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(TmOrange.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.ConfirmationNumber, null, tint = TmOrange)
            }
        },
        title = {
            Text(
                "Voucher phòng từ Admin",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Status message
                AnimatedVisibility(
                    visible = msg != null,
                    enter = fadeIn(tween(200)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
                ) {
                    msg?.let {
                        Surface(
                            color = Color(0xFFE0F2FE),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Info, null, tint = TmBlueDark, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(it, color = TmBlueDark, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                val d = data
                if (d == null) {
                    Box(
                        Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = TmOrange, strokeWidth = 3.dp)
                    }
                } else {
                    if (d.catalog.isNotEmpty() && d.approvedRooms.isNotEmpty()) {
                        // ── Voucher selection card ──
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7ED)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Chọn voucher:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = TmOrange
                                )
                                d.catalog.forEachIndexed { idx, v ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { selectedVoucherIdx = idx }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        RadioButton(
                                            selected = selectedVoucherIdx == idx,
                                            onClick = { selectedVoucherIdx = idx },
                                            colors = RadioButtonDefaults.colors(selectedColor = TmOrange)
                                        )
                                        Text(
                                            "${v.code} — ${v.name ?: ""} (Chịu phí: ${v.costBearer})",
                                            fontSize = 11.sp,
                                            color = TmSlate
                                        )
                                    }
                                }
                            }
                        }

                        // ── Room selection card ──
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Chọn phòng áp dụng:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = TmBlue
                                )
                                d.approvedRooms.forEachIndexed { idx, r ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { selectedRoomIdx = idx }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        RadioButton(
                                            selected = selectedRoomIdx == idx,
                                            onClick = { selectedRoomIdx = idx },
                                            colors = RadioButtonDefaults.colors(selectedColor = TmBlue)
                                        )
                                        Text(
                                            "${r.accommodationName ?: ""} · ${r.roomName}",
                                            fontSize = 11.sp,
                                            color = TmSlate
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val v = d.catalog.getOrNull(selectedVoucherIdx) ?: return@Button
                                val r = d.approvedRooms.getOrNull(selectedRoomIdx) ?: return@Button
                                scope.launch {
                                    try {
                                        val res = api.assignVoucher(AssignVoucherRequest(v.id, r.id))
                                        msg = res.message ?: "Đã gắn voucher."
                                        load()
                                    } catch (e: Exception) {
                                        msg = ApiClient.extractErrorMessage(e)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.LinkOff, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gắn voucher vào phòng", fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        EmptyState(
                            icon = Icons.Default.ConfirmationNumber,
                            message = "Chưa có voucher hoặc phòng đã duyệt."
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    // ── Current assignments ──
                    Text(
                        "Đang áp dụng (${d.assignments.size}):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = TmSlate
                    )
                    if (d.assignments.isEmpty()) {
                        Text("Chưa gắn voucher nào.", fontSize = 12.sp, color = TmMuted)
                    } else {
                        d.assignments.forEach { a ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "${a.voucherCode} → ${a.roomName}",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = TmSlate
                                        )
                                        Text(
                                            a.accommodationName ?: "",
                                            fontSize = 10.sp,
                                            color = TmMuted
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                runCatching { api.removeVoucherAssignment(a.id) }.onSuccess {
                                                    msg = "Đã gỡ voucher."
                                                    load()
                                                }
                                            }
                                        }
                                    ) {
                                        Text("Gỡ", color = TmRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}

// ════════════════════════════ REVIEWS DIALOG ════════════════════════════

@Composable
private fun PartnerReviewsDialog(api: PartnerApi, onDismiss: () -> Unit) {
    var res by remember { mutableStateOf<PartnerReviewsResponse?>(null) }
    LaunchedEffect(Unit) {
        runCatching { api.getReviews() }.onSuccess { if (it.success) res = it.data }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(TmYellow.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Star, null, tint = TmYellow)
            }
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Đánh giá từ khách",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Spacer(Modifier.height(4.dp))
                // Average rating visual
                val avg = res?.avgRating ?: 0.0
                val ratingColor = when {
                    avg >= 4.0 -> TmGreen
                    avg >= 3.0 -> TmOrange
                    else -> TmRed
                }
                Surface(
                    color = ratingColor.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("★", color = ratingColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "${formatPartnerStar5(avg)}/5.0",
                            color = ratingColor,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val r = res
                if (r == null) {
                    Box(
                        Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = TmYellow, strokeWidth = 3.dp)
                    }
                } else if (r.reviews.isEmpty()) {
                    EmptyState(
                        icon = Icons.Default.StarBorder,
                        message = "Chưa có đánh giá nào."
                    )
                } else {
                    r.reviews.forEachIndexed { index, item ->
                        AnimatedListItem(index = index) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(TmBlue.copy(alpha = 0.1f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Default.Person,
                                                    null,
                                                    tint = TmBlue,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Text(
                                                item.authorName ?: "Khách hàng",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = TmSlate
                                            )
                                        }

                                        // Star rating with colored text
                                        val ratingColor = when {
                                            item.rating >= 4 -> TmGreen
                                            item.rating >= 3 -> TmOrange
                                            else -> TmRed
                                        }
                                        Surface(
                                            color = ratingColor.copy(alpha = 0.1f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                "★ ${formatPartnerStar5(item.rating)}/5.0",
                                                color = ratingColor,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    if (!item.accommodationName.isNullOrBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Apartment,
                                                null,
                                                tint = TmBlueDark,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                item.accommodationName,
                                                fontSize = 11.sp,
                                                color = TmBlueDark,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                    if (!item.comment.isNullOrBlank()) {
                                        Text(
                                            item.comment,
                                            fontSize = 12.sp,
                                            color = Color(0xFF334155),
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

// ════════════════════════════ SUPPORT DIALOG ════════════════════════════

@Composable
private fun PartnerSupportDialog(api: PartnerApi, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var tickets by remember { mutableStateOf<List<PartnerSupportTicketDto>>(emptyList()) }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Kỹ thuật") }
    var msg by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            runCatching { api.getSupportTickets() }.onSuccess { if (it.success && it.data != null) tickets = it.data }
        }
    }
    LaunchedEffect(Unit) { load() }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(TmBlue.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.SupportAgent, null, tint = TmBlue)
            }
        },
        title = {
            Text(
                "Hỗ trợ từ Admin",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // ── New ticket section ──
                Text(
                    "Tạo yêu cầu mới",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TmSlate
                )

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Danh mục") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(Icons.Default.Category, null, modifier = Modifier.size(18.dp))
                    }
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Tiêu đề *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(Icons.Default.Title, null, modifier = Modifier.size(18.dp))
                    }
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Nội dung chi tiết") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(Icons.Default.Description, null, modifier = Modifier.size(18.dp))
                    }
                )

                Button(
                    enabled = subject.isNotBlank() && !sending,
                    onClick = {
                        scope.launch {
                            sending = true
                            try {
                                val r = api.createSupportTicket(
                                    CreateSupportTicketRequest(
                                        category,
                                        subject.trim(),
                                        "Trung bình",
                                        description.trim()
                                    )
                                )
                                msg = r.message ?: "Đã gửi yêu cầu."
                                subject = ""
                                description = ""
                                load()
                            } catch (e: Exception) {
                                msg = ApiClient.extractErrorMessage(e)
                            } finally {
                                sending = false
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (sending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(6.dp))
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Gửi ticket tới Admin", fontWeight = FontWeight.SemiBold)
                }

                // Status message
                AnimatedVisibility(
                    visible = msg != null,
                    enter = fadeIn(tween(200)) + expandVertically(tween(200))
                ) {
                    msg?.let {
                        Surface(
                            color = Color(0xFFE0F2FE),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Info, null, tint = TmBlueDark, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(it, color = TmBlueDark, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                // ── Existing tickets section ──
                Text(
                    "Lịch sử yêu cầu (${tickets.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TmSlate
                )

                if (tickets.isEmpty()) {
                    Text("Chưa có yêu cầu nào.", fontSize = 12.sp, color = TmMuted)
                } else {
                    tickets.forEachIndexed { index, t ->
                        AnimatedListItem(index = index) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            t.subject ?: "",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = TmSlate,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusBadge(
                                            t.status ?: "OPEN",
                                            Color(0xFFE0F2FE),
                                            TmBlueDark
                                        )
                                    }
                                    AnimatedVisibility(
                                        visible = !t.adminResponse.isNullOrBlank(),
                                        enter = fadeIn(tween(200)) + expandVertically(tween(200))
                                    ) {
                                        Surface(
                                            color = Color(0xFFECFDF5),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                Modifier.padding(8.dp),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.CheckCircle,
                                                    null,
                                                    tint = TmGreen,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    "Phản hồi Admin: ${t.adminResponse}",
                                                    fontSize = 11.sp,
                                                    color = TmGreen,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}
