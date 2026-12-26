package com.travelmate.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Đánh giá của khách hàng cho Tour đã tham gia (thang 1.0 - 5.0 sao).
 * Mỗi TourBooking đã hoàn thành chỉ được đánh giá tối đa 1 lần.
 */
@Entity
@Table(name = "tour_reviews",
       uniqueConstraints = {
           @UniqueConstraint(name = "uk_tour_review_tour_booking", columnNames = "tour_booking_id")
       },
       indexes = {
           @Index(name = "idx_tour_review_tour", columnList = "tour_id, is_hidden, created_at"),
           @Index(name = "idx_tour_review_user", columnList = "user_id")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TourReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tour_id", nullable = false)
    private Tour tour;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tour_booking_id", nullable = false)
    private TourBooking tourBooking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Min(1)
    @Max(5)
    @Column(nullable = false)
    private Integer rating;

    @Column(length = 1000)
    private String comment;

    @Column(name = "is_hidden", nullable = false)
    private Boolean isHidden = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
