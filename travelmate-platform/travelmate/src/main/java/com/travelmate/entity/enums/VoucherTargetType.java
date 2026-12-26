package com.travelmate.entity.enums;

/**
 * Phạm vi dịch vụ mà Voucher được phép áp dụng.
 */
public enum VoucherTargetType {
    ALL("Toàn hệ sinh thái (Phòng, Tour & Combo)"),
    ROOM_ONLY("Chỉ áp dụng đặt phòng lưu trú"),
    TOUR_ONLY("Chỉ áp dụng đặt Tour du lịch"),
    COMBO_ONLY("Chỉ áp dụng Combo Tour & Lưu trú"),
    TOUR_AND_COMBO("Áp dụng Tour & Combo");

    private final String displayName;

    VoucherTargetType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean supportsRoomBooking() {
        return this == ALL || this == ROOM_ONLY;
    }

    public boolean supportsTripOrder(TripOrderType orderType) {
        if (orderType == null) {
            return this == ALL;
        }
        return switch (orderType) {
            case ROOM_ONLY -> supportsRoomBooking();
            case TOUR_ONLY -> this == ALL || this == TOUR_ONLY || this == TOUR_AND_COMBO;
            case COMBO_TOUR_STAY -> this == ALL || this == COMBO_ONLY || this == TOUR_AND_COMBO;
        };
    }
}
