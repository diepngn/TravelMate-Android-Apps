package com.travelmate.android.data.model

import com.google.gson.annotations.SerializedName

data class ApiResponse<T>(
    val success: Boolean,
    val message: String?,
    val data: T?
)

data class LoginRequest(val email: String, val password: String)

data class GoogleLoginRequest(
    val idToken: String,
    val portal: String = "CUSTOMER"
)

data class GoogleAuthConfigDto(
    val enabled: Boolean = false,
    val serverClientId: String? = null
)

data class RegisterRequest(
    val firstName: String,
    val lastName: String,
    val email: String,
    val phone: String?,
    val password: String
)

data class ForgotPasswordRequest(val email: String)

data class UpdateProfileRequest(
    val fullName: String? = null,
    val phone: String? = null,
    val dateOfBirth: String? = null,
    val clearDateOfBirth: Boolean? = null,
    val gender: String? = null
)

data class UserSummary(
    val id: Long,
    val email: String,
    val fullName: String,
    val phone: String?,
    val avatarUrl: String?,
    val role: String,
    val status: String?,
    val partnerPropertyType: String? = null,
    val dateOfBirth: String? = null,
    val gender: String? = null
)

data class PreferenceOptionDto(
    val code: String,
    val label: String
)

data class AmenityPreferenceOptionDto(
    val id: Long,
    val name: String,
    val icon: String? = null,
    val category: String? = null
)

data class TravelPreferencesResponse(
    val selectedStarRatings: List<Int> = emptyList(),
    val selectedTravelStyles: List<String> = emptyList(),
    val selectedPropertyTypes: List<String> = emptyList(),
    val selectedCompanions: List<String> = emptyList(),
    val selectedAmenityIds: List<Long> = emptyList(),
    val availableStarRatings: List<Int> = emptyList(),
    val availableTravelStyles: List<PreferenceOptionDto> = emptyList(),
    val availablePropertyTypes: List<PreferenceOptionDto> = emptyList(),
    val availableCompanions: List<PreferenceOptionDto> = emptyList(),
    val availableAmenities: List<AmenityPreferenceOptionDto> = emptyList()
)

data class UpdateTravelPreferencesRequest(
    val starRatings: List<Int>,
    val travelStyles: List<String>,
    val propertyTypes: List<String>,
    val companions: List<String>,
    val amenityIds: List<Long>
)

data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String,
    val confirmPassword: String
)

data class DeleteAccountEligibilityDto(
    val canDelete: Boolean = false,
    val activeBookingsCount: Int = 0,
    val activeTourBookingsCount: Int = 0,
    val pendingTripOrdersCount: Int = 0,
    val pendingPaymentsCount: Int = 0,
    val refundingPaymentsCount: Int = 0,
    val blockingReasons: List<String> = emptyList(),
    val policyNotice: String? = null
)

data class DeleteAccountRequest(
    val currentPassword: String,
    val agreedAllConditions: Boolean
)

data class DeleteAccountResultDto(
    val deleted: Boolean = false,
    val message: String? = null
)

data class AuthResponse(
    val token: String,
    val tokenType: String,
    val user: UserSummary
)

data class DestinationDto(
    val id: Long,
    val name: String,
    val slug: String?,
    val region: String?,
    val imageUrl: String?,
    val shortDescription: String?
)

data class VoucherDto(
    val id: Long,
    val code: String,
    val name: String?,
    val description: String?,
    val discountType: String?,
    val discountValue: Double?,
    val maxDiscountAmount: Double? = null,
    val minOrderAmount: Double?,
    val startDate: String?,
    val endDate: String?,
    val voucherScope: String? = null,
    val imageUrl: String? = null,
    val targetType: String? = null,
    val currentlyValid: Boolean = true
)

private fun pickPreferredCoord(
    centerLat: Double?,
    centerLng: Double?,
    entranceLat: Double?,
    entranceLng: Double?
): Pair<Double, Double>? {
    val lat = if (entranceLat != null && entranceLng != null) entranceLat else centerLat
    val lng = if (entranceLat != null && entranceLng != null) entranceLng else centerLng
    if (lat == null || lng == null || !lat.isFinite() || !lng.isFinite()) return null
    if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
    if (kotlin.math.abs(lat) < 1e-7 && kotlin.math.abs(lng) < 1e-7) return null
    return lat to lng
}

data class AccommodationSummary(
    val id: Long,
    val name: String,
    val address: String?,
    val city: String?,
    val description: String?,
    val propertyType: String?,
    val thumbnailUrl: String?,
    val rating: Double?,
    val reviewCount: Int?,
    val minPrice: Double?,
    val cardImages: List<String> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val entranceLatitude: Double? = null,
    val entranceLongitude: Double? = null,
    val coordinateVerified: Boolean = false
) {
    fun resolveNavigationLatitude(): Double? =
        pickPreferredCoord(latitude, longitude, entranceLatitude, entranceLongitude)?.first

    fun resolveNavigationLongitude(): Double? =
        pickPreferredCoord(latitude, longitude, entranceLatitude, entranceLongitude)?.second

    fun hasVerifiedCoordinates(): Boolean =
        coordinateVerified && pickPreferredCoord(latitude, longitude, entranceLatitude, entranceLongitude) != null
}

data class HomeResponse(
    val heroVoucher: VoucherDto? = null,
    val vouchers: List<VoucherDto> = emptyList(),
    val northDestinations: List<DestinationDto> = emptyList(),
    val centralDestinations: List<DestinationDto> = emptyList(),
    val southDestinations: List<DestinationDto> = emptyList(),
    val featuredAccommodations: List<AccommodationSummary> = emptyList()
)

data class GalleryImageDto(val src: String, val alt: String?)

data class AmenityDto(val id: Long, val name: String, val icon: String?, val category: String?)

data class RoomImageDto(val id: Long, val imageUrl: String, val caption: String?, val primary: Boolean)

data class RoomChildAgeRuleDto(
    val id: Long? = null,
    val minAgeInclusive: Int = 0,
    val maxAgeExclusive: Int = 6,
    val pricingType: String = "FREE",
    val feeValue: Double = 0.0,
    val chargeUnit: String = "PER_NIGHT",
    val beddingCondition: String = "SHARED_BED",
    val countsTowardFreeQuota: Boolean = false
)

data class RoomChildPolicyDto(
    val roomId: Long? = null,
    val includedAdults: Int = 2,
    val includedChildren: Int = 0,
    val maxAdults: Int = 2,
    val maxChildren: Int = 0,
    val maxOccupancy: Int = 2,
    val extraAdultFee: Double = 0.0,
    val maxFreeChildren: Int = 0,
    val freeChildMaxAge: Int = 6,
    val adultAgeThreshold: Int = 16,
    val childPolicyMode: String = "ADULT_RATE",
    val childFeeValue: Double = 0.0,
    val extraBedAvailable: Boolean = false,
    val extraBedFee: Double = 0.0,
    val childPolicyConfigured: Boolean = false,
    val policySummary: String? = null,
    val policyNeedsSetup: Boolean = true,
    val ageRules: List<RoomChildAgeRuleDto> = emptyList()
)

data class TourChildPolicyDto(
    val tourId: Long? = null,
    val infantMaxAge: Int = 0,
    val childMinAge: Int = 0,
    val adultMinAge: Int = 16,
    val infantConsumesSlot: Boolean = false,
    val childConsumesSlot: Boolean = true,
    val childPricingType: String = "FIXED_AMOUNT",
    val baseChildPrice: Double = 0.0,
    val baseInfantPrice: Double = 0.0,
    val childPricePercentage: Double? = null,
    val infantPricePercentage: Double? = null,
    val childPolicyConfigured: Boolean = true,
    val policySummary: String? = null
)

data class ChildAgeBreakdownDto(
    val age: Int? = null,
    val category: String? = null,
    val fee: Double = 0.0,
    val note: String? = null
)

data class PriceLineItemDto(
    val code: String? = null,
    val label: String,
    val amount: Double = 0.0
)

data class RoomDto(
    val id: Long,
    val roomCode: String?,
    val roomName: String,
    val bedType: String?,
    val capacity: Int?,
    val pricePerNight: Double,
    val availableQuantity: Int?,
    val availableInRange: Int?,
    val availableForBooking: Boolean,
    val imageUrl: String?,
    val description: String?,
    val roomCategory: String?,
    val amenities: List<AmenityDto> = emptyList(),
    val images: List<RoomImageDto> = emptyList(),
    val childPolicy: RoomChildPolicyDto? = null
)

data class ReviewDto(
    val id: Long,
    val authorName: String,
    val authorAvatarUrl: String?,
    val rating: Int,
    val comment: String?,
    val createdAt: String?
)

data class TravelPostDto(
    val id: Long,
    val title: String,
    val destinationName: String?,
    val destinationSlug: String?,
    val summary: String?,
    val thumbnailUrl: String?,
    val sourceUrl: String?,
    val sourceName: String?,
    val content: String?,
    val category: String?,
    val categoryDisplay: String?,
    val createdAt: String? = null
)

data class AccommodationDetail(
    val accommodation: AccommodationSummary,
    val galleryImages: List<GalleryImageDto> = emptyList(),
    val rooms: List<RoomDto> = emptyList(),
    val reviews: List<ReviewDto> = emptyList(),
    val travelSuggestions: List<TravelPostDto> = emptyList()
)

data class TravelPageResponse(
    val destinationMode: Boolean,
    val destination: String?,
    val destinationLabel: String?,
    val destinationPosts: List<TravelPostDto> = emptyList(),
    val guidePosts: List<TravelPostDto> = emptyList(),
    val attractionPosts: List<TravelPostDto> = emptyList(),
    val essentialPosts: List<TravelPostDto> = emptyList(),
    val recommendedTours: List<TourSummaryDto> = emptyList(),
    val recommendedAccommodations: List<AccommodationSummary> = emptyList()
)

data class TravelEcosystemResponse(
    val destinationSlug: String? = null,
    val destinationLabel: String? = null,
    val posts: List<TravelPostDto> = emptyList(),
    val tours: List<TourSummaryDto> = emptyList(),
    val combos: List<TourSummaryDto> = emptyList(),
    val accommodations: List<AccommodationSummary> = emptyList()
)

data class VoucherCheckResult(
    val valid: Boolean,
    val discountAmount: Long = 0,
    val newTotal: Long = 0,
    val newFull: Long = 0,
    val newDeposit: Long = 0,
    val discountDesc: String? = null,
    val errorMsg: String? = null
)

data class BookingVoucherOption(
    val id: Long,
    val code: String,
    val name: String? = null,
    val description: String? = null,
    val discountType: String? = null,
    val discountValue: Double? = null,
    val maxDiscountAmount: Double? = null,
    val minOrderAmount: Double? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val voucherScope: String? = null,
    val costBearer: String? = null,
    val imageUrl: String? = null,
    val estimatedDiscount: Long = 0,
    val eligible: Boolean = true,
    val ineligibleReason: String? = null,
    val depositAllowed: Boolean = true,
    val depositBlockMessage: String? = null
)

data class BookingVoucherOptionsResponse(
    val accommodationId: Long? = null,
    val accommodationName: String? = null,
    val propertyType: String? = null,
    val accommodationVouchers: List<BookingVoucherOption> = emptyList(),
    val systemVouchers: List<BookingVoucherOption> = emptyList()
)

data class StackedVoucherCheckResult(
    val valid: Boolean = false,
    val partnerDiscount: Long = 0,
    val systemDiscount: Long = 0,
    val partnerDesc: String? = null,
    val systemDesc: String? = null,
    val discountAmount: Long = 0,
    val newTotal: Long = 0,
    val newFull: Long = 0,
    val newDeposit: Long = 0,
    val newRemainingDeposit: Long = 0,
    val depositAllowed: Boolean = true,
    val depositBlockMessage: String? = null,
    val errorMsg: String? = null
)

data class BookingQuoteRequest(
    val roomId: Long,
    val checkIn: String,
    val checkOut: String,
    val adults: Int = 2,
    val children: Int = 0,
    val childrenAges: List<Int> = emptyList(),
    val roomQuantity: Int = 1,
    val extraBedCount: Int = 0,
    val paymentOption: String = "DEPOSIT_30",
    val voucherCode: String? = null,
    val partnerVoucherCode: String? = null,
    val requireExplicitAges: Boolean? = null
)

data class BookingQuoteResponse(
    val roomId: Long,
    val accommodationId: Long? = null,
    val nights: Int = 1,
    val roomQuantity: Int = 1,
    val adults: Int = 2,
    val children: Int = 0,
    val childrenAges: List<Int> = emptyList(),
    val effectiveAdults: Int = 2,
    val freeChildrenCount: Int = 0,
    val chargedChildrenCount: Int = 0,
    val promotedFromChildrenCount: Int = 0,
    val extraAdultCount: Int = 0,
    val extraBedCount: Int = 0,
    val unitPricePerNight: Double = 0.0,
    val roomBaseSubtotal: Double = 0.0,
    val extraAdultFeeSubtotal: Double = 0.0,
    val childSurchargeSubtotal: Double = 0.0,
    val extraBedFeeSubtotal: Double = 0.0,
    val totalBeforeDiscount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paymentOption: String = "DEPOSIT_30",
    val depositAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val depositAllowed: Boolean = true,
    val depositRejectedReason: String? = null,
    val bookable: Boolean = true,
    val rejectionReason: String? = null,
    val policyNeedsSetup: Boolean = false,
    val pricingPolicySummary: String? = null,
    val childPolicy: RoomChildPolicyDto? = null,
    val childBreakdowns: List<ChildAgeBreakdownDto> = emptyList(),
    val lineItems: List<PriceLineItemDto> = emptyList(),
    val policyVersion: Int? = null,
    val quoteSignature: String? = null
)

data class CreateBookingRequest(
    val roomId: Long,
    val checkIn: String,
    val checkOut: String,
    val adults: Int,
    val children: Int,
    val roomQuantity: Int,
    val paymentOption: String,
    val customerName: String,
    val customerPhone: String,
    val customerEmail: String,
    val voucherCode: String? = null,
    val partnerVoucherCode: String? = null,
    val childrenAges: List<Int> = emptyList(),
    val extraBedCount: Int = 0,
    val expectedTotalAmount: Double? = null,
    val quoteSignature: String? = null,
    val requireExplicitAges: Boolean? = null
)

data class CreateReviewRequest(val rating: Int, val comment: String)

data class PaymentSummaryDto(
    val id: Long? = null,
    val transactionCode: String? = null,
    val vnpTxnRef: String? = null,
    val vnpTransactionNo: String? = null,
    val vnpBankCode: String? = null,
    val vnpPayDate: String? = null,
    val gateway: String? = null,
    val paymentOption: String? = null,
    val paymentStatus: String? = null,
    val amount: Double? = null,
    val paidAt: String? = null,
    val vnpayLaunchedAt: String? = null,
    val lastQueriedAt: String? = null,
    val refundedAt: String? = null,
    val refundNote: String? = null,
    val note: String? = null
)

data class PaymentVerificationDto(
    val vnpTxnRef: String? = null,
    val orderType: String = "BOOKING",
    val bookingId: Long? = null,
    val tripOrderId: Long? = null,
    val orderCode: String = "",
    val orderStatus: String = "PENDING_PAYMENT",
    val paymentStatus: String = "PENDING_PAYMENT",
    val paymentOption: String? = null,
    val amount: Double = 0.0,
    val vnpTransactionNo: String? = null,
    val vnpBankCode: String? = null,
    val vnpPayDate: String? = null,
    val gatewayConfigured: Boolean = false,
    val verifiedByGateway: Boolean = false,
    val verificationSource: String = "LOCAL_DB",
    val message: String = "",
    val errorCode: String? = null,
    val canRetryPayment: Boolean = false,
    val nextPayUrlEndpoint: String? = null
)

data class BookingSummary(
    val id: Long,
    val bookingCode: String,
    val accommodationId: Long?,
    val accommodationName: String?,
    val accommodationCity: String?,
    val accommodationThumbnailUrl: String? = null,
    val roomId: Long?,
    val roomName: String?,
    val checkIn: String?,
    val checkOut: String?,
    val adults: Int?,
    val children: Int?,
    val roomQuantity: Int?,
    val totalAmount: Double?,
    val paidAmount: Double?,
    val remainingAmount: Double?,
    val discountAmount: Double? = 0.0,
    val voucherCode: String? = null,
    val paymentOption: String?,
    val bookingStatus: String?,
    val paymentStatus: String?,
    val partnerStatus: String? = null,
    val expireAt: String? = null,
    val createdAt: String? = null,
    val reviewed: Boolean = false,
    val accommodationLatitude: Double? = null,
    val accommodationLongitude: Double? = null,
    val accommodationEntranceLatitude: Double? = null,
    val accommodationEntranceLongitude: Double? = null,
    val accommodationCoordinateVerified: Boolean = false,
    val accommodationAddress: String? = null,
    val nights: Int? = null,
    val customerName: String? = null,
    val customerPhone: String? = null,
    val customerEmail: String? = null,
    val note: String? = null,
    val totalBeforeDiscount: Double? = null,
    val partnerVoucherCode: String? = null,
    val refundAmount: Double? = null,
    val cancellationFee: Double? = null,
    val bookingSource: String? = null,
    val tripOrderId: Long? = null,
    val tripCode: String? = null,
    val stayIncludedInTourPrice: Boolean = false,
    val remainingPaymentStatus: String? = null,
    val cancellationPolicy: String? = null,
    val canPay: Boolean = false,
    val canCancel: Boolean = false,
    val canReview: Boolean = false,
    val vnpTxnRef: String? = null,
    val latestPayment: PaymentSummaryDto? = null,
    val infants: Int? = 0,
    val childrenAges: List<Int> = emptyList(),
    val accommodationNameSnapshot: String? = null,
    val roomNameSnapshot: String? = null,
    val requestedExtraBeds: Int? = 0,
    val pricingPolicySummarySnapshot: String? = null,
    val roomBaseSubtotalSnapshot: Double? = null,
    val extraAdultFeeSnapshot: Double? = null,
    val childSurchargeSnapshot: Double? = null,
    val extraBedFeeSnapshot: Double? = null
) {
    fun resolveAccommodationNavigationLatitude(): Double? =
        pickPreferredCoord(
            accommodationLatitude,
            accommodationLongitude,
            accommodationEntranceLatitude,
            accommodationEntranceLongitude
        )?.first

    fun resolveAccommodationNavigationLongitude(): Double? =
        pickPreferredCoord(
            accommodationLatitude,
            accommodationLongitude,
            accommodationEntranceLatitude,
            accommodationEntranceLongitude
        )?.second

    fun hasVerifiedAccommodationCoordinates(): Boolean =
        accommodationCoordinateVerified && pickPreferredCoord(
            accommodationLatitude,
            accommodationLongitude,
            accommodationEntranceLatitude,
            accommodationEntranceLongitude
        ) != null
}

data class CreateBookingResponse(
    val booking: BookingSummary,
    val vnpayUrl: String?,
    val vnpTxnRef: String? = null
)

data class ContactRequest(
    val name: String,
    val email: String,
    val phone: String?,
    val category: String,
    val subject: String,
    val priority: String = "Trung bình",
    val message: String
)

data class ChatbotRequest(val message: String)

data class ChatbotResponse(
    val intent: String?,
    val reply: String?,
    val quickReplies: List<String> = emptyList()
)

data class ArDestinationItemDto(
    val destinationType: String,
    val destinationId: Long,
    val name: String,
    val subtitle: String? = null,
    val city: String? = null,
    val address: String? = null,
    val thumbnailUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val entranceLatitude: Double? = null,
    val entranceLongitude: Double? = null,
    val coordinateVerified: Boolean = false
) {
    fun resolveNavigationLatitude(): Double? =
        pickPreferredCoord(latitude, longitude, entranceLatitude, entranceLongitude)?.first

    fun resolveNavigationLongitude(): Double? =
        pickPreferredCoord(latitude, longitude, entranceLatitude, entranceLongitude)?.second

    fun hasVerifiedCoordinates(): Boolean =
        coordinateVerified && pickPreferredCoord(latitude, longitude, entranceLatitude, entranceLongitude) != null
}

data class WalkingRouteRequest(
    val destinationType: String = "ACCOMMODATION",
    val destinationId: Long,
    val originLatitude: Double,
    val originLongitude: Double,
    val bypassCache: Boolean? = null
)

data class RouteCoordinateDto(
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Double? = null
)

data class WalkingRouteStepDto(
    val distanceMeters: Int? = null,
    val durationSeconds: Int? = null,
    val instruction: String? = null,
    val maneuver: String? = null,
    val streetName: String? = null,
    val startLatitude: Double? = null,
    val startLongitude: Double? = null,
    val endLatitude: Double? = null,
    val endLongitude: Double? = null,
    val wayPointStartIndex: Int? = null,
    val wayPointEndIndex: Int? = null
)

data class WalkingRouteResponse(
    val destinationType: String,
    val destinationId: Long,
    val destinationName: String,
    val destinationLatitude: Double,
    val destinationLongitude: Double,
    val distanceMeters: Int? = null,
    val durationSeconds: Int? = null,
    val ascentMeters: Double? = null,
    val descentMeters: Double? = null,
    val coordinates: List<RouteCoordinateDto> = emptyList(),
    val warnings: List<String> = emptyList(),
    val steps: List<WalkingRouteStepDto> = emptyList(),
    val provider: String? = null,
    val attribution: String? = null,
    val cached: Boolean = false,
    val entranceVerified: Boolean = false,
    val accessibleEndpointGapMeters: Double? = null
) {
    fun hasValidRouteGeometry(): Boolean = coordinates.size >= 2
}

// ─── Tour, Combo & TripOrder DTOs ───────────────────────────────────────────

data class TourCategoryDto(
    val id: Long,
    val code: String,
    val name: String,
    val slug: String? = null,
    val description: String? = null,
    val displayOrder: Int = 0,
    val active: Boolean = true,
    val tourCount: Long = 0
)

data class TourDestinationStopDto(
    val id: Long,
    val name: String,
    val slug: String? = null,
    val region: String? = null
)

data class TourItineraryDayDto(
    val id: Long? = null,
    val dayNumber: Int,
    val title: String,
    val destinationCity: String? = null,
    val attractions: String? = null,
    val meals: String? = null,
    val stayCity: String? = null,
    val description: String? = null
)

data class TourDepartureDto(
    val id: Long,
    val tourId: Long? = null,
    val departureCode: String,
    val departureDate: String,
    val returnDate: String? = null,
    val departureTime: String? = null,
    val meetingPoint: String? = null,
    val adultPrice: Double = 0.0,
    val childPrice: Double = 0.0,
    val maxCapacity: Int = 0,
    val bookedGuests: Int = 0,
    val remainingSlots: Int = 0,
    val status: String = "OPEN",
    val statusLabel: String? = null,
    val note: String? = null,
    val meetingLatitude: Double? = null,
    val meetingLongitude: Double? = null,
    val meetingCoordinateVerified: Boolean = false,
    val bookable: Boolean = true,
    val availabilityCode: String? = null,
    val availabilityMessage: String? = null,
    val bookingDeadline: String? = null,
    val infantPrice: Double? = null
) {
    fun hasVerifiedMeetingCoordinates(): Boolean =
        meetingCoordinateVerified && pickPreferredCoord(meetingLatitude, meetingLongitude, null, null) != null
}

data class TourSummaryDto(
    val id: Long,
    val tourCode: String,
    val name: String,
    val slug: String? = null,
    val tourType: String,
    val tourTypeLabel: String? = null,
    val departureLocation: String? = null,
    val destinationSummary: String? = null,
    val primaryDestinationId: Long? = null,
    val primaryDestinationName: String? = null,
    val primaryDestinationSlug: String? = null,
    val shortDescription: String? = null,
    val coverImageUrl: String? = null,
    val thumbnailUrl: String? = null,
    val durationLabel: String? = null,
    val days: Int = 1,
    val nights: Int = 0,
    val requiresAccommodation: Boolean = false,
    val transportMode: String? = null,
    val organizerName: String? = null,
    val startingAdultPrice: Double = 0.0,
    val baseAdultPrice: Double = 0.0,
    val baseChildPrice: Double = 0.0,
    val nextDepartureDate: String? = null,
    val availableDeparturesCount: Int = 0,
    val totalRemainingSlots: Int = 0,
    val rating: Double? = null,
    val reviewCount: Int? = 0,
    val status: String? = null,
    val featured: Boolean = false,
    val categoryId: Long? = null,
    val categoryCode: String? = null,
    val categoryName: String? = null,
    val baseInfantPrice: Double? = null,
    val childPolicy: TourChildPolicyDto? = null
)

data class TourStaySegmentDto(
    val id: Long,
    val tourId: Long? = null,
    val segmentOrder: Int = 1,
    val title: String,
    val destinationCity: String,
    val destinationId: Long? = null,
    val destinationSlug: String? = null,
    val checkInOffsetDays: Int = 0,
    val nights: Int = 1,
    val requiredStay: Boolean = true,
    val note: String? = null,
    val resolvedCheckIn: String? = null,
    val resolvedCheckOut: String? = null,
    val stayIncludedInTourPrice: Boolean = false
)

data class TourDetailDto(
    val id: Long,
    val tourCode: String,
    val name: String,
    val slug: String? = null,
    val tourType: String,
    val tourTypeLabel: String? = null,
    val departureLocation: String? = null,
    val destinationSummary: String? = null,
    val primaryDestinationId: Long? = null,
    val primaryDestinationName: String? = null,
    val primaryDestinationSlug: String? = null,
    val destinationsText: String? = null,
    val shortDescription: String? = null,
    val description: String? = null,
    val thumbnailUrl: String? = null,
    val galleryUrls: List<String> = emptyList(),
    val durationLabel: String? = null,
    val days: Int = 1,
    val nights: Int = 0,
    val requiresAccommodation: Boolean = false,
    val highlights: String? = null,
    val transportMode: String? = null,
    val organizerName: String? = null,
    val includedServices: String? = null,
    val excludedServices: String? = null,
    val startingAdultPrice: Double = 0.0,
    val baseAdultPrice: Double = 0.0,
    val baseChildPrice: Double = 0.0,
    val defaultMaxGuests: Int = 0,
    val cancellationPolicy: String? = null,
    val freeCancelHoursBefore: Int? = 72,
    val rating: Double? = null,
    val reviewCount: Int? = 0,
    val status: String? = null,
    val featured: Boolean = false,
    val createdAt: String? = null,
    val itineraryDays: List<TourItineraryDayDto> = emptyList(),
    val departures: List<TourDepartureDto> = emptyList(),
    val staySegments: List<TourStaySegmentDto> = emptyList(),
    val categoryId: Long? = null,
    val categoryCode: String? = null,
    val categoryName: String? = null,
    val destinations: List<TourDestinationStopDto> = emptyList(),
    val baseInfantPrice: Double? = null,
    val childPolicy: TourChildPolicyDto? = null
)

data class LinkedRoomOptionDto(
    val roomId: Long,
    val roomCode: String? = null,
    val roomName: String,
    val roomCategory: String? = null,
    val bedType: String? = null,
    val capacity: Int? = null,
    val pricePerNight: Double? = null,
    @SerializedName(value = "effectiveNightlyPrice", alternate = ["effectivePricePerNight"])
    val effectiveNightlyPrice: Double? = null,
    @SerializedName(value = "availableQuantity", alternate = ["availableRooms"])
    val availableQuantity: Int? = null,
    val availableForBooking: Boolean? = null,
    @SerializedName(value = "imageUrl", alternate = ["thumbnailUrl"])
    val imageUrl: String? = null,
    val defaultForTour: Boolean = false,
    val childPolicy: RoomChildPolicyDto? = null
) {
    fun hasCompletePricingAndInventory(): Boolean =
        pricePerNight != null && pricePerNight > 0.0 &&
            effectiveNightlyPrice != null && effectiveNightlyPrice >= 0.0 &&
            availableQuantity != null && availableQuantity >= 0

    fun resolvedCapacity(): Int = (childPolicy?.maxOccupancy ?: capacity ?: 0).coerceAtLeast(1)

    fun resolvedAvailableQuantity(): Int = (availableQuantity ?: 0).coerceAtLeast(0)

    fun resolvedEffectiveNightlyPrice(): Double? = effectiveNightlyPrice ?: pricePerNight
}

data class LinkedAccommodationOptionDto(
    val linkId: Long? = null,
    val tourId: Long? = null,
    val segmentId: Long? = null,
    val accommodationId: Long,
    val accommodationName: String,
    val propertyType: String? = null,
    val city: String? = null,
    val address: String? = null,
    val thumbnailUrl: String? = null,
    val rating: Double? = null,
    val starRating: Int? = null,
    val reviewCount: Int? = null,
    val packageRole: String? = null,
    val packageRoleLabel: String? = null,
    val comboDiscountPercent: Double = 0.0,
    val recommended: Boolean = false,
    val active: Boolean = true,
    val specialNote: String? = null,
    val minRoomPrice: Double? = null,
    val availableRooms: List<LinkedRoomOptionDto> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val entranceLatitude: Double? = null,
    val entranceLongitude: Double? = null,
    val coordinateVerified: Boolean = false
)

data class SegmentStayOptionsDto(
    val segment: TourStaySegmentDto,
    val accommodations: List<LinkedAccommodationOptionDto> = emptyList()
)

data class TourStayOptionsResponse(
    val tourId: Long,
    val tourCode: String,
    val tourType: String,
    val departureId: Long? = null,
    val departureDate: String? = null,
    val returnDate: String? = null,
    val segments: List<SegmentStayOptionsDto> = emptyList(),
    val dayTourSuggestedAccommodations: List<LinkedAccommodationOptionDto> = emptyList()
)

data class RecommendedTourSuggestionDto(
    val tourId: Long,
    val tourCode: String,
    val name: String,
    val slug: String? = null,
    val tourType: String,
    val tourTypeLabel: String? = null,
    val durationLabel: String? = null,
    val departureLocation: String? = null,
    val destinationSummary: String? = null,
    val thumbnailUrl: String? = null,
    val startingAdultPrice: Double = 0.0,
    val nextDepartureDate: String? = null,
    val availableSlotsOnNextDeparture: Int = 0,
    val rating: Double? = null,
    val reviewCount: Int? = 0,
    val relationType: String? = null,
    val relationReason: String? = null,
    val comboDiscountPercent: Double = 0.0
)

data class MatchingDayTourDepartureDto(
    val departureId: Long,
    val departureCode: String,
    val departureDate: String,
    val departureTime: String? = null,
    val meetingPoint: String? = null,
    val adultPrice: Double = 0.0,
    val childPrice: Double = 0.0,
    val remainingSlots: Int = 0
)

data class SuggestedDayTourItemDto(
    val tourId: Long,
    val tourCode: String,
    val name: String,
    val durationLabel: String? = null,
    val highlights: String? = null,
    val transportMode: String? = null,
    val thumbnailUrl: String? = null,
    val rating: Double? = null,
    val reviewCount: Int? = 0,
    val matchingDepartures: List<MatchingDayTourDepartureDto> = emptyList()
)

data class SuggestedDayToursForBookingResponse(
    val bookingId: Long,
    val bookingCode: String,
    val accommodationId: Long,
    val accommodationName: String,
    val city: String? = null,
    val checkIn: String,
    val checkOut: String,
    val guests: Int = 1,
    val suggestedTours: List<SuggestedDayTourItemDto> = emptyList()
)

data class TourReviewDto(
    val id: Long,
    val tourId: Long? = null,
    val tourCode: String? = null,
    val tourName: String? = null,
    val authorName: String? = null,
    val authorAvatarUrl: String? = null,
    val rating: Int = 5,
    val comment: String? = null,
    val createdAt: String? = null,
    val hidden: Boolean = false
)

data class CreateTourReviewRequest(
    val rating: Int,
    val comment: String? = null
)

data class StaySelectionRequest(
    val segmentId: Long? = null,
    val accommodationId: Long,
    val roomId: Long,
    val roomQuantity: Int = 1,
    val extraBedCount: Int = 0
)

data class PassengerInput(
    val fullName: String,
    val passengerType: String = "ADULT",
    val gender: String? = null,
    val dateOfBirth: String? = null,
    val identityNumber: String? = null,
    val phone: String? = null,
    val note: String? = null,
    val ageAtService: Int? = null
)

data class TripOrderQuoteRequest(
    val tourId: Long,
    val departureId: Long,
    val adults: Int = 1,
    val children: Int = 0,
    val paymentOption: String = "FULL_PAYMENT",
    val linkedExistingBookingId: Long? = null,
    val staySelections: List<StaySelectionRequest> = emptyList(),
    val voucherCode: String? = null,
    val childrenAges: List<Int> = emptyList(),
    val requireExplicitAges: Boolean? = null
)

data class TripOrderCreateRequest(
    val tourId: Long,
    val departureId: Long,
    val adults: Int = 1,
    val children: Int = 0,
    val paymentOption: String = "FULL_PAYMENT",
    val customerName: String,
    val customerPhone: String,
    val customerEmail: String,
    val linkedExistingBookingId: Long? = null,
    val staySelections: List<StaySelectionRequest> = emptyList(),
    val passengers: List<PassengerInput> = emptyList(),
    val voucherCode: String? = null,
    val note: String? = null,
    val idempotencyKey: String? = null,
    val expectedRemainingSlots: Int? = null,
    val expectedAdultPrice: Double? = null,
    val expectedChildPrice: Double? = null,
    val childrenAges: List<Int> = emptyList(),
    val expectedTotalAmount: Double? = null,
    val quoteSignature: String? = null,
    val requireExplicitAges: Boolean? = null
)

data class SegmentStayQuoteDto(
    val segmentId: Long? = null,
    val segmentOrder: Int = 1,
    val segmentTitle: String? = null,
    val destinationCity: String? = null,
    val checkIn: String? = null,
    val checkOut: String? = null,
    val nights: Int = 1,
    val accommodationId: Long,
    val accommodationName: String? = null,
    val roomId: Long,
    val roomName: String? = null,
    val roomQuantity: Int = 1,
    val basePricePerNight: Double = 0.0,
    val comboDiscountPercent: Double = 0.0,
    val effectivePricePerNight: Double = 0.0,
    val staySubtotal: Double = 0.0,
    val availableRoomsInRange: Int = 0,
    val capacitySufficient: Boolean = true,
    val stayIncludedInTourPrice: Boolean = false,
    val extraAdultFeeSubtotal: Double = 0.0,
    val childSurchargeSubtotal: Double = 0.0,
    val extraBedCount: Int = 0,
    val extraBedFeeSubtotal: Double = 0.0,
    val childPolicySummary: String? = null,
    val childBreakdowns: List<ChildAgeBreakdownDto> = emptyList()
)

data class TripOrderQuoteResponse(
    val tourId: Long,
    val tourCode: String,
    val tourName: String,
    val tourType: String,
    val departureId: Long,
    val departureCode: String,
    val departureDate: String,
    val returnDate: String? = null,
    val adults: Int = 1,
    val children: Int = 0,
    val totalGuests: Int = 1,
    val remainingTourSlots: Int = 0,
    val unitAdultPrice: Double = 0.0,
    val unitChildPrice: Double = 0.0,
    val tourSubtotal: Double = 0.0,
    val accommodationSubtotal: Double = 0.0,
    val totalBeforeDiscount: Double = 0.0,
    val voucherCode: String? = null,
    val discountAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paymentOption: String = "FULL_PAYMENT",
    val paidAmount: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val staySegments: List<SegmentStayQuoteDto> = emptyList(),
    val bookable: Boolean = true,
    val availabilityMessage: String? = null,
    val effectiveAdults: Int = adults,
    val effectiveChildren: Int = children,
    val effectiveInfants: Int = 0,
    val promotedToAdultCount: Int = 0,
    val unitInfantPrice: Double = 0.0,
    val adultSubtotal: Double = 0.0,
    val childSubtotal: Double = 0.0,
    val infantSubtotal: Double = 0.0,
    val tourChildPolicy: TourChildPolicyDto? = null,
    val tourChildBreakdowns: List<ChildAgeBreakdownDto> = emptyList(),
    val lineItems: List<PriceLineItemDto> = emptyList(),
    val quoteSignature: String? = null
)

data class TourPassengerDto(
    val id: Long? = null,
    val fullName: String,
    val passengerType: String = "ADULT",
    val gender: String? = null,
    val dateOfBirth: String? = null,
    val identityNumber: String? = null,
    val phone: String? = null,
    val note: String? = null,
    val ageAtService: Int? = null
)

data class RebookDraftDto(
    val roomId: Long,
    val checkIn: String,
    val checkOut: String,
    val adults: Int = 1,
    val children: Int = 0,
    val rooms: Int = 1,
    val notice: String? = null,
    val childrenAges: List<Int> = emptyList(),
    val extraBedCount: Int = 0
)

data class SegmentStayBookingDto(
    val bookingId: Long,
    val bookingCode: String,
    val segmentId: Long? = null,
    val segmentTitle: String? = null,
    val accommodationId: Long? = null,
    val accommodationName: String? = null,
    val accommodationCity: String? = null,
    val roomId: Long? = null,
    val roomName: String? = null,
    val checkIn: String,
    val checkOut: String,
    val roomQuantity: Int = 1,
    val comboDiscountPercent: Double? = null,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val bookingSource: String? = null,
    val bookingStatus: String? = null,
    val paymentStatus: String? = null,
    val partnerStatus: String? = null,
    val stayIncludedInTourPrice: Boolean = false,
    val partnerStatusLabel: String? = null,
    val accommodationAddress: String? = null,
    val accommodationThumbnailUrl: String? = null,
    val accommodationLatitude: Double? = null,
    val accommodationLongitude: Double? = null,
    val accommodationEntranceLatitude: Double? = null,
    val accommodationEntranceLongitude: Double? = null,
    val accommodationCoordinateVerified: Boolean = false,
    val nights: Int = 1,
    val adults: Int? = null,
    val children: Int? = null,
    val remainingPaymentStatus: String? = null,
    val extraBedCountSnapshot: Int? = 0,
    val extraAdultFeeSnapshot: Double? = null,
    val childSurchargeSnapshot: Double? = null,
    val extraBedFeeSnapshot: Double? = null,
    val pricingPolicySummary: String? = null
) {
    fun resolveNavigationLatitude(): Double? =
        pickPreferredCoord(
            accommodationLatitude,
            accommodationLongitude,
            accommodationEntranceLatitude,
            accommodationEntranceLongitude
        )?.first

    fun resolveNavigationLongitude(): Double? =
        pickPreferredCoord(
            accommodationLatitude,
            accommodationLongitude,
            accommodationEntranceLatitude,
            accommodationEntranceLongitude
        )?.second

    fun hasVerifiedCoordinates(): Boolean =
        accommodationCoordinateVerified && pickPreferredCoord(
            accommodationLatitude,
            accommodationLongitude,
            accommodationEntranceLatitude,
            accommodationEntranceLongitude
        ) != null
}

data class TourBookingSummaryDto(
    val id: Long,
    val tourBookingCode: String,
    val tourId: Long? = null,
    val tourCode: String? = null,
    val tourName: String? = null,
    val tourType: String? = null,
    val departureId: Long? = null,
    val departureCode: String? = null,
    val departureDate: String? = null,
    val returnDate: String? = null,
    val linkedExistingBookingId: Long? = null,
    val linkedExistingBookingCode: String? = null,
    val adults: Int = 1,
    val children: Int = 0,
    val totalGuests: Int = 1,
    val unitAdultPrice: Double = 0.0,
    val unitChildPrice: Double = 0.0,
    val tourAmount: Double = 0.0,
    val status: String? = null,
    val passengers: List<TourPassengerDto> = emptyList(),
    val durationLabel: String? = null,
    val departureLocation: String? = null,
    val destinationSummary: String? = null,
    val departureTime: String? = null,
    val meetingPoint: String? = null,
    val meetingLatitude: Double? = null,
    val meetingLongitude: Double? = null,
    val meetingCoordinateVerified: Boolean = false,
    val cancellationPolicy: String? = null,
    val freeCancelHoursBefore: Int? = 72,
    val itinerarySnapshot: List<TourItineraryDayDto> = emptyList(),
    val infants: Int = 0,
    val childrenAges: List<Int> = emptyList(),
    val unitInfantPrice: Double = 0.0,
    val adultSubtotal: Double = 0.0,
    val childSubtotal: Double = 0.0,
    val infantSubtotal: Double = 0.0,
    val slotsConsumed: Int? = null,
    val pricingPolicySummary: String? = null
) {
    fun hasVerifiedMeetingCoordinates(): Boolean =
        meetingCoordinateVerified && pickPreferredCoord(meetingLatitude, meetingLongitude, null, null) != null
}

data class TripOrderSummaryDto(
    val id: Long,
    val tripCode: String,
    val orderType: String,
    val orderStatus: String,
    val paymentStatus: String,
    val paymentOption: String,
    val tourSubtotal: Double = 0.0,
    val accommodationSubtotal: Double = 0.0,
    val totalBeforeDiscount: Double = 0.0,
    val voucherCode: String? = null,
    val discountAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val primaryTourName: String? = null,
    val departureDate: String? = null,
    val returnDate: String? = null,
    val roomBookingCount: Int = 0,
    val expireAt: String? = null,
    val createdAt: String? = null,
    val primaryTourId: Long? = null,
    val primaryTourCode: String? = null,
    val totalGuests: Int = 0,
    val refundAmount: Double = 0.0,
    val cancellationFee: Double = 0.0,
    val reviewed: Boolean = false,
    val canCancel: Boolean = false,
    val canReview: Boolean = false,
    val primaryTourImageUrl: String? = null,
    val primaryTourDurationLabel: String? = null,
    val primaryTourDestination: String? = null,
    val adults: Int? = null,
    val children: Int? = null,
    val infants: Int? = null,
    val childrenAges: List<Int> = emptyList()
)

data class TripOrderDetailDto(
    val id: Long,
    val tripCode: String,
    val orderType: String,
    val orderStatus: String,
    val paymentStatus: String,
    val paymentOption: String,
    val customerName: String? = null,
    val customerPhone: String? = null,
    val customerEmail: String? = null,
    val tourSubtotal: Double = 0.0,
    val accommodationSubtotal: Double = 0.0,
    val totalBeforeDiscount: Double = 0.0,
    val voucherCode: String? = null,
    val discountAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val refundAmount: Double = 0.0,
    val cancellationFee: Double = 0.0,
    val note: String? = null,
    val expireAt: String? = null,
    val createdAt: String? = null,
    val tourBookings: List<TourBookingSummaryDto> = emptyList(),
    val roomBookings: List<SegmentStayBookingDto> = emptyList(),
    val vnpayUrl: String? = null,
    val cancellationPolicy: String? = null,
    val freeCancelHoursBefore: Int? = 72,
    val confirmedAt: String? = null,
    val completedAt: String? = null,
    val cancelledAt: String? = null,
    val refundedAt: String? = null,
    val refundNote: String? = null,
    val reviewed: Boolean = false,
    val canCancel: Boolean = false,
    val canReview: Boolean = false,
    val vnpTxnRef: String? = null,
    val latestPayment: PaymentSummaryDto? = null,
    val primaryTourImageUrl: String? = null
)

data class TripOrderVoucherOptionDto(
    val id: Long,
    val code: String,
    val name: String,
    val description: String? = null,
    val discountType: String? = null,
    val discountValue: Double = 0.0,
    val maxDiscountAmount: Double? = null,
    val minOrderAmount: Double? = null,
    val targetType: String? = null,
    val targetTypeLabel: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val estimatedDiscount: Long = 0,
    val eligible: Boolean = false,
    val ineligibleReason: String? = null
)
