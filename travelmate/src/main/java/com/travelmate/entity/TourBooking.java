package com.travelmate.entity;

import com.travelmate.entity.enums.TripOrderStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Đơn đặt suất Tour du lịch thuộc một TripOrder.
 * Hỗ trợ gắn liên kết tới một Booking phòng có sẵn trước đó (linkedExistingBooking)
 * khi khách đặt Tour trong ngày kết hợp kỳ lưu trú hiện có.
 */
@Entity
@Table(name = "tour_bookings",
       indexes = {
           @Index(name = "idx_tb_code", columnList = "tour_booking_code", unique = true),
           @Index(name = "idx_tb_trip_order", columnList = "trip_order_id"),
           @Index(name = "idx_tb_departure", columnList = "departure_id, status"),
           @Index(name = "idx_tb_user", columnList = "user_id, created_at")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TourBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tour_booking_code", nullable = false, unique = true, length = 40)
    private String tourBookingCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_order_id", nullable = false)
    private TripOrder tripOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tour_id", nullable = false)
    private Tour tour;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "departure_id", nullable = false)
    private TourDeparture departure;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_room_booking_id")
    private Booking linkedExistingBooking;

    @Column(nullable = false)
    private Integer adults = 1;

    @Column(nullable = false)
    private Integer children = 0;

    @Column(name = "total_guests", nullable = false)
    private Integer totalGuests = 1;

    @Column(name = "unit_adult_price", nullable = false, precision = 15, scale = 0)
    private BigDecimal unitAdultPrice = BigDecimal.ZERO;

    @Column(name = "unit_child_price", nullable = false, precision = 15, scale = 0)
    private BigDecimal unitChildPrice = BigDecimal.ZERO;

    @Column(name = "tour_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal tourAmount = BigDecimal.ZERO;

    @Column(name = "departure_date", nullable = false)
    private LocalDate departureDate;

    @Column(name = "return_date", nullable = false)
    private LocalDate returnDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TripOrderStatus status = TripOrderStatus.PENDING_PAYMENT;

    @Column(name = "special_request", length = 500)
    private String specialRequest;

    // ===== SNAPSHOT BẤT BIẾN TẠI THỜI ĐIỂM ĐẶT =====

    @Column(name = "tour_code_snapshot", length = 30)
    private String tourCodeSnapshot;

    @Column(name = "tour_name_snapshot", length = 200)
    private String tourNameSnapshot;

    @Column(name = "tour_type_snapshot", length = 30)
    private String tourTypeSnapshot;

    @Column(name = "duration_label_snapshot", length = 60)
    private String durationLabelSnapshot;

    @Column(name = "departure_location_snapshot", length = 120)
    private String departureLocationSnapshot;

    @Column(name = "destination_summary_snapshot", length = 200)
    private String destinationSummarySnapshot;

    @Column(name = "departure_code_snapshot", length = 40)
    private String departureCodeSnapshot;

    @Column(name = "departure_time_snapshot", length = 20)
    private String departureTimeSnapshot;

    @Column(name = "meeting_point_snapshot", length = 250)
    private String meetingPointSnapshot;

    @Column(name = "meeting_latitude_snapshot")
    private Double meetingLatitudeSnapshot;

    @Column(name = "meeting_longitude_snapshot")
    private Double meetingLongitudeSnapshot;

    @Column(name = "meeting_coordinate_verified_snapshot")
    private Boolean meetingCoordinateVerifiedSnapshot;

    @Column(name = "cancellation_policy_snapshot", columnDefinition = "TEXT")
    private String cancellationPolicySnapshot;

    @Column(name = "free_cancel_hours_snapshot")
    private Integer freeCancelHoursSnapshot;

    @Column(name = "itinerary_snapshot_json", columnDefinition = "TEXT")
    private String itinerarySnapshotJson;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "expire_at")
    private LocalDateTime expireAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "tourBooking", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TourPassenger> passengers = new ArrayList<>();
}
