package com.travelmate.entity.enums;

/**
 * BookingSource — Nguồn gốc tạo booking phòng.
 *
 * ONLINE       : User đặt phòng lẻ qua TravelMate platform.
 * TOUR         : Phòng lưu trú phát sinh từ đơn Tour nhiều ngày có lưu trú.
 * COMBO        : Phòng lưu trú phát sinh từ đơn Combo Tour & Lưu trú.
 * DIRECT       : Partner tạo thủ công cho khách tới trực tiếp tại cơ sở.
 * MANUAL_BLOCK : Partner chặn phòng/căn (bảo trì, giữ nội bộ, v.v.)
 *
 * Chỉ các nguồn platform online (ONLINE, TOUR, COMBO) đi vào settlement và tính commission.
 */
public enum BookingSource {
    ONLINE,         // Đặt phòng lẻ qua TravelMate
    TOUR,           // Phòng thuộc tour du lịch nhiều ngày
    COMBO,          // Phòng thuộc gói combo tour & lưu trú
    DIRECT,         // Booking trực tiếp tại cơ sở (partner tạo)
    MANUAL_BLOCK;   // Chặn phòng/căn (bảo trì, giữ nội bộ)

    public boolean isPlatformOnline() {
        return this == ONLINE || this == TOUR || this == COMBO;
    }
}
