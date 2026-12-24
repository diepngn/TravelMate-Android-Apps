package com.travelmate.android.ui.components.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmSubtleText
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerBottomSheet(
    visible: Boolean,
    initialCheckIn: LocalDate,
    initialCheckOut: LocalDate,
    onDismiss: () -> Unit,
    onApply: (checkIn: LocalDate, checkOut: LocalDate) -> Unit
) {
    if (!visible) return

    val today = remember { LocalDate.now() }
    val currentMonth = remember(today) { YearMonth.from(today) }
    val maxMonth = remember(currentMonth) { currentMonth.plusMonths(24) }

    var draftStart by remember { mutableStateOf<LocalDate?>(initialCheckIn) }
    var draftEnd by remember { mutableStateOf<LocalDate?>(initialCheckOut) }
    var displayedMonth by remember { mutableStateOf(YearMonth.from(initialCheckIn)) }

    LaunchedEffect(visible, initialCheckIn, initialCheckOut) {
        val (safeStart, safeEnd) = HomeDateRangeLogic.normalizeRange(initialCheckIn, initialCheckOut, today)
        draftStart = safeStart
        draftEnd = safeEnd
        displayedMonth = YearMonth.from(safeStart)
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val minHeightDp = (screenHeightDp * 0.56f).coerceIn(380f, 480f).dp
    val maxHeightDp = (screenHeightDp * 0.68f).coerceIn(440f, 620f).dp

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
                .heightIn(min = minHeightDp, max = maxHeightDp)
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Chọn ngày",
                    color = TmNavy,
                    fontSize = 20.sp,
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

            // 2 Ô tóm tắt Nhận phòng -> Trả phòng
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DateSummaryChip(
                    label = "NHẬN PHÒNG",
                    value = draftStart?.let { HomeDateRangeLogic.formatShortSheetDate(it) } ?: "Chọn ngày",
                    highlighted = draftStart == null || draftEnd != null,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = TmSubtleText,
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .size(18.dp)
                )
                DateSummaryChip(
                    label = "TRẢ PHÒNG",
                    value = draftEnd?.let { HomeDateRangeLogic.formatShortSheetDate(it) } ?: "Chọn ngày",
                    highlighted = draftStart != null && draftEnd == null,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(14.dp))

            // Hàng thứ T2 -> CN
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").forEach { day ->
                    Text(
                        text = day,
                        color = TmSubtleText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = Color(0xFFEFF3F8))

            // Nội dung lịch (có thể cuộn nhẹ trên màn hình nhỏ)
            Column(
                modifier = Modifier
                    .weight(1f, fill = true)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Dòng tiêu đề tháng kèm nút << và >> hai bên
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val canGoPrev = displayedMonth.isAfter(currentMonth)
                    IconButton(
                        onClick = { if (canGoPrev) displayedMonth = displayedMonth.minusMonths(1) },
                        enabled = canGoPrev,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardDoubleArrowLeft,
                            contentDescription = "Tháng trước",
                            tint = if (canGoPrev) TmNavy else Color(0xFFCBD5E1)
                        )
                    }

                    Text(
                        text = HomeDateRangeLogic.formatMonthHeader(displayedMonth),
                        color = TmNavy,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    )

                    val canGoNext = displayedMonth.isBefore(maxMonth)
                    IconButton(
                        onClick = { if (canGoNext) displayedMonth = displayedMonth.plusMonths(1) },
                        enabled = canGoNext,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardDoubleArrowRight,
                            contentDescription = "Tháng sau",
                            tint = if (canGoNext) TmNavy else Color(0xFFCBD5E1)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Lưới ngày của tháng đang hiển thị
                val cells = remember(displayedMonth) { HomeDateRangeLogic.buildMonthCells(displayedMonth) }
                cells.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        week.forEach { date ->
                            CalendarDayCell(
                                date = date,
                                today = today,
                                rangeStart = draftStart,
                                rangeEnd = draftEnd,
                                onDayClick = { clicked ->
                                    val (nextStart, nextEnd) = HomeDateRangeLogic.applyDateTap(
                                        currentStart = draftStart,
                                        currentEnd = draftEnd,
                                        tappedDate = clicked,
                                        today = today
                                    )
                                    draftStart = nextStart
                                    draftEnd = nextEnd
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFEFF3F8))

            val canApply = draftStart != null && draftEnd != null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = {
                        val s = draftStart
                        val e = draftEnd
                        if (s != null && e != null) onApply(s, e)
                    },
                    enabled = canApply,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TmHeroBlue,
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFFCBD5E1),
                        disabledContentColor = Color.White
                    )
                ) {
                    Text(
                        text = "ÁP DỤNG",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun DateSummaryChip(
    label: String,
    value: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF4F7FB),
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) TmHeroBlue else Color(0xFFE6EDF5)
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Text(
                text = label,
                color = TmSubtleText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                color = TmNavy,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate?,
    today: LocalDate,
    rangeStart: LocalDate?,
    rangeEnd: LocalDate?,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    if (date == null) {
        Box(modifier = modifier.height(42.dp))
        return
    }

    val isPast = date.isBefore(today)
    val isStart = date == rangeStart
    val isEnd = date == rangeEnd
    val hasCompleteRange = rangeStart != null && rangeEnd != null && rangeEnd.isAfter(rangeStart)
    val isInMiddle = hasCompleteRange && date.isAfter(rangeStart) && date.isBefore(rangeEnd)

    val textColor = when {
        isPast -> Color(0xFFCBD5E1)
        isStart || isEnd -> Color.White
        else -> TmNavy
    }

    Box(
        modifier = modifier
            .height(42.dp)
            .clickable(enabled = !isPast) { onDayClick(date) },
        contentAlignment = Alignment.Center
    ) {
        // Dải nền liên tục nối giữa ngày nhận và ngày trả phòng
        if (hasCompleteRange) {
            Row(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (isInMiddle || isEnd) TmIceBlue else Color.Transparent)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (isInMiddle || isStart) TmIceBlue else Color.Transparent)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isStart || isEnd) TmHeroBlue else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = date.dayOfMonth.toString(),
                    color = textColor,
                    fontSize = 14.sp,
                    fontWeight = if (isStart || isEnd || date == today) FontWeight.Bold else FontWeight.Medium
                )
                if (date == today) {
                    Box(
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (isStart || isEnd) Color.White else TmHeroBlue)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestRoomBottomSheet(
    visible: Boolean,
    initialRooms: Int,
    initialAdults: Int,
    initialChildren: Int,
    onDismiss: () -> Unit,
    onApply: (rooms: Int, adults: Int, children: Int) -> Unit,
    initialChildAges: List<Int> = emptyList(),
    onApplyWithAges: ((rooms: Int, adults: Int, children: Int, childAges: List<Int>) -> Unit)? = null
) {
    if (!visible) return

    var draftRooms by remember { mutableIntStateOf(HomeGuestPolicy.clampRooms(initialRooms)) }
    var draftAdults by remember { mutableIntStateOf(HomeGuestPolicy.clampAdults(initialAdults)) }
    var draftChildren by remember { mutableIntStateOf(HomeGuestPolicy.clampChildren(initialChildren)) }
    var draftChildAges by remember {
        mutableStateOf(HomeGuestPolicy.normalizedChildAges(initialChildren, initialChildAges))
    }

    LaunchedEffect(visible, initialRooms, initialAdults, initialChildren, initialChildAges) {
        draftRooms = HomeGuestPolicy.clampRooms(initialRooms)
        draftAdults = HomeGuestPolicy.clampAdults(initialAdults)
        draftChildren = HomeGuestPolicy.clampChildren(initialChildren)
        draftChildAges = HomeGuestPolicy.normalizedChildAges(initialChildren, initialChildAges)
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Chọn khách & phòng",
                    color = TmNavy,
                    fontSize = 20.sp,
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

            Spacer(Modifier.height(10.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE5ECF4)),
                shadowElevation = 1.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    GuestStepperRow(
                        title = "Phòng",
                        subtitle = null,
                        value = draftRooms,
                        min = HomeGuestPolicy.MIN_ROOMS,
                        max = HomeGuestPolicy.MAX_ROOMS,
                        onDecrement = { draftRooms = HomeGuestPolicy.clampRooms(draftRooms - 1) },
                        onIncrement = { draftRooms = HomeGuestPolicy.clampRooms(draftRooms + 1) }
                    )
                    HorizontalDivider(
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    GuestStepperRow(
                        title = "Người lớn",
                        subtitle = HomeGuestPolicy.ADULT_AGE_DESC,
                        value = draftAdults,
                        min = HomeGuestPolicy.MIN_ADULTS,
                        max = HomeGuestPolicy.MAX_ADULTS,
                        onDecrement = { draftAdults = HomeGuestPolicy.clampAdults(draftAdults - 1) },
                        onIncrement = { draftAdults = HomeGuestPolicy.clampAdults(draftAdults + 1) }
                    )
                    HorizontalDivider(
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    GuestStepperRow(
                        title = "Trẻ em",
                        subtitle = HomeGuestPolicy.CHILD_AGE_DESC,
                        value = draftChildren,
                        min = HomeGuestPolicy.MIN_CHILDREN,
                        max = HomeGuestPolicy.MAX_CHILDREN,
                        onDecrement = {
                            draftChildren = HomeGuestPolicy.clampChildren(draftChildren - 1)
                            draftChildAges = emptyList()
                        },
                        onIncrement = {
                            draftChildren = HomeGuestPolicy.clampChildren(draftChildren + 1)
                            draftChildAges = emptyList()
                        }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    onApplyWithAges?.invoke(draftRooms, draftAdults, draftChildren, emptyList())
                        ?: onApply(draftRooms, draftAdults, draftChildren)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TmHeroBlue,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "ÁP DỤNG",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
private fun GuestStepperRow(
    title: String,
    subtitle: String?,
    value: Int,
    min: Int,
    max: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TmNavy,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TmSubtleText,
                    fontSize = 12.5.sp
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StepperCircleButton(
                icon = Icons.Default.Remove,
                contentDescription = "Giảm $title",
                enabled = value > min,
                onClick = onDecrement
            )
            Text(
                text = value.toString(),
                color = TmNavy,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(24.dp)
            )
            StepperCircleButton(
                icon = Icons.Default.Add,
                contentDescription = "Tăng $title",
                enabled = value < max,
                onClick = onIncrement
            )
        }
    }
}

@Composable
private fun StepperCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (enabled) Color(0xFFBBD7F5) else Color(0xFFE2E8F0)
    val tint = if (enabled) TmHeroBlue else Color(0xFFCBD5E1)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.White)
            .border(1.dp, borderColor, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}
