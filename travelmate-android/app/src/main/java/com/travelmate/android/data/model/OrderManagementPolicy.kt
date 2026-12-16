package com.travelmate.android.data.model

import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class OrderFilterKey(val label: String) {
    ALL("Tất cả"),
    PENDING_PAYMENT("Chờ thanh toán"),
    CONFIRMED("Đã xác nhận"),
    IN_PROGRESS("Đang diễn ra"),
    COMPLETED("Hoàn thành"),
    CANCELLED("Đã hủy"),
    REFUND_PENDING("Đang hoàn tiền")
}

enum class OrderSemanticTone {
    PENDING,
    CONFIRMED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED,
    EXPIRED,
    REFUND_PENDING,
    REFUNDED
}

data class OrderBadgeSpec(
    val label: String,
    val tone: OrderSemanticTone
)

data class CancellationPreview(
    val title: String,
    val summary: String,
    val estimatedFee: Double,
    val estimatedRefund: Double
)

object OrderManagementPolicy {

    private val viDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val viDayMonthFormatter = DateTimeFormatter.ofPattern("dd/MM")
    private val viDateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    private val syntheticHotelRegex = Regex("^(KS Hủy Lịch|KS Expiry|KS Đà Lạt A|Resort Nha Trang B|KS ĐL|KS NT)\\b", RegexOption.IGNORE_CASE)
    private val syntheticBookingCodeRegex = Regex("^BK-(TN|TP|TA|TB|TAN)[0-9]+-.*", RegexOption.IGNORE_CASE)
    private val syntheticTourCodeRegex = Regex("^TOUR-(ADMCAN|EXP|SLOT|LC-\\d+).*", RegexOption.IGNORE_CASE)

    fun filterDisplayableBookings(
        raw: List<BookingSummary>,
        hideSyntheticTestOrders: Boolean = true
    ): List<BookingSummary> {
        return raw.filter { b ->
            // Phân tách hoàn toàn đơn lưu trú lẻ và đơn thuộc TripOrder ở danh sách Lưu trú
            b.tripOrderId == null && (!hideSyntheticTestOrders || !isSyntheticTestBooking(b))
        }
    }

    fun filterDisplayableTripOrders(
        raw: List<TripOrderSummaryDto>,
        hideSyntheticTestOrders: Boolean = true
    ): List<TripOrderSummaryDto> {
        return raw.filter { o ->
            !hideSyntheticTestOrders || !isSyntheticTestTripOrder(o)
        }
    }

    fun isSyntheticTestBooking(b: BookingSummary): Boolean {
        val hotelName = b.accommodationName.orEmpty().trim()
        val code = b.bookingCode.trim()
        return syntheticHotelRegex.containsMatchIn(hotelName) || syntheticBookingCodeRegex.containsMatchIn(code)
    }

    fun isSyntheticTestTripOrder(o: TripOrderSummaryDto): Boolean {
        val tourCode = o.primaryTourCode.orEmpty().trim()
        val tourName = o.primaryTourName.orEmpty().trim()
        if (syntheticTourCodeRegex.containsMatchIn(tourCode)) return true
        return tourName.startsWith("Tour Hủy Lịch ", ignoreCase = true) ||
            tourName.startsWith("Tour Hết Hạn ", ignoreCase = true) ||
            tourName.startsWith("Tour Đua Suất Cuối ", ignoreCase = true) ||
            Regex("^Combo Đà Lạt - Nha Trang \\d+$").matches(tourName)
    }

    fun isExpiredHold(expireAt: String?, now: LocalDateTime = LocalDateTime.now()): Boolean {
        if (expireAt.isNullOrBlank()) return false
        return runCatching { LocalDateTime.parse(expireAt.trim()) }
            .map { !it.isAfter(now) }
            .getOrDefault(false)
    }

    fun resolveStayBadge(
        bookingStatus: String?,
        paymentStatus: String?,
        expireAt: String? = null,
        now: LocalDateTime = LocalDateTime.now()
    ): OrderBadgeSpec {
        return when (paymentStatus?.uppercase()) {
            "REFUND_PENDING" -> OrderBadgeSpec("Đang hoàn tiền", OrderSemanticTone.REFUND_PENDING)
            "REFUNDED" -> OrderBadgeSpec("Đã hoàn tiền", OrderSemanticTone.REFUNDED)
            else -> when (bookingStatus?.uppercase()) {
                "PENDING_PAYMENT" -> if (isExpiredHold(expireAt, now)) {
                    OrderBadgeSpec("Hết hạn giữ chỗ", OrderSemanticTone.EXPIRED)
                } else {
                    OrderBadgeSpec("Chờ thanh toán", OrderSemanticTone.PENDING)
                }
                "PENDING_ADMIN_APPROVAL" -> OrderBadgeSpec("Chờ đối soát", OrderSemanticTone.PENDING)
                "CONFIRMED" -> OrderBadgeSpec("Đã xác nhận", OrderSemanticTone.CONFIRMED)
                "CHECKED_IN" -> OrderBadgeSpec("Đang lưu trú", OrderSemanticTone.IN_PROGRESS)
                "COMPLETED" -> OrderBadgeSpec("Hoàn thành", OrderSemanticTone.COMPLETED)
                "NO_SHOW" -> OrderBadgeSpec("Không đến (mất cọc)", OrderSemanticTone.CANCELLED)
                "CANCELLED" -> when (paymentStatus?.uppercase()) {
                    "EXPIRED" -> OrderBadgeSpec("Hết hạn giữ chỗ", OrderSemanticTone.EXPIRED)
                    "FAILED" -> OrderBadgeSpec("Thanh toán lỗi", OrderSemanticTone.CANCELLED)
                    "DEPOSIT_FORFEITED" -> OrderBadgeSpec("Đã hủy (mất cọc)", OrderSemanticTone.CANCELLED)
                    else -> OrderBadgeSpec("Đã hủy", OrderSemanticTone.CANCELLED)
                }
                else -> OrderBadgeSpec("Đang cập nhật", OrderSemanticTone.EXPIRED)
            }
        }
    }

    fun resolveTripOrderBadge(
        orderStatus: String?,
        paymentStatus: String?,
        expireAt: String? = null,
        now: LocalDateTime = LocalDateTime.now()
    ): OrderBadgeSpec {
        return when (paymentStatus?.uppercase()) {
            "REFUND_PENDING" -> OrderBadgeSpec("Đang hoàn tiền", OrderSemanticTone.REFUND_PENDING)
            "REFUNDED" -> OrderBadgeSpec("Đã hoàn tiền", OrderSemanticTone.REFUNDED)
            else -> when (orderStatus?.uppercase()) {
                "PENDING_PAYMENT" -> if (isExpiredHold(expireAt, now)) {
                    OrderBadgeSpec("Hết hạn giữ chỗ", OrderSemanticTone.EXPIRED)
                } else {
                    OrderBadgeSpec("Chờ thanh toán", OrderSemanticTone.PENDING)
                }
                "CONFIRMED" -> OrderBadgeSpec("Đã xác nhận", OrderSemanticTone.CONFIRMED)
                "COMPLETED" -> OrderBadgeSpec("Hoàn thành", OrderSemanticTone.COMPLETED)
                "EXPIRED" -> OrderBadgeSpec("Hết hạn giữ chỗ", OrderSemanticTone.EXPIRED)
                "CANCELLED" -> if (paymentStatus.equals("DEPOSIT_FORFEITED", ignoreCase = true)) {
                    OrderBadgeSpec("Đã hủy (mất cọc)", OrderSemanticTone.CANCELLED)
                } else {
                    OrderBadgeSpec("Đã hủy", OrderSemanticTone.CANCELLED)
                }
                else -> OrderBadgeSpec("Đang cập nhật", OrderSemanticTone.EXPIRED)
            }
        }
    }

    fun resolvePaymentStatusLabel(
        paymentStatus: String?,
        paymentOption: String? = null,
        stayIncludedInTourPrice: Boolean = false
    ): String {
        if (stayIncludedInTourPrice) return "Đã bao gồm trong giá Tour"
        return when (paymentStatus?.uppercase()) {
            "PENDING_PAYMENT" -> "Chờ thanh toán"
            "PENDING_ADMIN_APPROVAL" -> "Chờ Admin đối soát"
            "APPROVED" -> if (paymentOption.equals("DEPOSIT_30", ignoreCase = true)) {
                "Đã cọc 30% (70% trả tại cơ sở)"
            } else {
                "Đã thanh toán 100%"
            }
            "DEPOSIT_FORFEITED" -> "Mất khoản cọc 30%"
            "REFUND_PENDING" -> "Đang chờ hoàn tiền"
            "REFUNDED" -> "Đã hoàn tiền"
            "EXPIRED" -> "Hết hạn thanh toán"
            "FAILED" -> "Thanh toán thất bại"
            "CANCELLED" -> "Đã hủy thanh toán"
            "NOT_REQUIRED" -> "Thanh toán trực tiếp"
            else -> "Chưa xác định"
        }
    }

    fun resolvePaymentOptionLabel(paymentOption: String?): String = when (paymentOption?.uppercase()) {
        "DEPOSIT_30" -> "Đặt cọc 30% trước"
        "FULL_PAYMENT" -> "Thanh toán 100%"
        else -> "Thanh toán VNPAY"
    }

    fun resolveTripOrderTypeLabel(orderType: String?): String = when (orderType?.uppercase()) {
        "TOUR_ONLY" -> "Tour du lịch"
        "COMBO_TOUR_STAY" -> "Combo Tour & Lưu trú"
        "ROOM_ONLY" -> "Đặt phòng"
        else -> "Tour & Combo"
    }

    fun resolveRemainingPaymentLabel(remainingStatus: String?, remainingAmount: Double?): String {
        if ((remainingAmount ?: 0.0) <= 0.0 || remainingStatus == "NOT_REQUIRED") {
            return "Không cần thu thêm"
        }
        return when (remainingStatus?.uppercase()) {
            "PAID_AT_PROPERTY" -> "Đã thanh toán phần còn lại tại cơ sở"
            else -> "Thanh toán tại cơ sở (${formatVndCompact(remainingAmount)})"
        }
    }

    fun resolvePartnerStatusLabel(partnerStatus: String?): String = when (partnerStatus?.uppercase()) {
        "PARTNER_CONFIRMED" -> "Đối tác đã giữ phòng"
        "PARTNER_COMPLETED" -> "Đã check-out"
        "PARTNER_CANCELLED" -> "Đối tác báo không thể tiếp nhận"
        "PENDING_PARTNER_CONFIRMATION" -> "Đang đồng bộ đối tác"
        else -> "Chờ xác nhận giữ phòng"
    }

    fun matchesStayFilter(
        booking: BookingSummary,
        filter: OrderFilterKey,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val status = booking.bookingStatus?.uppercase()
        val payStatus = booking.paymentStatus?.uppercase()
        return when (filter) {
            OrderFilterKey.ALL -> true
            OrderFilterKey.PENDING_PAYMENT -> status == "PENDING_PAYMENT" && !isExpiredHold(booking.expireAt, now)
            OrderFilterKey.CONFIRMED -> status == "CONFIRMED"
            OrderFilterKey.IN_PROGRESS -> status == "CHECKED_IN"
            OrderFilterKey.COMPLETED -> status == "COMPLETED"
            OrderFilterKey.REFUND_PENDING -> payStatus == "REFUND_PENDING"
            OrderFilterKey.CANCELLED -> status == "CANCELLED" || status == "NO_SHOW" ||
                (status == "PENDING_PAYMENT" && isExpiredHold(booking.expireAt, now))
        }
    }

    fun matchesTripFilter(
        order: TripOrderSummaryDto,
        filter: OrderFilterKey,
        today: LocalDate = LocalDate.now(),
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val status = order.orderStatus.uppercase()
        val payStatus = order.paymentStatus.uppercase()
        return when (filter) {
            OrderFilterKey.ALL -> true
            OrderFilterKey.PENDING_PAYMENT -> status == "PENDING_PAYMENT" && !isExpiredHold(order.expireAt, now)
            OrderFilterKey.CONFIRMED -> status == "CONFIRMED"
            OrderFilterKey.IN_PROGRESS -> {
                if (status != "CONFIRMED") return false
                val dep = parseDate(order.departureDate) ?: return false
                val ret = parseDate(order.returnDate) ?: dep
                !today.isBefore(dep) && !today.isAfter(ret)
            }
            OrderFilterKey.COMPLETED -> status == "COMPLETED"
            OrderFilterKey.REFUND_PENDING -> payStatus == "REFUND_PENDING"
            OrderFilterKey.CANCELLED -> status == "CANCELLED" || status == "EXPIRED" ||
                (status == "PENDING_PAYMENT" && isExpiredHold(order.expireAt, now))
        }
    }

    fun sortStayBookingsForDisplay(
        bookings: List<BookingSummary>,
        now: LocalDateTime = LocalDateTime.now()
    ): List<BookingSummary> {
        return bookings.sortedWith(
            compareBy<BookingSummary>(
                { stayPriority(it, now) },
                { -(it.id) }
            )
        )
    }

    fun sortTripOrdersForDisplay(
        orders: List<TripOrderSummaryDto>,
        now: LocalDateTime = LocalDateTime.now()
    ): List<TripOrderSummaryDto> {
        return orders.sortedWith(
            compareBy<TripOrderSummaryDto>(
                { tripPriority(it, now) },
                { -(it.id) }
            )
        )
    }

    private fun stayPriority(b: BookingSummary, now: LocalDateTime): Int = when {
        b.bookingStatus == "PENDING_PAYMENT" && !isExpiredHold(b.expireAt, now) -> 0
        b.bookingStatus == "CHECKED_IN" -> 1
        b.bookingStatus == "CONFIRMED" -> 2
        b.paymentStatus == "REFUND_PENDING" -> 3
        b.bookingStatus == "COMPLETED" -> 4
        else -> 5
    }

    private fun tripPriority(o: TripOrderSummaryDto, now: LocalDateTime): Int = when {
        o.orderStatus == "PENDING_PAYMENT" && !isExpiredHold(o.expireAt, now) -> 0
        o.orderStatus == "CONFIRMED" -> 1
        o.paymentStatus == "REFUND_PENDING" -> 2
        o.orderStatus == "COMPLETED" -> 3
        else -> 4
    }

    fun canPayStayBooking(b: BookingSummary, now: LocalDateTime = LocalDateTime.now()): Boolean {
        if (b.tripOrderId != null) return false
        return b.bookingStatus == "PENDING_PAYMENT" &&
            b.paymentStatus == "PENDING_PAYMENT" &&
            !isExpiredHold(b.expireAt, now)
    }

    fun canCancelStayBooking(b: BookingSummary): Boolean {
        if (b.tripOrderId != null) return false
        return b.bookingStatus == "PENDING_PAYMENT" ||
            b.bookingStatus == "PENDING_ADMIN_APPROVAL" ||
            b.bookingStatus == "CONFIRMED"
    }

    fun canReviewStayBooking(b: BookingSummary): Boolean =
        b.bookingStatus == "COMPLETED" && !b.reviewed

    fun canPayTripOrder(o: TripOrderSummaryDto, now: LocalDateTime = LocalDateTime.now()): Boolean =
        o.orderStatus == "PENDING_PAYMENT" &&
            o.paymentStatus == "PENDING_PAYMENT" &&
            !isExpiredHold(o.expireAt, now)

    fun canPayTripOrder(o: TripOrderDetailDto, now: LocalDateTime = LocalDateTime.now()): Boolean =
        o.orderStatus == "PENDING_PAYMENT" &&
            o.paymentStatus == "PENDING_PAYMENT" &&
            !isExpiredHold(o.expireAt, now)

    fun computeStayCancellationPreview(booking: BookingSummary): CancellationPreview {
        val paid = booking.paidAmount ?: 0.0
        if (booking.bookingStatus == "PENDING_PAYMENT" || booking.paymentStatus == "PENDING_PAYMENT") {
            return CancellationPreview(
                title = "Hủy đơn chờ thanh toán?",
                summary = "Đơn chưa thanh toán sẽ được hủy ngay và phòng giữ tạm sẽ được mở lại cho khách khác.",
                estimatedFee = 0.0,
                estimatedRefund = 0.0
            )
        }
        if (booking.paymentOption == "DEPOSIT_30") {
            return CancellationPreview(
                title = "Xác nhận hủy đơn cọc 30%?",
                summary = "Theo chính sách đặt cọc 30%, hủy phòng sau khi thanh toán cọc sẽ không được hoàn lại khoản cọc đã đóng (${formatVndCompact(paid)}).",
                estimatedFee = paid,
                estimatedRefund = 0.0
            )
        }
        val refund = kotlin.math.round(paid * 0.70)
        val fee = (paid - refund).coerceAtLeast(0.0)
        return CancellationPreview(
            title = "Xác nhận hủy đơn đặt phòng?",
            summary = "Đơn thanh toán 100%: hủy trước khi nhận phòng được hoàn 70% (${formatVndCompact(refund)}) và giữ lại 30% phí hủy (${formatVndCompact(fee)}). Yêu cầu hoàn tiền sẽ chuyển sang trạng thái chờ đối soát.",
            estimatedFee = fee,
            estimatedRefund = refund
        )
    }

    fun computeTripCancellationPreview(order: TripOrderDetailDto, now: LocalDateTime = LocalDateTime.now()): CancellationPreview {
        val paid = order.paidAmount
        if (order.orderStatus == "PENDING_PAYMENT" || order.paymentStatus == "PENDING_PAYMENT") {
            return CancellationPreview(
                title = "Hủy đơn Tour & Combo chờ thanh toán?",
                summary = "Suất Tour và các phòng liên kết sẽ được giải phóng ngay, không phát sinh chi phí.",
                estimatedFee = 0.0,
                estimatedRefund = 0.0
            )
        }
        val primaryTb = order.tourBookings.firstOrNull()
        val freeHours = order.freeCancelHoursBefore ?: primaryTb?.freeCancelHoursBefore ?: 72
        val depDate = parseDate(primaryTb?.departureDate)
        val hoursRemaining = if (depDate != null) {
            ChronoUnit.HOURS.between(now, depDate.atTime(7, 30))
        } else 0L

        if (hoursRemaining >= freeHours) {
            return CancellationPreview(
                title = "Hủy miễn phí trước ${freeHours}h?",
                summary = "Hủy đúng hạn trước ${freeHours} giờ khởi hành: dự kiến hoàn 100% số tiền đã thanh toán (${formatVndCompact(paid)}) sau khi TravelMate đối soát.",
                estimatedFee = 0.0,
                estimatedRefund = paid
            )
        }
        if (order.paymentOption == "DEPOSIT_30") {
            return CancellationPreview(
                title = "Hủy sát giờ khởi hành (đơn cọc 30%)?",
                summary = "Hủy trong vòng ${freeHours} giờ trước khởi hành áp dụng giữ lại toàn bộ khoản cọc ${formatVndCompact(paid)}.",
                estimatedFee = paid,
                estimatedRefund = 0.0
            )
        }
        val fee = kotlin.math.round(order.totalAmount * 0.30).coerceAtMost(paid)
        val refund = (paid - fee).coerceAtLeast(0.0)
        return CancellationPreview(
            title = "Hủy sát giờ khởi hành?",
            summary = "Hủy trong vòng ${freeHours} giờ trước khởi hành: áp dụng phí hủy 30% (${formatVndCompact(fee)}), dự kiến hoàn ${formatVndCompact(refund)}.",
            estimatedFee = fee,
            estimatedRefund = refund
        )
    }

    fun formatVndCompact(amount: Double?): String {
        val value = (amount ?: 0.0).toLong()
        val formatted = NumberFormat.getNumberInstance(Locale("vi", "VN")).format(value)
        return "$formatted\u00A0đ"
    }

    fun formatDateVn(raw: String?): String {
        val date = parseDate(raw) ?: return raw.orEmpty()
        return date.format(viDateFormatter)
    }

    fun formatDateTimeVn(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return runCatching { LocalDateTime.parse(raw.trim()).format(viDateTimeFormatter) }
            .getOrElse { formatDateVn(raw) }
    }

    fun formatDateRangeCompactVn(checkIn: String?, checkOut: String?): String {
        val d1 = parseDate(checkIn)
        val d2 = parseDate(checkOut)
        if (d1 == null || d2 == null) {
            return listOfNotNull(checkIn?.takeIf { it.isNotBlank() }, checkOut?.takeIf { it.isNotBlank() })
                .joinToString(" – ")
        }
        return if (d1.year == d2.year) {
            "${d1.format(viDayMonthFormatter)} – ${d2.format(viDateFormatter)}"
        } else {
            "${d1.format(viDateFormatter)} – ${d2.format(viDateFormatter)}"
        }
    }

    fun formatPayDateVn(vnpPayDate: String?): String {
        if (vnpPayDate.isNullOrBlank() || vnpPayDate.length < 12) return vnpPayDate.orEmpty()
        return runCatching {
            val dt = LocalDateTime.parse(vnpPayDate.take(14), DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
            dt.format(viDateTimeFormatter)
        }.getOrDefault(vnpPayDate)
    }

    fun friendlyVnpayCodeMessage(code: String?): String = when (code?.trim()) {
        "00" -> "Giao dịch được VNPAY xác nhận thành công."
        "07" -> "Giao dịch bị nghi ngờ gian lận, vui lòng liên hệ hỗ trợ."
        "09" -> "Thẻ hoặc tài khoản chưa đăng ký Internet Banking tại ngân hàng."
        "10" -> "Xác thực thông tin thẻ/tài khoản sai quá số lần quy định."
        "11" -> "Đã hết thời gian chờ thanh toán VNPAY."
        "12" -> "Thẻ hoặc tài khoản đang bị khóa."
        "24" -> "Bạn đã hủy giao dịch trên cổng thanh toán VNPAY."
        "51" -> "Tài khoản không đủ số dư để thực hiện giao dịch."
        "65" -> "Tài khoản đã vượt hạn mức giao dịch trong ngày."
        "71" -> "Website/Merchant chưa được phê duyệt trên VNPAY Sandbox."
        "75" -> "Ngân hàng thanh toán đang bảo trì."
        "79" -> "Nhập sai mật khẩu thanh toán OTP quá số lần quy định."
        "97" -> "Chữ ký giao dịch không hợp lệ, hệ thống từ chối ghi nhận."
        else -> "Thanh toán chưa hoàn tất. Bạn có thể kiểm tra lại trạng thái hoặc thử lại."
    }

    fun parseDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(raw.trim().take(10)) }.getOrNull()
    }
}
