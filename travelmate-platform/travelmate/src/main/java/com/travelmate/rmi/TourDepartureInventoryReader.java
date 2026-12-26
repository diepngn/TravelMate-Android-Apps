package com.travelmate.rmi;

/**
 * Cung cấp số chỗ Tour còn lại thực tế đã commit trong DB cho RMI Server.
 */
@FunctionalInterface
public interface TourDepartureInventoryReader {

    int getAvailableTourSlots(Long departureId);
}
