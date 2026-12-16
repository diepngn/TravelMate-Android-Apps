package com.travelmate.entity.enums;

/**
 * Chế độ tính giá / phụ thu trẻ em áp dụng cho loại phòng hoặc Tour.
 */
public enum ChildPricingType {
    /** Miễn phí theo điều kiện (VD: dưới ngưỡng tuổi, ngủ chung giường, trong giới hạn số trẻ miễn phí). */
    FREE,
    /** Phụ thu hoặc giá vé cố định (VNĐ/đêm hoặc VNĐ/khách). */
    FIXED_AMOUNT,
    /** Tính theo tỷ lệ % dựa trên giá phòng/đêm hoặc giá vé người lớn hiệu lực. */
    PERCENTAGE,
    /** Áp dụng hoàn toàn chính sách & giá như người lớn. */
    ADULT_RATE,
    /** Không tiếp nhận trẻ em ở nhóm tuổi này hoặc loại phòng này. */
    NOT_ALLOWED
}
