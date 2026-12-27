package com.travelmate.util;

import com.travelmate.entity.User;
import com.travelmate.entity.enums.*;
import org.springframework.stereotype.Component;

/**
 * BusinessLabelUtil — Bộ nhãn nghiệp vụ chuẩn cho toàn hệ thống TravelMate.
 *
 * Dùng trong Thymeleaf: ${@businessLabelUtil.bookingStatusLabel(b.bookingStatus)}
 *
 * Nguyên tắc đặt tên:
 *   - "Ghi nhận thanh toán" dùng cho payment (không gọi là "Duyệt")
 *   - "Duyệt" chỉ dùng cho listing / room / nội dung
 *   - "Chờ ghi nhận chi trả" / "Đã ghi nhận chi trả" cho settlement
 *   - "Chặn bán trên TravelMate" cho MANUAL_BLOCK
 */
@Component("businessLabelUtil")
public class BusinessLabelUtil {

    // ─── BookingStatus ────────────────────────────────────────────────────────

    public String bookingStatusLabel(BookingStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case PENDING_PAYMENT        -> "⏳ Chờ thanh toán VNPAY";
            case PENDING_ADMIN_APPROVAL -> "⚠ Cần Admin đối soát";
            case CONFIRMED              -> "✅ Booking đã được ghi nhận";
            case CHECKED_IN             -> "🏨 Khách đang lưu trú";
            case NO_SHOW                -> "🚫 Khách không đến";
            case CANCELLED              -> "❌ Đã hủy";
            case COMPLETED              -> "🏁 Đã hoàn tất";
        };
    }

    public String bookingStatusBadgeClass(BookingStatus status) {
        if (status == null) return "badge--muted";
        return switch (status) {
            case PENDING_PAYMENT        -> "badge--muted";
            case PENDING_ADMIN_APPROVAL -> "badge--warning";
            case CONFIRMED              -> "badge--primary";
            case CHECKED_IN             -> "badge--info";
            case COMPLETED              -> "badge--success";
            case NO_SHOW, CANCELLED     -> "badge--danger";
        };
    }

    // ─── PaymentStatus ────────────────────────────────────────────────────────

    public String paymentStatusLabel(PaymentStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case PENDING_PAYMENT        -> "⏳ Đang chờ thanh toán VNPAY";
            case SUBMITTED              -> "⏳ Chờ đối soát thanh toán";   // legacy
            case PENDING_ADMIN_APPROVAL -> "⚠ Cần Admin đối soát";
            case APPROVED               -> "✅ TravelMate đã ghi nhận thanh toán";
            case FAILED                 -> "❌ Thanh toán VNPAY thất bại";
            case EXPIRED                -> "⌛ Quá hạn thanh toán";
            case REJECTED               -> "❌ Thanh toán bị từ chối";
            case CANCELLED              -> "🚫 Đã hủy";
            case DEPOSIT_FORFEITED      -> "💰 Giữ cọc 30% (hủy/no-show)";
            case REFUND_PENDING         -> "🔄 Chờ Admin xử lý hoàn tiền";
            case REFUNDED               -> "✅ Đã ghi nhận hoàn tiền";
            case NOT_REQUIRED           -> "—  Không qua TravelMate";
        };
    }

    public String paymentStatusLabelShort(PaymentStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case PENDING_PAYMENT        -> "Chờ thanh toán VNPAY";
            case SUBMITTED              -> "Chờ đối soát";
            case PENDING_ADMIN_APPROVAL -> "Cần đối soát";
            case APPROVED               -> "Đã ghi nhận thanh toán";
            case FAILED                 -> "Thanh toán VNPAY thất bại";
            case EXPIRED                -> "Quá hạn thanh toán";
            case REJECTED               -> "Từ chối thanh toán";
            case CANCELLED              -> "Đã hủy";
            case DEPOSIT_FORFEITED      -> "Giữ cọc 30%";
            case REFUND_PENDING         -> "Chờ xử lý hoàn";
            case REFUNDED               -> "Đã ghi nhận hoàn";
            case NOT_REQUIRED           -> "Không áp dụng";
        };
    }

    // ─── PaymentOption ────────────────────────────────────────────────────────

    public String paymentOptionLabel(PaymentOption option) {
        if (option == null) return "—";
        return switch (option) {
            case FULL_PAYMENT -> "💳 Thanh toán 100% qua TravelMate";
            case DEPOSIT_30   -> "💰 Cọc 30% qua TravelMate — còn 70% tại cơ sở";
        };
    }

    public String paymentOptionShort(PaymentOption option) {
        if (option == null) return "—";
        return switch (option) {
            case FULL_PAYMENT -> "Thanh toán 100%";
            case DEPOSIT_30   -> "Cọc 30%";
        };
    }

    // ─── PartnerBookingStatus ─────────────────────────────────────────────────

    public String partnerStatusLabel(PartnerBookingStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case PENDING_PARTNER_CONFIRMATION -> "⚠️ Cần kiểm tra trạng thái giữ phòng/căn";
            case PARTNER_CONFIRMED            -> "✅ TravelMate đã giữ phòng/căn";
            case PARTNER_COMPLETED            -> "🏁 Đã trả phòng / Hoàn tất";
            case PARTNER_CANCELLED            -> "❌ Không thể tiếp nhận khách";
        };
    }

    // ─── BookingSource ────────────────────────────────────────────────────────

    public String bookingSourceLabel(BookingSource source) {
        if (source == null) return "🌐 TravelMate Online";
        return switch (source) {
            case ONLINE       -> "🌐 TravelMate Online";
            case TOUR         -> "🗺️ Tour TravelMate";
            case COMBO        -> "🎒 Combo Tour & Lưu trú";
            case DIRECT       -> "🏃 Trực tiếp tại cơ sở";
            case MANUAL_BLOCK -> "🔒 Chặn bán trên TravelMate";
        };
    }

    // ─── SettlementStatus ────────────────────────────────────────────────────

    public String settlementStatusLabel(SettlementStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case PENDING   -> "⏳ Chờ ghi nhận chi trả";
            case PAID      -> "✅ Đã ghi nhận chi trả";
            case CANCELLED -> "❌ Đã hủy";
        };
    }

    // ─── ApprovalStatus (Listing/Room) ────────────────────────────────────────

    public String approvalStatusLabel(ApprovalStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case PENDING  -> "⏳ Chờ Admin duyệt listing";
            case APPROVED -> "✅ Đã duyệt — Đang mở bán";
            case REJECTED -> "❌ Bị từ chối — Liên hệ Admin";
        };
    }

    // ─── Tour, TripOrder & Nhãn tiếng Việt ngắn gọn (2-3 từ) ──────────────────

    public String tourStatusLabel(String status) {
        if (status == null || status.isBlank()) return "—";
        return switch (status.trim().toUpperCase()) {
            case "ACTIVE"   -> "Đang mở bán";
            case "DRAFT"    -> "Bản nháp";
            case "INACTIVE" -> "Tạm ngưng";
            default         -> status;
        };
    }

    public String tourDepartureStatusLabel(String status) {
        if (status == null || status.isBlank()) return "—";
        return switch (status.trim().toUpperCase()) {
            case "OPEN"      -> "Còn chỗ";
            case "FULL"      -> "Hết chỗ";
            case "CLOSED"    -> "Đã đóng";
            case "CANCELLED" -> "Đã hủy";
            default          -> status;
        };
    }

    public String tripOrderTypeLabel(String orderType) {
        if (orderType == null || orderType.isBlank()) return "—";
        return switch (orderType.trim().toUpperCase()) {
            case "COMBO_TOUR_STAY" -> "Combo Tour & Lưu trú";
            case "TOUR_ONLY"       -> "Tour trọn gói";
            case "ROOM_ONLY"       -> "Đặt phòng";
            default                -> orderType;
        };
    }

    public String tripOrderStatusLabel(String status) {
        if (status == null || status.isBlank()) return "—";
        return switch (status.trim().toUpperCase()) {
            case "PENDING_PAYMENT" -> "Chờ thanh toán";
            case "CONFIRMED"       -> "Đã xác nhận";
            case "COMPLETED"       -> "Hoàn tất";
            case "CANCELLED"       -> "Đã hủy";
            case "EXPIRED"         -> "Hết hạn";
            default                -> status;
        };
    }

    public String bookingStatusShortVi(String status) {
        if (status == null || status.isBlank()) return "—";
        return switch (status.trim().toUpperCase()) {
            case "PENDING_PAYMENT"        -> "Chờ thanh toán";
            case "PENDING_ADMIN_APPROVAL" -> "Cần đối soát";
            case "CONFIRMED"              -> "Đã xác nhận";
            case "CHECKED_IN"             -> "Đang lưu trú";
            case "COMPLETED"              -> "Hoàn tất";
            case "NO_SHOW"                -> "Không đến";
            case "CANCELLED"              -> "Đã hủy";
            default                       -> status;
        };
    }

    public String paymentStatusShortVi(String status, String paymentOption) {
        if (status == null || status.isBlank()) return "—";
        return switch (status.trim().toUpperCase()) {
            case "PENDING_PAYMENT"        -> "Chờ thanh toán";
            case "SUBMITTED",
                 "PENDING_ADMIN_APPROVAL" -> "Cần đối soát";
            case "APPROVED"               -> "DEPOSIT_30".equalsIgnoreCase(paymentOption) ? "Đã cọc 30%" : "Đã thanh toán";
            case "FAILED"                 -> "Thất bại";
            case "CANCELLED"              -> "Đã hủy";
            case "EXPIRED"                -> "Quá hạn";
            case "REJECTED"               -> "Từ chối";
            case "DEPOSIT_FORFEITED"      -> "Mất cọc";
            case "REFUND_PENDING"         -> "Chờ hoàn tiền";
            case "REFUNDED"               -> "Đã hoàn tiền";
            case "NOT_REQUIRED"           -> "—";
            default                       -> status;
        };
    }

    public String paymentOptionVi(String option) {
        if (option == null || option.isBlank()) return "—";
        return switch (option.trim().toUpperCase()) {
            case "FULL_PAYMENT" -> "Thanh toán đủ";
            case "DEPOSIT_30"   -> "Cọc 30%";
            default             -> option;
        };
    }

    public String passengerTypeVi(String type) {
        if (type == null || type.isBlank()) return "Hành khách";
        return switch (type.trim().toUpperCase()) {
            case "ADULT"  -> "Người lớn";
            case "CHILD",
                 "INFANT" -> "Trẻ em";
            default       -> type;
        };
    }

    public String propertyTypeVi(PropertyType type) {
        if (type == null) return "Cơ sở lưu trú";
        return switch (type) {
            case HOTEL    -> "Khách sạn";
            case VILLA    -> "Villa";
            case HOMESTAY -> "Homestay";
            case RESORT   -> "Resort";
        };
    }

    public String approvalStatusShortVi(ApprovalStatus status) {
        if (status == null) return "Chờ duyệt";
        return switch (status) {
            case PENDING  -> "Chờ duyệt";
            case APPROVED -> "Đã duyệt";
            case REJECTED -> "Từ chối";
        };
    }

    public String roomCategoryShortVi(RoomCategory category) {
        if (category == null) return "Tiêu chuẩn";
        return switch (category) {
            case STANDARD -> "Tiêu chuẩn";
            case DELUXE   -> "Deluxe";
            case FAMILY   -> "Gia đình";
            case VIP      -> "VIP";
            case SUITE    -> "Suite";
            case OTHER    -> "Khác";
        };
    }

    public String userRoleVi(User.Role role) {
        if (role == null) return "—";
        return switch (role) {
            case USER    -> "Khách hàng";
            case PARTNER -> "Đối tác";
            case ADMIN   -> "Quản trị viên";
        };
    }

    public String userStatusVi(String status) {
        if (status == null || status.isBlank()) return "—";
        return switch (status.trim().toUpperCase()) {
            case "ACTIVE" -> "Hoạt động";
            case "LOCKED" -> "Bị khóa";
            default       -> status;
        };
    }

    public String settlementStatusShortVi(SettlementStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case PENDING   -> "Chờ chi trả";
            case PAID      -> "Đã chi trả";
            case CANCELLED -> "Đã hủy";
        };
    }

    public String withdrawalStatusShortVi(PartnerWithdrawalStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case PENDING  -> "Chờ xử lý";
            case PAID     -> "Đã xử lý";
            case REJECTED -> "Từ chối";
        };
    }

    public String voucherScopeVi(VoucherScope scope) {
        if (scope == null) return "—";
        return switch (scope) {
            case USER_GLOBAL           -> "Toàn hệ thống";
            case PARTNER_ROOM          -> "Kho đối tác";
            case PARTNER_ACCOMMODATION -> "Cơ sở lưu trú";
        };
    }

    public String revenuePaymentStatusShortVi(String paymentStatus) {
        if (paymentStatus == null || paymentStatus.isBlank()) return "—";
        return switch (paymentStatus.trim().toUpperCase()) {
            case "APPROVED"          -> "Đã thanh toán";
            case "DEPOSIT_FORFEITED" -> "Giữ tiền cọc";
            default                  -> paymentStatusShortVi(paymentStatus, null);
        };
    }

    public String bookingSourceShortVi(String source) {
        if (source == null || source.isBlank()) return "Đặt trực tuyến";
        return switch (source.trim().toUpperCase()) {
            case "ONLINE" -> "Đặt trực tuyến";
            case "TOUR"   -> "Lưu trú Tour";
            case "COMBO"  -> "Combo Tour";
            default       -> source;
        };
    }
}
