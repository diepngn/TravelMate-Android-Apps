package com.travelmate.dto.api;

import java.util.List;

public final class AccountDtos {

    private AccountDtos() {
    }

    public record PreferenceOptionDto(String code, String label) {
    }

    public record AmenityPreferenceOptionDto(Long id, String name, String icon, String category) {
    }

    public record TravelPreferencesResponse(
            List<Integer> selectedStarRatings,
            List<String> selectedTravelStyles,
            List<String> selectedPropertyTypes,
            List<String> selectedCompanions,
            List<Long> selectedAmenityIds,
            List<Integer> availableStarRatings,
            List<PreferenceOptionDto> availableTravelStyles,
            List<PreferenceOptionDto> availablePropertyTypes,
            List<PreferenceOptionDto> availableCompanions,
            List<AmenityPreferenceOptionDto> availableAmenities
    ) {
    }

    public record UpdateTravelPreferencesRequest(
            List<Integer> starRatings,
            List<String> travelStyles,
            List<String> propertyTypes,
            List<String> companions,
            List<Long> amenityIds
    ) {
    }

    public record ChangePasswordRequest(
            String currentPassword,
            String newPassword,
            String confirmPassword
    ) {
    }

    public record DeleteAccountEligibilityDto(
            boolean canDelete,
            int activeBookingsCount,
            int activeTourBookingsCount,
            int pendingTripOrdersCount,
            int pendingPaymentsCount,
            int refundingPaymentsCount,
            List<String> blockingReasons,
            String policyNotice
    ) {
    }

    public record DeleteAccountRequest(
            String currentPassword,
            Boolean agreedAllConditions
    ) {
    }

    public record DeleteAccountResultDto(
            boolean deleted,
            String message
    ) {
    }
}
