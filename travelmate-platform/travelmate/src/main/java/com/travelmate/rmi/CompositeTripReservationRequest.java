package com.travelmate.rmi;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Yêu cầu khóa đồng bộ đa tài nguyên (suất Tour + nhiều chặng phòng) qua Java Serialization & RMI.
 */
public final class CompositeTripReservationRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String requestId;
    private final Long tourDepartureId;
    private final String departureCode;
    private final int requestedGuests;
    private final Integer fallbackTourSlotsHint;
    private final List<CompositeStayHoldItem> stayItems;
    private final String requesterKey;
    private final String bookingSource;
    private final boolean useFallbackHintOnly;
    private final long requestedAtEpochMs;

    public CompositeTripReservationRequest(Long tourDepartureId,
                                           String departureCode,
                                           int requestedGuests,
                                           Integer fallbackTourSlotsHint,
                                           List<CompositeStayHoldItem> stayItems,
                                           String requesterKey,
                                           String bookingSource,
                                           boolean useFallbackHintOnly) {
        this.requestId = UUID.randomUUID().toString();
        this.tourDepartureId = Objects.requireNonNull(tourDepartureId, "tourDepartureId must not be null");
        this.departureCode = departureCode != null ? departureCode : ("DEP-" + tourDepartureId);
        this.requestedGuests = requestedGuests;
        this.fallbackTourSlotsHint = fallbackTourSlotsHint;
        this.stayItems = stayItems != null ? List.copyOf(stayItems) : Collections.emptyList();
        this.requesterKey = requesterKey != null ? requesterKey : "anonymous";
        this.bookingSource = bookingSource != null ? bookingSource : "TOUR";
        this.useFallbackHintOnly = useFallbackHintOnly;
        this.requestedAtEpochMs = System.currentTimeMillis();
    }

    public String getRequestId() {
        return requestId;
    }

    public Long getTourDepartureId() {
        return tourDepartureId;
    }

    public String getDepartureCode() {
        return departureCode;
    }

    public int getRequestedGuests() {
        return requestedGuests;
    }

    public Integer getFallbackTourSlotsHint() {
        return fallbackTourSlotsHint;
    }

    public List<CompositeStayHoldItem> getStayItems() {
        return stayItems;
    }

    public String getRequesterKey() {
        return requesterKey;
    }

    public String getBookingSource() {
        return bookingSource;
    }

    public boolean isUseFallbackHintOnly() {
        return useFallbackHintOnly;
    }

    public long getRequestedAtEpochMs() {
        return requestedAtEpochMs;
    }
}
