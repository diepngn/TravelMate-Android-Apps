package com.travelmate.android.ui.components.tour

import com.travelmate.android.data.model.TourDetailDto
import com.travelmate.android.data.model.TourStaySegmentDto
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DetailBadgeSpec(
    val shortLabel: String,
    val fullLabel: String
)

/**
 * Logic thuần phục vụ trình bày TourDetailScreen:
 * chuẩn hóa nhãn đồng đều, định dạng tiền tệ không tách đơn vị, định dạng ngày dd/MM/yyyy,
 * tách điểm đón, ánh xạ ảnh chặng lưu trú an toàn và tách danh sách dịch vụ không dùng bullet.
 */
object TourDetailPolicy {

    private const val NBSP = '\u00A0'
    private val viLocale = Locale("vi", "VN")
    private val displayDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val leadingDayPrefixRegex = Regex("""^\s*Ngày\s*\d+\s*[:.\-–]\s*""", RegexOption.IGNORE_CASE)
    private val leadingBulletRegex = Regex("""^\s*[•*\-–]+\s*""")

    /**
     * Định dạng tiền VNĐ dạng `3.290.000 đ` sử dụng non-breaking space trước `đ`
     * để đơn vị tiền tệ luôn gắn liền cùng cụm số và không rơi xuống dòng riêng.
     */
    fun formatTourPrice(amount: Double?): String {
        val value = (amount ?: 0.0).toLong().coerceAtLeast(0L)
        val numberStr = NumberFormat.getNumberInstance(viLocale).format(value)
        return "$numberStr${NBSP}đ"
    }

    /** Chuyển ngày ISO (`yyyy-MM-dd` hoặc `yyyy-MM-ddTHH:mm:ss`) sang `dd/MM/yyyy` trên UI. */
    fun formatDisplayDate(rawDate: String?): String {
        val raw = rawDate?.trim()?.takeIf { it.isNotEmpty() } ?: return ""
        return runCatching {
            LocalDate.parse(raw.take(10)).format(displayDateFormatter)
        }.getOrElse { raw }
    }

    fun formatDepartureTime(rawTime: String?): String? {
        val raw = rawTime?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (raw.length >= 5) raw.take(5) else raw
    }

    /** Tách điểm tập trung (vd `Nhà Văn Hóa Thanh Niên, Quận 1, TP.HCM`) thành tên chính và địa chỉ ngắn. */
    fun splitMeetingPoint(rawMeetingPoint: String?): Pair<String, String?>? {
        val cleaned = rawMeetingPoint?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val commaIndex = cleaned.indexOf(',')
        if (commaIndex <= 0) return cleaned to null
        val name = cleaned.substring(0, commaIndex).trim()
        val address = cleaned.substring(commaIndex + 1).trim().takeIf { it.isNotEmpty() }
        return if (name.isEmpty()) cleaned to null else name to address
    }

    /** Tạo tối đa 2 nhãn đồng nhất phản ánh đúng loại Tour và danh mục Admin cấu hình. */
    fun resolveDetailBadges(tour: TourDetailDto): List<DetailBadgeSpec> {
        val result = mutableListOf<DetailBadgeSpec>()

        val fullType = tour.tourTypeLabel?.trim()?.takeIf { it.isNotEmpty() }
            ?: when (tour.tourType.uppercase(Locale.US)) {
                "MULTI_DAY_STAY" -> "Tour nhiều ngày có lưu trú"
                "DAY_TOUR" -> "Tour trong ngày"
                "COMBO_TOUR_STAY" -> "Combo Tour & Lưu trú"
                else -> "Tour du lịch"
            }
        val shortType = when (tour.tourType.uppercase(Locale.US)) {
            "MULTI_DAY_STAY" -> "Tour có lưu trú"
            "DAY_TOUR" -> "Tour trong ngày"
            "COMBO_TOUR_STAY" -> "Trọn gói"
            else -> shortenBadgeLabel(fullType)
        }
        result += DetailBadgeSpec(shortLabel = shortType, fullLabel = fullType)

        val fullCat = tour.categoryName?.trim()?.takeIf { it.isNotEmpty() }
        val catCode = tour.categoryCode?.trim()?.uppercase(Locale.US).orEmpty()
        if (fullCat != null || catCode.isNotEmpty()) {
            val resolvedFull = fullCat ?: catCode
            val lower = resolvedFull.lowercase(viLocale)
            val shortCat = when {
                catCode == "MULTI_STOP_JOURNEY" || lower.contains("liên tuyến") -> "Liên tuyến"
                catCode.contains("RESORT") || lower.contains("nghỉ dưỡng") -> "Nghỉ dưỡng"
                catCode.contains("ALL_INCLUSIVE") || catCode.contains("PACKAGE") || lower.contains("trọn gói") -> "Trọn gói"
                catCode.contains("DAY") || lower.contains("trong ngày") -> "Trong ngày"
                catCode.contains("STAY") || lower.contains("lưu trú") -> "Có lưu trú"
                else -> shortenBadgeLabel(resolvedFull)
            }
            result += DetailBadgeSpec(shortLabel = shortCat, fullLabel = resolvedFull)
        }

        return result
    }

    private fun shortenBadgeLabel(label: String): String {
        val trimmed = label.trim()
        if (trimmed.length <= 16) return trimmed
        val ampersandIndex = trimmed.indexOf('&')
        if (ampersandIndex in 3..18) {
            return trimmed.substring(0, ampersandIndex).trim()
        }
        return trimmed
    }

    /** Ghép đầy đủ mô tả do Admin nhập mà không sửa nội dung hoặc làm lặp thông tin. */
    fun buildFullAdminOverview(tour: TourDetailDto): String {
        val shortDesc = tour.shortDescription?.trim().orEmpty()
        val fullDesc = tour.description?.trim().orEmpty()
        return when {
            shortDesc.isNotEmpty() && fullDesc.isNotEmpty() -> {
                if (fullDesc.equals(shortDesc, ignoreCase = true) || fullDesc.contains(shortDesc, ignoreCase = true)) {
                    fullDesc
                } else if (shortDesc.contains(fullDesc, ignoreCase = true)) {
                    shortDesc
                } else {
                    "$shortDesc\n\n$fullDesc"
                }
            }
            fullDesc.isNotEmpty() -> fullDesc
            else -> shortDesc
        }
    }

    /** Ảnh đại diện & gallery của Tour ưu tiên URL thực từ Backend trước khi fallback theo điểm đến. */
    fun resolveTourGalleryPaths(tour: TourDetailDto): List<String> {
        val ordered = linkedSetOf<String>()
        tour.thumbnailUrl?.trim()?.takeIf { it.isNotEmpty() }?.let { ordered += it }
        tour.galleryUrls.forEach { url ->
            val trimmed = url.trim()
            if (trimmed.isNotEmpty()) ordered += trimmed
        }
        if (ordered.isEmpty()) {
            ordered += resolveDestinationAssetPath(
                cityOrHint = tour.primaryDestinationName ?: tour.destinationSummary ?: tour.name,
                slug = tour.primaryDestinationSlug
            )
        }
        return ordered.toList()
    }

    /**
     * Trả về tài nguyên ảnh điểm đến dùng cho chặng lưu trú.
     * Tuyệt đối không gán ảnh khách sạn cụ thể khi khách chưa chọn nơi lưu trú.
     */
    fun resolveStaySegmentImage(segment: TourStaySegmentDto): String =
        resolveDestinationAssetPath(segment.destinationCity, segment.destinationSlug)

    fun resolveDestinationAssetPath(cityOrHint: String?, slug: String? = null): String {
        val search = "${slug.orEmpty()} ${cityOrHint.orEmpty()}".lowercase(viLocale)
        return when {
            search.contains("da-lat") || search.contains("đà lạt") || search.contains("da lat") ->
                "/media/accommodations/demo/homestay-o-da-lat.jpg"
            search.contains("nha-trang") || search.contains("nha trang") ->
                "/media/destinations/demo/mientrung-nhatrang.jpg"
            search.contains("phu-quoc") || search.contains("phú quốc") || search.contains("phu quoc") ->
                "/media/accommodations/demo/resort.jpg"
            search.contains("sapa") || search.contains("sa pa") ->
                "/media/destinations/demo/mienbac-sapa.jpg"
            search.contains("da-nang") || search.contains("đà nẵng") || search.contains("da nang") ->
                "/media/destinations/demo/mientrung-dn.jpg"
            search.contains("hue") || search.contains("huế") ->
                "/media/destinations/demo/mientrung-hue.jpg"
            search.contains("ha-giang") || search.contains("hà giang") || search.contains("ha giang") ->
                "/media/destinations/demo/hagiang.jpg"
            else -> "/media/accommodations/demo/resort.jpg"
        }
    }

    fun formatDayNumberBadge(dayNumber: Int): String =
        dayNumber.coerceAtLeast(1).toString().padStart(2, '0')

    /**
     * Rút gọn tiền tố `Ngày X:` trong tiêu đề hàng lịch trình khi đã có badge `Ngày 0X` ở bên trái;
     * vẫn giữ nguyên toàn bộ nội dung chính thức của ngày.
     */
    fun formatItineraryDayTitle(rawTitle: String): String {
        val stripped = leadingDayPrefixRegex.replace(rawTitle.trim(), "").trim()
        return stripped.ifEmpty { rawTitle.trim() }
    }

    /**
     * Tách chuỗi dịch vụ theo xuống dòng / dấu chấm phẩy và loại bỏ bullet thô để render bằng icon Check/Minus.
     * Giữ nguyên câu chữ đầy đủ bên trong từng mục.
     */
    fun parseServiceLines(rawText: String?): List<String> {
        val raw = rawText?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        return raw
            .split(Regex("""[\r\n;]+"""))
            .map { line -> leadingBulletRegex.replace(line, "").trim() }
            .filter { it.isNotEmpty() }
    }
}
