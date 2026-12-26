package com.travelmate.entity;

import com.travelmate.entity.enums.ChildPricingType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * RoomChildAgeRule — Quy tắc phụ thu / miễn phí trẻ em theo từng khoảng tuổi cho một loại phòng.
 * Khoảng tuổi sử dụng quy ước [minAgeInclusive, maxAgeExclusive):
 *   - minAgeInclusive <= tuổi < maxAgeExclusive (null = không giới hạn trên trong chính sách).
 */
@Entity
@Table(name = "room_child_age_rules",
       indexes = {
           @Index(name = "idx_rcar_room_min_age", columnList = "room_id, min_age_inclusive")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RoomChildAgeRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @Column(name = "min_age_inclusive", nullable = false)
    private Integer minAgeInclusive = 0;

    @Column(name = "max_age_exclusive")
    private Integer maxAgeExclusive;

    @Enumerated(EnumType.STRING)
    @Column(name = "pricing_type", nullable = false, length = 30)
    private ChildPricingType pricingType = ChildPricingType.FREE;

    @Column(name = "fee_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal feeValue = BigDecimal.ZERO;

    /** PER_NIGHT hoặc PER_STAY */
    @Column(name = "charge_unit", nullable = false, length = 20)
    private String chargeUnit = "PER_NIGHT";

    /** ANY, SHARED_BED, EXTRA_BED */
    @Column(name = "bedding_condition", nullable = false, length = 30)
    private String beddingCondition = "ANY";

    @Column(name = "counts_toward_free_quota", nullable = false)
    private Boolean countsTowardFreeQuota = true;
}
