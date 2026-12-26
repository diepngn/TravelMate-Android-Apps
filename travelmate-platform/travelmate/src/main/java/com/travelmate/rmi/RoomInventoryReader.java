package com.travelmate.rmi;

import java.time.LocalDate;

/**
 * Cung cấp số phòng trống thực tế đã commit cho RMI Server khi kiểm tra tranh chấp.
 */
@FunctionalInterface
public interface RoomInventoryReader {

    int getAvailableForRange(Long roomId, LocalDate checkIn, LocalDate checkOut);
}
