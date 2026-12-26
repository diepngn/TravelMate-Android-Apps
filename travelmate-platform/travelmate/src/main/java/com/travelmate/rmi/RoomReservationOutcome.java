package com.travelmate.rmi;

import java.io.Serializable;

/**
 * Kết quả xử lý tranh chấp đặt phòng từ Java RMI Server.
 * Chỉ trả về 2 kết quả rõ ràng khi có yêu cầu đặt phòng:
 * - PROCEED_TO_PAYMENT: Người nhấn đặt trước giữ được phòng và bước tiếp sang thanh toán.
 * - SOLD_OUT: Phòng đã hết trong lúc tranh chấp, trả về thông báo đã hết phòng.
 */
public enum RoomReservationOutcome implements Serializable {
    PROCEED_TO_PAYMENT,
    SOLD_OUT
}
