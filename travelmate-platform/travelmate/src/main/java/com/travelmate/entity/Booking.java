package com.travelmate.entity;

import com.travelmate.entity.enums.BookingSource;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.PartnerBookingStatus;
import com.travelmate.entity.enums.PaymentOption;
import com.travelmate.entity.enums.PaymentStatus;
import com.travelmate.entity.enums.RemainingPaymentStatus;
import com.travelmate.entity.enums.VoucherCostBearer;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Booking — Entity ánh xạ bảng `bookings` trong MySQL.
 *
 * Luồng trạng thái (VNPAY):
 *   User tạo yêu cầu  → PENDING_PAYMENT  (phòng đã giữ tạm)
 *   VNPAY thành công  → CONFIRMED + PARTNER_CONFIRMED (TravelMate tự giữ phòng/căn)
 *   Partner check-in  → CHECKED_IN
 *   Partner check-out → COMPLETED
 *
 * Booking code format: BK-<roomCode>-<sequence>
 */
@Entity
@Table(name = "bookings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Mã đặt phòng duy nhất: BK-<roomCode>-<sequence>.
     * Được sinh tự động trong BookingService.
     */
    @Column(nullable = false, unique = true, length = 50)
    private String bookingCode;

    /** User đặt phòng (người đăng nhập) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Khách sạn được đặt */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "accommodation_id", nullable = false)
    private Accommodation accommodation;

    /** Phòng cụ thể được đặt */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    // ===== THÔNG TIN KHÁCH HÀNG =====

    @Column(nullable = false, length = 100)
    private String customerName;

    @Column(length = 20)
    private String customerPhone;

    @Column(length = 100)
    private String customerEmail;

    // ===== THÔNG TIN ĐẶT PHÒNG =====

    @Column(nullable = false)
    private LocalDate checkIn;

    @Column(nullable = false)
    private LocalDate checkOut;

    @Column(nullable = false)
    private Integer adults = 1;

    @Column(nullable = false)
    private Integer children = 0;

    @Column(nullable = false)
    private Integer infants = 0;

    @Column(name = "children_ages_json", length = 200)
    private String childrenAgesJson;

    @Column(name = "requested_extra_beds", nullable = false)
    private Integer requestedExtraBeds = 0;

    @Column(nullable = false)
    private Integer roomQuantity = 1;

    // ===== THÔNG TIN THANH TOÁN =====

    @Column(nullable = false, precision = 15, scale = 0)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentOption paymentOption;

    @Column(nullable = false, precision = 15, scale = 0)
    private BigDecimal paidAmount;

    @Column(nullable = false, precision = 15, scale = 0)
    private BigDecimal remainingAmount;

    // ===== TRẠNG THÁI =====

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private BookingStatus bookingStatus = BookingStatus.PENDING_PAYMENT;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING_PAYMENT;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "partner_status", length = 40)
    private PartnerBookingStatus partnerStatus;

    // ===== VOUCHER / GIẢM GIÁ =====

    @Column(name = "voucher_code", length = 50)
    private String voucherCode;

    @Column(name = "partner_voucher_code", length = 50)
    private String partnerVoucherCode;

    @Column(name = "discount_amount", precision = 15, scale = 0)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "voucher_cost_bearer", length = 20)
    private VoucherCostBearer voucherCostBearer;

    @Column(name = "total_before_discount", precision = 15, scale = 0)
    private BigDecimal totalBeforeDiscount = BigDecimal.ZERO;

    // ===== SNAPSHOT TAI CHINH TAI THOI DIEM DAT PHONG =====

    /**
     * Ty le hoa hong dang thap phan (VD: 0.1800 = 18%).
     * Luu tren booking de viec doi rate cua phong sau nay khong lam sai doi soat cu.
     */
    @Column(name = "commission_rate_snapshot", precision = 5, scale = 4)
    private BigDecimal commissionRateSnapshot;

    /** Nguon ty le: ROOM_OVERRIDE hoac PROPERTY_TYPE_DEFAULT. */
    @Column(name = "commission_source_snapshot", length = 30)
    private String commissionSourceSnapshot;

    /** Co so tinh hoa hong: tong don goc truoc voucher. */
    @Column(name = "commission_base_amount", precision = 15, scale = 0)
    private BigDecimal commissionBaseAmount = BigDecimal.ZERO;

    @Column(name = "commission_amount_snapshot", precision = 15, scale = 0)
    private BigDecimal commissionAmountSnapshot = BigDecimal.ZERO;

    @Column(name = "partner_voucher_amount_snapshot", precision = 15, scale = 0)
    private BigDecimal partnerVoucherAmountSnapshot = BigDecimal.ZERO;

    @Column(name = "admin_voucher_amount_snapshot", precision = 15, scale = 0)
    private BigDecimal adminVoucherAmountSnapshot = BigDecimal.ZERO;

    /** Khoan TravelMate chuyen cho doi tac, khong bao gom tien khach tra tai co so. */
    @Column(name = "partner_payout_snapshot", precision = 15, scale = 0)
    private BigDecimal partnerPayoutSnapshot = BigDecimal.ZERO;

    @Column(name = "online_paid_amount_snapshot", precision = 15, scale = 0)
    private BigDecimal onlinePaidAmountSnapshot = BigDecimal.ZERO;

    @Column(name = "onsite_amount_snapshot", precision = 15, scale = 0)
    private BigDecimal onsiteAmountSnapshot = BigDecimal.ZERO;

    /** Tien du kien hoan khi khach huy don da thanh toan. */
    @Column(name = "refund_amount", precision = 15, scale = 0)
    private BigDecimal refundAmount = BigDecimal.ZERO;

    /** Phi huy don giu lai theo chinh sach. */
    @Column(name = "cancellation_fee", precision = 15, scale = 0)
    private BigDecimal cancellationFee = BigDecimal.ZERO;

    @Column(name = "unit_price_per_night_snapshot", precision = 15, scale = 0)
    private BigDecimal unitPricePerNightSnapshot;

    @Column(name = "room_base_subtotal_snapshot", precision = 15, scale = 0)
    private BigDecimal roomBaseSubtotalSnapshot;

    @Column(name = "extra_adult_count_snapshot", nullable = false)
    private Integer extraAdultCountSnapshot = 0;

    @Column(name = "extra_adult_fee_snapshot", nullable = false, precision = 15, scale = 0)
    private BigDecimal extraAdultFeeSnapshot = BigDecimal.ZERO;

    @Column(name = "charged_child_count_snapshot", nullable = false)
    private Integer chargedChildCountSnapshot = 0;

    @Column(name = "free_child_count_snapshot", nullable = false)
    private Integer freeChildCountSnapshot = 0;

    @Column(name = "child_surcharge_snapshot", nullable = false, precision = 15, scale = 0)
    private BigDecimal childSurchargeSnapshot = BigDecimal.ZERO;

    @Column(name = "extra_bed_count_snapshot", nullable = false)
    private Integer extraBedCountSnapshot = 0;

    @Column(name = "extra_bed_fee_snapshot", nullable = false, precision = 15, scale = 0)
    private BigDecimal extraBedFeeSnapshot = BigDecimal.ZERO;

    @Column(name = "child_policy_version_snapshot")
    private Integer childPolicyVersionSnapshot;

    @Column(name = "pricing_policy_summary_snapshot", length = 500)
    private String pricingPolicySummarySnapshot;

    // ===== NGUỒN BOOKING =====

    @Enumerated(EnumType.STRING)
    @Column(name = "booking_source", length = 20)
    private BookingSource bookingSource = BookingSource.ONLINE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_order_id")
    private TripOrder tripOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tour_stay_segment_id")
    private TourStaySegment tourStaySegment;

    @Column(name = "combo_discount_percent", precision = 5, scale = 2)
    private BigDecimal comboDiscountPercent = BigDecimal.ZERO;

    @Column(name = "stay_segment_title_snapshot", length = 200)
    private String staySegmentTitleSnapshot;

    @Column(name = "accommodation_name_snapshot", length = 200)
    private String accommodationNameSnapshot;

    @Column(name = "accommodation_city_snapshot", length = 120)
    private String accommodationCitySnapshot;

    @Column(name = "room_name_snapshot", length = 200)
    private String roomNameSnapshot;

    @Column(name = "stay_included_in_tour_price")
    private Boolean stayIncludedInTourPrice = false;

    @Column(name = "block_reason", length = 300)
    private String blockReason;

    // ===== THANH TOÁN PHẦN CÒN LẠI (DEPOSIT_30) =====

    @Enumerated(EnumType.STRING)
    @Column(name = "remaining_payment_status", length = 30)
    private RemainingPaymentStatus remainingPaymentStatus = RemainingPaymentStatus.NOT_REQUIRED;

    @Column(name = "remaining_paid_at")
    private LocalDateTime remainingPaidAt;

    @Column(name = "remaining_payment_note", length = 300)
    private String remainingPaymentNote;

    // ===== VNPAY =====

    /**
     * Thời điểm booking PENDING_PAYMENT hết hạn (mặc định createdAt + 3 phút).
     * Scheduler sẽ hủy booking và trả lại quota nếu quá mốc này mà VNPAY chưa xác nhận.
     */
    @Column(name = "expire_at")
    private LocalDateTime expireAt;

    /** Thời gian tạo booking */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
