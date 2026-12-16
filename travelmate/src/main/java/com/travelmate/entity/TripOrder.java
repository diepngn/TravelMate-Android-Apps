package com.travelmate.entity;

import com.travelmate.entity.enums.PaymentOption;
import com.travelmate.entity.enums.PaymentStatus;
import com.travelmate.entity.enums.TripOrderStatus;
import com.travelmate.entity.enums.TripOrderType;
import com.travelmate.entity.enums.VoucherCostBearer;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Đơn đặt tổng hợp thống nhất cho hệ sinh thái TravelMate (Tour đơn lẻ,
 * Tour nhiều ngày kèm nhiều chặng phòng, hoặc Combo Tour & Lưu trú).
 */
@Entity
@Table(name = "trip_orders",
       indexes = {
           @Index(name = "idx_trip_order_code", columnList = "trip_code", unique = true),
           @Index(name = "idx_trip_order_user", columnList = "user_id, created_at"),
           @Index(name = "idx_trip_order_status_expire", columnList = "order_status, expire_at"),
           @Index(name = "idx_trip_order_idem", columnList = "idempotency_key", unique = true)
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TripOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trip_code", nullable = false, unique = true, length = 40)
    private String tripCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_type", nullable = false, length = 30)
    private TripOrderType orderType = TripOrderType.TOUR_ONLY;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_status", nullable = false, length = 30)
    private TripOrderStatus orderStatus = TripOrderStatus.PENDING_PAYMENT;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 30)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING_PAYMENT;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_option", nullable = false, length = 30)
    private PaymentOption paymentOption = PaymentOption.FULL_PAYMENT;

    @Column(name = "customer_name", nullable = false, length = 150)
    private String customerName;

    @Column(name = "customer_phone", nullable = false, length = 30)
    private String customerPhone;

    @Column(name = "customer_email", nullable = false, length = 150)
    private String customerEmail;

    @Column(nullable = false)
    private Integer adults = 1;

    @Column(nullable = false)
    private Integer children = 0;

    @Column(nullable = false)
    private Integer infants = 0;

    @Column(name = "children_ages_json", length = 200)
    private String childrenAgesJson;

    @Column(name = "pricing_policy_snapshot_json", columnDefinition = "LONGTEXT")
    private String pricingPolicySnapshotJson;

    @Column(name = "tour_subtotal", nullable = false, precision = 15, scale = 0)
    private BigDecimal tourSubtotal = BigDecimal.ZERO;

    @Column(name = "accommodation_subtotal", nullable = false, precision = 15, scale = 0)
    private BigDecimal accommodationSubtotal = BigDecimal.ZERO;

    @Column(name = "total_before_discount", nullable = false, precision = 15, scale = 0)
    private BigDecimal totalBeforeDiscount = BigDecimal.ZERO;

    @Column(name = "voucher_code", length = 50)
    private String voucherCode;

    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "voucher_cost_bearer", length = 20)
    private VoucherCostBearer voucherCostBearer;

    @Column(name = "total_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "paid_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Column(name = "remaining_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal remainingAmount = BigDecimal.ZERO;

    @Column(name = "refund_amount", precision = 15, scale = 0)
    private BigDecimal refundAmount = BigDecimal.ZERO;

    @Column(name = "cancellation_fee", precision = 15, scale = 0)
    private BigDecimal cancellationFee = BigDecimal.ZERO;

    @Column(name = "cancellation_policy_snapshot", columnDefinition = "TEXT")
    private String cancellationPolicySnapshot;

    @Column(name = "free_cancel_hours_snapshot")
    private Integer freeCancelHoursSnapshot;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    @Column(name = "refund_note", length = 500)
    private String refundNote;

    @Column(name = "idempotency_key", unique = true, length = 100)
    private String idempotencyKey;

    @Column(length = 500)
    private String note;

    @Column(name = "expire_at")
    private LocalDateTime expireAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "tripOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TourBooking> tourBookings = new ArrayList<>();

    @OneToMany(mappedBy = "tripOrder")
    @OrderBy("checkIn ASC")
    private List<Booking> roomBookings = new ArrayList<>();
}
