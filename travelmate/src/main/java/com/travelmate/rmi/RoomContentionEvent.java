package com.travelmate.rmi;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * Sự kiện ghi nhận quá trình xử lý tranh chấp phòng qua RMI Server (không chứa dữ liệu nhạy cảm của khách hàng).
 */
public final class RoomContentionEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String requestId;
    private final Long roomId;
    private final String roomName;
    private final LocalDate checkIn;
    private final LocalDate checkOut;
    private final RoomReservationOutcome outcome;
    private final int remainingBefore;
    private final int remainingAfter;
    private final int competingRequestCount;
    private final String message;
    private final long occurredAtEpochMs;

    public RoomContentionEvent(String requestId,
                               Long roomId,
                               String roomName,
                               LocalDate checkIn,
                               LocalDate checkOut,
                               RoomReservationOutcome outcome,
                               int remainingBefore,
                               int remainingAfter,
                               int competingRequestCount,
                               String message,
                               long occurredAtEpochMs) {
        this.requestId = requestId;
        this.roomId = roomId;
        this.roomName = roomName;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.outcome = outcome;
        this.remainingBefore = remainingBefore;
        this.remainingAfter = remainingAfter;
        this.competingRequestCount = competingRequestCount;
        this.message = message;
        this.occurredAtEpochMs = occurredAtEpochMs;
    }

    public String getRequestId() {
        return requestId;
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

    public RoomReservationOutcome getOutcome() {
        return outcome;
    }

    public int getRemainingBefore() {
        return remainingBefore;
    }

    public int getRemainingAfter() {
        return remainingAfter;
    }

    public int getCompetingRequestCount() {
        return competingRequestCount;
    }

    public String getMessage() {
        return message;
    }

    public long getOccurredAtEpochMs() {
        return occurredAtEpochMs;
    }
}
