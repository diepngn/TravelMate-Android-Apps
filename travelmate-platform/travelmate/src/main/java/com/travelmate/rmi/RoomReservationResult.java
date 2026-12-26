package com.travelmate.rmi;

import java.io.Serializable;

/**
 * Kết quả phản hồi được tuần tự hóa (Java Serialization) từ RMI Server về RMI Client.
 */
public final class RoomReservationResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String requestId;
    private final Long roomId;
    private final RoomReservationOutcome outcome;
    private final boolean allowedToProceed;
    private final String reservationToken;
    private final int remainingBefore;
    private final int remainingAfter;
    private final boolean contentionDetected;
    private final int competingRequestCount;
    private final String message;
    private final String rmiServerNode;
    private final long processedAtEpochMs;

    public RoomReservationResult(String requestId,
                                 Long roomId,
                                 RoomReservationOutcome outcome,
                                 boolean allowedToProceed,
                                 String reservationToken,
                                 int remainingBefore,
                                 int remainingAfter,
                                 boolean contentionDetected,
                                 int competingRequestCount,
                                 String message,
                                 String rmiServerNode,
                                 long processedAtEpochMs) {
        this.requestId = requestId;
        this.roomId = roomId;
        this.outcome = outcome;
        this.allowedToProceed = allowedToProceed;
        this.reservationToken = reservationToken;
        this.remainingBefore = remainingBefore;
        this.remainingAfter = remainingAfter;
        this.contentionDetected = contentionDetected;
        this.competingRequestCount = competingRequestCount;
        this.message = message;
        this.rmiServerNode = rmiServerNode;
        this.processedAtEpochMs = processedAtEpochMs;
    }

    public static RoomReservationResult proceedToPayment(String requestId,
                                                         Long roomId,
                                                         String reservationToken,
                                                         int remainingBefore,
                                                         int remainingAfter,
                                                         boolean contentionDetected,
                                                         int competingRequestCount,
                                                         String message,
                                                         String rmiServerNode) {
        return new RoomReservationResult(
                requestId,
                roomId,
                RoomReservationOutcome.PROCEED_TO_PAYMENT,
                true,
                reservationToken,
                remainingBefore,
                remainingAfter,
                contentionDetected,
                competingRequestCount,
                message,
                rmiServerNode,
                System.currentTimeMillis()
        );
    }

    public static RoomReservationResult soldOut(String requestId,
                                                Long roomId,
                                                int remainingBefore,
                                                boolean contentionDetected,
                                                int competingRequestCount,
                                                String message,
                                                String rmiServerNode) {
        return new RoomReservationResult(
                requestId,
                roomId,
                RoomReservationOutcome.SOLD_OUT,
                false,
                null,
                remainingBefore,
                remainingBefore,
                contentionDetected,
                competingRequestCount,
                message,
                rmiServerNode,
                System.currentTimeMillis()
        );
    }

    public String getRequestId() {
        return requestId;
    }

    public Long getRoomId() {
        return roomId;
    }

    public RoomReservationOutcome getOutcome() {
        return outcome;
    }

    public boolean isAllowedToProceed() {
        return allowedToProceed;
    }

    public String getReservationToken() {
        return reservationToken;
    }

    public int getRemainingBefore() {
        return remainingBefore;
    }

    public int getRemainingAfter() {
        return remainingAfter;
    }

    public boolean isContentionDetected() {
        return contentionDetected;
    }

    public int getCompetingRequestCount() {
        return competingRequestCount;
    }

    public String getMessage() {
        return message;
    }

    public String getRmiServerNode() {
        return rmiServerNode;
    }

    public long getProcessedAtEpochMs() {
        return processedAtEpochMs;
    }

    @Override
    public String toString() {
        return "RoomReservationResult{" +
                "requestId='" + requestId + '\'' +
                ", roomId=" + roomId +
                ", outcome=" + outcome +
                ", allowedToProceed=" + allowedToProceed +
                ", remainingBefore=" + remainingBefore +
                ", remainingAfter=" + remainingAfter +
                ", contentionDetected=" + contentionDetected +
                ", message='" + message + '\'' +
                '}';
    }
}
