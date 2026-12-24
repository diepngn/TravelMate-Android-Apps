package com.travelmate.android.ui.components.tour

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.TourDepartureDto
import com.travelmate.android.data.model.TourDepartureSelectionPolicy
import com.travelmate.android.data.model.TourDetailDto
import com.travelmate.android.data.model.TourItineraryDayDto
import com.travelmate.android.data.model.TourReviewDto
import com.travelmate.android.data.model.TourStaySegmentDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmPrice
import com.travelmate.android.ui.theme.TmSuccess
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TmYellow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TourDepartureCard(
    dep: TourDepartureDto,
    selected: Boolean,
    onSelect: () -> Unit,
    onOpenMeetingPointAr: (TourDepartureDto) -> Unit,
    modifier: Modifier = Modifier
) {
    val (statusText, isBookable) = remember(dep) {
        TourDepartureSelectionPolicy.availabilityBadgeText(dep)
    }
    val availabilityCode = remember(dep) {
        TourDepartureSelectionPolicy.evaluateCode(dep)
    }
    val statusColor = when {
        isBookable -> TmSuccess
        availabilityCode == "CANCELLED" || availabilityCode == "SOLD_OUT" -> TmError
        else -> TmMuted
    }
    val cardBg = if (selected) TmIceBlue else Color.White
    val cardBorder = if (selected) BorderStroke(1.5.dp, TmHeroBlue) else BorderStroke(1.dp, TmBorder)
    val dividerColor = if (selected) Color(0xFFBFDBFE) else TmBorder
    val displayDate = remember(dep.departureDate) { TourDetailPolicy.formatDisplayDate(dep.departureDate) }
    val displayTime = remember(dep.departureTime) { TourDetailPolicy.formatDepartureTime(dep.departureTime) }
    val meetingParts = remember(dep.meetingPoint) { TourDetailPolicy.splitMeetingPoint(dep.meetingPoint) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isBookable) Modifier.clickable(onClick = onSelect) else Modifier
            ),
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = cardBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = when {
                            selected -> TmHeroBlue
                            isBookable -> TmMuted
                            else -> Color(0xFFCBD5E1)
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = buildString {
                            append(displayDate)
                            if (displayTime != null) append(" — $displayTime")
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) TmNavy else TmTextPrimary,
                        maxLines = 1
                    )
                }

                Text(
                    text = statusText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor,
                    maxLines = 1
                )
            }

            HorizontalDivider(thickness = 1.dp, color = dividerColor)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Người lớn",
                    fontSize = 14.sp,
                    color = TmMuted
                )
                Text(
                    text = TourDetailPolicy.formatTourPrice(dep.adultPrice),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmPrice,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Trẻ em (<16 tuổi)",
                    fontSize = 14.sp,
                    color = TmMuted
                )
                Text(
                    text = TourDetailPolicy.formatTourPrice(dep.childPrice),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmPrice,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (meetingParts != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = TmHeroBlue,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = meetingParts.first,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = TmTextPrimary
                        )
                        val address = meetingParts.second
                        if (!address.isNullOrBlank()) {
                            Text(
                                text = address,
                                fontSize = 12.sp,
                                color = TmMuted
                            )
                        }
                    }
                }
            }

            if (!isBookable && !dep.availabilityMessage.isNullOrBlank()) {
                Text(
                    text = dep.availabilityMessage,
                    fontSize = 12.sp,
                    color = TmError
                )
            }

            if (dep.hasVerifiedMeetingCoordinates()) {
                OutlinedButton(
                    onClick = { onOpenMeetingPointAr(dep) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TmHeroBlue)
                ) {
                    Icon(
                        imageVector = Icons.Default.NearMe,
                        contentDescription = null,
                        tint = TmHeroBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "AR dẫn tới điểm đón",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TmNavy
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TourStaySegmentCard(
    segments: List<TourStaySegmentDto>,
    sessionManager: SessionManager?,
    modifier: Modifier = Modifier
) {
    if (segments.isEmpty()) return

    val orderedSegments = remember(segments) { segments.sortedBy { it.segmentOrder } }

    Surface(
        modifier = modifier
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Các chặng lưu trú",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = TmTextPrimary
            )

            orderedSegments.forEachIndexed { idx, seg ->
                if (idx > 0) {
                    HorizontalDivider(thickness = 1.dp, color = TmBorder)
                }

                var noteExpanded by rememberSaveable(seg.id) { mutableStateOf(false) }
                val segNote = seg.note?.trim()?.takeIf { it.isNotEmpty() }
                val assetPath = remember(seg.destinationCity, seg.destinationSlug) {
                    TourDetailPolicy.resolveStaySegmentImage(seg)
                }
                val resolvedUrl = remember(assetPath, sessionManager) {
                    if (sessionManager != null) ApiClient.resolveImageUrl(sessionManager, assetPath) else assetPath
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (segNote != null) Modifier.clickable { noteExpanded = !noteExpanded } else Modifier
                        )
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TmIceBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Landscape,
                                contentDescription = null,
                                tint = TmHeroBlue.copy(alpha = 0.6f),
                                modifier = Modifier.size(28.dp)
                            )
                            AsyncImage(
                                model = resolvedUrl,
                                contentDescription = seg.destinationCity,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Chặng ${seg.segmentOrder}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = TmMuted
                            )
                            Text(
                                text = seg.destinationCity,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TmTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.NightsStay,
                                        contentDescription = null,
                                        tint = TmHeroBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${seg.nights} đêm",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TmTextPrimary,
                                        maxLines = 1
                                    )
                                }

                                Text(
                                    text = if (seg.stayIncludedInTourPrice) {
                                        "Đã gồm trong giá Tour"
                                    } else {
                                        "Chưa gồm trong giá Tour"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (seg.stayIncludedInTourPrice) TmSuccess else TmMuted
                                )
                            }
                        }

                        if (segNote != null) {
                            Icon(
                                imageVector = if (noteExpanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = if (noteExpanded) "Thu gọn ghi chú" else "Xem ghi chú",
                                tint = TmMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (segNote != null) {
                        AnimatedVisibility(
                            visible = noteExpanded,
                            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                        ) {
                            Text(
                                text = segNote,
                                fontSize = 13.sp,
                                color = TmMuted,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = TmBorder)
            Text(
                text = "Chọn nơi lưu trú ở bước đặt Tour.",
                fontSize = 13.sp,
                color = TmMuted
            )
        }
    }
}

@Composable
fun TourItineraryTimeline(
    itineraryDays: List<TourItineraryDayDto>,
    modifier: Modifier = Modifier
) {
    if (itineraryDays.isEmpty()) return

    val orderedDays = remember(itineraryDays) { itineraryDays.sortedBy { it.dayNumber } }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, TmBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Lịch trình Tour",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = TmTextPrimary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            orderedDays.forEachIndexed { index, day ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = TmBorder,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                ExpandableItineraryDay(
                    day = day,
                    isLast = index == orderedDays.lastIndex
                )
            }
        }
    }
}

@Composable
fun ExpandableItineraryDay(
    day: TourItineraryDayDto,
    isLast: Boolean = false,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable(day.id ?: day.dayNumber) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "itineraryChevron"
    )
    val dayTitle = remember(day.title) { TourDetailPolicy.formatItineraryDayTitle(day.title) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(12.dp),
                color = if (expanded) TmHeroBlue else TmIceBlue
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Ngày",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (expanded) Color.White else TmNavy,
                        lineHeight = 13.sp
                    )
                    Text(
                        text = TourDetailPolicy.formatDayNumberBadge(day.dayNumber),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (expanded) Color.White else TmNavy,
                        lineHeight = 20.sp
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = dayTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmTextPrimary,
                    maxLines = if (expanded) 4 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!expanded && !day.meals.isNullOrBlank()) {
                    Text(
                        text = day.meals.trim(),
                        fontSize = 13.sp,
                        color = TmMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Thu gọn ngày ${day.dayNumber}" else "Xem chi tiết ngày ${day.dayNumber}",
                tint = TmMuted,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(chevronRotation)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(durationMillis = 220)) + fadeIn(tween(durationMillis = 180)),
            exit = shrinkVertically(tween(durationMillis = 200)) + fadeOut(tween(durationMillis = 150))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(top = 8.dp, bottom = 4.dp)
            ) {
                Box(
                    modifier = Modifier.width(52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!isLast) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(Color(0xFFCCE3FF))
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!day.attractions.isNullOrBlank()) {
                        ItineraryIconLine(
                            icon = Icons.Default.Place,
                            iconTint = TmHeroBlue,
                            text = day.attractions.trim()
                        )
                    }
                    if (!day.meals.isNullOrBlank()) {
                        ItineraryIconLine(
                            icon = Icons.Default.Restaurant,
                            iconTint = TmPrice,
                            text = "Bữa ăn: ${day.meals.trim()}"
                        )
                    }
                    if (!day.stayCity.isNullOrBlank()) {
                        ItineraryIconLine(
                            icon = Icons.Default.Hotel,
                            iconTint = TmNavy,
                            text = "Nghỉ đêm: ${day.stayCity.trim()}"
                        )
                    }
                    if (!day.description.isNullOrBlank()) {
                        Text(
                            text = day.description.trim(),
                            fontSize = 14.sp,
                            color = TmTextPrimary,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ItineraryIconLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    text: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = TmTextPrimary,
            lineHeight = 19.sp
        )
    }
}

@Composable
fun TourServicePolicyAccordion(
    tour: TourDetailDto,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable(tour.id) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "servicePolicyChevron"
    )
    val includedLines = remember(tour.includedServices) {
        TourDetailPolicy.parseServiceLines(tour.includedServices)
    }
    val excludedLines = remember(tour.excludedServices) {
        TourDetailPolicy.parseServiceLines(tour.excludedServices)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, TmBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.FactCheck,
                    contentDescription = null,
                    tint = TmHeroBlue,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Dịch vụ & Chính sách hủy",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Thu gọn" else "Mở rộng",
                    tint = TmMuted,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(durationMillis = 220)) + fadeIn(tween(durationMillis = 180)),
                exit = shrinkVertically(tween(durationMillis = 200)) + fadeOut(tween(durationMillis = 150))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 1.dp, color = TmBorder)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (includedLines.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Dịch vụ bao gồm",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TmTextPrimary
                                )
                                includedLines.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = TmSuccess,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = item,
                                            fontSize = 14.sp,
                                            color = TmTextPrimary,
                                            lineHeight = 20.sp
                                        )
                                    }
                                }
                            }
                        }

                        if (excludedLines.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Dịch vụ không bao gồm",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TmTextPrimary
                                )
                                excludedLines.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Remove,
                                            contentDescription = null,
                                            tint = TmMuted,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = item,
                                            fontSize = 14.sp,
                                            color = TmMuted,
                                            lineHeight = 20.sp
                                        )
                                    }
                                }
                            }
                        }

                        val freeCancelHours = tour.freeCancelHoursBefore ?: 0
                        val cancelPolicy = tour.cancellationPolicy?.trim()
                        val childPolicyText = tour.childPolicy?.policySummary?.trim()
                        if (!childPolicyText.isNullOrEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Chính sách trẻ em & độ tuổi",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TmTextPrimary
                                )
                                Text(
                                    text = childPolicyText,
                                    fontSize = 14.sp,
                                    color = TmTextPrimary,
                                    lineHeight = 20.sp
                                )
                            }
                        }
                        if (freeCancelHours > 0 || !cancelPolicy.isNullOrEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Chính sách hủy",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TmTextPrimary
                                )
                                if (freeCancelHours > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.EventAvailable,
                                            contentDescription = null,
                                            tint = TmSuccess,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Miễn phí hủy trước $freeCancelHours giờ",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = TmSuccess
                                        )
                                    }
                                }
                                if (!cancelPolicy.isNullOrEmpty()) {
                                    Text(
                                        text = cancelPolicy,
                                        fontSize = 14.sp,
                                        color = TmTextPrimary,
                                        lineHeight = 20.sp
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

@Composable
fun TourReviewsSection(
    reviews: List<TourReviewDto>,
    modifier: Modifier = Modifier
) {
    val visibleReviews = remember(reviews) { reviews.filterNot { it.hidden } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Đánh giá từ khách hàng",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = TmTextPrimary
        )

        if (visibleReviews.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, TmBorder)
            ) {
                Text(
                    text = "Chưa có đánh giá nào cho Tour này.",
                    fontSize = 14.sp,
                    color = TmMuted,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            visibleReviews.take(5).forEach { review ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, TmBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = review.authorName?.takeIf { it.isNotBlank() } ?: "Khách du lịch",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TmTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = TmYellow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "${review.rating.coerceIn(1, 5)}/5",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TmTextPrimary
                                )
                            }
                        }

                        if (!review.comment.isNullOrBlank()) {
                            Text(
                                text = review.comment.trim(),
                                fontSize = 14.sp,
                                color = TmTextPrimary,
                                lineHeight = 20.sp
                            )
                        }

                        val dateLabel = TourDetailPolicy.formatDisplayDate(review.createdAt)
                        if (dateLabel.isNotBlank()) {
                            Text(
                                text = dateLabel,
                                fontSize = 12.sp,
                                color = TmMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TourBookingBottomBar(
    tour: TourDetailDto,
    selectedDeparture: TourDepartureDto?,
    onBookTour: (TourDepartureDto) -> Unit,
    modifier: Modifier = Modifier
) {
    val isBookable = selectedDeparture != null &&
        TourDepartureSelectionPolicy.isDepartureBookableLocally(selectedDeparture)
    val adultPrice = selectedDeparture?.adultPrice ?: tour.startingAdultPrice
    val fontScale = LocalDensity.current.fontScale

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 6.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = TmBorder)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                val availableWidth = maxWidth
                val stackVertically = availableWidth < 330.dp && fontScale >= 1.35f
                val compact = availableWidth < 340.dp
                if (stackVertically) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BottomBarPriceColumn(
                            adultPrice = adultPrice,
                            hasBookableDeparture = isBookable,
                            compact = true
                        )
                        BookTourActionButton(
                            enabled = isBookable,
                            onClick = { selectedDeparture?.let(onBookTour) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BottomBarPriceColumn(
                            adultPrice = adultPrice,
                            hasBookableDeparture = isBookable,
                            compact = compact,
                            modifier = Modifier.weight(1f)
                        )
                        BookTourActionButton(
                            enabled = isBookable,
                            onClick = { selectedDeparture?.let(onBookTour) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookTourActionButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = TmHeroBlue,
            disabledContainerColor = Color(0xFFCBD5E1)
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(
            text = "Đặt Tour ngay",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun BottomBarPriceColumn(
    adultPrice: Double,
    hasBookableDeparture: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = if (hasBookableDeparture) "Giá/người lớn" else "Chọn lịch hợp lệ",
            fontSize = 12.sp,
            color = TmMuted,
            maxLines = 1
        )
        Text(
            text = TourDetailPolicy.formatTourPrice(adultPrice),
            fontSize = if (compact) 18.sp else 20.sp,
            fontWeight = FontWeight.Bold,
            color = TmPrice,
            maxLines = 1,
            softWrap = false
        )
    }
}
