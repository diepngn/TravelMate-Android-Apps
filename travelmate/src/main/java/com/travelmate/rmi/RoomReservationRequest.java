package com.travelmate.rmi;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Yêu cầu giữ chỗ đặt phòng được tuần tự hóa (Java Serialization)
 * để gửi từ RMI Client (Spring Backend) sang RMI Server.
 */
public final class RoomReservationRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String requestId;
    private final Long roomId;
    private final String roomName;
    private final String unitLabel;
    private final LocalDate checkIn;
    private final LocalDate checkOut;
    private final int requestedQuantity;
    private final String requesterKey;
    private final String bookingSource;
    private final Integer fallbackAvailableHint;
    private final boolean useFallbackHintOnly;
    private final long requestedAtEpochMs;

    public RoomReservationRequest(Long roomId,
                                  String roomName,
                                  String unitLabel,
                                  LocalDate checkIn,
                                  LocalDate checkOut,
                                  int requestedQuantity,
                                  String requesterKey,
                                  String bookingSource,
                                  Integer fallbackAvailableHint,
                                  boolean useFallbackHintOnly) {
        this(UUID.randomUUID().toString(),
                roomId,
                roomName,
                unitLabel,
                checkIn,
                checkOut,
                requestedQuantity,
                requesterKey,
                bookingSource,
                fallbackAvailableHint,
                useFallbackHintOnly,
                System.currentTimeMillis());
    }

    public RoomReservationRequest(String requestId,
                                  Long roomId,
                                  String roomName,
                                  String unitLabel,
                                  LocalDate checkIn,
                                  LocalDate checkOut,
                                  int requestedQuantity,
                                  String requesterKey,
                                  String bookingSource,
                                  Integer fallbackAvailableHint,
                                  boolean useFallbackHintOnly,
                                  long requestedAtEpochMs) {
        this.requestId = Objects.requireNonNull(requestId, "requestId must not be null");
        this.roomId = Objects.requireNonNull(roomId, "roomId must not be null");
        this.roomName = roomName != null ? roomName : ("Phòng #" + roomId);
        this.unitLabel = (unitLabel != null && !unitLabel.isBlank()) ? unitLabel : "phòng";
        this.checkIn = Objects.requireNonNull(checkIn, "checkIn must not be null");
        this.checkOut = Objects.requireNonNull(checkOut, "checkOut must not be null");
        this.requestedQuantity = requestedQuantity;
        this.requesterKey = requesterKey != null ? requesterKey : "anonymous";
        this.bookingSource = bookingSource != null ? bookingSource : "ONLINE";
        this.fallbackAvailableHint = fallbackAvailableHint;
        this.useFallbackHintOnly = useFallbackHintOnly;
        this.requestedAtEpochMs = requestedAtEpochMs;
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

    public String getUnitLabel() {
        return unitLabel;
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

    public String getRequesterKey() {
        return requesterKey;
    }

    public String getBookingSource() {
        return bookingSource;
    }

    public Integer getFallbackAvailableHint() {
        return fallbackAvailableHint;
    }

    public boolean isUseFallbackHintOnly() {
        return useFallbackHintOnly;
    }

    public long getRequestedAtEpochMs() {
        return requestedAtEpochMs;
    }

    @Override
    public String toString() {
        return "RoomReservationRequest{" +
                "requestId='" + requestId + '\'' +
                ", roomId=" + roomId +
                ", checkIn=" + checkIn +
                ", checkOut=" + checkOut +
                ", requestedQuantity=" + requestedQuantity +
                ", bookingSource='" + bookingSource + '\'' +
                '}';
    }
}
