package com.travelmate.partner.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.partner.data.local.SessionManager
import com.travelmate.partner.data.model.PartnerDashboardDto
import com.travelmate.partner.data.remote.ApiClient
import com.travelmate.partner.data.remote.PartnerApi
import com.travelmate.partner.ui.components.*
import com.travelmate.partner.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    api: PartnerApi,
    sessionManager: SessionManager,
    onNavigateProperties: () -> Unit,
    onNavigateBookings: () -> Unit,
    onNavigateFinance: () -> Unit,
    onNavigateAccount: () -> Unit,
    onServerChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<PartnerDashboardDto?>(null) }
    var unreadCount by remember { mutableStateOf(0L) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                val res = api.getDashboard()
                if (res.success && res.data != null) {
                    data = res.data
                } else {
                    error = res.message ?: "Không tải được tổng quan"
                }
                runCatching { api.getNotificationCount() }.onSuccess { unreadCount = it.count }
            } catch (e: Exception) {
                error = ApiClient.extractErrorMessage(e, "Không kết nối được server")
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TmBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ═══════════════════════ HEADER ═══════════════════════
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TravelMatePartnerLogo()
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showNotifications = true }) {
                    BadgedBox(
                        badge = {
                            if (unreadCount > 0) {
                                Badge(containerColor = TmRed) {
                                    Text(
                                        if (unreadCount > 9) "9+" else "$unreadCount",
                                        color = Color.White,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = "Thông báo", tint = TmSlate)
                    }
                }
                IconButton(onClick = { showServerDialog = true }) {
                    Icon(Icons.Default.Settings, contentDescription = "Server", tint = TmSlate)
                }
                IconButton(onClick = { load() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Làm mới", tint = TmBlue)
                }
            }
        }

        // ═══════════════════════ LOADING STATE ═══════════════════════
        if (loading && data == null) {
            ShimmerList(count = 4)
            return@Column
        }

        // ═══════════════════════ ERROR STATE ═══════════════════════
        error?.let { msg ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(msg, color = TmRed, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { load() }) { Text("Thử lại") }
                        OutlinedButton(onClick = { showServerDialog = true }) { Text("Đổi Server") }
                    }
                }
            }
        }

        // ═══════════════════════ DATA CONTENT ═══════════════════════
        data?.let { d ->
            val uWord = unitWord(d.partnerPropertyType)

            // Track section visibility
            val sectionsVisible = remember { mutableStateOf(false) }
            LaunchedEffect(d) { sectionsVisible.value = true }

            // ─── 1. HERO WALLET CARD with animated balance ───
            val targetBalance = d.availableWalletBalance.toFloat()
            val animatedBalance by animateFloatAsState(
                targetValue = targetBalance,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                label = "balanceCountUp"
            )

            GradientHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            d.partnerName ?: "Đối tác TravelMate",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Loại hình: ${propertyTypeLabel(d.partnerPropertyType)} (${d.totalAccom} cơ sở)",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp
                        )
                    }
                    StatusBadge(
                        label = d.partnerPropertyType ?: "PARTNER",
                        bgColor = TmYellow,
                        textColor = TmSlate
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    "Số dư ví khả dụng (nhận từ Admin)",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp
                )
                Text(
                    formatVnd(animatedBalance.toDouble()),
                    color = TmYellow,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Chờ quyết toán Admin", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)
                        Text(
                            formatVnd(d.pendingSettlementAmount),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Doanh thu tháng này", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)
                        Text(
                            formatVnd(d.monthlyRevenue),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    TextButton(
                        onClick = onNavigateFinance,
                        colors = ButtonDefaults.textButtonColors(contentColor = TmYellow)
                    ) {
                        Text("Ví & Rút tiền →", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // ─── 2. VIỆC CẦN XỬ LÝ HÔM NAY — compact KpiChips ───
            AnimatedVisibility(
                visible = sectionsVisible.value,
                enter = fadeIn(tween(400, delayMillis = 100)) + slideInVertically(tween(400, delayMillis = 100)) { it / 3 }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = "Việc cần xử lý hôm nay")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KpiChip(
                            icon = Icons.AutoMirrored.Filled.Login,
                            value = "${d.checkinTodayCount}",
                            label = "Chờ check-in",
                            accent = TmBlue,
                            modifier = Modifier.clickable { onNavigateBookings() }
                        )
                        KpiChip(
                            icon = Icons.AutoMirrored.Filled.Logout,
                            value = "${d.checkoutTodayCount}",
                            label = "Chờ check-out",
                            accent = TmOrange,
                            modifier = Modifier.clickable { onNavigateBookings() }
                        )
                        KpiChip(
                            icon = Icons.Default.AttachMoney,
                            value = "${d.depositPendingCollectCount}",
                            label = "Thu 70% tại quầy",
                            accent = TmRed,
                            modifier = Modifier.clickable { onNavigateBookings() }
                        )
                    }
                }
            }

            // ─── 3. ROOM STATUS — progress bar + text ───
            AnimatedVisibility(
                visible = sectionsVisible.value,
                enter = fadeIn(tween(400, delayMillis = 200)) + slideInVertically(tween(400, delayMillis = 200)) { it / 3 }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = "Tình trạng $uWord & cơ sở")
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateProperties() }
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Tổng quota $uWord hôm nay",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    "${d.dashFreeRooms}/${d.dashTotalRooms} trống",
                                    color = TmGreen,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                            }

                            // Progress bar for occupancy
                            val occupancyFraction = if (d.dashTotalRooms > 0) {
                                (d.dashTotalRooms - d.dashFreeRooms).toFloat() / d.dashTotalRooms.toFloat()
                            } else 0f
                            val animatedProgress by animateFloatAsState(
                                targetValue = occupancyFraction,
                                animationSpec = tween(800, easing = FastOutSlowInEasing),
                                label = "roomProgress"
                            )
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = TmBlue,
                                trackColor = TmBorder
                            )

                            // Compact stat chips row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MiniStatChip("Còn trống", "${d.dashFreeRooms}", Color(0xFFDCFCE7), Color(0xFF15803D), Modifier.weight(1f))
                                MiniStatChip("Đang ở", "${d.dashCheckedIn}", Color(0xFFE0F2FE), TmBlueDark, Modifier.weight(1f))
                                MiniStatChip("Giữ online", "${d.dashHeldOnline}", Color(0xFFFEF3C7), Color(0xFFB45309), Modifier.weight(1f))
                                MiniStatChip("Quầy/Khóa", "${d.dashBlocked}", Color(0xFFF1F5F9), TmSlate, Modifier.weight(1f))
                            }

                            HorizontalDivider(color = TmBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Cơ sở: ${d.approvedAccom} duyệt · ${d.pendingAccom} chờ · ${d.rejectedAccom} từ chối",
                                    fontSize = 12.sp,
                                    color = TmMuted
                                )
                                Text("Quản lý →", color = TmBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // ─── 4. QUICK ACTIONS — using component QuickActionTile ───
            AnimatedVisibility(
                visible = sectionsVisible.value,
                enter = fadeIn(tween(400, delayMillis = 300)) + slideInVertically(tween(400, delayMillis = 300)) { it / 3 }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = "Thao tác nhanh")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickActionTile("Cơ sở & Phòng", Icons.Default.Apartment, TmBlue, onNavigateProperties, Modifier.weight(1f))
                        QuickActionTile("Đơn đặt", Icons.AutoMirrored.Filled.EventNote, TmOrange, onNavigateBookings, Modifier.weight(1f))
                        QuickActionTile("Tiền & Ví", Icons.Default.AccountBalanceWallet, TmGreen, onNavigateFinance, Modifier.weight(1f))
                        QuickActionTile("Voucher & Hỗ trợ", Icons.Default.ConfirmationNumber, TmBlueDark, onNavigateAccount, Modifier.weight(1f))
                    }
                }
            }

            // ─── 5. RECENT BOOKINGS — simplified cards + staggered animation ───
            AnimatedVisibility(
                visible = sectionsVisible.value,
                enter = fadeIn(tween(400, delayMillis = 400)) + slideInVertically(tween(400, delayMillis = 400)) { it / 3 }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Đơn đặt gần đây (${d.totalBookings})",
                        actionLabel = "Xem tất cả",
                        onAction = onNavigateBookings
                    )

                    if (d.recentBookings.isEmpty()) {
                        EmptyState(
                            icon = Icons.AutoMirrored.Filled.EventNote,
                            message = "Chưa có đơn đặt nào."
                        )
                    } else {
                        d.recentBookings.forEachIndexed { index, b ->
                            val (lbl, bg, fg) = bookingStatusStyle(b.bookingStatus)
                            AnimatedListItem(index = index) {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onNavigateBookings() }
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        // Row 1: booking code + status badge
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                b.bookingCode,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.sp,
                                                color = TmBlueDark
                                            )
                                            StatusBadge(lbl, bg, fg)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        // Row 2: room name
                                        Text(
                                            b.roomName ?: "",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        // Row 3: customer name
                                        Text(
                                            "Khách: ${b.customerName ?: "—"}",
                                            fontSize = 11.sp,
                                            color = TmMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        // Row 4: check-in date + total amount
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                "Nhận: ${b.checkIn ?: "—"}",
                                                fontSize = 11.sp,
                                                color = TmMuted
                                            )
                                            Text(
                                                formatVnd(b.totalAmount),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TmSlate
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
    }

    // ═══════════════════════ DIALOGS ═══════════════════════
    if (showNotifications) {
        NotificationsDialog(
            api = api,
            onDismiss = { showNotifications = false },
            onReadChanged = {
                scope.launch {
                    runCatching { api.getNotificationCount() }.onSuccess { unreadCount = it.count }
                }
            }
        )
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
private fun MiniStatChip(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(color = bg, shape = RoundedCornerShape(10.dp), modifier = modifier) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = fg)
            Text(label, fontSize = 10.sp, color = fg, maxLines = 1)
        }
    }
}
