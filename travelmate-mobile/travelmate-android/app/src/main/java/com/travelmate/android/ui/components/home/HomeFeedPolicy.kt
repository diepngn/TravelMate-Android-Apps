package com.travelmate.android.ui.components.home

import com.travelmate.android.data.model.TourSummaryDto
import com.travelmate.android.data.model.VoucherDto
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Chuẩn hóa hiển thị ngắn gọn, dễ quét (1–2 giây) cho các card Tour/Combo và Voucher trên HomeScreen,
 * hạn chế nhồi chữ và cung cấp ảnh fallback theo điểm đến/loại hình khi API chưa trả ảnh.
 */
object HomeFeedPolicy {

    private val vnNumberFormat: NumberFormat
        get() = NumberFormat.getNumberInstance(Locale("vi", "VN"))

    private val dayNightRegex = Regex("""(\d+)\s*Ngày\s*(\d+)\s*Đêm""", RegexOption.IGNORE_CASE)
    private val trailingPercentRegex = Regex("""\s*-?\s*\d+%\s*$""")

    fun formatVndCompact(amount: Double?): String {
        val value = (amount ?: 0.0).toLong().coerceAtLeast(0L)
        return "${vnNumberFormat.format(value)}đ"
    }

    /** Tour rating từ backend sử dụng thang 5.0 (ví dụ 4.9), giữ nguyên tối đa 1 chữ số thập phân. */
    fun formatTourRating(rating: Double?): String {
        val value = (rating ?: 0.0).coerceIn(0.0, 5.0)
        return String.format(Locale.US, "%.1f", value)
    }

    fun resolveTourCoverPath(tour: TourSummaryDto): String {
        val explicit = tour.coverImageUrl?.trim()?.takeIf { it.isNotEmpty() }
            ?: tour.thumbnailUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (explicit != null) return explicit

        val searchHint = "${tour.primaryDestinationName.orEmpty()} ${tour.destinationSummary.orEmpty()} ${tour.name}"
            .lowercase(Locale("vi", "VN"))
        return when {
            searchHint.contains("nha trang") -> "/media/destinations/demo/mientrung-nhatrang.jpg"
            searchHint.contains("đà lạt") || searchHint.contains("da lat") -> "/media/accommodations/demo/homestay-o-da-lat.jpg"
            searchHint.contains("sapa") -> "/media/destinations/demo/mienbac-sapa.jpg"
            searchHint.contains("phú quốc") || searchHint.contains("phu quoc") -> "/media/accommodations/demo/resort.jpg"
            searchHint.contains("đà nẵng") || searchHint.contains("da nang") -> "/media/destinations/demo/mientrung-dn.jpg"
            searchHint.contains("huế") || searchHint.contains("hue") -> "/media/destinations/demo/mientrung-hue.jpg"
            searchHint.contains("hà giang") || searchHint.contains("ha giang") -> "/media/destinations/demo/hagiang.jpg"
            tour.tourType.equals("COMBO_TOUR_STAY", ignoreCase = true) -> "/media/accommodations/demo/resort.jpg"
            tour.tourType.equals("DAY_TOUR", ignoreCase = true) -> "/media/accommodations/demo/homestay-o-da-lat.jpg"
            else -> "/media/destinations/demo/mientrung-nhatrang.jpg"
        }
    }

    fun resolveTourBadgeText(tour: TourSummaryDto): String = when (tour.tourType.uppercase(Locale.US)) {
        "COMBO_TOUR_STAY" -> "Combo nổi bật"
        "DAY_TOUR" -> "Tour trong ngày"
        "MULTI_DAY_STAY" -> "Tour nhiều ngày"
        else -> tour.tourTypeLabel?.takeIf { it.isNotBlank() } ?: "Tour"
    }

    fun formatConciseTourTitle(rawName: String): String {
        val normalized = dayNightRegex.replace(rawName.trim()) { match ->
            "${match.groupValues[1]}N${match.groupValues[2]}Đ"
        }
        val colonIdx = normalized.indexOf(':')
        if (colonIdx <= 0) return normalized

        val left = normalized.substring(0, colonIdx).trim()
        val right = normalized.substring(colonIdx + 1).trim()
        val leftLower = left.lowercase(Locale("vi", "VN"))
        val leftIsDescriptive = leftLower.startsWith("tour ") || leftLower.startsWith("combo")
        return when {
            leftIsDescriptive -> left
            right.isNotEmpty() -> right
            else -> left
        }
    }

    fun formatConciseTourMeta(tour: TourSummaryDto): String {
        val durationPart = when {
            tour.nights > 0 && tour.days > 0 -> "${tour.days}N${tour.nights}Đ"
            tour.days == 1 && tour.nights == 0 -> "1 ngày"
            !tour.durationLabel.isNullOrBlank() -> tour.durationLabel.trim()
            else -> "${tour.days} ngày"
        }
        return "$durationPart • Còn ${tour.totalRemainingSlots} chỗ"
    }

    fun formatConciseVoucherTitle(voucher: VoucherDto): String {
        val raw = voucher.name?.trim().orEmpty()
        if (raw.isEmpty()) return voucher.code
        // Tên vốn đã ngắn gọn (<= 24 ký tự, ví dụ "Ưu đãi Hè 10%", "Chào mừng 50K") giữ nguyên tự nhiên
        if (raw.length <= 24) return raw

        val cleaned = raw
            .replace("TravelMate", "", ignoreCase = true)
            .replace(trailingPercentRegex, "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .let { text ->
                if (text.startsWith("Ưu đãi ", ignoreCase = true) && text.length > 22) {
                    text.removePrefix("Ưu đãi ").trim()
                } else {
                    text
                }
            }
        val capitalized = cleaned.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale("vi", "VN")) else ch.toString()
        }
        return if (capitalized.length >= 8) capitalized else raw
    }

    fun formatVoucherBadgeLabel(voucher: VoucherDto): String {
        val v = voucher.discountValue ?: 0.0
        if (v <= 0.0) return "ƯU ĐÃI"
        return if (voucher.discountType.equals("PERCENT", ignoreCase = true)) {
            "-${v.toLong()}%"
        } else {
            val amount = v.toLong()
            if (amount >= 1000 && amount % 1000 == 0L) "-${amount / 1000}K" else "-${formatVndCompact(v)}"
        }
    }

    fun formatVoucherDiscountSummary(voucher: VoucherDto): String {
        val v = voucher.discountValue ?: 0.0
        val mainPart = if (voucher.discountType.equals("PERCENT", ignoreCase = true)) {
            "Giảm ${v.toLong()}%"
        } else {
            "Giảm ${formatVndCompact(v)}"
        }
        val maxDiscount = voucher.maxDiscountAmount ?: 0.0
        val minOrder = voucher.minOrderAmount ?: 0.0
        return when {
            maxDiscount > 0.0 -> "$mainPart • tối đa ${formatVndCompact(maxDiscount)}"
            minOrder > 0.0 -> "$mainPart • đơn từ ${formatVndCompact(minOrder)}"
            else -> mainPart
        }
    }

    fun formatVoucherExpiry(endDate: String?): String? {
        val raw = endDate?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching {
            val parsed = LocalDate.parse(raw.take(10))
            "HSD: ${parsed.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}"
        }.getOrElse { "HSD: $raw" }
    }
}
