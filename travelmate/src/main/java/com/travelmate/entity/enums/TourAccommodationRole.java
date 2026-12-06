package com.travelmate.entity.enums;

/**
 * Vai trò / hạng gói của một cơ sở lưu trú khi liên kết với Tour.
 */
public enum TourAccommodationRole {
    STANDARD("Tiêu chuẩn"),
    DELUXE("Nâng cao / Deluxe"),
    LUXURY("Cao cấp / Resort & Villa"),
    DAY_USE_SUGGESTION("Gợi ý lưu trú kết hợp tour trong ngày");

    private final String displayName;

    TourAccommodationRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
