package com.travelmate.entity;

import com.travelmate.entity.enums.TourAccommodationRole;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Liên kết giữa một Tour (và tùy chọn chặng lưu trú) với một Accommodation
 * hiện có trong TravelMate (HOTEL, RESORT, VILLA, HOMESTAY).
 * Tuyệt đối không tạo dữ liệu khách sạn độc lập cho tour.
 */
@Entity
@Table(name = "tour_accommodation_links",
       uniqueConstraints = {
           @UniqueConstraint(name = "uk_tal_segment_accommodation", columnNames = {"segment_id", "accommodation_id"})
       },
       indexes = {
           @Index(name = "idx_tal_tour", columnList = "tour_id, active, display_order"),
           @Index(name = "idx_tal_segment", columnList = "segment_id, active"),
           @Index(name = "idx_tal_accommodation", columnList = "accommodation_id, active")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TourAccommodationLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tour_id", nullable = false)
    private Tour tour;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "segment_id")
    private TourStaySegment segment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "accommodation_id", nullable = false)
    private Accommodation accommodation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "default_room_id")
    private Room defaultRoom;

    @Enumerated(EnumType.STRING)
    @Column(name = "package_role", nullable = false, length = 30)
    private TourAccommodationRole packageRole = TourAccommodationRole.STANDARD;

    @Column(name = "combo_discount_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal comboDiscountPercent = BigDecimal.ZERO;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder = 1;

    @Column(nullable = false)
    private Boolean recommended = false;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(name = "special_note", length = 400)
    private String specialNote;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
