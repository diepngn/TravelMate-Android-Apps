package com.travelmate.entity.enums;

/**
 * Trạng thái vòng đời của đơn tổng hợp TripOrder & TourBooking.
 */
public enum TripOrderStatus {
    PENDING_PAYMENT("Chờ thanh toán"),
    CONFIRMED("Đã xác nhận"),
    COMPLETED("Hoàn tất"),
    CANCELLED("Đã hủy"),
    EXPIRED("Hết hạn giữ chỗ");

    private final String displayName;

    TripOrderStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
