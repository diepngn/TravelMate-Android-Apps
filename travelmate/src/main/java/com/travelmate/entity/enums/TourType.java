package com.travelmate.entity.enums;

/**
 * Phân loại dịch vụ tour trong hệ sinh thái TravelMate.
 *
 * - DAY_TOUR        : Tour trong ngày, không bắt buộc đặt phòng; có thể kết hợp với đơn phòng sẵn có.
 * - MULTI_DAY_STAY  : Tour nhiều ngày có một hoặc nhiều chặng lưu trú tại cơ sở thuộc TravelMate.
 * - COMBO_TOUR_STAY : Gói combo kết hợp tour + chọn cơ sở lưu trú + loại phòng trong cùng một đơn.
 */
public enum TourType {
    DAY_TOUR("Tour trong ngày"),
    MULTI_DAY_STAY("Tour nhiều ngày có lưu trú"),
    COMBO_TOUR_STAY("Combo tour & lưu trú");

    private final String displayName;

    TourType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
