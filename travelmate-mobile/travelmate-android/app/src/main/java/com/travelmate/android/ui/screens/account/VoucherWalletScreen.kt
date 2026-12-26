package com.travelmate.android.ui.screens.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.VoucherDto
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.account.AccountPolicy
import com.travelmate.android.ui.components.account.AccountTopBar
import com.travelmate.android.ui.components.account.VoucherWalletFilter
import com.travelmate.android.ui.components.account.parseApiErrorMessage
import com.travelmate.android.ui.components.home.HomeFeedPolicy
import com.travelmate.android.ui.components.home.VoucherDetailBottomSheet
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.launch

@Composable
fun VoucherWalletScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var activeVouchers by remember { mutableStateOf<List<VoucherDto>>(emptyList()) }
    var selectedFilter by remember { mutableStateOf(VoucherWalletFilter.ALL) }
    var detailVoucher by remember { mutableStateOf<VoucherDto?>(null) }

    fun loadVouchers() {
        scope.launch {
            loading = true
            loadError = null
            runCatching { api.getVouchers() }
                .onSuccess { res ->
                    if (res.success) {
                        val validList = (res.data ?: emptyList()).filter { AccountPolicy.isVoucherUsableNow(it) }
                        activeVouchers = validList
                        val filters = AccountPolicy.availableWalletFilters(validList)
                        if (selectedFilter !in filters) selectedFilter = VoucherWalletFilter.ALL
                    } else {
                        loadError = res.message ?: "Không thể tải kho voucher."
                    }
                }
                .onFailure { ex ->
                    loadError = parseApiErrorMessage(ex, "Không thể tải kho voucher.")
                }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadVouchers()
    }

    fun copyCode(voucher: VoucherDto) {
        clipboard.setText(AnnotatedString(voucher.code))
        scope.launch {
            snackbarHostState.showSnackbar("Đã sao chép mã ${voucher.code}")
        }
    }

    VoucherWalletContent(
        loading = loading,
        loadError = loadError,
        activeVouchers = activeVouchers,
        selectedFilter = selectedFilter,
        snackbarHostState = snackbarHostState,
        onSelectFilter = { selectedFilter = it },
        onOpenVoucherDetail = { detailVoucher = it },
        onCopyCode = ::copyCode,
        onRetry = ::loadVouchers,
        onBack = onBack
    )

    VoucherDetailBottomSheet(
        voucher = detailVoucher,
        sessionManager = sessionManager,
        onDismiss = { detailVoucher = null },
        onCopyCode = ::copyCode
    )
}

@Composable
fun VoucherWalletContent(
    loading: Boolean,
    loadError: String?,
    activeVouchers: List<VoucherDto>,
    selectedFilter: VoucherWalletFilter,
    snackbarHostState: SnackbarHostState,
    onSelectFilter: (VoucherWalletFilter) -> Unit,
    onOpenVoucherDetail: (VoucherDto) -> Unit,
    onCopyCode: (VoucherDto) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    val availableFilters = remember(activeVouchers) {
        AccountPolicy.availableWalletFilters(activeVouchers)
    }
    val filteredVouchers = remember(activeVouchers, selectedFilter) {
        activeVouchers.filter { AccountPolicy.matchesWalletFilter(it, selectedFilter) }
    }

    Scaffold(
        containerColor = TmPageBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AccountTopBar(title = "Kho voucher", onBack = onBack, showBottomBorder = false)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Surface(color = Color.White) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableFilters.forEach { filter ->
                        val active = filter == selectedFilter
                        Surface(
                            onClick = { onSelectFilter(filter) },
                            shape = RoundedCornerShape(50),
                            color = if (active) TmPrimaryButton else TmIceBlue,
                            modifier = Modifier.heightIn(min = 38.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    color = if (active) Color.White else TmNavy,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            when {
                loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TmHeroBlue)
                    }
                }

                loadError != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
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
                            Text("Thử lại")
                        }
                    }
                }

                filteredVouchers.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ConfirmationNumber,
                            contentDescription = null,
                            tint = TmMuted,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Hiện chưa có voucher phù hợp",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TmTextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Thử chuyển sang mục Tất cả hoặc quay lại khi có chương trình ưu đãi mới.",
                            fontSize = 13.sp,
                            color = TmMuted
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredVouchers, key = { it.id }) { voucher ->
                            WalletVoucherCard(
                                voucher = voucher,
                                onCardClick = { onOpenVoucherDetail(voucher) },
                                onCopyClick = { onCopyCode(voucher) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletVoucherCard(
    voucher: VoucherDto,
    onCardClick: () -> Unit,
    onCopyClick: () -> Unit
) {
    val icon = when (voucher.targetType?.uppercase()) {
        "TOUR_ONLY" -> Icons.Default.Map
        "COMBO_ONLY", "TOUR_AND_COMBO" -> Icons.Default.Luggage
        "ROOM_ONLY" -> Icons.Default.Hotel
        else -> Icons.Default.CardGiftcard
    }
    val heroValue = AccountPolicy.formatVoucherHeroValue(voucher)
    val title = HomeFeedPolicy.formatConciseVoucherTitle(voucher)
    val limitLine = AccountPolicy.formatVoucherLimitLine(voucher)
    val expiryLine = HomeFeedPolicy.formatVoucherExpiry(voucher.endDate)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onCardClick),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, TmBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Khối điểm nhấn giảm giá bên trái
            Box(
                modifier = Modifier
                    .width(98.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(TmNavy, Color(0xFF145299))
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Giảm",
                        color = Color(0xFFD6E8FF),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = heroValue,
                        color = Color.White,
                        fontSize = if (heroValue.length <= 4) 21.sp else 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }

            // Nội dung voucher + nút Sao chép bên phải
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = limitLine,
                        fontSize = 12.5.sp,
                        color = TmTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!expiryLine.isNullOrBlank()) {
                        Text(
                            text = expiryLine,
                            fontSize = 11.5.sp,
                            color = TmMuted,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = voucher.code,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmPrimaryButton,
                        maxLines = 1
                    )
                    Text(
                        text = "Điều kiện áp dụng",
                        fontSize = 11.5.sp,
                        color = TmMuted
                    )
                }

                Button(
                    onClick = onCopyClick,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TmPrimaryButton,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 42.dp)
                ) {
                    Text(
                        text = "Sao chép",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun VoucherWalletPreview() {
    TravelMateTheme {
        VoucherWalletContent(
            loading = false,
            loadError = null,
            activeVouchers = listOf(
                VoucherDto(
                    id = 1L,
                    code = "COMBO15",
                    name = "Combo Tour & Lưu trú",
                    description = "Áp dụng cho Combo",
                    discountType = "PERCENT",
                    discountValue = 15.0,
                    maxDiscountAmount = 500000.0,
                    minOrderAmount = 0.0,
                    startDate = "2026-01-01",
                    endDate = "2026-12-31",
                    targetType = "COMBO_ONLY",
                    currentlyValid = true
                ),
                VoucherDto(
                    id = 2L,
                    code = "WELCOME50",
                    name = "Ưu đãi chào mừng",
                    description = null,
                    discountType = "FIXED",
                    discountValue = 50000.0,
                    maxDiscountAmount = null,
                    minOrderAmount = 200000.0,
                    startDate = "2026-01-01",
                    endDate = "2026-12-31",
                    targetType = "ALL",
                    currentlyValid = true
                )
            ),
            selectedFilter = VoucherWalletFilter.ALL,
            snackbarHostState = remember { SnackbarHostState() },
            onSelectFilter = {},
            onOpenVoucherDetail = {},
            onCopyCode = {},
            onRetry = {},
            onBack = {}
        )
    }
}
