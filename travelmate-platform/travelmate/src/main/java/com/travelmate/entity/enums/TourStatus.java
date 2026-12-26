package com.travelmate.entity.enums;

/**
 * Trạng thái hoạt động của một Tour du lịch.
 */
public enum TourStatus {
    DRAFT("Bản nháp"),
    ACTIVE("Đang mở bán"),
    INACTIVE("Tạm ngưng");

    private final String displayName;

    TourStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
