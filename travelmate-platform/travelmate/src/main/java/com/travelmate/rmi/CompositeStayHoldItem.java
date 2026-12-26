package com.travelmate.rmi;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Mô tả 1 chặng phòng trong giao dịch khóa đa tài nguyên qua Java RMI.
 */
public final class CompositeStayHoldItem implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Long roomId;
    private final String roomName;
    private final LocalDate checkIn;
    private final LocalDate checkOut;
    private final int requestedQuantity;
    private final Integer fallbackAvailableHint;

    public CompositeStayHoldItem(Long roomId,
                                 String roomName,
                                 LocalDate checkIn,
                                 LocalDate checkOut,
                                 int requestedQuantity,
                                 Integer fallbackAvailableHint) {
        this.roomId = Objects.requireNonNull(roomId, "roomId must not be null");
        this.roomName = roomName != null ? roomName : ("Phòng #" + roomId);
        this.checkIn = Objects.requireNonNull(checkIn, "checkIn must not be null");
        this.checkOut = Objects.requireNonNull(checkOut, "checkOut must not be null");
        this.requestedQuantity = requestedQuantity;
        this.fallbackAvailableHint = fallbackAvailableHint;
    }

    public Long getRoomId() {
        return roomId;
    }

    public String getRoomName() {
        return roomName;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public int getRequestedQuantity() {
        return requestedQuantity;
    }

    public Integer getFallbackAvailableHint() {
        return fallbackAvailableHint;
    }
}
