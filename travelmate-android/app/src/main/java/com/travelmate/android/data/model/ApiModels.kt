package com.travelmate.android.data.model

data class ApiResponse<T>(
    val success: Boolean,
    val message: String?,
    val data: T?
)

data class LoginRequest(val email: String, val password: String)

data class RegisterRequest(
    val firstName: String,
    val lastName: String,
    val email: String,
    val phone: String?,
    val password: String
)

data class ForgotPasswordRequest(val email: String)

data class UpdateProfileRequest(val fullName: String, val phone: String?)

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
    val minOrderAmount: Double?,
    val startDate: String?,
    val endDate: String?,
    val imageUrl: String? = null
)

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
    val cardImages: List<String> = emptyList()
)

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
    val images: List<RoomImageDto> = emptyList()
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
    val categoryDisplay: String?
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
    val essentialPosts: List<TravelPostDto> = emptyList()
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
    val partnerVoucherCode: String? = null
)

data class CreateReviewRequest(val rating: Int, val comment: String)

data class BookingSummary(
    val id: Long,
    val bookingCode: String,
    val accommodationId: Long?,
    val accommodationName: String?,
    val accommodationCity: String?,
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
    val paymentOption: String?,
    val bookingStatus: String?,
    val paymentStatus: String?,
    val reviewed: Boolean = false
)

data class CreateBookingResponse(val booking: BookingSummary, val vnpayUrl: String?)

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
