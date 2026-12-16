package com.travelmate.entity;

import com.travelmate.entity.enums.ChildPricingType;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.entity.enums.TourStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Entity
@Table(name = "tour_departures",
       indexes = {
           @Index(name = "idx_departure_code", columnList = "departure_code", unique = true),
           @Index(name = "idx_departure_tour_date", columnList = "tour_id, departure_date"),
           @Index(name = "idx_departure_status_date", columnList = "status, departure_date")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TourDeparture {

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DEADLINE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public enum AvailabilityCode {
        BOOKABLE,
        TOUR_INACTIVE,
        TOUR_NOT_PUBLISHED,
        CANCELLED,
        ENDED,
        BOOKING_DEADLINE_PASSED,
        CLOSED,
        SOLD_OUT,
        INSUFFICIENT_SLOTS
    }

    public record AvailabilityEvaluation(
            boolean bookable,
            AvailabilityCode code,
            String message,
            int remainingSlots,
            LocalDateTime bookingDeadline
    ) {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tour_id", nullable = false)
    private Tour tour;

    @Column(name = "departure_code", nullable = false, unique = true, length = 40)
    private String departureCode;

    @Column(name = "departure_date", nullable = false)
    private LocalDate departureDate;

    @Column(name = "return_date", nullable = false)
    private LocalDate returnDate;

    @Column(name = "departure_time", length = 20)
    private String departureTime = "07:30";

    @Column(name = "meeting_point", length = 250)
    private String meetingPoint;

    @Column(name = "meeting_latitude")
    private Double meetingLatitude;

    @Column(name = "meeting_longitude")
    private Double meetingLongitude;

    @Column(name = "meeting_coordinate_verified")
    private Boolean meetingCoordinateVerified = false;

    @Column(name = "adult_price", nullable = false, precision = 15, scale = 0)
    private BigDecimal adultPrice;

    @Column(name = "child_price", nullable = false, precision = 15, scale = 0)
    private BigDecimal childPrice;

    @Column(name = "infant_price", precision = 15, scale = 0)
    private BigDecimal infantPrice;

    @Column(name = "adult_price_override", precision = 15, scale = 0)
    private BigDecimal adultPriceOverride;

    @Column(name = "child_price_override", precision = 15, scale = 0)
    private BigDecimal childPriceOverride;

    @Column(name = "infant_price_override", precision = 15, scale = 0)
    private BigDecimal infantPriceOverride;

    @Column(name = "child_price_percentage_override", precision = 5, scale = 2)
    private BigDecimal childPricePercentageOverride;

    @Column(name = "max_capacity", nullable = false)
    private Integer maxCapacity;

    @Column(name = "booked_guests", nullable = false)
    private Integer bookedGuests = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TourDepartureStatus status = TourDepartureStatus.OPEN;

    @Column(length = 300)
    private String note;

    @Column(name = "booking_deadline")
    private LocalDateTime bookingDeadline;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public int getRemainingSlots() {
        int cap = maxCapacity != null ? maxCapacity : 0;
        int booked = bookedGuests != null ? bookedGuests : 0;
        return Math.max(0, cap - booked);
    }

    public LocalTime resolveDepartureTimeParsed() {
        if (departureTime == null || departureTime.isBlank()) {
            return LocalTime.of(7, 30);
        }
        String raw = departureTime.trim();
        for (String pattern : new String[]{"HH:mm", "H:mm"}) {
            try {
                return LocalTime.parse(raw, DateTimeFormatter.ofPattern(pattern));
            } catch (Exception ignored) {
            }
        }
        return LocalTime.of(7, 30);
    }

    public LocalDateTime resolveEffectiveBookingDeadline() {
        if (bookingDeadline != null) {
            return bookingDeadline;
        }
        if (departureDate == null) {
            return null;
        }
        return LocalDateTime.of(departureDate, resolveDepartureTimeParsed());
    }

    public AvailabilityEvaluation evaluateAvailability(Tour targetTour, int guests, LocalDateTime referenceNow) {
        LocalDateTime now = referenceNow != null ? referenceNow : LocalDateTime.now(VIETNAM_ZONE);
        LocalDate today = now.toLocalDate();
        int remaining = getRemainingSlots();
        LocalDateTime effectiveDeadline = resolveEffectiveBookingDeadline();
        String depCode = departureCode != null && !departureCode.isBlank() ? departureCode : ("#" + id);

        if (targetTour != null) {
            String tourCode = targetTour.getTourCode() != null && !targetTour.getTourCode().isBlank()
                    ? targetTour.getTourCode()
                    : ("#" + targetTour.getId());
            if (targetTour.getStatus() == TourStatus.INACTIVE) {
                return new AvailabilityEvaluation(
                        false,
                        AvailabilityCode.TOUR_INACTIVE,
                        "Tour " + tourCode + " đã ngừng kinh doanh.",
                        remaining,
                        effectiveDeadline
                );
            }
            if (targetTour.getStatus() == TourStatus.DRAFT) {
                return new AvailabilityEvaluation(
                        false,
                        AvailabilityCode.TOUR_NOT_PUBLISHED,
                        "Tour " + tourCode + " chưa mở bán.",
                        remaining,
                        effectiveDeadline
                );
            }
        }

        if (status == TourDepartureStatus.CANCELLED) {
            return new AvailabilityEvaluation(
                    false,
                    AvailabilityCode.CANCELLED,
                    "Lịch khởi hành " + depCode + " đã bị hủy.",
                    remaining,
                    effectiveDeadline
            );
        }

        if (departureDate == null || departureDate.isBefore(today)
                || (returnDate != null && returnDate.isBefore(today))) {
            return new AvailabilityEvaluation(
                    false,
                    AvailabilityCode.ENDED,
                    "Lịch khởi hành " + depCode + " đã kết thúc (quá hạn ngày khởi hành " + departureDate + ").",
                    remaining,
                    effectiveDeadline
            );
        }

        if (effectiveDeadline != null && !now.isBefore(effectiveDeadline)) {
            return new AvailabilityEvaluation(
                    false,
                    AvailabilityCode.BOOKING_DEADLINE_PASSED,
                    "Đã hết thời hạn nhận đặt Tour cho lịch khởi hành " + depCode
                            + " (hạn nhận khách: " + effectiveDeadline.format(DEADLINE_FMT) + ").",
                    remaining,
                    effectiveDeadline
            );
        }

        if (status == TourDepartureStatus.CLOSED) {
            return new AvailabilityEvaluation(
                    false,
                    AvailabilityCode.CLOSED,
                    "Lịch khởi hành " + depCode + " chưa mở bán hoặc đã đóng bán.",
                    remaining,
                    effectiveDeadline
            );
        }

        if (status == TourDepartureStatus.FULL || remaining <= 0) {
            return new AvailabilityEvaluation(
                    false,
                    AvailabilityCode.SOLD_OUT,
                    "Tour đã hết suất cho lịch khởi hành " + depCode + " (còn 0 suất).",
                    remaining,
                    effectiveDeadline
            );
        }

        if (guests <= 0) {
            return new AvailabilityEvaluation(
                    false,
                    AvailabilityCode.INSUFFICIENT_SLOTS,
                    "Số lượng hành khách không hợp lệ.",
                    remaining,
                    effectiveDeadline
            );
        }

        if (remaining < guests) {
            return new AvailabilityEvaluation(
                    false,
                    AvailabilityCode.INSUFFICIENT_SLOTS,
                    "Lịch khởi hành " + depCode + " chỉ còn " + remaining + " suất, không đủ cho " + guests + " khách.",
                    remaining,
                    effectiveDeadline
            );
        }

        return new AvailabilityEvaluation(
                true,
                AvailabilityCode.BOOKABLE,
                "Còn " + remaining + " suất",
                remaining,
                effectiveDeadline
        );
    }

    public boolean isBookableAt(int guests, LocalDateTime referenceNow) {
        return evaluateAvailability(tour, guests, referenceNow).bookable();
    }

    public boolean isBookableFor(int guests, LocalDate referenceToday) {
        if (guests <= 0 || departureDate == null) {
            return false;
        }
        LocalDate today = referenceToday != null ? referenceToday : LocalDate.now(VIETNAM_ZONE);
        if (referenceToday == null || referenceToday.equals(LocalDate.now(VIETNAM_ZONE))) {
            LocalDateTime now = LocalDateTime.now(VIETNAM_ZONE);
            LocalDateTime effectiveDeadline = resolveEffectiveBookingDeadline();
            if (effectiveDeadline != null && !now.isBefore(effectiveDeadline)) {
                return false;
            }
        }
        return status == TourDepartureStatus.OPEN
                && !departureDate.isBefore(today)
                && getRemainingSlots() >= guests;
    }

    public boolean hasUsableMeetingCoordinates() {
        return Boolean.TRUE.equals(meetingCoordinateVerified)
                && com.travelmate.util.GeoCoordinateValidator.isFiniteCoordinate(
                        meetingLatitude,
                        meetingLongitude);
    }

    public void syncStatusFromCapacity() {
        if (status == TourDepartureStatus.CLOSED || status == TourDepartureStatus.CANCELLED) {
            return;
        }
        if (getRemainingSlots() <= 0) {
            this.status = TourDepartureStatus.FULL;
        } else {
            this.status = TourDepartureStatus.OPEN;
        }
    }

    public BigDecimal resolveEffectiveAdultPrice(Tour targetTour) {
        if (adultPriceOverride != null) {
            return adultPriceOverride.max(BigDecimal.ZERO);
        }
        Tour t = targetTour != null ? targetTour : tour;
        if (t != null && Boolean.TRUE.equals(t.getChildPolicyConfigured()) && t.getBaseAdultPrice() != null) {
            return t.getBaseAdultPrice().max(BigDecimal.ZERO);
        }
        if (adultPrice != null) {
            return adultPrice.max(BigDecimal.ZERO);
        }
        return t != null && t.getBaseAdultPrice() != null ? t.getBaseAdultPrice().max(BigDecimal.ZERO) : BigDecimal.ZERO;
    }

    public BigDecimal resolveEffectiveChildPrice(Tour targetTour) {
        Tour t = targetTour != null ? targetTour : tour;
        if (childPriceOverride != null) {
            return childPriceOverride.max(BigDecimal.ZERO);
        }
        BigDecimal effAdult = resolveEffectiveAdultPrice(t);
        if (childPricePercentageOverride != null) {
            return effAdult.multiply(childPricePercentageOverride)
                    .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP)
                    .max(BigDecimal.ZERO);
        }
        if (t != null && t.getChildPricingType() == ChildPricingType.PERCENTAGE && t.getChildPricePercentage() != null) {
            return effAdult.multiply(t.getChildPricePercentage())
                    .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP)
                    .max(BigDecimal.ZERO);
        }
        if (t != null && t.getChildPricingType() == ChildPricingType.ADULT_RATE) {
            return effAdult;
        }
        if (t != null && t.getChildPricingType() == ChildPricingType.FREE) {
            return BigDecimal.ZERO;
        }
        if (t != null && Boolean.TRUE.equals(t.getChildPolicyConfigured()) && t.getBaseChildPrice() != null) {
            return t.getBaseChildPrice().max(BigDecimal.ZERO);
        }
        if (childPrice != null) {
            return childPrice.max(BigDecimal.ZERO);
        }
        return t != null && t.getBaseChildPrice() != null ? t.getBaseChildPrice().max(BigDecimal.ZERO) : BigDecimal.ZERO;
    }

    public BigDecimal resolveEffectiveInfantPrice(Tour targetTour) {
        Tour t = targetTour != null ? targetTour : tour;
        if (infantPriceOverride != null) {
            return infantPriceOverride.max(BigDecimal.ZERO);
        }
        if (t != null && Boolean.TRUE.equals(t.getChildPolicyConfigured())) {
            if (t.getBaseInfantPrice() != null) {
                return t.getBaseInfantPrice().max(BigDecimal.ZERO);
            }
            if (t.getInfantPricePercentage() != null) {
                return resolveEffectiveAdultPrice(t)
                        .multiply(t.getInfantPricePercentage())
                        .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP)
                        .max(BigDecimal.ZERO);
            }
            return BigDecimal.ZERO;
        }
        if (infantPrice != null) {
            return infantPrice.max(BigDecimal.ZERO);
        }
        if (t != null) {
            if (t.getBaseInfantPrice() != null) {
                return t.getBaseInfantPrice().max(BigDecimal.ZERO);
            }
            if (t.getInfantPricePercentage() != null) {
                return resolveEffectiveAdultPrice(t)
                        .multiply(t.getInfantPricePercentage())
                        .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP)
                        .max(BigDecimal.ZERO);
            }
        }
        return resolveEffectiveChildPrice(t);
    }
}
