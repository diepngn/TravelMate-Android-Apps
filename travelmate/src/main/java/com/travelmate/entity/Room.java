package com.travelmate.entity;

import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.ChildPricingType;
import com.travelmate.entity.enums.RoomCategory;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Room — Entity ánh xạ bảng `rooms` trong MySQL.
 *
 * Đại diện cho 1 loại phòng trong khách sạn.
 * Ví dụ: Standard King Room, Deluxe Double Room, Family Room, Suite Room.
 *
 * Quan hệ:
 *   - Nhiều Room thuộc 1 Accommodation (ManyToOne)
 *
 * Lưu ý:
 *   - roomCode dùng để sinh bookingCode: BK-<roomCode>-<sequence>
 *   - availableQuantity giảm tạm khi user đặt (đơn giản hóa cho đồ án)
 */
@Entity
@Table(name = "rooms")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Mã phòng — dùng để sinh booking code.
     * VD: R101, R202, R301, R401
     */
    @Column(nullable = false, unique = true, length = 20)
    private String roomCode;

    /** Tên loại phòng hiển thị cho user */
    @Column(nullable = false, length = 100)
    private String roomName;

    /** Loại giường: "1 giường King", "2 giường đơn", v.v. */
    @Column(length = 100)
    private String bedType;

    /** Sức chứa tối đa (số người) */
    @Column(nullable = false)
    private Integer capacity;

    /**
     * Giá mỗi đêm (VND).
     * Dùng BigDecimal để tính toán chính xác, tránh lỗi floating point.
     */
    @Column(nullable = false, precision = 15, scale = 0)
    private BigDecimal pricePerNight;

    /**
     * Số phòng còn trống.
     * ⚠️ Đơn giản hóa cho đồ án: giảm trực tiếp khi user đặt phòng.
     * Production thực tế cần cơ chế lock/reserve phức tạp hơn.
     */
    @Column(nullable = false)
    private Integer availableQuantity;

    /**
     * Partner/Admin có thể tạm ngừng mở bán online mà không làm mất quota gốc.
     * Phòng/căn tắt cờ này không xuất hiện ở trang user/chatbot, nhưng Partner vẫn thấy để mở bán lại.
     */
    @Column(name = "available_for_booking", nullable = false)
    private Boolean availableForBooking = true;

    /** URL ảnh phòng (placeholder trước, ảnh thật sau) */
    @Column(length = 500)
    private String imageUrl;

    /** Mô tả ngắn về phòng */
    @Column(columnDefinition = "TEXT")
    private String description;

    /**
     * Trạng thái duyệt phòng.
     * - PENDING  : Partner vừa tạo, chờ Admin duyệt.
     * - APPROVED : Admin đã duyệt, User có thể đặt.
     * - REJECTED : Admin từ chối, Partner thấy badge "Từ chối".
     *
     * Luồng: Partner tạo phòng → PENDING → Admin duyệt → APPROVED → User thấy.
     * Phòng từ SQL gốc / DataInitializer được backfill = APPROVED tự động.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", length = 50)
    private ApprovalStatus approvalStatus = ApprovalStatus.PENDING;

    /**
     * Loại phòng trong cơ sở lưu trú.
     * VD: STANDARD, DELUXE, FAMILY, VIP, SUITE, OTHER
     *
     * Dùng để phân biệt commission riêng nếu commissionRateOverride != null.
     * Mặc định STANDARD nếu không chọn.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "room_category", length = 30)
    private RoomCategory roomCategory = RoomCategory.STANDARD;

    /**
     * Tỷ lệ hoa hồng riêng cho phòng này (đơn vị %).
     *
     * - null    : dùng commission mặc định theo PropertyType của Accommodation.
     * - có giá trị: dùng rate này thay vì default.
     *
     * Ví dụ:
     *   STANDARD → null → HOTEL 15%
     *   DELUXE   → 16.00 → 16%
     *   VIP      → 20.00 → 20%
     *   SUITE    → 20.00 → 20%
     *
     * ⚠️ DB lưu theo %, ví dụ: 20.00 nghĩa là 20%.
     * Khi tính: commissionAmount = gross × (commissionRateOverride / 100)
     */
    @Column(name = "commission_rate_override", precision = 5, scale = 2)
    private BigDecimal commissionRateOverride;

    // ===== CHÍNH SÁCH TRẺ EM & SỨC CHỨA CHI TIẾT =====

    @Column(name = "included_adults")
    private Integer includedAdults;

    @Column(name = "included_children", nullable = false)
    private Integer includedChildren = 0;

    @Column(name = "max_adults")
    private Integer maxAdults;

    @Column(name = "max_children")
    private Integer maxChildren;

    @Column(name = "max_occupancy")
    private Integer maxOccupancy;

    @Column(name = "extra_adult_fee", nullable = false, precision = 15, scale = 0)
    private BigDecimal extraAdultFee = BigDecimal.ZERO;

    @Column(name = "max_free_children", nullable = false)
    private Integer maxFreeChildren = 0;

    @Column(name = "free_child_max_age")
    private Integer freeChildMaxAge;

    @Column(name = "adult_age_threshold", nullable = false)
    private Integer adultAgeThreshold = 12;

    @Enumerated(EnumType.STRING)
    @Column(name = "child_policy_mode", length = 30)
    private ChildPricingType childPolicyMode;

    @Column(name = "child_fee_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal childFeeValue = BigDecimal.ZERO;

    @Column(name = "extra_bed_available", nullable = false)
    private Boolean extraBedAvailable = false;

    @Column(name = "extra_bed_fee", nullable = false, precision = 15, scale = 0)
    private BigDecimal extraBedFee = BigDecimal.ZERO;

    @Column(name = "child_policy_configured", nullable = false)
    private Boolean childPolicyConfigured = false;

    @Column(name = "child_policy_version", nullable = false)
    private Integer childPolicyVersion = 1;

    @OneToMany(mappedBy = "room", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("minAgeInclusive ASC, id ASC")
    private List<RoomChildAgeRule> childAgeRules = new ArrayList<>();

    /**
     * Khách sạn chứa phòng này.
     * LAZY: chỉ load khi cần (tối ưu performance).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "accommodation_id", nullable = false)
    private Accommodation accommodation;

    /**
     * Tiện nghi của phòng/căn.
     * EAGER: load ngay khi lấy Room — Thymeleaf template dùng trực tiếp không cần session.
     * Bảng join: room_amenities (room_id, amenity_id).
     */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "room_amenities",
        joinColumns = @JoinColumn(name = "room_id"),
        inverseJoinColumns = @JoinColumn(name = "amenity_id")
    )
    private List<Amenity> amenities = new ArrayList<>();

    public int resolveMaxOccupancy() {
        int cap = capacity != null && capacity > 0 ? capacity : 2;
        return maxOccupancy != null && maxOccupancy > 0 ? maxOccupancy : cap;
    }

    public int resolveIncludedAdults() {
        int maxAd = resolveMaxAdults();
        if (includedAdults != null && includedAdults > 0) {
            return Math.min(includedAdults, maxAd);
        }
        return maxAd;
    }

    public int resolveIncludedChildren() {
        return includedChildren != null && includedChildren > 0 ? includedChildren : 0;
    }

    public int resolveMaxAdults() {
        int occ = resolveMaxOccupancy();
        if (maxAdults != null && maxAdults > 0) {
            return Math.min(maxAdults, occ);
        }
        return occ;
    }

    public int resolveMaxChildren() {
        int occ = resolveMaxOccupancy();
        if (maxChildren != null && maxChildren >= 0) {
            return maxChildren;
        }
        return occ;
    }

    public int resolveAdultAgeThreshold() {
        return adultAgeThreshold != null && adultAgeThreshold >= 1 ? adultAgeThreshold : 12;
    }

    public int resolveMaxFreeChildren() {
        if (!Boolean.TRUE.equals(childPolicyConfigured)) {
            return 0;
        }
        return maxFreeChildren != null && maxFreeChildren >= 0 ? maxFreeChildren : 0;
    }
}
