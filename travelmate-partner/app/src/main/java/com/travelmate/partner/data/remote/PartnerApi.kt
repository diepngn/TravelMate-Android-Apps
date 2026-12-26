package com.travelmate.partner.data.remote

import com.travelmate.partner.data.model.*
import okhttp3.MultipartBody
import retrofit2.http.*

interface PartnerApi {

    // Auth
    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequest): ApiResponse<AuthResponse>

    @GET("api/v1/auth/google/config")
    suspend fun getGoogleAuthConfig(): ApiResponse<GoogleAuthConfigDto>

    @POST("api/v1/auth/google")
    suspend fun googleLogin(@Body request: GoogleLoginRequest): ApiResponse<AuthResponse>

    @POST("api/v1/auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): ApiResponse<Map<String, String>>

    @GET("api/v1/auth/me")
    suspend fun getMe(): ApiResponse<UserSummary>

    // Notifications
    @GET("api/notifications")
    suspend fun getNotifications(): List<NotificationDto>

    @GET("api/notifications/count")
    suspend fun getNotificationCount(): NotificationCountDto

    @POST("api/notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: Long): Map<String, Any>

    @POST("api/notifications/read-all")
    suspend fun markAllNotificationsRead(): Map<String, Any>

    // Dashboard
    @GET("api/v1/partner/dashboard")
    suspend fun getDashboard(): ApiResponse<PartnerDashboardDto>

    // Accommodations, Rooms, Amenities & Image Upload
    @GET("api/v1/partner/accommodations")
    suspend fun getAccommodations(): ApiResponse<List<PartnerAccommodationDto>>

    @GET("api/v1/partner/accommodations/{id}")
    suspend fun getAccommodationDetail(@Path("id") id: Long): ApiResponse<PartnerAccommodationDto>

    @POST("api/v1/partner/accommodations")
    suspend fun createAccommodation(@Body request: CreateAccommodationRequest): ApiResponse<PartnerAccommodationDto>

    @PUT("api/v1/partner/accommodations/{id}")
    suspend fun updateAccommodation(
        @Path("id") id: Long,
        @Body request: UpdateAccommodationRequest
    ): ApiResponse<PartnerAccommodationDto>

    @GET("api/v1/partner/amenities")
    suspend fun getAmenities(): ApiResponse<List<AmenityDto>>

    @GET("api/v1/partner/rooms")
    suspend fun getRooms(): ApiResponse<List<PartnerRoomDto>>

    @POST("api/v1/partner/accommodations/{id}/rooms")
    suspend fun createRoom(
        @Path("id") accommodationId: Long,
        @Body request: CreateRoomRequest
    ): ApiResponse<PartnerRoomDto>

    @PUT("api/v1/partner/rooms/{roomId}")
    suspend fun updateRoom(
        @Path("roomId") roomId: Long,
        @Body request: UpdateRoomRequest
    ): ApiResponse<PartnerRoomDto>

    @POST("api/v1/partner/rooms/{roomId}/toggle-selling")
    suspend fun toggleRoomSelling(@Path("roomId") roomId: Long): ApiResponse<PartnerRoomDto>

    @PUT("api/v1/partner/rooms/{roomId}/amenities")
    suspend fun updateRoomAmenities(
        @Path("roomId") roomId: Long,
        @Body request: UpdateAmenitiesRequest
    ): ApiResponse<PartnerRoomDto>

    @PUT("api/v1/partner/rooms/{roomId}/child-policy")
    suspend fun updateRoomChildPolicy(
        @Path("roomId") roomId: Long,
        @Body request: RoomChildPolicyRequest
    ): ApiResponse<PartnerRoomDto>

    @Multipart
    @POST("api/v1/partner/upload-image")
    suspend fun uploadImage(
        @Part file: MultipartBody.Part,
        @Query("type") type: String = "accommodations"
    ): ApiResponse<Map<String, String>>

    // Room status & Availability
    @GET("api/v1/partner/room-status")
    suspend fun getRoomStatus(): ApiResponse<List<PartnerRoomStatusDto>>

    @GET("api/v1/partner/availability")
    suspend fun checkAvailability(
        @Query("checkIn") checkIn: String,
        @Query("checkOut") checkOut: String
    ): ApiResponse<List<RoomAvailabilityDto>>

    // Bookings & Direct/Block operations
    @GET("api/v1/partner/linked-tours")
    suspend fun getLinkedTours(): ApiResponse<List<PartnerLinkedTourDto>>

    @GET("api/v1/partner/bookings")
    suspend fun getBookings(): ApiResponse<List<PartnerBookingDto>>

    @GET("api/v1/partner/bookings/{id}")
    suspend fun getBookingDetail(@Path("id") id: Long): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/bookings/{id}/confirm-hold")
    suspend fun confirmHold(@Path("id") id: Long): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/bookings/{id}/check-in")
    suspend fun checkIn(@Path("id") id: Long): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/bookings/{id}/check-in-with-confirm")
    suspend fun checkInWithConfirm(
        @Path("id") id: Long,
        @Body request: CheckInConfirmRequest
    ): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/bookings/{id}/confirm-remaining")
    suspend fun confirmRemaining(
        @Path("id") id: Long,
        @Body request: RemainingConfirmRequest
    ): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/bookings/{id}/check-out")
    suspend fun checkOut(@Path("id") id: Long): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/bookings/{id}/report-no-show")
    suspend fun reportNoShow(@Path("id") id: Long): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/bookings/{id}/cancel-hold")
    suspend fun cancelHold(@Path("id") id: Long): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/bookings/{id}/note")
    suspend fun addNote(
        @Path("id") id: Long,
        @Body request: BookingNoteRequest
    ): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/direct-booking")
    suspend fun createDirectBooking(@Body request: DirectBookingRequest): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/block-room")
    suspend fun blockRoom(@Body request: BlockRoomRequest): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/bookings/{id}/cancel-block")
    suspend fun cancelBlock(@Path("id") id: Long): ApiResponse<PartnerBookingDto>

    @POST("api/v1/partner/bookings/{id}/cancel-direct")
    suspend fun cancelDirectBooking(@Path("id") id: Long): ApiResponse<PartnerBookingDto>

    // Finance: Revenue, Settlements from Admin, Wallet
    @GET("api/v1/partner/revenue")
    suspend fun getRevenue(): ApiResponse<PartnerRevenueResponse>

    @GET("api/v1/partner/settlements")
    suspend fun getSettlements(): ApiResponse<PartnerSettlementsResponse>

    @GET("api/v1/partner/settlements/{id}")
    suspend fun getSettlementDetail(@Path("id") id: Long): ApiResponse<PartnerSettlementDetailResponse>

    @GET("api/v1/partner/wallet")
    suspend fun getWallet(): ApiResponse<PartnerWalletOverviewResponse>

    @PUT("api/v1/partner/wallet/bank")
    suspend fun updateBankInfo(@Body request: UpdateBankInfoRequest): ApiResponse<PartnerWalletOverviewResponse>

    @POST("api/v1/partner/wallet/withdrawals")
    suspend fun requestWithdrawal(@Body request: WithdrawalCreateRequest): ApiResponse<PartnerWithdrawalDto>

    // Vouchers, Reviews, Support, Profile
    @GET("api/v1/partner/vouchers")
    suspend fun getVouchers(): ApiResponse<PartnerVouchersResponse>

    @POST("api/v1/partner/vouchers/assign")
    suspend fun assignVoucher(@Body request: AssignVoucherRequest): ApiResponse<PartnerVoucherAssignmentDto>

    @DELETE("api/v1/partner/vouchers/assignments/{id}")
    suspend fun removeVoucherAssignment(@Path("id") id: Long): ApiResponse<Unit>

    @GET("api/v1/partner/reviews")
    suspend fun getReviews(): ApiResponse<PartnerReviewsResponse>

    @GET("api/v1/partner/support")
    suspend fun getSupportTickets(): ApiResponse<List<PartnerSupportTicketDto>>

    @POST("api/v1/partner/support")
    suspend fun createSupportTicket(@Body request: CreateSupportTicketRequest): ApiResponse<PartnerSupportTicketDto>

    @GET("api/v1/partner/profile")
    suspend fun getProfile(): ApiResponse<PartnerProfileDto>

    @PUT("api/v1/partner/profile")
    suspend fun updateProfile(@Body request: UpdatePartnerProfileRequest): ApiResponse<PartnerProfileDto>
}
