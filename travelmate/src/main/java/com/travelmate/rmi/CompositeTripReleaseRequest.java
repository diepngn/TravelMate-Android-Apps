package com.travelmate.rmi;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * Yêu cầu giải phóng hoặc xác nhận commit lease đa tài nguyên (Tour + Multi-Room) trên RMI Server.
 */
public final class CompositeTripReleaseRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String compositeReservationToken;
    private final Long tourDepartureId;
    private final List<Long> roomIds;
    private final boolean committed;
    private final String tripCode;
    private final long releasedAtEpochMs;

    public CompositeTripReleaseRequest(String compositeReservationToken,
                                       Long tourDepartureId,
                                       List<Long> roomIds,
                                       boolean committed,
                                       String tripCode) {
        this.compositeReservationToken = compositeReservationToken;
        this.tourDepartureId = tourDepartureId;
        this.roomIds = roomIds != null ? List.copyOf(roomIds) : Collections.emptyList();
        this.committed = committed;
        this.tripCode = tripCode;
        this.releasedAtEpochMs = System.currentTimeMillis();
    }

    public String getCompositeReservationToken() {
        return compositeReservationToken;
    }

    public Long getTourDepartureId() {
        return tourDepartureId;
    }

    public List<Long> getRoomIds() {
        return roomIds;
    }

    public boolean isCommitted() {
        return committed;
    }

    public String getTripCode() {
        return tripCode;
    }

    public long getReleasedAtEpochMs() {
        return releasedAtEpochMs;
    }
}
