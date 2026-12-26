package com.travelmate.android.data.remote

import com.travelmate.android.data.model.*
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface TravelMateApi {

    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequest): ApiResponse<AuthResponse>

    @GET("api/v1/auth/google/config")
    suspend fun getGoogleAuthConfig(): ApiResponse<GoogleAuthConfigDto>

    @POST("api/v1/auth/google")
    suspend fun googleLogin(@Body request: GoogleLoginRequest): ApiResponse<AuthResponse>

    @POST("api/v1/auth/register")
    suspend fun register(@Body request: RegisterRequest): ApiResponse<AuthResponse>

    @POST("api/v1/auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): ApiResponse<Map<String, String>>

    @GET("api/v1/auth/me")
    suspend fun getMe(): ApiResponse<UserSummary>

    @GET("api/v1/home")
    suspend fun getHome(): ApiResponse<HomeResponse>

    @GET("api/v1/vouchers")
    suspend fun getVouchers(): ApiResponse<List<VoucherDto>>

    @GET("api/v1/travel")
    suspend fun getTravel(@Query("destination") destination: String = ""): ApiResponse<TravelPageResponse>

    @GET("api/v1/travel/ecosystem")
    suspend fun getTravelEcosystem(
        @Query("destination") destination: String = "",
        @Query("keyword") keyword: String = ""
    ): ApiResponse<TravelEcosystemResponse>

    @GET("api/travel-posts/{id}")
    suspend fun getTravelPostDetail(@Path("id") id: Long): TravelPostDto

    @GET("api/v1/accommodations")
    suspend fun searchAccommodations(
        @Query("type") type: String? = null,
        @Query("keyword") keyword: String? = null,
        @Query("adults") adults: Int? = null,
        @Query("children") children: Int? = null,
        @Query("rooms") rooms: Int? = null
    ): ApiResponse<List<AccommodationSummary>>

    @GET("api/v1/accommodations/{id}")
    suspend fun getAccommodationDetail(
        @Path("id") id: Long,
        @Query("checkIn") checkIn: String? = null,
        @Query("checkOut") checkOut: String? = null
    ): ApiResponse<AccommodationDetail>

    @GET("api/voucher/check")
    suspend fun checkVoucher(
        @Query("code") code: String,
        @Query("roomId") roomId: Long,
        @Query("totalAmount") totalAmount: Long
    ): VoucherCheckResult

    @GET("api/voucher/options")
    suspend fun getBookingVoucherOptions(
        @Query("roomId") roomId: Long,
        @Query("totalAmount") totalAmount: Long
    ): BookingVoucherOptionsResponse

    @GET("api/voucher/check-stack")
    suspend fun checkStackedVouchers(
        @Query("roomId") roomId: Long,
        @Query("totalAmount") totalAmount: Long,
        @Query("partnerCode") partnerCode: String? = null,
        @Query("systemCode") systemCode: String? = null
    ): StackedVoucherCheckResult

    @GET("api/v1/bookings")
    suspend fun getMyBookings(
        @Query("includeTripStays") includeTripStays: Boolean = false
    ): ApiResponse<List<BookingSummary>>

    @GET("api/v1/bookings/{id}")
    suspend fun getBookingDetail(@Path("id") id: Long): ApiResponse<BookingSummary>

    @POST("api/v1/bookings/quote")
    suspend fun quoteBooking(@Body request: BookingQuoteRequest): ApiResponse<BookingQuoteResponse>

    @POST("api/v1/bookings")
    suspend fun createBooking(@Body request: CreateBookingRequest): ApiResponse<CreateBookingResponse>

    @POST("api/v1/bookings/{id}/cancel")
    suspend fun cancelBooking(@Path("id") id: Long): ApiResponse<BookingSummary>

    @POST("api/v1/bookings/{id}/rebook")
    suspend fun rebookBooking(@Path("id") id: Long): ApiResponse<RebookDraftDto>

    @POST("api/v1/bookings/{id}/review")
    suspend fun createReview(
        @Path("id") id: Long,
        @Body request: CreateReviewRequest
    ): ApiResponse<String>

    @GET("api/v1/payments/vnpay-url/{bookingId}")
    suspend fun getVnpayUrl(@Path("bookingId") bookingId: Long): ApiResponse<Map<String, String>>

    @GET("api/v1/payments/status/{vnpTxnRef}")
    suspend fun getPaymentStatus(
        @Path("vnpTxnRef") vnpTxnRef: String,
        @Query("queryGateway") queryGateway: Boolean = true
    ): ApiResponse<PaymentVerificationDto>

    @POST("api/v1/payments/{vnpTxnRef}/query-dr")
    suspend fun triggerQueryDr(
        @Path("vnpTxnRef") vnpTxnRef: String
    ): ApiResponse<PaymentVerificationDto>

    @POST("api/v1/payments/verify-return")
    suspend fun verifyVnpayReturn(
        @Body vnpParams: Map<String, String>
    ): ApiResponse<PaymentVerificationDto>

    @PUT("api/v1/profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): ApiResponse<UserSummary>

    @Multipart
    @POST("api/v1/profile/avatar")
    suspend fun uploadAvatar(@Part avatarFile: MultipartBody.Part): ApiResponse<UserSummary>

    @DELETE("api/v1/profile/avatar")
    suspend fun deleteAvatar(): ApiResponse<UserSummary>

    @GET("api/v1/profile/preferences")
    suspend fun getTravelPreferences(): ApiResponse<TravelPreferencesResponse>

    @PUT("api/v1/profile/preferences")
    suspend fun saveTravelPreferences(@Body request: UpdateTravelPreferencesRequest): ApiResponse<TravelPreferencesResponse>

    @DELETE("api/v1/profile/preferences")
    suspend fun clearTravelPreferences(): ApiResponse<TravelPreferencesResponse>

    @POST("api/v1/profile/change-password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): ApiResponse<AuthResponse>

    @GET("api/v1/profile/delete-eligibility")
    suspend fun getDeleteEligibility(): ApiResponse<DeleteAccountEligibilityDto>

    @POST("api/v1/profile/delete-account")
    suspend fun deleteAccount(@Body request: DeleteAccountRequest): ApiResponse<DeleteAccountResultDto>

    @POST("api/v1/contact")
    suspend fun submitContact(@Body request: ContactRequest): ApiResponse<String>

    @POST("api/chatbot/message")
    suspend fun chat(@Body request: ChatbotRequest): ChatbotResponse

    @GET("api/v1/navigation/destinations")
    suspend fun getArDestinations(
        @Query("keyword") keyword: String = ""
    ): ApiResponse<List<ArDestinationItemDto>>

    @POST("api/v1/navigation/walking-route")
    suspend fun computeWalkingRoute(
        @Body request: WalkingRouteRequest
    ): ApiResponse<WalkingRouteResponse>

    // ─── Tours, Categories & Multi-Stay Linking ──────────────────────────────────

    @GET("api/v1/tours/categories")
    suspend fun getTourCategories(): ApiResponse<List<TourCategoryDto>>

    @GET("api/v1/tours")
    suspend fun searchTours(
        @Query("keyword") keyword: String? = null,
        @Query("destinationId") destinationId: Long? = null,
        @Query("destination") destination: String? = null,
        @Query("tourType") tourType: String? = null,
        @Query("categoryId") categoryId: Long? = null,
        @Query("categoryCode") categoryCode: String? = null,
        @Query("departureDate") departureDate: String? = null,
        @Query("guests") guests: Int? = null,
        @Query("minPrice") minPrice: Double? = null,
        @Query("maxPrice") maxPrice: Double? = null,
        @Query("hasAccommodation") hasAccommodation: Boolean? = null,
        @Query("availableOnly") availableOnly: Boolean? = null,
        @Query("sortBy") sortBy: String? = null
    ): ApiResponse<List<TourSummaryDto>>

    @GET("api/v1/tours/{id}")
    suspend fun getTourDetail(@Path("id") id: Long): ApiResponse<TourDetailDto>

    @GET("api/v1/tours/{id}/departures")
    suspend fun getTourDepartures(
        @Path("id") id: Long,
        @Query("fromDate") fromDate: String? = null,
        @Query("guests") guests: Int? = null,
        @Query("availableOnly") availableOnly: Boolean = false
    ): ApiResponse<List<TourDepartureDto>>

    @GET("api/v1/tours/{id}/linked-accommodations")
    suspend fun getTourLinkedAccommodations(
        @Path("id") id: Long,
        @Query("departureId") departureId: Long? = null
    ): ApiResponse<TourStayOptionsResponse>

    @GET("api/v1/tours/{id}/reviews")
    suspend fun getTourReviews(@Path("id") id: Long): ApiResponse<List<TourReviewDto>>

    @GET("api/v1/accommodations/{id}/recommended-tours")
    suspend fun getRecommendedToursForAccommodation(
        @Path("id") id: Long
    ): ApiResponse<List<RecommendedTourSuggestionDto>>

    @GET("api/v1/bookings/{id}/suggested-day-tours")
    suspend fun getSuggestedDayToursForBooking(
        @Path("id") id: Long
    ): ApiResponse<SuggestedDayToursForBookingResponse>

    // ─── Unified TripOrders & Vouchers ───────────────────────────────────────────

    @GET("api/v1/trip-orders/vouchers")
    suspend fun getAvailableTripOrderVouchers(
        @Query("amount") amount: Double,
        @Query("orderType") orderType: String? = null
    ): ApiResponse<List<TripOrderVoucherOptionDto>>

    @POST("api/v1/trip-orders/quote")
    suspend fun quoteTripOrder(@Body req: TripOrderQuoteRequest): ApiResponse<TripOrderQuoteResponse>

    @POST("api/v1/trip-orders")
    suspend fun createTripOrder(@Body req: TripOrderCreateRequest): ApiResponse<TripOrderDetailDto>

    @GET("api/v1/trip-orders")
    suspend fun getMyTripOrders(): ApiResponse<List<TripOrderSummaryDto>>

    @GET("api/v1/trip-orders/{id}")
    suspend fun getTripOrderDetail(@Path("id") id: Long): ApiResponse<TripOrderDetailDto>

    @GET("api/v1/trip-orders/{id}/vnpay-url")
    suspend fun getTripOrderVnpayUrl(@Path("id") id: Long): ApiResponse<Map<String, String>>

    @POST("api/v1/trip-orders/{id}/cancel")
    suspend fun cancelTripOrder(@Path("id") id: Long): ApiResponse<TripOrderDetailDto>

    @POST("api/v1/trip-orders/{id}/review")
    suspend fun reviewTripOrder(
        @Path("id") id: Long,
        @Body req: CreateTourReviewRequest
    ): ApiResponse<TourReviewDto>
}
