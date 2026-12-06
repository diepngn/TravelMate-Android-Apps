package com.travelmate.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Đại diện cho một chặng lưu trú trong hành trình Tour nhiều ngày hoặc Combo.
 * Ví dụ Tour Đà Lạt - Nha Trang 4N3Đ gồm:
 *   - segmentOrder = 1: Đà Lạt (checkInOffsetDays = 0, nights = 2)
 *   - segmentOrder = 2: Nha Trang (checkInOffsetDays = 2, nights = 1)
 */
@Entity
@Table(name = "tour_stay_segments",
       uniqueConstraints = {
           @UniqueConstraint(name = "uk_tour_stay_segment_order", columnNames = {"tour_id", "segment_order"})
       },
       indexes = {
           @Index(name = "idx_stay_segment_tour", columnList = "tour_id, segment_order")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TourStaySegment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tour_id", nullable = false)
    private Tour tour;

    @Column(name = "segment_order", nullable = false)
    private Integer segmentOrder;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "destination_city", nullable = false, length = 120)
    private String destinationCity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_id")
    private TravelDestination destination;

    @Column(name = "check_in_offset_days", nullable = false)
    private Integer checkInOffsetDays = 0;

    @Column(nullable = false)
    private Integer nights = 1;

    @Column(name = "required_stay", nullable = false)
    private Boolean requiredStay = true;

    @Column(length = 400)
    private String note;

    public LocalDate resolveCheckIn(LocalDate departureDate) {
        if (departureDate == null) {
            return null;
        }
        int offset = checkInOffsetDays != null ? checkInOffsetDays : 0;
        return departureDate.plusDays(offset);
    }

    public LocalDate resolveCheckOut(LocalDate departureDate) {
        LocalDate checkIn = resolveCheckIn(departureDate);
        if (checkIn == null) {
            return null;
        }
        int n = nights != null ? nights : 1;
        return checkIn.plusDays(n);
    }
}
