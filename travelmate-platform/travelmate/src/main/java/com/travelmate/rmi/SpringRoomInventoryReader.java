package com.travelmate.rmi;

import com.travelmate.entity.Room;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.RoomRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Đọc số phòng trống thực tế đã commit trong MySQL để phục vụ RMI Server.
 */
@Component
public class SpringRoomInventoryReader implements RoomInventoryReader {

    private static final List<BookingStatus> OCCUPY_STATUSES = List.of(
            BookingStatus.PENDING_PAYMENT,
            BookingStatus.PENDING_ADMIN_APPROVAL,
            BookingStatus.CONFIRMED,
            BookingStatus.CHECKED_IN
    );

    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;

    public SpringRoomInventoryReader(RoomRepository roomRepository,
                                     BookingRepository bookingRepository) {
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public int getAvailableForRange(Long roomId, LocalDate checkIn, LocalDate checkOut) {
        Room room = roomRepository.findById(roomId).orElse(null);
        if (room == null) {
            return 0;
        }
        int sumAllActive = bookingRepository.sumActiveQtyForRoom(roomId, OCCUPY_STATUSES);
        int currentAvail = room.getAvailableQuantity() != null ? room.getAvailableQuantity() : 0;
        int totalRooms = currentAvail + sumAllActive;
        int occupiedInRange = bookingRepository.sumOverlappingQtyForRoom(roomId, checkIn, checkOut, OCCUPY_STATUSES);
        return Math.max(0, totalRooms - occupiedInRange);
    }
}
