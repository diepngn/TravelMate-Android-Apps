package com.travelmate.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.travelmate.android.data.model.OrderBadgeSpec
import com.travelmate.android.data.model.OrderManagementPolicy
import com.travelmate.android.data.model.OrderSemanticTone
import com.travelmate.android.data.model.SegmentStayBookingDto
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmBrandYellow
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmPrice
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmSuccess
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.arnav.domain.model.ArDestination
import com.travelmate.arnav.domain.model.ArDestinationCategory

@Composable
fun OrderStatusBadge(
    badge: OrderBadgeSpec,
    modifier: Modifier = Modifier
) {
    val (bgColor, fgColor, icon) = when (badge.tone) {
        OrderSemanticTone.PENDING -> Triple(Color(0xFFFEF3C7), Color(0xFFA16207), Icons.Outlined.Schedule)
        OrderSemanticTone.CONFIRMED -> Triple(Color(0xFFDCFCE7), TmSuccess, Icons.Outlined.CheckCircle)
        OrderSemanticTone.IN_PROGRESS -> Triple(TmIceBlue, TmNavy, Icons.Outlined.Hotel)
        OrderSemanticTone.COMPLETED -> Triple(Color(0xFFDCFCE7), TmSuccess, Icons.Outlined.TaskAlt)
        OrderSemanticTone.CANCELLED -> Triple(Color(0xFFFEE2E2), TmError, Icons.Outlined.Cancel)
        OrderSemanticTone.EXPIRED -> Triple(Color(0xFFF1F5F9), Color(0xFF475569), Icons.Outlined.Schedule)
        OrderSemanticTone.REFUND_PENDING -> Triple(Color(0xFFF3E8FF), Color(0xFF6D28D9), Icons.Outlined.Autorenew)
        OrderSemanticTone.REFUNDED -> Triple(Color(0xFFDCFCE7), TmSuccess, Icons.Outlined.CurrencyExchange)
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.heightIn(min = 28.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = badge.label,
                color = fgColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OrderAccordionCard(
    title: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, TmBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = TmHeroBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TmTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank() && !expanded) {
                            Text(
                                text = subtitle,
                                fontSize = 12.sp,
                                color = TmMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Thu gọn" else "Mở rộng",
                    tint = TmMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(200))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = TmBorder)
                    Spacer(Modifier.height(2.dp))
                    content()
                }
            }
        }
    }
}

@Composable
fun OrderLabelValueRow(
    label: String,
    value: String,
    valueColor: Color = TmTextPrimary,
    boldValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = TmMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = 165.dp)
                .padding(end = 12.dp)
        )
        Text(
            text = value,
            fontSize = if (boldValue) 14.sp else 13.sp,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium,
            color = valueColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReviewBottomSheet(
    visible: Boolean,
    title: String,
    usageSubtitle: String,
    submitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (stars: Int, comment: String) -> Unit
) {
    if (!visible) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var stars by remember(title) { mutableIntStateOf(5) }
    var comment by remember(title) { mutableStateOf("") }
    var localError by remember(title) { mutableStateOf<String?>(null) }

    val quickTags = listOf("Phòng sạch sẽ", "Vị trí thuận tiện", "Phục vụ nhiệt tình", "Đúng mô tả")
    val starDescriptions = mapOf(
        1 to "Chưa hài lòng",
        2 to "Tạm ổn",
        3 to "Khá tốt",
        4 to "Rất tốt",
        5 to "Tuyệt vời"
    )

    ModalBottomSheet(
        onDismissRequest = { if (!submitting) onDismiss() },
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Đánh giá trải nghiệm",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmTextPrimary
                )
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmPrimaryButton,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (usageSubtitle.isNotBlank()) {
                    Text(text = usageSubtitle, fontSize = 12.5.sp, color = TmMuted)
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (1..5).forEach { s ->
                        IconButton(
                            onClick = { if (!submitting) stars = s },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (s <= stars) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$s sao",
                                tint = if (s <= stars) TmBrandYellow else Color(0xFFCBD5E1),
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "$stars.0 / 5.0 - ${starDescriptions[stars].orEmpty()}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmTextPrimary
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickTags.forEach { tag ->
                    val alreadyAdded = comment.contains(tag, ignoreCase = true)
                    FilterChip(
                        selected = alreadyAdded,
                        onClick = {
                            if (!submitting && !alreadyAdded) {
                                comment = if (comment.isBlank()) tag else "${comment.trim()}, $tag"
                            }
                        },
                        label = { Text(tag, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TmIceBlue,
                            selectedLabelColor = TmNavy
                        )
                    )
                }
            }

            OutlinedTextField(
                value = comment,
                onValueChange = {
                    comment = it
                    localError = null
                },
                label = { Text("Chia sẻ cảm nhận của bạn") },
                placeholder = { Text("Không gian, dịch vụ, tiện ích...") },
                minLines = 3,
                maxLines = 5,
                enabled = !submitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val shownError = localError ?: errorMessage
            if (!shownError.isNullOrBlank()) {
                Text(shownError, color = TmError, fontSize = 12.5.sp)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !submitting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Để sau", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = {
                        val trimmed = comment.trim()
                        if (trimmed.length < 3) {
                            localError = "Vui lòng nhập nhận xét ngắn (tối thiểu 3 ký tự)."
                        } else {
                            onSubmit(stars, trimmed)
                        }
                    },
                    enabled = !submitting,
                    colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                ) {
                    Text(
                        text = if (submitting) "Đang gửi..." else "Gửi đánh giá",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaySegmentDetailSheet(
    segment: SegmentStayBookingDto?,
    tripCode: String,
    resolveImageUrl: (String?) -> String?,
    onDismiss: () -> Unit,
    onOpenAr: (ArDestination) -> Unit
) {
    if (segment == null) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val badge = OrderManagementPolicy.resolveStayBadge(segment.bookingStatus, segment.paymentStatus)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = segment.segmentTitle ?: "Chặng lưu trú trong Tour",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmTextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                OrderStatusBadge(badge)
            }

            val imgUrl = resolveImageUrl(segment.accommodationThumbnailUrl)
            if (!imgUrl.isNullOrBlank()) {
                SubcomposeAsyncImage(
                    model = imgUrl,
                    contentDescription = segment.accommodationName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = segment.accommodationName ?: "Cơ sở lưu trú",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmTextPrimary
                )
                if (!segment.accommodationAddress.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = TmHeroBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(segment.accommodationAddress, fontSize = 12.5.sp, color = TmMuted)
                    }
                }
            }

            Surface(
                color = TmIceBlue,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Chặng lưu trú thuộc đơn tổng $tripCode. Thanh toán và hủy đơn được thực hiện đồng bộ ở đơn tổng.",
                    color = TmNavy,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }

            HorizontalDivider(color = TmBorder)
            OrderLabelValueRow("Mã lưu trú", segment.bookingCode)
            OrderLabelValueRow("Loại phòng", "${segment.roomName ?: "Phòng tiêu chuẩn"} (${segment.roomQuantity} phòng)")
            OrderLabelValueRow(
                "Nhận - Trả phòng",
                "${OrderManagementPolicy.formatDateVn(segment.checkIn)} – ${OrderManagementPolicy.formatDateVn(segment.checkOut)} (${segment.nights} đêm)"
            )
            OrderLabelValueRow(
                "Tiếp nhận đối tác",
                segment.partnerStatusLabel ?: OrderManagementPolicy.resolvePartnerStatusLabel(segment.partnerStatus)
            )
            OrderLabelValueRow(
                "Chi phí lưu trú",
                if (segment.stayIncludedInTourPrice) {
                    "Đã bao gồm trong giá Tour"
                } else {
                    OrderManagementPolicy.formatVndCompact(segment.totalAmount)
                },
                valueColor = if (segment.stayIncludedInTourPrice) TmSuccess else TmPrice,
                boldValue = true
            )

            if (segment.hasVerifiedCoordinates() && segment.accommodationId != null) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenAr(
                            ArDestination(
                                destinationType = "ACCOMMODATION",
                                destinationId = segment.accommodationId,
                                name = segment.accommodationName ?: "Cơ sở lưu trú",
                                subtitle = segment.segmentTitle ?: tripCode,
                                city = segment.accommodationCity,
                                address = segment.accommodationAddress,
                                latitude = segment.resolveNavigationLatitude(),
                                longitude = segment.resolveNavigationLongitude(),
                                isEntrancePin = segment.accommodationEntranceLatitude != null,
                                coordinateVerified = segment.accommodationCoordinateVerified,
                                category = ArDestinationCategory.ACCOMMODATION,
                                badgeLabel = "Chặng lưu trú Tour"
                            )
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Dẫn đường AR tới khách sạn", fontWeight = FontWeight.SemiBold)
                }
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Đóng")
            }
        }
    }
}
