package com.travelmate.entity.enums;

/**
 * Phân loại đơn đặt tổng hợp trong hệ sinh thái TravelMate.
 */
public enum TripOrderType {
    ROOM_ONLY("Đặt phòng lưu trú"),
    TOUR_ONLY("Đặt tour du lịch"),
    COMBO_TOUR_STAY("Combo Tour & Lưu trú");

    private final String displayName;

    TripOrderType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
