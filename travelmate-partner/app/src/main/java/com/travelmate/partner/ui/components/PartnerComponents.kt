package com.travelmate.partner.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.travelmate.partner.data.local.SessionManager
import com.travelmate.partner.data.model.NotificationDto
import com.travelmate.partner.data.remote.ApiClient
import com.travelmate.partner.data.remote.PartnerApi
import com.travelmate.partner.ui.theme.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

// ════════════════════════════ HELPERS ════════════════════════════

fun formatVnd(amount: Double?): String {
    val valNum = amount ?: 0.0
    val formatted = NumberFormat.getNumberInstance(Locale("vi", "VN")).format(valNum.toLong())
    return "$formatted đ"
}

fun propertyTypeLabel(type: String?): String = when (type?.uppercase()) {
    "HOTEL" -> "Khách sạn"
    "RESORT" -> "Resort"
    "VILLA" -> "Villa"
    "HOMESTAY" -> "Homestay"
    else -> "Cơ sở lưu trú"
}

fun roomCategoryLabel(cat: String?): String = when (cat?.uppercase()) {
    "STANDARD" -> "Tiêu chuẩn"
    "DELUXE" -> "Deluxe"
    "FAMILY" -> "Gia đình"
    "VIP" -> "VIP"
    "SUITE" -> "Suite"
    "OTHER" -> "Khác"
    else -> cat ?: "Tiêu chuẩn"
}

fun unitWord(propertyType: String?, capitalized: Boolean = false): String {
    val lower = when (propertyType?.uppercase()) {
        "VILLA" -> "căn"
        "RESORT" -> "phòng/suite"
        else -> "phòng"
    }
    return if (capitalized) lower.replaceFirstChar { it.uppercase() } else lower
}

fun approvalStatusStyle(status: String?): Triple<String, Color, Color> = when (status?.uppercase()) {
    "APPROVED" -> Triple("Đã duyệt", Color(0xFFDCFCE7), Color(0xFF15803D))
    "REJECTED" -> Triple("Từ chối", Color(0xFFFEE2E2), Color(0xFFB91C1C))
    else -> Triple("Chờ duyệt", Color(0xFFFEF3C7), Color(0xFFB45309))
}

fun bookingStatusStyle(status: String?): Triple<String, Color, Color> = when (status?.uppercase()) {
    "CONFIRMED" -> Triple("Đã giữ chỗ", Color(0xFFDBEAFE), Color(0xFF1D4ED8))
    "CHECKED_IN" -> Triple("Đang lưu trú", Color(0xFFE0F2FE), Color(0xFF0369A1))
    "COMPLETED" -> Triple("Hoàn tất", Color(0xFFDCFCE7), Color(0xFF15803D))
    "NO_SHOW" -> Triple("No-show", Color(0xFFFEE2E2), Color(0xFFB91C1C))
    "CANCELLED" -> Triple("Đã hủy", Color(0xFFF1F5F9), Color(0xFF64748B))
    "PENDING_ADMIN_APPROVAL" -> Triple("Chờ đối soát", Color(0xFFFEF3C7), Color(0xFFB45309))
    else -> Triple(status ?: "—", Color(0xFFF1F5F9), Color(0xFF475569))
}

fun bookingSourceLabel(source: String?): String = when (source) {
    "DIRECT" -> "Tại quầy"
    "MANUAL_BLOCK" -> "Khóa phòng"
    "TOUR_COMBO" -> "Tour / Combo"
    else -> "Online"
}

fun bookingSourceIcon(source: String?): ImageVector = when (source) {
    "DIRECT" -> Icons.Default.Storefront
    "MANUAL_BLOCK" -> Icons.Default.Lock
    "TOUR_COMBO" -> Icons.Default.Explore
    else -> Icons.Default.Language
}

// ════════════════════════════ SHIMMER ════════════════════════════

fun Modifier.shimmerEffect(): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )
    background(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFE2E8F0),
                Color(0xFFF1F5F9),
                Color(0xFFE2E8F0)
            ),
            start = Offset(translateAnim - 200f, 0f),
            end = Offset(translateAnim, 0f)
        ),
        shape = RoundedCornerShape(8.dp)
    )
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .shimmerEffect()
    )
}

@Composable
fun ShimmerCard(modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ShimmerBox(Modifier.fillMaxWidth(0.6f), 14.dp)
            ShimmerBox(Modifier.fillMaxWidth(0.9f), 12.dp)
            ShimmerBox(Modifier.fillMaxWidth(0.4f), 12.dp)
        }
    }
}

@Composable
fun ShimmerList(count: Int = 4, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count) { ShimmerCard() }
    }
}

// ════════════════════════════ ANIMATED COMPONENTS ════════════════════════════

@Composable
fun TravelMatePartnerLogo(modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    Brush.linearGradient(listOf(TmBlueDark, TmBlue))
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Apartment, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text("TRAVEL", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = TmBlueDark, letterSpacing = (-0.3).sp)
        Text("MATE", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = TmYellow, letterSpacing = (-0.3).sp)
        Spacer(Modifier.width(6.dp))
        Surface(
            color = TmBlueDark,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                "PARTNER",
                color = TmYellow,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun StatusBadge(
    label: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedBg by animateColorAsState(bgColor, tween(300), label = "badgeBg")
    val animatedFg by animateColorAsState(textColor, tween(300), label = "badgeFg")
    Surface(
        color = animatedBg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            color = animatedFg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AnimatedKpiCard(
    title: String,
    value: String,
    accent: Color,
    subtitle: String? = null,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp, pressedElevation = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(8.dp))
            }
            Text(title, fontSize = 11.sp, color = TmMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = accent, maxLines = 1)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 10.sp, color = TmMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Compact KPI chip for horizontal scroll */
@Composable
fun KpiChip(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
            Column {
                Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = accent)
                Text(label, fontSize = 10.sp, color = TmMuted, maxLines = 1)
            }
        }
    }
}

/** Section header with optional action */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = TmSlate)
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Detail info row for key-value pairs in detail screens */
@Composable
fun DetailInfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = TmSlate,
    valueFontWeight: FontWeight = FontWeight.Normal
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = TmMuted, modifier = Modifier.weight(1f))
        Text(
            value, fontSize = 13.sp, color = valueColor,
            fontWeight = valueFontWeight, maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.5f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

/** Animated quick action tile with scale on press */
@Composable
fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(dampingRatio = 0.6f), label = "tileScale")
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp, pressedElevation = 6.dp),
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale }
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Empty state placeholder */
@Composable
fun EmptyState(
    icon: ImageVector = Icons.Default.Inbox,
    message: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(TmBorder),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = TmMuted, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(message, color = TmMuted, fontSize = 13.sp)
    }
}

/** Animated item entrance — wrap each list item */
@Composable
fun AnimatedListItem(
    index: Int,
    content: @Composable () -> Unit
) {
    val visible = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible.value = true }
    AnimatedVisibility(
        visible = visible.value,
        enter = fadeIn(tween(300, delayMillis = index * 50)) +
                slideInVertically(tween(300, delayMillis = index * 50)) { it / 4 }
    ) {
        content()
    }
}

/** Gradient hero box used for wallet/finance cards */
@Composable
fun GradientHeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(TmGradientStart, TmGradientEnd),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
            .padding(18.dp)
    ) {
        Column(content = content)
    }
}

/** Feedback banner for success/error messages */
@Composable
fun FeedbackBanner(
    feedback: Pair<Boolean, String>?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = feedback != null,
        enter = fadeIn(tween(200)) + expandVertically(tween(200)),
        exit = fadeOut(tween(200)) + shrinkVertically(tween(200)),
        modifier = modifier
    ) {
        feedback?.let { (ok, msg) ->
            Surface(
                color = if (ok) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (ok) Icons.Default.CheckCircle else Icons.Default.Error,
                        null,
                        tint = if (ok) TmGreen else TmRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(msg, color = if (ok) TmGreen else TmRed, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

// ════════════════════════════ SERVER CONFIG DIALOG ════════════════════════════

@Composable
fun ServerConfigDialog(
    sessionManager: SessionManager,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var url by remember { mutableStateOf(sessionManager.getServerUrl()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Settings, contentDescription = null, tint = TmBlue) },
        title = { Text("Kết nối Backend", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Chọn địa chỉ kết nối Backend:", fontSize = 13.sp, color = TmMuted)
                OutlinedButton(
                    onClick = { url = SessionManager.DEFAULT_USB_URL },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("📱 USB (127.0.0.1:8080)") }

                OutlinedButton(
                    onClick = { url = SessionManager.DEFAULT_LAN_URL },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("📶 Wi-Fi LAN (10.18.250.68:8080)") }

                OutlinedButton(
                    onClick = { url = SessionManager.DEFAULT_EMULATOR_URL },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("🖥 Emulator (10.0.2.2:8080)") }

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL tùy chỉnh") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    sessionManager.setServerUrl(url.trim())
                    onSaved()
                },
                shape = RoundedCornerShape(10.dp)
            ) { Text("Lưu & Kết nối lại") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}

// ════════════════════════════ NOTIFICATIONS DIALOG ════════════════════════════

@Composable
fun NotificationsDialog(
    api: PartnerApi,
    onDismiss: () -> Unit,
    onReadChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<NotificationDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                list = api.getNotifications()
            } catch (e: Exception) {
                error = ApiClient.extractErrorMessage(e)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Notifications, null, tint = TmBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("Thông báo", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Row {
                        IconButton(onClick = {
                            scope.launch {
                                runCatching { api.markAllNotificationsRead() }
                                load()
                                onReadChanged()
                            }
                        }) {
                            Icon(Icons.Default.DoneAll, contentDescription = "Đọc tất cả", tint = TmBlue)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Đóng")
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TmBlue, strokeWidth = 3.dp)
                    }
                } else if (error != null) {
                    Text(error!!, color = TmRed, fontSize = 13.sp)
                } else if (list.isEmpty()) {
                    EmptyState(Icons.Default.NotificationsNone, "Chưa có thông báo mới")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(list, key = { it.id }) { n ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (n.isRead) Color(0xFFF8FAFC) else Color(0xFFE0F2FE)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(n.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TmSlate)
                                        Spacer(Modifier.height(2.dp))
                                        Text(n.message, fontSize = 12.sp, color = Color(0xFF334155))
                                        if (!n.createdAt.isNullOrBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(n.createdAt, fontSize = 10.sp, color = TmMuted)
                                        }
                                    }
                                    if (!n.isRead) {
                                        IconButton(onClick = {
                                            scope.launch {
                                                runCatching { api.markNotificationRead(n.id) }
                                                load()
                                                onReadChanged()
                                            }
                                        }) {
                                            Icon(Icons.Default.CheckCircle, null, tint = TmBlue, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
