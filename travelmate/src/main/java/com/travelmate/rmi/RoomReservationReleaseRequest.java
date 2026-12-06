package com.travelmate.rmi;

import java.io.Serializable;

/**
 * Yêu cầu xác nhận hoàn tất giao dịch DB hoặc giải phóng lease giữ phòng trên RMI Server.
 */
public final class RoomReservationReleaseRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String reservationToken;
    private final Long roomId;
    private final boolean committed;
    private final String bookingCode;
    private final long releasedAtEpochMs;

    public RoomReservationReleaseRequest(String reservationToken,
                                         Long roomId,
                                         boolean committed,
                                         String bookingCode) {
        this.reservationToken = reservationToken;
        this.roomId = roomId;
        this.committed = committed;
        this.bookingCode = bookingCode;
        this.releasedAtEpochMs = System.currentTimeMillis();
    }

    public String getReservationToken() {
        return reservationToken;
    }

    public Long getRoomId() {
        return roomId;
    }

    public boolean isCommitted() {
        return committed;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public long getReleasedAtEpochMs() {
        return releasedAtEpochMs;
    }
}
