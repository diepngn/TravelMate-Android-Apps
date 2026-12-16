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

    /**
     * Nếu true: chi phí phòng tại chặng này đã được bao gồm sẵn trong giá vé Tour.
     * Hệ thống vẫn chọn phòng liên kết để kiểm tra sức chứa, trừ tồn kho qua RMI và tạo Booking cho Partner,
     * nhưng không cộng thêm tiền phòng lần thứ hai vào hóa đơn của khách.
     */
    @Column(name = "stay_included_in_tour_price", nullable = false)
    private Boolean stayIncludedInTourPrice = false;

    @Column(length = 400)
    private String note;

    public TourStaySegment(Long id,
                           Tour tour,
                           Integer segmentOrder,
                           String title,
                           String destinationCity,
                           TravelDestination destination,
                           Integer checkInOffsetDays,
                           Integer nights,
                           Boolean requiredStay,
                           String note) {
        this(id, tour, segmentOrder, title, destinationCity, destination, checkInOffsetDays, nights, requiredStay, false, note);
    }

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
