package com.travelmate.entity;

import com.travelmate.entity.enums.TourDepartureStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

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

    @Column(name = "max_capacity", nullable = false)
    private Integer maxCapacity;

    @Column(name = "booked_guests", nullable = false)
    private Integer bookedGuests = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TourDepartureStatus status = TourDepartureStatus.OPEN;

    @Column(length = 300)
    private String note;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public int getRemainingSlots() {
        int cap = maxCapacity != null ? maxCapacity : 0;
        int booked = bookedGuests != null ? bookedGuests : 0;
        return Math.max(0, cap - booked);
    }

    public boolean isBookableFor(int guests, LocalDate referenceToday) {
        if (guests <= 0 || departureDate == null) {
            return false;
        }
        LocalDate today = referenceToday != null ? referenceToday : LocalDate.now();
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
}
