package com.travelmate.entity.enums;

/**
 * Trạng thái của từng lịch khởi hành thuộc một Tour.
 */
public enum TourDepartureStatus {
    OPEN("Còn chỗ"),
    FULL("Hết chỗ"),
    CLOSED("Đã đóng nhận khách"),
    CANCELLED("Đã hủy");

    private final String displayName;

    TourDepartureStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
