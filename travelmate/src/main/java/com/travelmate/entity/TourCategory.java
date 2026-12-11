package com.travelmate.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Danh mục Tour du lịch chuẩn hóa (VD: Tour trong ngày, Liên tuyến đa điểm, Combo nghỉ dưỡng).
 * Quản lý tập trung bởi Admin Web & tái sử dụng làm bộ lọc trên Customer App.
 */
@Entity
@Table(name = "tour_categories",
       indexes = {
           @Index(name = "idx_tour_cat_code", columnList = "code", unique = true),
           @Index(name = "idx_tour_cat_slug", columnList = "slug", unique = true)
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TourCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, unique = true, length = 140)
    private String slug;

    @Column(length = 300)
    private String description;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder = 1;

    @Column(nullable = false)
    private Boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
