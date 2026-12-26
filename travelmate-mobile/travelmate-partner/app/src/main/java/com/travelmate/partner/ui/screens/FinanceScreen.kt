package com.travelmate.partner.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.travelmate.partner.data.model.*
import com.travelmate.partner.data.remote.ApiClient
import com.travelmate.partner.data.remote.PartnerApi
import com.travelmate.partner.ui.components.*
import com.travelmate.partner.ui.theme.*
import kotlinx.coroutines.launch

// ════════════════════════════ MAIN SCREEN ════════════════════════════

@Composable
fun FinanceScreen(api: PartnerApi) {
    val scope = rememberCoroutineScope()
    var subTab by remember { mutableIntStateOf(0) } // 0 = Ví & Rút tiền, 1 = Quyết toán Admin, 2 = Doanh thu

    var walletData by remember { mutableStateOf<PartnerWalletOverviewResponse?>(null) }
    var settlementsData by remember { mutableStateOf<PartnerSettlementsResponse?>(null) }
    var revenueData by remember { mutableStateOf<PartnerRevenueResponse?>(null) }

    var loading by remember { mutableStateOf(true) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var showBankDialog by remember { mutableStateOf(false) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var settlementDetail by remember { mutableStateOf<PartnerSettlementDetailResponse?>(null) }

    fun loadAll() {
        scope.launch {
            loading = true
            try {
                api.getWallet().let { if (it.success && it.data != null) walletData = it.data }
                api.getSettlements().let { if (it.success && it.data != null) settlementsData = it.data }
                api.getRevenue().let { if (it.success && it.data != null) revenueData = it.data }
            } catch (e: Exception) {
                feedback = false to ApiClient.extractErrorMessage(e)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadAll() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TmBg)
            .padding(16.dp)
    ) {
        // ── Header ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Tiền thu từ Admin",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp,
                    color = TmSlate
                )
                Text(
                    "Ví quyết toán, đối soát hàng tháng & doanh thu",
                    fontSize = 12.sp,
                    color = TmMuted
                )
            }
            IconButton(onClick = { loadAll() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Làm mới", tint = TmBlue)
            }
        }

        Spacer(Modifier.height(8.dp))

        // ── Tabs ──
        TabRow(
            selectedTabIndex = subTab,
            containerColor = Color.White
        ) {
            Tab(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                text = { Text("Ví & Rút tiền", fontSize = 12.sp, maxLines = 1) }
            )
            Tab(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                text = { Text("Quyết toán", fontSize = 12.sp, maxLines = 1) }
            )
            Tab(
                selected = subTab == 2,
                onClick = { subTab = 2 },
                text = { Text("Doanh thu", fontSize = 12.sp, maxLines = 1) }
            )
        }

        // ── Feedback Banner ──
        FeedbackBanner(
            feedback = feedback,
            onDismiss = { feedback = null },
            modifier = Modifier.padding(top = 8.dp)
        )

        Spacer(Modifier.height(10.dp))

        // ── Content with animated transition ──
        if (loading && walletData == null && settlementsData == null) {
            ShimmerList(count = 5)
        } else {
            Crossfade(
                targetState = subTab,
                animationSpec = tween(350),
                label = "financeTabCrossfade"
            ) { tab ->
                when (tab) {
                    0 -> WalletTabContent(
                        wallet = walletData,
                        onOpenBank = { showBankDialog = true },
                        onOpenWithdraw = { showWithdrawDialog = true }
                    )

                    1 -> SettlementsTabContent(
                        data = settlementsData,
                        onOpenDetail = { settlementId ->
                            scope.launch {
                                try {
                                    val r = api.getSettlementDetail(settlementId)
                                    if (r.success && r.data != null) {
                                        settlementDetail = r.data
                                    } else {
                                        feedback =
                                            false to (r.message ?: "Không tải được chi tiết quyết toán")
                                    }
                                } catch (e: Exception) {
                                    feedback = false to ApiClient.extractErrorMessage(e)
                                }
                            }
                        }
                    )

                    2 -> RevenueTabContent(data = revenueData)
                }
            }
        }
    }

    // ── Dialogs ──
    if (showBankDialog && walletData != null) {
        BankInfoDialog(
            wallet = walletData!!,
            api = api,
            onDismiss = { showBankDialog = false },
            onSaved = { updated ->
                walletData = updated
                showBankDialog = false
                feedback = true to "Đã cập nhật tài khoản ngân hàng nhận tiền!"
            }
        )
    }

    if (showWithdrawDialog && walletData != null) {
        WithdrawDialog(
            wallet = walletData!!,
            api = api,
            onDismiss = { showWithdrawDialog = false },
            onRequested = { msg ->
                showWithdrawDialog = false
                feedback = true to msg
                loadAll()
            }
        )
    }

    settlementDetail?.let { detail ->
        SettlementDetailDialog(
            detail = detail,
            onDismiss = { settlementDetail = null }
        )
    }
}

// ════════════════════════════ ANIMATED BALANCE COUNTER ════════════════════════════

@Composable
private fun AnimatedBalanceText(
    targetValue: Double,
    modifier: Modifier = Modifier
) {
    var previousValue by remember { mutableDoubleStateOf(0.0) }
    val animatedValue by animateFloatAsState(
        targetValue = targetValue.toFloat(),
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "balanceCounter"
    )

    LaunchedEffect(targetValue) { previousValue = targetValue }

    Text(
        text = formatVnd(animatedValue.toDouble()),
        color = TmGoldLight,
        fontSize = 28.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

// ════════════════════════════ ANIMATED PRESS BUTTON ════════════════════════════

@Composable
private fun PressAnimatedButton(
    onClick: () -> Unit,
    colors: ButtonColors,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (isPressed) 0.94f else 1f,
        spring(dampingRatio = 0.6f),
        label = "btnScale"
    )

    Button(
        onClick = onClick,
        colors = colors,
        shape = shape,
        interactionSource = interactionSource,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        content = content
    )
}

// ════════════════════════════ WALLET TAB ════════════════════════════

@Composable
private fun WalletTabContent(
    wallet: PartnerWalletOverviewResponse?,
    onOpenBank: () -> Unit,
    onOpenWithdraw: () -> Unit
) {
    if (wallet == null) return

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // ── Hero Card ──
        item {
            AnimatedListItem(index = 0) {
                GradientHeroCard {
                    Text(
                        "Số dư khả dụng trong ví",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    AnimatedBalanceText(targetValue = wallet.availableBalance)
                    Spacer(Modifier.height(10.dp))

                    // Compact stats row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WalletStatChip(
                            icon = Icons.Default.HourglassTop,
                            label = "Chờ rút",
                            value = formatVnd(wallet.pendingWithdrawalAmount),
                            modifier = Modifier.weight(1f)
                        )
                        WalletStatChip(
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            label = "Tổng nhận",
                            value = formatVnd(wallet.totalEarnedAmount),
                            modifier = Modifier.weight(1f)
                        )
                        WalletStatChip(
                            icon = Icons.AutoMirrored.Filled.CallMade,
                            label = "Đã rút",
                            value = formatVnd(wallet.totalWithdrawnAmount),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Action buttons with press animation
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PressAnimatedButton(
                            onClick = onOpenWithdraw,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TmYellow,
                                contentColor = TmSlate
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.AccountBalanceWallet,
                                null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Rút tiền về TK",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                        PressAnimatedButton(
                            onClick = onOpenBank,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.15f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.AccountBalance,
                                null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("TK Ngân hàng", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // ── Bank Info Card ──
        item {
            AnimatedListItem(index = 1) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (wallet.hasBankInfo) TmGreen.copy(alpha = 0.1f)
                                        else TmOrange.copy(alpha = 0.1f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.AccountBalance,
                                    null,
                                    tint = if (wallet.hasBankInfo) TmGreen else TmOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    "Tài khoản nhận tiền",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                if (wallet.hasBankInfo) {
                                    Text(
                                        "${wallet.bankName} · ${wallet.maskedBankAccountNumber} · ${wallet.bankAccountHolder}",
                                        fontSize = 11.sp,
                                        color = TmGreen,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Text(
                                        "Chưa cấu hình (bắt buộc trước khi rút)",
                                        fontSize = 11.sp,
                                        color = TmOrange
                                    )
                                }
                            }
                        }
                        TextButton(onClick = onOpenBank) { Text("Sửa", fontSize = 12.sp) }
                    }
                }
            }
        }

        // ── Withdrawals section ──
        item {
            AnimatedListItem(index = 2) {
                SectionHeader(title = "Yêu cầu rút tiền (${wallet.withdrawals.size})")
            }
        }

        if (wallet.withdrawals.isEmpty()) {
            item {
                AnimatedListItem(index = 3) {
                    EmptyState(
                        icon = Icons.Default.MoneyOff,
                        message = "Chưa có yêu cầu rút tiền nào."
                    )
                }
            }
        } else {
            itemsIndexed(wallet.withdrawals, key = { _, w -> w.id }) { idx, w ->
                val (stLbl, stBg, stFg) = when (w.withdrawalStatus) {
                    "PAID" -> Triple("Admin đã CK", Color(0xFFDCFCE7), TmGreen)
                    "REJECTED" -> Triple("Từ chối (hoàn ví)", Color(0xFFFEE2E2), TmRed)
                    else -> Triple("Chờ Admin xử lý", Color(0xFFFEF3C7), Color(0xFFB45309))
                }
                AnimatedListItem(index = idx + 3) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Icon
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(stBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    when (w.withdrawalStatus) {
                                        "PAID" -> Icons.Default.CheckCircle
                                        "REJECTED" -> Icons.Default.Cancel
                                        else -> Icons.Default.Schedule
                                    },
                                    null,
                                    tint = stFg,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            // Amount + code
                            Column(Modifier.weight(1f)) {
                                Text(
                                    formatVnd(w.amount),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = TmSlate
                                )
                                Text(
                                    w.requestCode ?: "#${w.id}",
                                    fontSize = 11.sp,
                                    color = TmMuted,
                                    maxLines = 1
                                )
                            }
                            // Status badge
                            StatusBadge(stLbl, stBg, stFg)
                        }
                        // Admin note (if any), shown below
                        if (!w.adminNote.isNullOrBlank()) {
                            Text(
                                "Admin: ${w.adminNote}",
                                fontSize = 11.sp,
                                color = TmBlueDark,
                                modifier = Modifier.padding(
                                    start = 58.dp,
                                    end = 12.dp,
                                    bottom = 10.dp
                                )
                            )
                        }
                    }
                }
            }
        }

        // ── Transaction history ──
        item {
            SectionHeader(title = "Lịch sử biến động ví (${wallet.transactions.size})")
        }

        if (wallet.transactions.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    message = "Chưa có giao dịch ví."
                )
            }
        } else {
            itemsIndexed(
                wallet.transactions,
                key = { _, tx -> tx.id }
            ) { idx, tx ->
                val isIn = tx.direction == "IN"
                val isOut = tx.direction == "OUT"
                AnimatedListItem(index = idx) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isIn) TmGreen.copy(alpha = 0.1f)
                                            else if (isOut) TmRed.copy(alpha = 0.1f)
                                            else TmBlue.copy(alpha = 0.1f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (isIn) Icons.Default.ArrowDownward
                                        else if (isOut) Icons.Default.ArrowUpward
                                        else Icons.Default.SwapHoriz,
                                        null,
                                        tint = if (isIn) TmGreen else if (isOut) TmRed else TmBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        tx.description ?: tx.transactionType ?: "Giao dịch",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "Sau: ${formatVnd(tx.balanceAfter)}",
                                        fontSize = 10.sp,
                                        color = TmMuted
                                    )
                                }
                            }
                            Text(
                                (if (isIn) "+" else if (isOut) "-" else "") + formatVnd(tx.amount),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = if (isIn) TmGreen else if (isOut) TmRed else TmBlueDark
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Mini stat chip inside the wallet hero */
@Composable
private fun WalletStatChip(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.1f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
            Spacer(Modifier.height(2.dp))
            Text(
                value,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(label, color = Color.White.copy(alpha = 0.65f), fontSize = 9.sp, maxLines = 1)
        }
    }
}

// ════════════════════════════ SETTLEMENTS TAB ════════════════════════════

@Composable
private fun SettlementsTabContent(
    data: PartnerSettlementsResponse?,
    onOpenDetail: (Long) -> Unit
) {
    if (data == null) return

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // KPI Row
        item {
            AnimatedListItem(index = 0) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnimatedKpiCard(
                        title = "Chờ Admin chi",
                        value = formatVnd(data.totalPending),
                        accent = TmOrange,
                        subtitle = "${data.pendingCount} kỳ",
                        icon = Icons.Default.HourglassTop,
                        modifier = Modifier.weight(1f)
                    )
                    AnimatedKpiCard(
                        title = "Đã quyết toán",
                        value = formatVnd(data.totalPaid),
                        accent = TmGreen,
                        subtitle = "${data.paidCount} kỳ",
                        icon = Icons.Default.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (data.settlements.isEmpty()) {
            item {
                AnimatedListItem(index = 1) {
                    EmptyState(
                        icon = Icons.Default.Assessment,
                        message = "Chưa có kỳ quyết toán hàng tháng nào từ Admin."
                    )
                }
            }
        } else {
            itemsIndexed(data.settlements, key = { _, s -> s.id }) { idx, s ->
                val paid = s.settlementStatus == "PAID"
                AnimatedListItem(index = idx + 1) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDetail(s.id) }
                    ) {
                        Column(
                            Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Period + Status
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Kỳ ${s.periodStart ?: ""} → ${s.periodEnd ?: ""}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = TmBlueDark
                                )
                                StatusBadge(
                                    if (paid) "Đã cộng vào ví" else "Chờ Admin chi",
                                    if (paid) Color(0xFFDCFCE7) else Color(0xFFFEF3C7),
                                    if (paid) TmGreen else Color(0xFFB45309)
                                )
                            }
                            // Payout row
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Thực nhận:",
                                    fontSize = 12.sp,
                                    color = TmMuted
                                )
                                Text(
                                    formatVnd(s.payoutAmount),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TmGreen
                                )
                            }
                            // Hint
                            Text(
                                "Bấm để xem đối soát chi tiết →",
                                fontSize = 11.sp,
                                color = TmBlue
                            )
                        }
                    }
                }
            }
        }
    }
}

// ════════════════════════════ REVENUE TAB ════════════════════════════

@Composable
private fun RevenueTabContent(data: PartnerRevenueResponse?) {
    if (data == null) return
    val sum = data.summary

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // KPI cards
        item {
            AnimatedListItem(index = 0) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AnimatedKpiCard(
                            title = "Thực nhận từ Admin",
                            value = formatVnd(sum.totalPayout),
                            accent = TmGreen,
                            subtitle = "${sum.totalBookings} giao dịch",
                            icon = Icons.Default.Payments,
                            modifier = Modifier.weight(1f)
                        )
                        AnimatedKpiCard(
                            title = "Thu online (Gross)",
                            value = formatVnd(sum.totalGross),
                            accent = TmBlueDark,
                            icon = Icons.Default.Language,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AnimatedKpiCard(
                            title = "Hoa hồng nền tảng",
                            value = formatVnd(sum.totalCommission),
                            accent = TmOrange,
                            icon = Icons.Default.Percent,
                            modifier = Modifier.weight(1f)
                        )
                        AnimatedKpiCard(
                            title = "Thu tại quầy (70%)",
                            value = formatVnd(sum.totalOnsiteAmount),
                            accent = TmSlate,
                            icon = Icons.Default.Storefront,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (data.items.isEmpty()) {
            item {
                AnimatedListItem(index = 1) {
                    EmptyState(
                        icon = Icons.Default.BarChart,
                        message = "Chưa có giao dịch doanh thu nào."
                    )
                }
            }
        } else {
            itemsIndexed(data.items) { idx, item ->
                AnimatedListItem(index = idx + 1) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.bookingCode ?: "—",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = TmBlueDark,
                                    maxLines = 1
                                )
                                Text(
                                    "${item.accommodationName ?: ""} · ${item.roomName ?: ""} (${roomCategoryLabel(item.roomCategory)})",
                                    fontSize = 11.sp,
                                    color = TmMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                formatVnd(item.partnerNetAmount),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = TmGreen
                            )
                        }
                    }
                }
            }
        }
    }
}

// ════════════════════════════ BANK INFO DIALOG ════════════════════════════

@Composable
private fun BankInfoDialog(
    wallet: PartnerWalletOverviewResponse,
    api: PartnerApi,
    onDismiss: () -> Unit,
    onSaved: (PartnerWalletOverviewResponse) -> Unit
) {
    val scope = rememberCoroutineScope()
    var bankName by remember { mutableStateOf(wallet.bankName ?: "") }
    var accNumber by remember { mutableStateOf(wallet.bankAccountNumber ?: "") }
    var holder by remember { mutableStateOf(wallet.bankAccountHolder ?: "") }
    var branch by remember { mutableStateOf(wallet.bankBranch ?: "") }
    var saving by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Header
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TmBlue.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AccountBalance,
                                null,
                                tint = TmBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Tài khoản Ngân hàng nhận tiền",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp))
                    }
                }

                HorizontalDivider(color = TmBorder)

                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = { Text("Tên ngân hàng * (VD: Vietcombank)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = accNumber,
                    onValueChange = { accNumber = it.filter(Char::isDigit) },
                    label = { Text("Số tài khoản * (6-30 số)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = holder,
                    onValueChange = { holder = it },
                    label = { Text("Tên chủ tài khoản *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = branch,
                    onValueChange = { branch = it },
                    label = { Text("Chi nhánh (tùy chọn)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                err?.let {
                    Text(it, color = TmRed, fontSize = 12.sp)
                }

                // Actions
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(onClick = onDismiss) { Text("Hủy") }
                    Button(
                        enabled = !saving,
                        onClick = {
                            scope.launch {
                                saving = true
                                err = null
                                try {
                                    val res = api.updateBankInfo(
                                        UpdateBankInfoRequest(
                                            bankName = bankName.trim(),
                                            bankAccountNumber = accNumber.trim(),
                                            bankAccountHolder = holder.trim(),
                                            bankBranch = branch.trim().ifBlank { null }
                                        )
                                    )
                                    if (res.success && res.data != null) {
                                        onSaved(res.data)
                                    } else {
                                        err = res.message ?: "Lưu thất bại"
                                    }
                                } catch (e: Exception) {
                                    err = ApiClient.extractErrorMessage(e)
                                } finally {
                                    saving = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (saving) "Đang lưu..." else "Lưu ngân hàng")
                    }
                }
            }
        }
    }
}

// ════════════════════════════ WITHDRAW DIALOG ════════════════════════════

@Composable
private fun WithdrawDialog(
    wallet: PartnerWalletOverviewResponse,
    api: PartnerApi,
    onDismiss: () -> Unit,
    onRequested: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var amount by remember {
        mutableStateOf(wallet.availableBalance.toLong().coerceAtLeast(0L).toString())
    }
    var saving by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Header
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TmYellow.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AccountBalanceWallet,
                                null,
                                tint = TmYellow,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Yêu cầu rút tiền từ Ví",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp))
                    }
                }

                HorizontalDivider(color = TmBorder)

                // Balance highlight
                Surface(
                    color = TmGreen.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.AccountBalanceWallet,
                            null,
                            tint = TmGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                "Số dư khả dụng",
                                fontSize = 11.sp,
                                color = TmMuted
                            )
                            Text(
                                formatVnd(wallet.availableBalance),
                                fontWeight = FontWeight.ExtraBold,
                                color = TmGreen,
                                fontSize = 16.sp
                            )
                        }
                    }
                }

                if (!wallet.hasBankInfo) {
                    Surface(
                        color = TmRed.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                null,
                                tint = TmRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                "Bạn chưa thiết lập tài khoản ngân hàng! Hãy lưu thông tin ngân hàng trước.",
                                color = TmRed,
                                fontSize = 12.sp
                            )
                        }
                    }
                } else {
                    Text(
                        "Nhận qua: ${wallet.bankName} (${wallet.maskedBankAccountNumber}) - ${wallet.bankAccountHolder}",
                        fontSize = 12.sp,
                        color = TmMuted
                    )
                }

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter(Char::isDigit) },
                    label = { Text("Số tiền muốn rút (VNĐ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                err?.let { Text(it, color = TmRed, fontSize = 12.sp) }

                // Actions
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(onClick = onDismiss) { Text("Đóng") }
                    Button(
                        enabled = !saving && wallet.hasBankInfo,
                        onClick = {
                            val v = amount.toDoubleOrNull() ?: 0.0
                            scope.launch {
                                saving = true
                                err = null
                                try {
                                    val res = api.requestWithdrawal(WithdrawalCreateRequest(v))
                                    if (res.success) {
                                        onRequested(
                                            res.message ?: "Đã gửi yêu cầu rút tiền tới Admin."
                                        )
                                    } else {
                                        err = res.message ?: "Không gửi được yêu cầu"
                                    }
                                } catch (e: Exception) {
                                    err = ApiClient.extractErrorMessage(e)
                                } finally {
                                    saving = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (saving) "Đang gửi..." else "Gửi yêu cầu")
                    }
                }
            }
        }
    }
}

// ════════════════════════════ SETTLEMENT DETAIL DIALOG ════════════════════════════

@Composable
private fun SettlementDetailDialog(
    detail: PartnerSettlementDetailResponse,
    onDismiss: () -> Unit
) {
    val s = detail.settlement

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
        ) {
            Column(Modifier.padding(20.dp)) {
                // Header
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Đối soát chi tiết",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = TmSlate
                        )
                        Text(
                            "Kỳ ${s.periodStart ?: ""} → ${s.periodEnd ?: ""}",
                            fontSize = 12.sp,
                            color = TmBlueDark
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Summary card
                Surface(
                    color = TmGreen.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Tổng thực nhận kỳ này",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TmSlate
                            )
                            Text(
                                formatVnd(s.payoutAmount),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TmGreen
                            )
                        }
                        HorizontalDivider(color = TmBorder.copy(alpha = 0.5f))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Thu online", fontSize = 11.sp, color = TmMuted)
                            Text(formatVnd(s.grossAmount), fontSize = 11.sp, color = TmSlate)
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Chiết khấu", fontSize = 11.sp, color = TmMuted)
                            Text(
                                "-${formatVnd(s.commissionAmount)}",
                                fontSize = 11.sp,
                                color = TmOrange
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Voucher", fontSize = 11.sp, color = TmMuted)
                            Text(
                                "-${formatVnd(s.voucherDeductionAmount)}",
                                fontSize = 11.sp,
                                color = TmOrange
                            )
                        }
                        if (!s.note.isNullOrBlank()) {
                            Text(
                                "Ghi chú Admin: ${s.note}",
                                fontSize = 11.sp,
                                color = TmBlueDark
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    "Danh sách booking trong kỳ (${detail.breakdown.size}):",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(8.dp))

                // Breakdown list with alternating backgrounds
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(detail.breakdown) { index, item ->
                        val bgColor =
                            if (index % 2 == 0) Color(0xFFF8FAFC) else Color.White
                        Surface(
                            color = bgColor,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.bookingCode ?: "—",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = TmBlueDark
                                    )
                                    Text(
                                        "${item.accName ?: ""} · ${item.roomName ?: ""}",
                                        fontSize = 10.sp,
                                        color = TmMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    formatVnd(item.partnerPayout),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = TmGreen
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Close button
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TmBlue)
                ) {
                    Text("Đóng", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
