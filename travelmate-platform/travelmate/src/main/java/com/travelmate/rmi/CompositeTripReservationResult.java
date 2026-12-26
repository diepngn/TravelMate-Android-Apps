package com.travelmate.rmi;

import java.io.Serializable;

/**
 * Phản hồi tuần tự hóa từ Java RMI Server cho giao dịch đặt Tour / Combo nhiều chặng.
 */
public final class CompositeTripReservationResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String requestId;
    private final RoomReservationOutcome outcome;
    private final boolean allowedToProceed;
    private final String compositeReservationToken;
    private final int remainingTourSlotsBefore;
    private final int remainingTourSlotsAfter;
    private final boolean contentionDetected;
    private final int competingRequestCount;
    private final String failedResourceType;
    private final Long failedResourceId;
    private final String message;
    private final String rmiServerNode;
    private final long processedAtEpochMs;

    public CompositeTripReservationResult(String requestId,
                                          RoomReservationOutcome outcome,
                                          boolean allowedToProceed,
                                          String compositeReservationToken,
                                          int remainingTourSlotsBefore,
                                          int remainingTourSlotsAfter,
                                          boolean contentionDetected,
                                          int competingRequestCount,
                                          String failedResourceType,
                                          Long failedResourceId,
                                          String message,
                                          String rmiServerNode,
                                          long processedAtEpochMs) {
        this.requestId = requestId;
        this.outcome = outcome;
        this.allowedToProceed = allowedToProceed;
        this.compositeReservationToken = compositeReservationToken;
        this.remainingTourSlotsBefore = remainingTourSlotsBefore;
        this.remainingTourSlotsAfter = remainingTourSlotsAfter;
        this.contentionDetected = contentionDetected;
        this.competingRequestCount = competingRequestCount;
        this.failedResourceType = failedResourceType;
        this.failedResourceId = failedResourceId;
        this.message = message;
        this.rmiServerNode = rmiServerNode;
        this.processedAtEpochMs = processedAtEpochMs;
    }

    public static CompositeTripReservationResult proceed(String requestId,
                                                         String token,
                                                         int tourBefore,
                                                         int tourAfter,
                                                         boolean contentionDetected,
                                                         int competingCount,
                                                         String message,
                                                         String node) {
        return new CompositeTripReservationResult(
                requestId, RoomReservationOutcome.PROCEED_TO_PAYMENT, true,
                token, tourBefore, tourAfter, contentionDetected, competingCount,
                null, null, message, node, System.currentTimeMillis());
    }

    public static CompositeTripReservationResult soldOut(String requestId,
                                                         int tourBefore,
                                                         boolean contentionDetected,
                                                         int competingCount,
                                                         String failedResourceType,
                                                         Long failedResourceId,
                                                         String message,
                                                         String node) {
        return new CompositeTripReservationResult(
                requestId, RoomReservationOutcome.SOLD_OUT, false,
                null, tourBefore, tourBefore, contentionDetected, competingCount,
                failedResourceType, failedResourceId, message, node, System.currentTimeMillis());
    }

    public String getRequestId() {
        return requestId;
    }

    public RoomReservationOutcome getOutcome() {
        return outcome;
    }

    public boolean isAllowedToProceed() {
        return allowedToProceed;
    }

    public String getCompositeReservationToken() {
        return compositeReservationToken;
    }

    public int getRemainingTourSlotsBefore() {
        return remainingTourSlotsBefore;
    }

    public int getRemainingTourSlotsAfter() {
        return remainingTourSlotsAfter;
    }

    public boolean isContentionDetected() {
        return contentionDetected;
    }

    public int getCompetingRequestCount() {
        return competingRequestCount;
    }

    public String getFailedResourceType() {
        return failedResourceType;
    }

    public Long getFailedResourceId() {
        return failedResourceId;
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
}
