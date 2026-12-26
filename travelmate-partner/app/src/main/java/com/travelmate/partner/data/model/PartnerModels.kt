package com.travelmate.partner.data.model

data class ApiResponse<T>(
    val success: Boolean,
    val message: String?,
    val data: T?
)

data class LoginRequest(val email: String, val password: String)

data class GoogleLoginRequest(
    val idToken: String,
    val portal: String = "PARTNER"
)

data class GoogleAuthConfigDto(
    val enabled: Boolean = false,
    val serverClientId: String? = null
)

data class ForgotPasswordRequest(val email: String)

data class UserSummary(
    val id: Long,
    val email: String,
    val fullName: String,
    val phone: String?,
    val avatarUrl: String?,
    val role: String,
    val status: String?,
    val partnerPropertyType: String? = null
)

data class AuthResponse(
    val token: String,
    val tokenType: String,
    val user: UserSummary
)

data class NotificationDto(
    val id: Long,
    val title: String,
    val message: String,
    val type: String?,
    val targetUrl: String?,
    val isRead: Boolean,
    val createdAt: String?
)

data class NotificationCountDto(val count: Long)

// ─── Dashboard ─────────────────────────────────────────────────────────────

data class PartnerDashboardDto(
    val partnerName: String?,
    val partnerPropertyType: String?,
    val totalBookings: Long = 0,
    val pendingConfirmCount: Long = 0,
    val confirmedCount: Long = 0,
    val completedCount: Long = 0,
    val noShowCount: Long = 0,
    val onlineBookingCount: Long = 0,
    val directBookingCount: Long = 0,
    val blockCount: Long = 0,
    val checkinTodayCount: Long = 0,
    val checkoutTodayCount: Long = 0,
    val depositPendingCollectCount: Long = 0,
    val totalAccom: Long = 0,
    val approvedAccom: Long = 0,
    val pendingAccom: Long = 0,
    val rejectedAccom: Long = 0,
    val monthlyRevenue: Double = 0.0,
    val pendingSettlementCount: Long = 0,
    val pendingSettlementAmount: Double = 0.0,
    val availableWalletBalance: Double = 0.0,
    val pendingWithdrawalAmount: Double = 0.0,
    val totalEarnedAmount: Double = 0.0,
    val dashTotalRooms: Int = 0,
    val dashFreeRooms: Int = 0,
    val dashCheckedIn: Int = 0,
    val dashHeldOnline: Int = 0,
    val dashBlocked: Int = 0,
    val recentBookings: List<PartnerBookingDto> = emptyList()
)

// ─── Accommodations & Rooms ────────────────────────────────────────────────

data class AmenityDto(
    val id: Long,
    val name: String,
    val icon: String?,
    val category: String?
)

data class RoomImageDto(
    val id: Long,
    val imageUrl: String,
    val caption: String?,
    val primary: Boolean
)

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

data class RoomChildAgeRuleInput(
    val minAgeInclusive: Int,
    val maxAgeExclusive: Int,
    val pricingType: String,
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

data class RoomChildPolicyRequest(
    val includedAdults: Int?,
    val includedChildren: Int?,
    val maxAdults: Int?,
    val maxChildren: Int?,
    val maxOccupancy: Int?,
    val extraAdultFee: Double?,
    val maxFreeChildren: Int?,
    val freeChildMaxAge: Int?,
    val adultAgeThreshold: Int?,
    val childPolicyMode: String?,
    val childFeeValue: Double?,
    val extraBedAvailable: Boolean?,
    val extraBedFee: Double?,
    val childPolicyConfigured: Boolean?,
    val ageRules: List<RoomChildAgeRuleInput>? = null
)

data class PartnerRoomDto(
    val id: Long,
    val accommodationId: Long?,
    val accommodationName: String?,
    val roomCode: String,
    val roomName: String,
    val bedType: String?,
    val capacity: Int?,
    val pricePerNight: Double,
    val availableQuantity: Int?,
    val availableForBooking: Boolean,
    val approvalStatus: String,
    val roomCategory: String?,
    val commissionRateOverride: Double?,
    val effectiveCommissionPercent: Double?,
    val imageUrl: String?,
    val description: String?,
    val amenities: List<AmenityDto> = emptyList(),
    val images: List<RoomImageDto> = emptyList(),
    val totalQuantity: Int? = null,
    val childPolicy: RoomChildPolicyDto? = null
)

data class PartnerAccommodationDto(
    val id: Long,
    val name: String,
    val address: String?,
    val city: String?,
    val description: String?,
    val propertyType: String?,
    val approvalStatus: String,
    val thumbnailUrl: String?,
    val rating: Double?,
    val reviewCount: Int?,
    val minPrice: Double?,
    val roomCount: Long = 0,
    val approvedRoomCount: Long = 0,
    val pendingRoomCount: Long = 0,
    val createdAt: String? = null,
    val rooms: List<PartnerRoomDto> = emptyList()
)

data class CreateAccommodationRequest(
    val name: String,
    val address: String,
    val city: String,
    val description: String,
    val thumbnailUrl: String?,
    val propertyType: String?
)

data class UpdateAccommodationRequest(
    val name: String,
    val address: String,
    val city: String,
    val description: String,
    val thumbnailUrl: String?
)

data class CreateRoomRequest(
    val roomCode: String,
    val roomName: String,
    val bedType: String?,
    val capacity: Int,
    val pricePerNight: Double,
    val availableQuantity: Int,
    val imageUrl: String?,
    val description: String?,
    val roomCategory: String,
    val commissionRateOverride: Double? = null,
    val amenityIds: List<Long> = emptyList(),
    val includedAdults: Int? = null,
    val includedChildren: Int? = null,
    val maxAdults: Int? = null,
    val maxChildren: Int? = null,
    val maxOccupancy: Int? = null,
    val extraAdultFee: Double? = null,
    val maxFreeChildren: Int? = null,
    val freeChildMaxAge: Int? = null,
    val adultAgeThreshold: Int? = null,
    val childPolicyMode: String? = null,
    val childFeeValue: Double? = null,
    val extraBedAvailable: Boolean? = null,
    val extraBedFee: Double? = null,
    val childPolicyConfigured: Boolean? = null,
    val ageRules: List<RoomChildAgeRuleInput>? = null
)

data class UpdateRoomRequest(
    val roomName: String,
    val bedType: String?,
    val capacity: Int,
    val pricePerNight: Double,
    val availableQuantity: Int,
    val roomCategory: String,
    val description: String?,
    val imageUrl: String?,
    val includedAdults: Int? = null,
    val includedChildren: Int? = null,
    val maxAdults: Int? = null,
    val maxChildren: Int? = null,
    val maxOccupancy: Int? = null,
    val extraAdultFee: Double? = null,
    val maxFreeChildren: Int? = null,
    val freeChildMaxAge: Int? = null,
    val adultAgeThreshold: Int? = null,
    val childPolicyMode: String? = null,
    val childFeeValue: Double? = null,
    val extraBedAvailable: Boolean? = null,
    val extraBedFee: Double? = null,
    val childPolicyConfigured: Boolean? = null,
    val ageRules: List<RoomChildAgeRuleInput>? = null
)

data class UpdateAmenitiesRequest(val amenityIds: List<Long>)

data class PartnerRoomStatusDto(
    val roomId: Long,
    val roomCode: String?,
    val roomName: String,
    val accommodationId: Long,
    val accommodationName: String,
    val propertyType: String?,
    val platformQuantity: Int,
    val heldOnline: Int,
    val checkedIn: Int,
    val directOccupied: Int,
    val blocked: Int,
    val freeToday: Int,
    val availableForBooking: Boolean,
    val pricePerNight: Double?,
    val statusLabel: String
)

data class RoomAvailabilityDto(
    val roomId: Long,
    val roomCode: String?,
    val roomName: String,
    val roomCategory: String?,
    val accommodationId: Long,
    val accommodationName: String,
    val city: String?,
    val propertyType: String?,
    val pricePerNight: Double?,
    val totalQuantity: Int,
    val occupiedQuantity: Int,
    val availableQuantity: Int,
    val status: String
)

// ─── Bookings ──────────────────────────────────────────────────────────────

data class PartnerBookingDto(
    val id: Long,
    val bookingCode: String,
    val accommodationId: Long?,
    val accommodationName: String?,
    val roomId: Long?,
    val roomCode: String?,
    val roomName: String?,
    val customerName: String?,
    val customerPhone: String?,
    val customerEmail: String?,
    val checkIn: String?,
    val checkOut: String?,
    val adults: Int?,
    val children: Int?,
    val roomQuantity: Int?,
    val totalAmount: Double?,
    val paidAmount: Double?,
    val remainingAmount: Double?,
    val discountAmount: Double?,
    val voucherCode: String?,
    val voucherCostBearer: String?,
    val paymentOption: String?,
    val bookingStatus: String?,
    val paymentStatus: String?,
    val partnerStatus: String?,
    val bookingSource: String?,
    val bookingSourceLabel: String? = null,
    val tripOrderId: Long? = null,
    val tripCode: String? = null,
    val tourStaySegmentId: Long? = null,
    val tourStaySegmentTitle: String? = null,
    val remainingPaymentStatus: String?,
    val remainingPaymentNote: String?,
    val note: String?,
    val blockReason: String?,
    val commissionAmountSnapshot: Double?,
    val partnerVoucherAmountSnapshot: Double?,
    val partnerPayoutSnapshot: Double?,
    val onsiteAmountSnapshot: Double?,
    val createdAt: String?,
    val tourCode: String? = null,
    val tourName: String? = null,
    val tourDepartureDate: String? = null,
    val tourDepartureTime: String? = null,
    val stayIncludedInTourPrice: Boolean = false,
    val paidInTripOrder: Boolean = false,
    val infants: Int? = 0,
    val childrenAges: List<Int> = emptyList(),
    val requestedExtraBeds: Int? = 0,
    val pricingPolicySummarySnapshot: String? = null
)

data class PartnerLinkedTourDto(
    val linkId: Long,
    val tourId: Long,
    val tourCode: String?,
    val tourName: String?,
    val tourType: String?,
    val tourTypeLabel: String?,
    val segmentId: Long?,
    val segmentTitle: String?,
    val accommodationId: Long,
    val accommodationName: String?,
    val packageRole: String?,
    val comboDiscountPercent: Double?,
    val recommended: Boolean = false,
    val active: Boolean = true,
    val openDeparturesCount: Long = 0,
    val confirmedStayBookingsCount: Long = 0
)

data class CheckInConfirmRequest(val remainingConfirmed: Boolean, val remainingNote: String? = null)
data class RemainingConfirmRequest(val paymentNote: String? = null)
data class BookingNoteRequest(val note: String)

data class DirectBookingRequest(
    val accommodationId: Long,
    val roomId: Long,
    val checkIn: String,
    val checkOut: String,
    val adults: Int = 1,
    val children: Int = 0,
    val roomQuantity: Int = 1,
    val customerName: String,
    val customerPhone: String,
    val customerEmail: String?,
    val note: String?,
    val childrenAges: List<Int> = emptyList(),
    val extraBedCount: Int = 0
)

data class BlockRoomRequest(
    val accommodationId: Long,
    val roomId: Long,
    val checkIn: String,
    val checkOut: String,
    val roomQuantity: Int = 1,
    val blockReason: String
)

// ─── Finance: Revenue, Settlements, Wallet ─────────────────────────────────

data class PartnerRevenueSummaryDto(
    val partnerName: String?,
    val propertyType: String?,
    val commissionRate: Double = 0.0,
    val totalGross: Double = 0.0,
    val totalOrderAmount: Double = 0.0,
    val totalOnsiteAmount: Double = 0.0,
    val totalCommission: Double = 0.0,
    val totalVoucherDeduction: Double = 0.0,
    val totalPayout: Double = 0.0,
    val totalBookings: Long = 0
)

data class RevenueItemDto(
    val bookingCode: String?,
    val accommodationName: String?,
    val roomName: String?,
    val propertyType: String?,
    val roomCategory: String?,
    val paymentOption: String?,
    val paymentStatus: String?,
    val totalOrderAmount: Double?,
    val grossAmount: Double?,
    val onsiteAmount: Double?,
    val commissionBaseLabel: String?,
    val commissionRate: Double?,
    val effectiveCommissionRate: Double?,
    val commissionAmount: Double?,
    val voucherDeductionAmount: Double?,
    val partnerNetAmount: Double?,
    val commissionSource: String?,
    val voucherCode: String?,
    val voucherCostBearer: String?,
    val createdAt: String?
)

data class PartnerRevenueResponse(
    val summary: PartnerRevenueSummaryDto,
    val items: List<RevenueItemDto> = emptyList()
)

data class PartnerSettlementDto(
    val id: Long,
    val periodStart: String?,
    val periodEnd: String?,
    val grossAmount: Double?,
    val commissionAmount: Double?,
    val voucherDeductionAmount: Double?,
    val payoutAmount: Double?,
    val scheduledPayoutDate: String?,
    val settlementStatus: String?,
    val settlementDate: String?,
    val note: String?,
    val createdAt: String?
)

data class PartnerSettlementsResponse(
    val pendingCount: Long = 0,
    val paidCount: Long = 0,
    val totalPending: Double = 0.0,
    val totalPaid: Double = 0.0,
    val settlements: List<PartnerSettlementDto> = emptyList()
)

data class SettlementDetailItemDto(
    val bookingCode: String?,
    val accName: String?,
    val roomName: String?,
    val checkIn: String?,
    val checkOut: String?,
    val totalOrderAmount: Double?,
    val gross: Double?,
    val onsiteAmount: Double?,
    val commissionBaseLabel: String?,
    val commissionRateDisplay: String?,
    val commissionAmount: Double?,
    val voucherCode: String?,
    val voucherDeductAmount: Double?,
    val partnerPayout: Double?,
    val paymentStatusVN: String?
)

data class PartnerSettlementDetailResponse(
    val settlement: PartnerSettlementDto,
    val breakdown: List<SettlementDetailItemDto> = emptyList(),
    val totals: Map<String, Double> = emptyMap()
)

data class PartnerWalletTxDto(
    val id: Long,
    val transactionCode: String?,
    val transactionType: String?,
    val direction: String?,
    val amount: Double?,
    val balanceBefore: Double?,
    val balanceAfter: Double?,
    val description: String?,
    val createdAt: String?
)

data class PartnerWithdrawalDto(
    val id: Long,
    val requestCode: String?,
    val amount: Double?,
    val bankName: String?,
    val bankAccountNumber: String?,
    val maskedBankAccountNumber: String?,
    val bankAccountHolder: String?,
    val bankBranch: String?,
    val withdrawalStatus: String?,
    val requestedAt: String?,
    val processedAt: String?,
    val adminNote: String?
)

data class PartnerWalletOverviewResponse(
    val availableBalance: Double = 0.0,
    val pendingWithdrawalAmount: Double = 0.0,
    val totalEarnedAmount: Double = 0.0,
    val totalWithdrawnAmount: Double = 0.0,
    val hasBankInfo: Boolean = false,
    val bankName: String? = null,
    val bankAccountNumber: String? = null,
    val maskedBankAccountNumber: String? = null,
    val bankAccountHolder: String? = null,
    val bankBranch: String? = null,
    val transactions: List<PartnerWalletTxDto> = emptyList(),
    val withdrawals: List<PartnerWithdrawalDto> = emptyList()
)

data class UpdateBankInfoRequest(
    val bankName: String,
    val bankAccountNumber: String,
    val bankAccountHolder: String,
    val bankBranch: String? = null
)

data class WithdrawalCreateRequest(val amount: Double)

// ─── Vouchers, Reviews, Support, Profile ───────────────────────────────────

data class PartnerVoucherDto(
    val id: Long,
    val code: String,
    val name: String?,
    val description: String?,
    val discountType: String?,
    val discountValue: Double?,
    val maxDiscountAmount: Double?,
    val minOrderAmount: Double?,
    val startDate: String?,
    val endDate: String?,
    val active: Boolean,
    val propertyType: String?,
    val costBearer: String?
)

data class PartnerVoucherAssignmentDto(
    val id: Long,
    val voucherId: Long?,
    val voucherCode: String?,
    val voucherName: String?,
    val costBearer: String?,
    val roomId: Long?,
    val roomName: String?,
    val accommodationName: String?,
    val active: Boolean,
    val assignedAt: String?
)

data class PartnerVouchersResponse(
    val catalog: List<PartnerVoucherDto> = emptyList(),
    val assignments: List<PartnerVoucherAssignmentDto> = emptyList(),
    val approvedRooms: List<PartnerRoomDto> = emptyList()
)

data class AssignVoucherRequest(val voucherId: Long, val roomId: Long)

data class PartnerReviewItemDto(
    val id: Long,
    val authorName: String?,
    val accommodationName: String?,
    val rating: Int,
    val comment: String?,
    val hidden: Boolean,
    val createdAt: String?
)

data class PartnerReviewsResponse(
    val totalCount: Long = 0,
    val avgRating: Double = 0.0,
    val reviews: List<PartnerReviewItemDto> = emptyList()
)

data class PartnerSupportTicketDto(
    val id: Long,
    val category: String?,
    val subject: String?,
    val priority: String?,
    val description: String?,
    val status: String?,
    val adminResponse: String?,
    val createdAt: String?,
    val updatedAt: String?
)

data class CreateSupportTicketRequest(
    val category: String,
    val subject: String,
    val priority: String,
    val description: String
)

data class PartnerProfileDto(
    val id: Long,
    val email: String,
    val fullName: String,
    val phone: String?,
    val avatarUrl: String?,
    val partnerPropertyType: String?,
    val status: String?,
    val bankName: String?,
    val bankAccountNumber: String?,
    val bankAccountHolder: String?,
    val bankBranch: String?
)

data class UpdatePartnerProfileRequest(
    val fullName: String?,
    val phone: String?,
    val bankName: String?,
    val bankAccountNumber: String?,
    val bankAccountHolder: String?,
    val bankBranch: String?
)
