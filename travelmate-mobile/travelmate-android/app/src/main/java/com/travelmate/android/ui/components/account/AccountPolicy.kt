package com.travelmate.android.ui.components.account

import com.travelmate.android.data.model.VoucherDto
import com.travelmate.android.ui.components.tour.TourDetailPolicy
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class PasswordValidationResult(
    val currentError: String? = null,
    val newError: String? = null,
    val confirmError: String? = null
) {
    val isValid: Boolean
        get() = currentError == null && newError == null && confirmError == null
}

enum class VoucherWalletFilter(val label: String) {
    ALL("Tất cả"),
    STAYS("Lưu trú"),
    TOURS("Tour"),
    COMBO("Combo")
}

data class PolicySection(
    val heading: String,
    val body: String
)

data class PolicyDocument(
    val id: String,
    val title: String,
    val statusBadge: String,
    val verifiedSummary: String,
    val sections: List<PolicySection>,
    val pendingOwnerApprovalItems: List<String>
)

/**
 * Logic thuần cho phân hệ Tài khoản Customer App:
 * - Avatar initials, định dạng ngày sinh/giới tính, kiểm tra họ tên/SĐT/mật khẩu.
 * - Bộ lọc Kho voucher bám sát `targetType` & hiệu lực thực tế từ Backend.
 * - Trung tâm Chính sách trung thực (phân tách quy định đang chạy vs mục chờ chủ dự án phê duyệt).
 */
object AccountPolicy {

    private val dobDisplayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val phoneRegex = Regex("""^(?:\+?84|0)[0-9]{8,10}$|^\+?[0-9]{9,15}$""")
    private val hasLetterRegex = Regex(""".*[A-Za-zÀ-ỹ].*""")
    private val hasDigitRegex = Regex(""".*\d.*""")

    val genderOptions: List<Pair<String, String>> = listOf(
        "MALE" to "Nam",
        "FEMALE" to "Nữ",
        "OTHER" to "Khác",
        "PREFER_NOT_TO_SAY" to "Không muốn tiết lộ"
    )

    fun userInitials(fullName: String?): String {
        val parts = fullName.orEmpty().trim()
            .split(Regex("""\s+"""))
            .filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "U"
            parts.size == 1 -> parts.first().take(1).uppercase(Locale("vi", "VN"))
            else -> {
                val first = parts.first().take(1)
                val last = parts.last().take(1)
                "$first$last".uppercase(Locale("vi", "VN"))
            }
        }
    }

    fun formatDobDisplay(isoDate: String?): String {
        val raw = isoDate?.trim()?.takeIf { it.isNotEmpty() } ?: return "Chưa cập nhật"
        return runCatching {
            LocalDate.parse(raw.take(10)).format(dobDisplayFormatter)
        }.getOrElse { raw }
    }

    fun genderDisplayLabel(genderCode: String?): String {
        val code = genderCode?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotEmpty() }
            ?: return "Chưa cập nhật"
        return genderOptions.firstOrNull { it.first == code }?.second ?: "Chưa cập nhật"
    }

    fun validateFullName(raw: String): String? {
        val trimmed = raw.trim().replace(Regex("""\s{2,}"""), " ")
        return when {
            trimmed.length < 2 -> "Họ và tên cần tối thiểu 2 ký tự."
            trimmed.length > 100 -> "Họ và tên tối đa 100 ký tự."
            else -> null
        }
    }

    fun validatePhone(raw: String): String? {
        val cleaned = raw.trim().replace(Regex("""[\s.\-()]"""), "")
        if (cleaned.isEmpty()) return null
        return if (phoneRegex.matches(cleaned)) {
            null
        } else {
            "Số điện thoại không hợp lệ (cần 9–15 chữ số)."
        }
    }

    fun validateChangePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): PasswordValidationResult {
        val currentErr = if (currentPassword.isEmpty()) {
            "Vui lòng nhập mật khẩu hiện tại."
        } else null

        val newErr = when {
            newPassword.length < 8 -> "Mật khẩu mới tối thiểu 8 ký tự."
            newPassword.length > 72 -> "Mật khẩu mới tối đa 72 ký tự."
            !hasLetterRegex.matches(newPassword) || !hasDigitRegex.matches(newPassword) ->
                "Mật khẩu mới cần gồm cả chữ cái và chữ số."
            currentPassword.isNotEmpty() && newPassword == currentPassword ->
                "Mật khẩu mới phải khác mật khẩu hiện tại."
            else -> null
        }

        val confirmErr = when {
            confirmPassword.isEmpty() -> "Vui lòng xác nhận mật khẩu mới."
            confirmPassword != newPassword -> "Mật khẩu xác nhận chưa trùng khớp."
            else -> null
        }

        return PasswordValidationResult(currentErr, newErr, confirmErr)
    }

    fun isVoucherUsableNow(
        voucher: VoucherDto,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        if (!voucher.currentlyValid) return false
        val start = voucher.startDate?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
        val end = voucher.endDate?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
        if (start != null && today.isBefore(start)) return false
        if (end != null && today.isAfter(end)) return false
        return true
    }

    fun availableWalletFilters(vouchers: List<VoucherDto>): List<VoucherWalletFilter> {
        if (vouchers.isEmpty()) return listOf(VoucherWalletFilter.ALL)
        val result = mutableListOf(VoucherWalletFilter.ALL)
        val targets = vouchers.map { (it.targetType ?: resolveFallbackTargetType(it)).uppercase(Locale.US) }
        val hasStays = targets.any { it == "ROOM_ONLY" || it == "ALL" }
        val hasTours = targets.any { it == "TOUR_ONLY" || it == "TOUR_AND_COMBO" || it == "ALL" }
        val hasCombo = targets.any { it == "COMBO_ONLY" || it == "TOUR_AND_COMBO" || it == "ALL" }
        if (hasStays) result += VoucherWalletFilter.STAYS
        if (hasTours) result += VoucherWalletFilter.TOURS
        if (hasCombo) result += VoucherWalletFilter.COMBO
        return result
    }

    fun matchesWalletFilter(voucher: VoucherDto, filter: VoucherWalletFilter): Boolean {
        if (filter == VoucherWalletFilter.ALL) return true
        val target = (voucher.targetType ?: resolveFallbackTargetType(voucher)).uppercase(Locale.US)
        return when (filter) {
            VoucherWalletFilter.ALL -> true
            VoucherWalletFilter.STAYS -> target == "ROOM_ONLY" || target == "ALL"
            VoucherWalletFilter.TOURS -> target == "TOUR_ONLY" || target == "TOUR_AND_COMBO" || target == "ALL"
            VoucherWalletFilter.COMBO -> target == "COMBO_ONLY" || target == "TOUR_AND_COMBO" || target == "ALL"
        }
    }

    private fun resolveFallbackTargetType(voucher: VoucherDto): String {
        if (voucher.voucherScope.equals("PARTNER_ROOM", ignoreCase = true)) {
            return "ROOM_ONLY"
        }
        return "ALL"
    }

    fun formatVoucherHeroValue(voucher: VoucherDto): String {
        val value = voucher.discountValue ?: 0.0
        if (value <= 0.0) return "Ưu đãi"
        return if (voucher.discountType.equals("PERCENT", ignoreCase = true)) {
            "${value.toLong()}%"
        } else {
            val amount = value.toLong()
            if (amount >= 1000 && amount % 1000 == 0L) "${amount / 1000}K" else TourDetailPolicy.formatTourPrice(value)
        }
    }

    fun formatVoucherLimitLine(voucher: VoucherDto): String {
        val max = voucher.maxDiscountAmount ?: 0.0
        val minOrder = voucher.minOrderAmount ?: 0.0
        return when {
            max > 0.0 -> "Tối đa ${TourDetailPolicy.formatTourPrice(max)}"
            minOrder > 0.0 -> "Đơn từ ${TourDetailPolicy.formatTourPrice(minOrder)}"
            else -> "Áp dụng theo điều kiện đơn"
        }
    }

    val policiesCatalog: List<PolicyDocument> = listOf(
        PolicyDocument(
            id = "terms",
            title = "Điều khoản và điều kiện sử dụng",
            statusBadge = "Bản tham khảo nghiệp vụ hệ thống",
            verifiedSummary = "Quy định quyền và phạm vi sử dụng tài khoản Khách hàng trên TravelMate.",
            sections = listOf(
                PolicySection(
                    heading = "1. Phân quyền tài khoản Khách hàng",
                    body = "Tài khoản Khách hàng (USER) được sử dụng để tìm kiếm nơi lưu trú, đặt phòng, đặt Tour/Combo, quản lý đơn đặt, áp dụng voucher và đánh giá dịch vụ sau khi hoàn tất."
                ),
                PolicySection(
                    heading = "2. Tính chính xác của thông tin",
                    body = "Khách hàng cần cung cấp họ tên, email và số điện thoại hợp lệ khi tạo đơn đặt phòng hoặc danh sách hành khách Tour để Đối tác liên hệ check-in và đón đoàn."
                )
            ),
            pendingOwnerApprovalItems = listOf(
                "Thông tin đơn vị vận hành pháp lý chính thức và điều khoản giải quyết tranh chấp thương mại cần chủ dự án phê duyệt."
            )
        ),
        PolicyDocument(
            id = "booking_policy",
            title = "Chính sách đặt phòng",
            statusBadge = "Đồng bộ nghiệp vụ Booking",
            verifiedSummary = "Áp dụng cho Khách sạn, Villa, Homestay và Resort được Admin phê duyệt trên TravelMate.",
            sections = listOf(
                PolicySection(
                    heading = "1. Giữ phòng & xử lý đồng thời",
                    body = "Khi nhiều khách cùng đặt phòng cuối cùng tại một thời điểm, hệ thống sử dụng cơ chế khóa tuần tự Java RMI để bảo đảm không vượt quá số phòng thực tế."
                ),
                PolicySection(
                    heading = "2. Snapshot giá và đơn đặt",
                    body = "Giá phòng, mức giảm voucher và điều kiện tại thời điểm tạo đơn được lưu cố định trên đơn đặt, không bị thay đổi khi cơ sở điều chỉnh giá về sau."
                )
            ),
            pendingOwnerApprovalItems = listOf(
                "Quy định giờ check-in / check-out tiêu chuẩn chung toàn sàn (ngoài quy định riêng từng cơ sở) chờ chủ dự án xác nhận."
            )
        ),
        PolicyDocument(
            id = "tour_policy",
            title = "Chính sách đặt Tour",
            statusBadge = "Đồng bộ nghiệp vụ TripOrder",
            verifiedSummary = "Chính sách riêng và snapshot của từng Tour luôn được ưu tiên giữ nguyên trên từng đơn.",
            sections = listOf(
                PolicySection(
                    heading = "1. Lịch khởi hành & số suất",
                    body = "Chỉ lịch khởi hành còn hiệu lực, chưa quá thời hạn nhận đặt và đủ suất cho tổng số người lớn và trẻ em mới được phép xác nhận đặt Tour."
                ),
                PolicySection(
                    heading = "2. Tour kết hợp chặng lưu trú",
                    body = "Mỗi chặng lưu trú trong Combo sử dụng trực tiếp tồn kho phòng thực tế từ Đối tác. Chính sách riêng của từng Tour và snapshot đơn tổng sẽ được bảo toàn khi Admin chỉnh sửa Tour."
                )
            ),
            pendingOwnerApprovalItems = listOf(
                "Quy định phụ thu phòng đơn hoặc thay đổi danh sách hành khách sát giờ khởi hành cần chủ dự án phê duyệt."
            )
        ),
        PolicyDocument(
            id = "payment_policy",
            title = "Chính sách thanh toán",
            statusBadge = "Đồng bộ cổng VNPAY",
            verifiedSummary = "Hỗ trợ thanh toán cọc 30% hoặc thanh toán 100% qua VNPAY tùy loại dịch vụ hợp lệ.",
            sections = listOf(
                PolicySection(
                    heading = "1. Phương thức thanh toán trực tuyến",
                    body = "Hệ thống hiện kết nối cổng VNPAY Sandbox cho các giao dịch trực tuyến. Đơn chưa hoàn tất thanh toán trong thời hạn giữ chỗ sẽ tự động hết hạn để mở lại tồn kho."
                ),
                PolicySection(
                    heading = "2. Khoản còn lại khi đặt cọc 30%",
                    body = "Đối với đơn chọn đặt cọc 30%, 70% giá trị còn lại được ghi nhận thanh toán trực tiếp khi nhận phòng hoặc theo hướng dẫn trên chi tiết đơn."
                )
            ),
            pendingOwnerApprovalItems = listOf(
                "Thông báo chuyển đổi từ VNPAY Sandbox sang VNPAY Production và các phương thức thanh toán bổ sung khi triển khai thực tế."
            )
        ),
        PolicyDocument(
            id = "cancellation_refund",
            title = "Chính sách hủy và hoàn tiền",
            statusBadge = "Bản tham khảo nghiệp vụ",
            verifiedSummary = "Không ghi đè chính sách hủy riêng đã hiển thị trên từng Tour hoặc đơn hàng trước khi đặt.",
            sections = listOf(
                PolicySection(
                    heading = "1. Chính sách riêng theo từng Tour / Cơ sở",
                    body = "Mức phí hủy và mốc miễn phí hủy cụ thể của từng Tour (ví dụ miễn phí trước số giờ quy định) được lưu ngay tại thời điểm đặt đơn và luôn ưu tiên áp dụng."
                ),
                PolicySection(
                    heading = "2. Trạng thái hoàn tiền",
                    body = "Các giao dịch thuộc diện xét hoàn tiền được chuyển sang trạng thái chờ đối soát và xử lý bởi Admin theo thông tin giao dịch VNPAY đã ghi nhận."
                )
            ),
            pendingOwnerApprovalItems = listOf(
                "Thời hạn hoàn tiền chính thức theo ngày làm việc ngân hàng và biểu phí hủy chuẩn đối với đơn phòng thường cần chủ dự án phê duyệt."
            )
        ),
        PolicyDocument(
            id = "voucher_policy",
            title = "Chính sách voucher",
            statusBadge = "Đồng bộ VoucherService",
            verifiedSummary = "Mỗi voucher có phạm vi áp dụng, hạn sử dụng, mức giảm tối đa và giá trị đơn tối thiểu riêng.",
            sections = listOf(
                PolicySection(
                    heading = "1. Phạm vi & điều kiện áp dụng",
                    body = "Voucher hệ thống và voucher của Đối tác được kiểm tra hiệu lực, thời hạn sử dụng, giá trị đơn tối thiểu và phạm vi dịch vụ (Lưu trú, Tour hoặc Combo) ngay tại Backend trước khi tính tổng thanh toán."
                ),
                PolicySection(
                    heading = "2. Giới hạn thanh toán tối thiểu",
                    body = "Giá trị còn lại sau giảm giá bảo đảm ngưỡng tối thiểu hợp lệ để khởi tạo giao dịch qua VNPAY."
                )
            ),
            pendingOwnerApprovalItems = listOf(
                "Quy định hoàn lại voucher khi khách chủ động hủy đơn đang chờ chủ dự án phê duyệt chính thức."
            )
        ),
        PolicyDocument(
            id = "privacy_policy",
            title = "Chính sách quyền riêng tư",
            statusBadge = "Bản tham khảo nghiệp vụ",
            verifiedSummary = "Giới hạn thu thập dữ liệu cần thiết cho đặt dịch vụ và cá nhân hóa trải nghiệm.",
            sections = listOf(
                PolicySection(
                    heading = "1. Dữ liệu tài khoản & ảnh đại diện",
                    body = "Ảnh đại diện tải lên được cắt vuông, thu nhỏ chuẩn 512×512 và loại bỏ siêu dữ liệu vị trí GPS trước khi lưu trữ. Sở thích du lịch là tùy chọn và có thể xóa bất kỳ lúc nào."
                ),
                PolicySection(
                    heading = "2. Bảo vệ dữ liệu với AI Chatbot",
                    body = "Hệ thống không truyền email, số điện thoại hoặc thông tin nhận dạng cá nhân nhạy cảm sang mô hình AI Chatbot bên ngoài."
                )
            ),
            pendingOwnerApprovalItems = listOf(
                "Thông tin cán bộ bảo vệ dữ liệu cá nhân và thời hạn lưu trữ log chi tiết theo Nghị định 13/2023/NĐ-CP cần chủ dự án phê duyệt."
            )
        ),
        PolicyDocument(
            id = "security_policy",
            title = "Chính sách bảo mật",
            statusBadge = "Đồng bộ Spring Security + JWT",
            verifiedSummary = "Bảo vệ mật khẩu bằng BCrypt và kiểm soát phiên theo chủ tài khoản.",
            sections = listOf(
                PolicySection(
                    heading = "1. Mã hóa mật khẩu & phiên đăng nhập",
                    body = "Mật khẩu được băm một chiều bằng BCrypt. Khi đổi mật khẩu thành công, phiên bản token tăng lên để thu hồi hiệu lực các JWT cũ."
                ),
                PolicySection(
                    heading = "2. Quyền truy cập dữ liệu",
                    body = "Khách hàng chỉ có quyền đọc và chỉnh sửa hồ sơ, sở thích và đơn đặt gắn với chính tài khoản đã xác thực; máy chủ từ chối mọi yêu cầu thay đổi ID người dùng trái phép."
                )
            ),
            pendingOwnerApprovalItems = listOf(
                "Quy trình xác thực đa yếu tố (2FA) hoặc OTP khi thay đổi email đăng nhập nếu mở rộng ở giai đoạn sau."
            )
        ),
        PolicyDocument(
            id = "account_deletion",
            title = "Chính sách xóa tài khoản",
            statusBadge = "Quy trình bảo toàn đối soát",
            verifiedSummary = "Xóa/ẩn danh dữ liệu cá nhân an toàn mà không làm mất lịch sử tài chính của Đối tác.",
            sections = listOf(
                PolicySection(
                    heading = "1. Điều kiện tiên quyết",
                    body = "Tài khoản không thể xóa khi vẫn còn đơn đặt phòng đang hoạt động, Tour chưa hoàn thành, giao dịch đang chờ thanh toán hoặc khoản hoàn tiền đang xử lý."
                ),
                PolicySection(
                    heading = "2. Cách thức xử lý dữ liệu",
                    body = "Sau khi xác thực lại mật khẩu, hệ thống ẩn danh họ tên, email, số điện thoại, ngày sinh, giới tính, gỡ ảnh đại diện, xóa sở thích du lịch, thu hồi toàn bộ phiên đăng nhập nhưng giữ nguyên chứng từ giao dịch và đối soát Partner đã phát sinh."
                )
            ),
            pendingOwnerApprovalItems = listOf(
                "Thời gian chờ ân hạn (grace period) và khả năng dùng lại email cũ sau xóa cần chủ dự án phê duyệt."
            )
        )
    )

    fun findPolicyById(policyId: String): PolicyDocument? =
        policiesCatalog.firstOrNull { it.id == policyId }
}
