package com.travelmate.android.data.remote

import com.travelmate.android.data.model.AccommodationDetail
import com.travelmate.android.data.model.AccommodationSummary
import com.travelmate.android.data.model.ApiResponse
import com.travelmate.android.data.model.ArDestinationItemDto
import com.travelmate.android.data.model.AuthResponse
import com.travelmate.android.data.model.BookingSummary
import com.travelmate.android.data.model.BookingVoucherOptionsResponse
import com.travelmate.android.data.model.ChatbotRequest
import com.travelmate.android.data.model.ChatbotResponse
import com.travelmate.android.data.model.ContactRequest
import com.travelmate.android.data.model.CreateBookingRequest
import com.travelmate.android.data.model.CreateBookingResponse
import com.travelmate.android.data.model.CreateReviewRequest
import com.travelmate.android.data.model.ForgotPasswordRequest
import com.travelmate.android.data.model.HomeResponse
import com.travelmate.android.data.model.LoginRequest
import com.travelmate.android.data.model.RegisterRequest
import com.travelmate.android.data.model.StackedVoucherCheckResult
import com.travelmate.android.data.model.TravelPageResponse
import com.travelmate.android.data.model.UpdateProfileRequest
import com.travelmate.android.data.model.UserSummary
import com.travelmate.android.data.model.VoucherCheckResult
import com.travelmate.android.data.model.VoucherDto
import com.travelmate.android.data.model.WalkingRouteRequest
import com.travelmate.android.data.model.WalkingRouteResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface TravelMateApi {

    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequest): ApiResponse<AuthResponse>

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

    @GET("api/v1/accommodations")
    suspend fun searchAccommodations(
        @Query("type") type: String? = null,
        @Query("keyword") keyword: String? = null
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
    suspend fun getMyBookings(): ApiResponse<List<BookingSummary>>

    @POST("api/v1/bookings")
    suspend fun createBooking(@Body request: CreateBookingRequest): ApiResponse<CreateBookingResponse>

    @POST("api/v1/bookings/{id}/cancel")
    suspend fun cancelBooking(@Path("id") id: Long): ApiResponse<BookingSummary>

    @POST("api/v1/bookings/{id}/review")
    suspend fun createReview(
        @Path("id") id: Long,
        @Body request: CreateReviewRequest
    ): ApiResponse<String>

    @GET("api/v1/payments/vnpay-url/{bookingId}")
    suspend fun getVnpayUrl(@Path("bookingId") bookingId: Long): ApiResponse<Map<String, String>>

    @PUT("api/v1/profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): ApiResponse<UserSummary>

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
}
