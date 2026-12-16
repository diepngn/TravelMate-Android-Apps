package com.travelmate.entity;

import com.travelmate.entity.enums.DiscountType;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.entity.enums.VoucherCostBearer;
import com.travelmate.entity.enums.VoucherScope;
import com.travelmate.entity.enums.VoucherTargetType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Voucher — Entity ánh xạ bảng `vouchers`.
 *
 * Admin là bên duy nhất tạo voucher.
 * USER_GLOBAL áp dụng tự động toàn hệ thống; PARTNER_ROOM xuất hiện trong
 * kho voucher để partner gắn vào phòng/căn của mình.
 * costBearer quy định chi phí do nền tảng hay đối tác chịu.
 */
@Entity
@Table(name = "vouchers")
@Getter
@Setter
@NoArgsConstructor
public class Voucher {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Mã voucher — unique, user nhập khi đặt phòng */
    @Column(nullable = false, unique = true, length = 50)
    private String code;

    /** Tên chương trình ưu đãi */
    @Column(length = 255)
    private String name;

    /** Mô tả chi tiết */
    @Column(columnDefinition = "TEXT")
    private String description;

    /** Ảnh banner voucher (do Admin tải lên cho voucher hệ thống) */
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    /** Loại giảm giá: PERCENT hoặc FIXED_AMOUNT */
    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 20)
    private DiscountType discountType = DiscountType.PERCENT;

    /** Giá trị giảm: nếu PERCENT thì đơn vị là %, nếu FIXED_AMOUNT thì đơn vị VNĐ */
    @Column(name = "discount_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountValue = BigDecimal.ZERO;

    /**
     * Giảm tối đa (chỉ dùng với PERCENT).
     * VD: 10% nhưng tối đa 500.000đ
     */
    @Column(name = "max_discount_amount", precision = 15, scale = 0)
    private BigDecimal maxDiscountAmount;

    /** Giá trị đơn tối thiểu để áp dụng voucher */
    @Column(name = "min_order_amount", precision = 15, scale = 0)
    private BigDecimal minOrderAmount = BigDecimal.ZERO;

    /** Ngày bắt đầu hiệu lực */
    @Column(name = "start_date")
    private LocalDate startDate;

    /** Ngày hết hạn */
    @Column(name = "end_date")
    private LocalDate endDate;

    /** Trạng thái: true = đang hoạt động */
    @Column(nullable = false)
    private Boolean active = true;

    /** Phạm vi voucher: USER_GLOBAL / PARTNER_ACCOMMODATION / PARTNER_ROOM */
    @Enumerated(EnumType.STRING)
    @Column(name = "voucher_scope", nullable = false, length = 30)
    private VoucherScope voucherScope = VoucherScope.USER_GLOBAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", length = 25)
    private VoucherTargetType targetType = VoucherTargetType.ALL;

    public VoucherTargetType resolveTargetType() {
        if (targetType != null) {
            return targetType;
        }
        return voucherScope == VoucherScope.USER_GLOBAL
                ? VoucherTargetType.ALL
                : VoucherTargetType.ROOM_ONLY;
    }

    /**
     * Loại cơ sở được phép dùng voucher trong kho Partner.
     * PARTNER_ROOM để null nghĩa là mọi loại Partner đều có thể gắn vào phòng/căn của mình.
     * USER_GLOBAL luôn để null vì áp dụng trực tiếp cho user toàn hệ thống.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "property_type", length = 20)
    private PropertyType propertyType;

    /**
     * Ai chịu chi phí giảm giá:
     * - ADMIN  → admin chịu, không trừ settlement partner
     * - PARTNER → trừ vào settlement partner
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "cost_bearer", nullable = false, length = 20)
    private VoucherCostBearer costBearer = VoucherCostBearer.ADMIN;

    /**
     * Trường tương thích dữ liệu cũ. Với nghiệp vụ hiện tại, voucher do Admin
     * tạo nên giá trị luôn null; đối tác gắn voucher qua room_voucher_assignments.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    /**
     * Accommodation gắn với voucher (chỉ có khi PARTNER_ACCOMMODATION).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "accommodation_id")
    private Accommodation accommodation;

    /**
     * Room gắn với voucher (chỉ có khi PARTNER_ROOM).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id")
    private Room room;

    /** Thời gian tạo */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    // ─── Business helpers ──────────────────────────────────────────────────

    /** Kiểm tra voucher còn hiệu lực không (ngày + active) */
    public boolean isCurrentlyValid() {
        if (!Boolean.TRUE.equals(active)) return false;
        LocalDate today = LocalDate.now();
        if (startDate != null && today.isBefore(startDate)) return false;
        if (endDate != null && today.isAfter(endDate)) return false;
        return true;
    }

    /** Trả về ảnh banner đã gắn hoặc ảnh mặc định của bộ voucher hệ thống do Admin phát hành */
    public String resolveBannerUrl() {
        if (imageUrl != null && !imageUrl.isBlank()) {
            return imageUrl.trim();
        }
        if (code == null) {
            return null;
        }
        return switch (code.trim().toUpperCase()) {
            case "SUMMER10" -> "/assets/images/site/vouchers/summer10.jpg";
            case "WELCOME50" -> "/assets/images/site/vouchers/welcome50.jpg";
            case "TRAVEL15" -> "/assets/images/site/vouchers/travel15.jpg";
            default -> null;
        };
    }
}
