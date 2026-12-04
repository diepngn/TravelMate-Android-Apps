package com.travelmate.android.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.model.BookingVoucherOption
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmOrange
import com.travelmate.android.ui.theme.TmSlate
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ShopeeOrange = Color(0xFFEE4D2D)
private val VoucherGreen = Color(0xFF0B9E1B)

fun propertyVoucherLabel(propertyType: String?): String = when (propertyType?.trim()?.uppercase()) {
    "HOTEL" -> "Voucher của khách sạn"
    "HOMESTAY" -> "Voucher của homestay"
    "RESORT" -> "Voucher của resort"
    "VILLA" -> "Voucher của villa"
    else -> "Voucher của nơi lưu trú"
}

fun propertyTypeDisplayName(propertyType: String?): String = when (propertyType?.trim()?.uppercase()) {
    "HOTEL" -> "Khách sạn"
    "HOMESTAY" -> "Homestay"
    "RESORT" -> "Resort"
    "VILLA" -> "Villa"
    else -> "Nơi lưu trú"
}

fun vietnameseWeekdayLabel(date: LocalDate): String = when (date.dayOfWeek) {
    DayOfWeek.MONDAY -> "Thứ 2"
    DayOfWeek.TUESDAY -> "Thứ 3"
    DayOfWeek.WEDNESDAY -> "Thứ 4"
    DayOfWeek.THURSDAY -> "Thứ 5"
    DayOfWeek.FRIDAY -> "Thứ 6"
    DayOfWeek.SATURDAY -> "Thứ 7"
    DayOfWeek.SUNDAY -> "Chủ Nhật"
}

fun formatDateShortVn(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))

fun formatFullVietnameseDate(date: LocalDate): String =
    String.format(
        Locale.US,
        "%s, ngày %02d tháng %02d năm %d",
        vietnameseWeekdayLabel(date),
        date.dayOfMonth,
        date.monthValue,
        date.year
    )

fun formatDiscountTicketText(amount: Long): String {
    val safe = maxOf(0L, amount)
    val formatted = NumberFormat.getNumberInstance(Locale("vi", "VN")).format(safe)
    return "-${formatted}đ"
}

/**
 * Định dạng hiển thị số điện thoại dạng (+84)... (bỏ số 0 ở đầu nếu có).
 */
fun formatPhonePlus84Display(rawPhone: String?): String {
    if (rawPhone.isNullOrBlank()) return "Chưa cập nhật"
    val stripped = rawPhone.replace(Regex("[\\s\\-\\.()]"), "")
    val localPart = when {
        stripped.startsWith("+84") -> stripped.removePrefix("+84")
        stripped.startsWith("84") && stripped.length >= 10 -> stripped.removePrefix("84")
        stripped.startsWith("0") -> stripped.removePrefix("0")
        else -> stripped
    }
    return if (localPart.isBlank()) "Chưa cập nhật" else "(+84)$localPart"
}

/**
 * Chuẩn hóa SĐT sang dạng backend BookingService chấp nhận (+84... hoặc 0...).
 */
fun normalizePhoneForBackend(rawPhone: String?): String {
    if (rawPhone.isNullOrBlank()) return ""
    val stripped = rawPhone.replace(Regex("[\\s\\-\\.()]"), "")
    return when {
        stripped.startsWith("+84") -> stripped
        stripped.startsWith("84") && stripped.length >= 10 -> "+$stripped"
        stripped.startsWith("0") -> "+84" + stripped.removePrefix("0")
        else -> "+84$stripped"
    }
}

/**
 * Icon cuốn lịch nét rõ (3 khoen trên + lưới 3x3) hiển thị trong ô Check-in / Check-out.
 */
@Composable
fun CalendarGridIcon(
    modifier: Modifier = Modifier,
    tint: Color = TmSlate
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val strokeW = w * 0.085f
        val topY = h * 0.18f
        val boxH = h * 0.72f
        val left = w * 0.08f
        val boxW = w * 0.84f

        // 3 khoen móc trên cuốn lịch
        listOf(0.28f, 0.50f, 0.72f).forEach { rx ->
            drawLine(
                color = tint,
                start = Offset(w * rx, h * 0.06f),
                end = Offset(w * rx, h * 0.25f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }

        // Khung lịch bo góc
        drawRoundRect(
            color = tint,
            topLeft = Offset(left, topY),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = strokeW)
        )

        // Lưới 3x3 ô ngày bên trong
        val cellSize = w * 0.13f
        val xs = listOf(0.26f, 0.435f, 0.61f)
        val ys = listOf(0.36f, 0.53f, 0.70f)
        for (y in ys) {
            for (x in xs) {
                drawRect(
                    color = tint,
                    topLeft = Offset(w * x, h * y),
                    size = Size(cellSize, cellSize)
                )
            }
        }
    }
}

/**
 * Icon phiếu voucher viền răng cưa ở hai cạnh trái/phải.
 */
@Composable
fun VoucherTicketBadge(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val borderColor = if (active) ShopeeOrange else Color(0xFFCBD5E1)
    val fillColor = if (active) Color(0xFFFFF5F2) else Color(0xFFF8FAFC)
    val textColor = if (active) ShopeeOrange else TmMuted

    Box(
        modifier = modifier.padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val notchR = h * 0.19f
            val corner = 4.dp.toPx()

            val path = Path().apply {
                moveTo(corner, 0f)
                lineTo(w - corner, 0f)
                quadraticTo(w, 0f, w, corner)
                lineTo(w, h / 2f - notchR)
                cubicTo(w - notchR, h / 2f - notchR, w - notchR, h / 2f + notchR, w, h / 2f + notchR)
                lineTo(w, h - corner)
                quadraticTo(w, h, w - corner, h)
                lineTo(corner, h)
                quadraticTo(0f, h, 0f, h - corner)
                lineTo(0f, h / 2f + notchR)
                cubicTo(notchR, h / 2f + notchR, notchR, h / 2f - notchR, 0f, h / 2f - notchR)
                lineTo(0f, corner)
                quadraticTo(0f, 0f, corner, 0f)
                close()
            }
            drawPath(path = path, color = fillColor)
            drawPath(path = path, color = borderColor, style = Stroke(width = 1.2.dp.toPx()))
        }
        Text(
            text = text,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * Icon tròn trống (mặc định) hoặc tròn xanh có dấu tick trắng khi chọn voucher.
 */
@Composable
fun VoucherSelectionCircle(
    selected: Boolean,
    enabled: Boolean,
    size: Dp = 24.dp
) {
    Canvas(modifier = Modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        if (selected) {
            drawCircle(color = VoucherGreen, radius = radius, center = center)
            val checkPath = Path().apply {
                moveTo(this@Canvas.size.width * 0.27f, this@Canvas.size.height * 0.52f)
                lineTo(this@Canvas.size.width * 0.44f, this@Canvas.size.height * 0.69f)
                lineTo(this@Canvas.size.width * 0.74f, this@Canvas.size.height * 0.34f)
            }
            drawPath(
                path = checkPath,
                color = Color.White,
                style = Stroke(
                    width = this.size.minDimension * 0.13f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        } else {
            val border = if (enabled) Color(0xFF1E293B) else Color(0xFFCBD5E1)
            drawCircle(
                color = Color.White,
                radius = radius - 1.dp.toPx(),
                center = center
            )
            drawCircle(
                color = border,
                radius = radius - 1.dp.toPx(),
                center = center,
                style = Stroke(width = 1.7.dp.toPx())
            )
        }
    }
}

/**
 * Trang Kho Voucher dùng chung cho cả Voucher của Nơi lưu trú và TravelMate Voucher (hệ thống).
 * Hàng đầu tiên căn giữa tiêu đề, bên phải có nút X thoát.
 * Chọn vào voucher hiện tick tròn xanh, nhấn lại để bỏ chọn về hình tròn trống, dưới cùng có nút Đồng ý.
 */
@Composable
fun VoucherWarehouseDialog(
    visible: Boolean = true,
    headerTitle: String,
    subtitleLabel: String? = null,
    accentColor: Color,
    vouchers: List<BookingVoucherOption>,
    initialSelectedCode: String?,
    resolveImageUrl: ((String?) -> String?)? = null,
    onValidateExternalCode: (suspend (String) -> String?)? = null,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit
) {
    var pendingSelectedCode by remember(initialSelectedCode, visible) { mutableStateOf(initialSelectedCode) }
    var codeInput by remember(visible) { mutableStateOf("") }
    var inputFeedback by remember(visible) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var checkingCode by remember { mutableStateOf(false) }
    val selectedOption = vouchers.firstOrNull { it.code.equals(pendingSelectedCode, ignoreCase = true) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    fun applyEnteredCode() {
        val cleanCode = codeInput.trim().uppercase()
        if (cleanCode.isEmpty()) {
            inputFeedback = false to "Vui lòng nhập mã voucher."
            return
        }
        keyboardController?.hide()
        val matchIndex = vouchers.indexOfFirst { it.code.equals(cleanCode, ignoreCase = true) }
        if (matchIndex >= 0) {
            val match = vouchers[matchIndex]
            if (match.eligible) {
                pendingSelectedCode = match.code
                inputFeedback = true to "Đã chọn mã ${match.code} — bấm Đồng ý bên dưới để áp dụng."
                scope.launch {
                    listState.animateScrollToItem(matchIndex)
                }
            } else {
                inputFeedback = false to (match.ineligibleReason ?: "Mã ${match.code} chưa đủ điều kiện áp dụng.")
            }
            return
        }
        if (onValidateExternalCode != null) {
            scope.launch {
                checkingCode = true
                val err = runCatching { onValidateExternalCode(cleanCode) }.getOrElse { it.message }
                checkingCode = false
                inputFeedback = false to (err ?: "Mã voucher '$cleanCode' không hợp lệ cho mục này.")
            }
        } else {
            inputFeedback = false to "Mã voucher '$cleanCode' không tồn tại trong mục này."
        }
    }

    WorkspaceBottomSheetPortal(
        visible = visible,
        closeOnOutsideClick = true,
        onDismissRequest = onDismiss
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, Color(0x140F172A)),
            shadowElevation = 24.dp,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                    // Header: Tiêu đề (tên Khách sạn / TravelMate Voucher) căn lề giữa, dấu X bên phải
                    Surface(color = Color.White) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp)
                            ) {
                                Text(
                                    text = headerTitle,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 17.sp,
                                    color = TmSlate,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 44.dp)
                                )
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.align(Alignment.CenterEnd)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Đóng",
                                        tint = TmSlate
                                    )
                                }
                            }
                            if (!subtitleLabel.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFF1F5F9))
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        subtitleLabel,
                                        fontSize = 11.5.sp,
                                        color = accentColor,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            HorizontalDivider(color = Color(0xFFE2E8F0))

                            // Ô nhập mã voucher bên trái + nút Áp dụng màu đỏ cam bên phải
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(6.dp))
                                        .background(Color.White),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (codeInput.isEmpty()) {
                                            Text(
                                                "Nhập mã voucher",
                                                color = Color(0xFF94A3B8),
                                                fontSize = 14.sp
                                            )
                                        }
                                        BasicTextField(
                                            value = codeInput,
                                            onValueChange = {
                                                codeInput = it.uppercase()
                                                if (inputFeedback != null) inputFeedback = null
                                            },
                                            singleLine = true,
                                            textStyle = TextStyle(
                                                color = TmSlate,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            cursorBrush = SolidColor(ShopeeOrange),
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.Characters,
                                                imeAction = ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(onDone = { applyEnteredCode() }),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    if (codeInput.isNotEmpty()) {
                                        Icon(
                                            Icons.Default.Cancel,
                                            contentDescription = "Xóa mã",
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier
                                                .padding(end = 8.dp)
                                                .size(18.dp)
                                                .clickable {
                                                    codeInput = ""
                                                    inputFeedback = null
                                                }
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .background(ShopeeOrange)
                                            .clickable(enabled = !checkingCode) { applyEnteredCode() }
                                            .padding(horizontal = 18.dp, vertical = 11.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (checkingCode) "..." else "Áp dụng",
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                    }
                                }

                                inputFeedback?.let { (ok, msg) ->
                                    Text(
                                        text = msg,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (ok) VoucherGreen else Color(0xFFDC2626)
                                    )
                                }
                            }
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                        }
                    }

                    // Danh sách voucher
                    if (vouchers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.ConfirmationNumber,
                                    contentDescription = null,
                                    tint = Color(0xFFCBD5E1),
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    "Hiện chưa có voucher khả dụng cho mục này",
                                    fontWeight = FontWeight.Bold,
                                    color = TmSlate,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    "Bạn có thể tiếp tục đặt phòng hoặc kiểm tra lại ở mục còn lại.",
                                    fontSize = 13.sp,
                                    color = TmMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(vouchers, key = { it.code }) { v ->
                                val isSelected = pendingSelectedCode.equals(v.code, ignoreCase = true)
                                val resolvedBanner = v.imageUrl
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let { raw -> resolveImageUrl?.invoke(raw) ?: raw }
                                VoucherOptionCard(
                                    voucher = v,
                                    selected = isSelected,
                                    accentColor = accentColor,
                                    resolvedImageUrl = resolvedBanner,
                                    onClick = {
                                        if (v.eligible) {
                                            pendingSelectedCode = if (isSelected) null else v.code
                                            inputFeedback = null
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Bottom bar cố định với nút Đồng ý
                    Surface(
                        color = Color.White,
                        shadowElevation = 8.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (selectedOption != null) "Đã chọn 1 voucher (${selectedOption.code})"
                                    else "Chưa chọn voucher",
                                    fontSize = 11.5.sp,
                                    color = if (selectedOption != null) TmSlate else TmMuted,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selectedOption != null) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Giảm ${formatVnd(selectedOption.estimatedDiscount.toDouble())}",
                                        fontSize = 12.sp,
                                        color = ShopeeOrange,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Button(
                                onClick = { onConfirm(pendingSelectedCode) },
                                colors = ButtonDefaults.buttonColors(containerColor = ShopeeOrange),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Đồng ý", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }

@Composable
private fun VoucherOptionCard(
    voucher: BookingVoucherOption,
    selected: Boolean,
    accentColor: Color,
    resolvedImageUrl: String? = null,
    onClick: () -> Unit
) {
    val badgeText = if (voucher.discountType == "PERCENT") {
        "-${(voucher.discountValue ?: 0.0).toInt()}%"
    } else {
        val k = ((voucher.discountValue ?: 0.0) / 1000.0).toLong()
        if (k >= 1) "-${k}K" else "-${(voucher.discountValue ?: 0.0).toLong()}đ"
    }
    val borderColor = if (selected) VoucherGreen else Color(0xFFE2E8F0)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(if (selected) 1.6.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (voucher.eligible) 1f else 0.58f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = voucher.eligible, onClick = onClick)
    ) {
        if (!resolvedImageUrl.isNullOrBlank()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFCF8EE)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = resolvedImageUrl,
                        contentDescription = voucher.code,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2.84f)
                    )
                }
                HorizontalDivider(color = Color(0xFFF1F5F9))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoucherOptionDetailsColumn(
                        voucher = voucher,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                    Box(
                        modifier = Modifier.padding(end = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        VoucherSelectionCircle(selected = selected, enabled = voucher.eligible)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cột trái màu nổi bật hiển thị mức giảm (dành cho voucher không có ảnh banner)
                Box(
                    modifier = Modifier
                        .width(86.dp)
                        .height(108.dp)
                        .background(if (voucher.eligible) accentColor else Color(0xFF94A3B8)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Text(
                            badgeText,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            voucher.code,
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                VoucherOptionDetailsColumn(
                    voucher = voucher,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )

                // Icon tròn chọn / bỏ chọn bên phải
                Box(
                    modifier = Modifier.padding(end = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    VoucherSelectionCircle(selected = selected, enabled = voucher.eligible)
                }
            }
        }
    }
}

@Composable
private fun VoucherOptionDetailsColumn(
    voucher: BookingVoucherOption,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            voucher.name ?: voucher.code,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = TmSlate,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!voucher.description.isNullOrBlank()) {
            Text(
                voucher.description,
                fontSize = 12.sp,
                color = Color(0xFF475569),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        val minAmt = voucher.minOrderAmount ?: 0.0
        Text(
            if (minAmt > 0) "Đơn tối thiểu ${formatVnd(minAmt)}" else "Áp dụng cho mọi giá trị đơn",
            fontSize = 11.sp,
            color = TmMuted
        )
        if (voucher.eligible) {
            Text(
                "Tiết kiệm ${formatVnd(voucher.estimatedDiscount.toDouble())}",
                fontSize = 12.sp,
                color = VoucherGreen,
                fontWeight = FontWeight.Bold
            )
            if (!voucher.depositAllowed && !voucher.depositBlockMessage.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Info, null, tint = TmOrange, modifier = Modifier.size(13.dp))
                    Text(
                        voucher.depositBlockMessage,
                        fontSize = 11.sp,
                        color = TmOrange,
                        lineHeight = 14.sp
                    )
                }
            }
        } else if (!voucher.ineligibleReason.isNullOrBlank()) {
            Text(
                voucher.ineligibleReason,
                fontSize = 11.sp,
                color = Color(0xFFDC2626),
                fontWeight = FontWeight.SemiBold
            )
        }
        if (!voucher.endDate.isNullOrBlank()) {
            Text("HSD: ${voucher.endDate}", fontSize = 11.sp, color = TmMuted)
        }
    }
}

/**
 * Bảng lịch chọn ngày tiếng Việt hiển thị đầy đủ Thứ, Ngày, Tháng, Năm.
 * - Check-in: minDate = LocalDate.now() (chỉ chọn hiện tại & tương lai).
 * - Check-out: minDate = checkInDate.plusDays(1) (cách ngày nhận phòng ít nhất 1 ngày).
 */
@Composable
fun BookingCalendarDialog(
    visible: Boolean = true,
    title: String,
    initialDate: LocalDate,
    minDate: LocalDate,
    checkInReference: LocalDate? = null,
    constraintHint: String? = null,
    onDismiss: () -> Unit,
    onConfirmDate: (LocalDate) -> Unit
) {
    val safeInitial = if (initialDate.isBefore(minDate)) minDate else initialDate
    var selectedDate by remember(initialDate, minDate, visible) { mutableStateOf(safeInitial) }
    var currentMonth by remember(safeInitial, visible) { mutableStateOf(YearMonth.from(safeInitial)) }
    val minMonth = YearMonth.from(minDate)
    val today = remember { LocalDate.now() }
    val enterEase = remember { CubicBezierEasing(0.16f, 1f, 0.3f, 1f) }

    WorkspaceOverlayPortal(
        visible = visible,
        closeOnOutsideClick = true,
        contentAlignment = Alignment.Center,
        onDismissRequest = onDismiss,
        enterTransition = fadeIn(tween(220, easing = enterEase)) +
            scaleIn(initialScale = 0.96f, animationSpec = tween(220, easing = enterEase)) +
            slideInVertically(initialOffsetY = { 24 }, animationSpec = tween(220, easing = enterEase)),
        exitTransition = fadeOut(tween(150, easing = FastOutLinearInEasing)) +
            scaleOut(targetScale = 0.98f, animationSpec = tween(150, easing = FastOutLinearInEasing)) +
            slideOutVertically(targetOffsetY = { 14 }, animationSpec = tween(150, easing = FastOutLinearInEasing))
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0x140F172A)),
            shadowElevation = 24.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header xanh hiển thị Thứ, Ngày, Tháng, Năm đang chọn
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TmBlue)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            title,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Đóng", tint = Color.White)
                        }
                    }
                    Text(
                        formatFullVietnameseDate(selectedDate),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Điều hướng Tháng / Năm
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (currentMonth.isAfter(minMonth)) {
                                    currentMonth = currentMonth.minusMonths(1)
                                }
                            },
                            enabled = currentMonth.isAfter(minMonth)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Tháng trước",
                                tint = if (currentMonth.isAfter(minMonth)) TmSlate else Color(0xFFCBD5E1)
                            )
                        }
                        Text(
                            "Tháng ${currentMonth.monthValue} năm ${currentMonth.year}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TmSlate
                        )
                        IconButton(
                            onClick = { currentMonth = currentMonth.plusMonths(1) }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Tháng sau",
                                tint = TmSlate
                            )
                        }
                    }

                    // Hàng Thứ trong tuần
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").forEach { dayName ->
                            Text(
                                text = dayName,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (dayName == "CN") Color(0xFFDC2626) else TmMuted
                            )
                        }
                    }

                    // Lưới các ngày trong tháng
                    val firstDay = currentMonth.atDay(1)
                    val leadingEmpty = firstDay.dayOfWeek.value - 1 // Monday=1 -> 0, Sunday=7 -> 6
                    val daysInMonth = currentMonth.lengthOfMonth()
                    val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (rowIndex in 0 until (totalCells / 7)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (colIndex in 0 until 7) {
                                    val cellIndex = rowIndex * 7 + colIndex
                                    val dayNumber = cellIndex - leadingEmpty + 1
                                    if (dayNumber < 1 || dayNumber > daysInMonth) {
                                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                    } else {
                                        val cellDate = currentMonth.atDay(dayNumber)
                                        val isEnabled = !cellDate.isBefore(minDate)
                                        val isSelected = cellDate == selectedDate
                                        val isCheckInDay = checkInReference != null && cellDate == checkInReference
                                        val isInStayRange = checkInReference != null
                                            && cellDate.isAfter(checkInReference)
                                            && cellDate.isBefore(selectedDate)
                                        val isToday = cellDate == today

                                        val bgColor = when {
                                            isSelected -> TmBlue
                                            isInStayRange -> Color(0xFFDBEAFE)
                                            isCheckInDay -> Color(0xFFFEF3C7)
                                            else -> Color.Transparent
                                        }
                                        val textColor = when {
                                            isSelected -> Color.White
                                            isCheckInDay -> Color(0xFFB45309)
                                            !isEnabled -> Color(0xFFCBD5E1)
                                            colIndex == 6 -> Color(0xFFDC2626)
                                            else -> TmSlate
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .padding(2.dp)
                                                .clip(CircleShape)
                                                .background(bgColor)
                                                .then(
                                                    if (isToday && !isSelected) {
                                                        Modifier.border(1.2.dp, TmBlue, CircleShape)
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .clickable(enabled = isEnabled) {
                                                    selectedDate = cellDate
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = dayNumber.toString(),
                                                    fontSize = 14.sp,
                                                    fontWeight = if (isSelected || isToday || isCheckInDay) FontWeight.Bold else FontWeight.Medium,
                                                    color = textColor
                                                )
                                                if (isCheckInDay) {
                                                    Text(
                                                        "Nhận",
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFB45309),
                                                        lineHeight = 8.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!constraintHint.isNullOrBlank()) {
                        Surface(
                            color = Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = constraintHint,
                                fontSize = 12.sp,
                                color = Color(0xFF475569),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Hủy")
                        }
                        Button(
                            onClick = { onConfirmDate(selectedDate) },
                            colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Xác nhận", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
