package com.travelmate.android.ui.components.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.VoucherDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmSubtleText

@Composable
fun VoucherSection(
    vouchers: List<VoucherDto>,
    sessionManager: SessionManager,
    onSeeAllClick: () -> Unit,
    onCopyCode: (VoucherDto) -> Unit,
    onVoucherClick: (VoucherDto) -> Unit,
    modifier: Modifier = Modifier
) {
    if (vouchers.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(
            title = "Phiếu giảm giá đang áp dụng",
            actionText = "Xem tất cả",
            onActionClick = onSeeAllClick
        )

        Spacer(Modifier.height(12.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(vouchers, key = { it.id }) { voucher ->
                VoucherCard(
                    voucher = voucher,
                    sessionManager = sessionManager,
                    onCardClick = { onVoucherClick(voucher) },
                    onCopyClick = { onCopyCode(voucher) }
                )
            }
        }
    }
}

@Composable
fun VoucherCard(
    voucher: VoucherDto,
    sessionManager: SessionManager,
    onCardClick: () -> Unit,
    onCopyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bannerUrl = ApiClient.resolveImageUrl(sessionManager, voucher.imageUrl)
    val badgeText = HomeFeedPolicy.formatVoucherBadgeLabel(voucher)
    val expiryText = HomeFeedPolicy.formatVoucherExpiry(voucher.endDate) ?: "Đang áp dụng"

    Surface(
        modifier = modifier
            .width(272.dp)
            .clickable(onClick = onCardClick),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, Color(0xFFE6EEF7))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Visual block / Banner ưu đãi phía trên
            VoucherVisualBanner(
                bannerUrl = bannerUrl,
                voucher = voucher,
                badgeText = badgeText
            )

            HorizontalDivider(color = Color(0xFFEAF0F7))

            // 2. Mã nổi bật -> Tên ngắn -> Giảm giá & HSD -> Nút Sao chép mã
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TmIceBlue,
                        border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ConfirmationNumber,
                                contentDescription = null,
                                tint = TmHeroBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = voucher.code,
                                color = TmNavy,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }

                    Text(
                        text = "Chi tiết ›",
                        color = TmHeroBlue,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(7.dp))

                Text(
                    text = HomeFeedPolicy.formatConciseVoucherTitle(voucher),
                    color = TmNavy,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = HomeFeedPolicy.formatVoucherDiscountSummary(voucher),
                    color = Color(0xFFC2410C),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(2.dp))

                Text(
                    text = expiryText,
                    color = TmSubtleText,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = onCopyClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TmHeroBlue,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Sao chép mã",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun VoucherVisualBanner(
    bannerUrl: String?,
    voucher: VoucherDto,
    badgeText: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(98.dp)
            .background(Color(0xFFF3F8FE))
    ) {
        if (!bannerUrl.isNullOrBlank()) {
            AsyncImage(
                model = bannerUrl,
                contentDescription = voucher.code,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x28071B34), Color.Transparent, Color(0x24071B34))
                        )
                    )
            )
        } else {
            // Banner minh họa đồng bộ nhận diện TravelMate khi campaign chưa gắn ảnh
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(TmNavy, TmHeroBlue)
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .align(Alignment.BottomEnd)
                        .offset(x = 24.dp, y = 28.dp)
                        .clip(CircleShape)
                        .background(Color(0x20FFFFFF))
                )
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .align(Alignment.TopStart)
                        .offset(x = (-16).dp, y = (-18).dp)
                        .clip(CircleShape)
                        .background(Color(0x16FFFFFF))
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x28FFFFFF)
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ConfirmationNumber,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = badgeText,
                            color = Color.White,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (voucher.code.contains("COMBO", ignoreCase = true)) {
                                "COMBO DEAL"
                            } else {
                                "TOUR & LƯU TRÚ"
                            },
                            color = Color(0xFFDBEAFE),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp
                        )
                    }
                }
            }
        }

        if (bannerUrl.isNullOrBlank()) {
            val topRightBadge = if (voucher.code.contains("COMBO", ignoreCase = true)) "COMBO" else "ƯU ĐÃI"
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFFEA580C),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Text(
                    text = topRightBadge,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoucherDetailBottomSheet(
    voucher: VoucherDto?,
    sessionManager: SessionManager,
    onDismiss: () -> Unit,
    onCopyCode: (VoucherDto) -> Unit
) {
    if (voucher == null) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bannerUrl = ApiClient.resolveImageUrl(sessionManager, voucher.imageUrl)
    val badgeText = HomeFeedPolicy.formatVoucherBadgeLabel(voucher)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = Color.White,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Chi tiết ưu đãi",
                    color = TmNavy,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Đóng",
                        tint = TmSubtleText
                    )
                }
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                VoucherVisualBanner(
                    bannerUrl = bannerUrl,
                    voucher = voucher,
                    badgeText = badgeText
                )
            }

            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TmIceBlue,
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                ) {
                    Text(
                        text = "Mã: ${voucher.code}",
                        color = TmNavy,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = voucher.name ?: voucher.code,
                    color = TmNavy,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = HomeFeedPolicy.formatVoucherDiscountSummary(voucher),
                    color = Color(0xFFC2410C),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                if ((voucher.minOrderAmount ?: 0.0) > 0.0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Đơn tối thiểu: ${HomeFeedPolicy.formatVndCompact(voucher.minOrderAmount)}",
                        color = TmSubtleText,
                        fontSize = 13.sp
                    )
                }

                HomeFeedPolicy.formatVoucherExpiry(voucher.endDate)?.let { expiry ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = expiry,
                        color = TmSubtleText,
                        fontSize = 13.sp
                    )
                }

                if (!voucher.description.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = voucher.description,
                        color = Color(0xFF475569),
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )
                }

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = {
                        onCopyCode(voucher)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TmHeroBlue,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Sao chép mã ${voucher.code}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
