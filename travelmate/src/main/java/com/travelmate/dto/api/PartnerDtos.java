package com.travelmate.dto.api;

import com.travelmate.dto.PartnerRevenueSummaryDto;
import com.travelmate.dto.RevenueItemDto;
import com.travelmate.dto.SettlementDetailItemDto;
import com.travelmate.dto.api.TravelDtos.AmenityDto;
import com.travelmate.dto.api.TravelDtos.RoomImageDto;
import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Booking;
import com.travelmate.entity.PartnerSettlement;
import com.travelmate.entity.PartnerWallet;
import com.travelmate.entity.PartnerWalletTransaction;
import com.travelmate.entity.PartnerWithdrawalRequest;
import com.travelmate.entity.Review;
import com.travelmate.entity.Room;
import com.travelmate.entity.RoomChildAgeRule;
import com.travelmate.entity.RoomImage;
import com.travelmate.entity.RoomVoucherAssignment;
import com.travelmate.entity.SupportTicket;
import com.travelmate.entity.User;
import com.travelmate.entity.Voucher;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.service.AvailabilityService.RoomStatusDto;
import com.travelmate.service.pricing.PricingDtos.RoomChildPolicyDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class PartnerDtos {

    private PartnerDtos() {
    }

    // ─── Dashboard ─────────────────────────────────────────────────────────────

    public record PartnerDashboardDto(
            String partnerName,
            String partnerPropertyType,
            long totalBookings,
            long pendingConfirmCount,
            long confirmedCount,
            long completedCount,
            long noShowCount,
            long onlineBookingCount,
            long directBookingCount,
            long blockCount,
            long checkinTodayCount,
            long checkoutTodayCount,
            long depositPendingCollectCount,
            long totalAccom,
            long approvedAccom,
            long pendingAccom,
            long rejectedAccom,
            BigDecimal monthlyRevenue,
            long pendingSettlementCount,
            BigDecimal pendingSettlementAmount,
            BigDecimal availableWalletBalance,
            BigDecimal pendingWithdrawalAmount,
            BigDecimal totalEarnedAmount,
            int dashTotalRooms,
            int dashFreeRooms,
            int dashCheckedIn,
            int dashHeldOnline,
            int dashBlocked,
            List<PartnerBookingDto> recentBookings
    ) {
    }

    // ─── Accommodations & Rooms ────────────────────────────────────────────────

    public record PartnerRoomDto(
            Long id,
            Long accommodationId,
            String accommodationName,
            String roomCode,
            String roomName,
            String bedType,
            Integer capacity,
            BigDecimal pricePerNight,
            Integer availableQuantity,
            boolean availableForBooking,
            String approvalStatus,
            String roomCategory,
            BigDecimal commissionRateOverride,
            BigDecimal effectiveCommissionPercent,
            String imageUrl,
            String description,
            List<AmenityDto> amenities,
            List<RoomImageDto> images,
            Integer totalQuantity,
            RoomChildPolicyDto childPolicy
    ) {
        public PartnerRoomDto(
                Long id,
                Long accommodationId,
                String accommodationName,
                String roomCode,
                String roomName,
                String bedType,
                Integer capacity,
                BigDecimal pricePerNight,
                Integer availableQuantity,
                boolean availableForBooking,
                String approvalStatus,
                String roomCategory,
                BigDecimal commissionRateOverride,
                BigDecimal effectiveCommissionPercent,
                String imageUrl,
                String description,
                List<AmenityDto> amenities,
                List<RoomImageDto> images
        ) {
            this(id, accommodationId, accommodationName, roomCode, roomName, bedType, capacity,
                    pricePerNight, availableQuantity, availableForBooking, approvalStatus, roomCategory,
                    commissionRateOverride, effectiveCommissionPercent, imageUrl, description,
                    amenities, images, availableQuantity, null);
        }

        public PartnerRoomDto(
                Long id,
                Long accommodationId,
                String accommodationName,
                String roomCode,
                String roomName,
                String bedType,
                Integer capacity,
                BigDecimal pricePerNight,
                Integer availableQuantity,
                boolean availableForBooking,
                String approvalStatus,
                String roomCategory,
                BigDecimal commissionRateOverride,
                BigDecimal effectiveCommissionPercent,
                String imageUrl,
                String description,
                List<AmenityDto> amenities,
                List<RoomImageDto> images,
                Integer totalQuantity
        ) {
            this(id, accommodationId, accommodationName, roomCode, roomName, bedType, capacity,
                    pricePerNight, availableQuantity, availableForBooking, approvalStatus, roomCategory,
                    commissionRateOverride, effectiveCommissionPercent, imageUrl, description,
                    amenities, images, totalQuantity, null);
        }

        public static PartnerRoomDto from(Room room,
                                          List<RoomImage> roomImages,
                                          BigDecimal effectiveRateDecimal) {
            return from(room, roomImages, effectiveRateDecimal, room.getAvailableQuantity());
        }

        public static PartnerRoomDto from(Room room,
                                          List<RoomImage> roomImages,
                                          BigDecimal effectiveRateDecimal,
                                          Integer totalQuantity) {
            List<RoomChildAgeRule> rules = org.hibernate.Hibernate.isInitialized(room.getChildAgeRules())
                    ? room.getChildAgeRules()
                    : List.of();
            return from(room, roomImages, effectiveRateDecimal, totalQuantity, rules);
        }

        public static PartnerRoomDto from(Room room,
                                          List<RoomImage> roomImages,
                                          BigDecimal effectiveRateDecimal,
                                          Integer totalQuantity,
                                          List<RoomChildAgeRule> childAgeRules) {
            List<AmenityDto> amenityDtos = room.getAmenities() != null
                    ? room.getAmenities().stream().map(AmenityDto::from).toList()
                    : List.of();
            List<RoomImageDto> imageDtos = roomImages != null
                    ? roomImages.stream().map(RoomImageDto::from).toList()
                    : List.of();
            BigDecimal percent = effectiveRateDecimal != null
                    ? effectiveRateDecimal.multiply(BigDecimal.valueOf(100))
                    : null;
            return new PartnerRoomDto(
                    room.getId(),
                    room.getAccommodation() != null ? room.getAccommodation().getId() : null,
                    room.getAccommodation() != null ? room.getAccommodation().getName() : null,
                    room.getRoomCode(),
                    room.getRoomName(),
                    room.getBedType(),
                    room.getCapacity(),
                    room.getPricePerNight(),
                    room.getAvailableQuantity(),
                    Boolean.TRUE.equals(room.getAvailableForBooking()),
                    room.getApprovalStatus() != null ? room.getApprovalStatus().name() : "PENDING",
                    room.getRoomCategory() != null ? room.getRoomCategory().name() : "STANDARD",
                    room.getCommissionRateOverride(),
                    percent,
                    room.getImageUrl(),
                    room.getDescription(),
                    amenityDtos,
                    imageDtos,
                    totalQuantity,
                    RoomChildPolicyDto.from(room, childAgeRules)
            );
        }
    }

    public record PartnerAccommodationDto(
            Long id,
            String name,
            String address,
            String city,
            String description,
            String propertyType,
            String approvalStatus,
            String thumbnailUrl,
            Double rating,
            Integer reviewCount,
            Double minPrice,
            long roomCount,
            long approvedRoomCount,
            long pendingRoomCount,
            LocalDateTime createdAt,
            List<PartnerRoomDto> rooms,
            Double latitude,
            Double longitude,
            Double entranceLatitude,
            Double entranceLongitude,
            boolean coordinateVerified
    ) {
        public PartnerAccommodationDto(
                Long id,
                String name,
                String address,
                String city,
                String description,
                String propertyType,
                String approvalStatus,
                String thumbnailUrl,
                Double rating,
                Integer reviewCount,
                Double minPrice,
                long roomCount,
                long approvedRoomCount,
                long pendingRoomCount,
                LocalDateTime createdAt,
                List<PartnerRoomDto> rooms
        ) {
            this(id, name, address, city, description, propertyType, approvalStatus,
                    thumbnailUrl, rating, reviewCount, minPrice, roomCount, approvedRoomCount,
                    pendingRoomCount, createdAt, rooms, null, null, null, null, false);
        }

        public static PartnerAccommodationDto from(Accommodation acc,
                                                   List<PartnerRoomDto> roomDtos) {
            List<Room> rawRooms = acc.getRooms();
            long totalRooms = rawRooms != null ? rawRooms.size() : 0L;
            long approved = rawRooms != null
                    ? rawRooms.stream()
                    .filter(r -> r.getApprovalStatus() == ApprovalStatus.APPROVED)
                    .filter(r -> Boolean.TRUE.equals(r.getAvailableForBooking()))
                    .count()
                    : 0L;
            long pending = rawRooms != null
                    ? rawRooms.stream().filter(r -> r.getApprovalStatus() == ApprovalStatus.PENDING).count()
                    : 0L;
            return new PartnerAccommodationDto(
                    acc.getId(),
                    acc.getName(),
                    acc.getAddress(),
                    acc.getCity(),
                    acc.getDescription(),
                    acc.getPropertyType() != null ? acc.getPropertyType().name() : null,
                    acc.getApprovalStatus() != null ? acc.getApprovalStatus().name() : "PENDING",
                    acc.getThumbnailUrl(),
                    acc.getRating(),
                    acc.getReviewCount(),
                    acc.getMinPrice(),
                    totalRooms,
                    approved,
                    pending,
                    acc.getCreatedAt(),
                    roomDtos,
                    acc.getLatitude(),
                    acc.getLongitude(),
                    acc.getEntranceLatitude(),
                    acc.getEntranceLongitude(),
                    acc.hasUsableCoordinates()
            );
        }
    }

    public record UpdateCoordinatesRequest(
            Double latitude,
            Double longitude,
            Double entranceLatitude,
            Double entranceLongitude,
            Boolean verified
    ) {
    }

    public record CreateAccommodationRequest(
            @NotBlank(message = "Tên cơ sở lưu trú không được để trống")
            String name,
            String address,
            @NotBlank(message = "Thành phố không được để trống")
            String city,
            String description,
            String thumbnailUrl,
            String propertyType
    ) {
    }

    public record UpdateAccommodationRequest(
            @NotBlank(message = "Tên cơ sở lưu trú không được để trống")
            String name,
            String address,
            @NotBlank(message = "Thành phố không được để trống")
            String city,
            String description,
            String thumbnailUrl
    ) {
    }

    public record RoomChildAgeRuleInput(
            @NotNull(message = "Thiếu tuổi bắt đầu")
            @Min(value = 0, message = "Tuổi bắt đầu từ 0")
            @Max(value = 17, message = "Tuổi bắt đầu tối đa 17")
            Integer minAgeInclusive,
            @Min(value = 1, message = "Tuổi kết thúc tối thiểu 1")
            @Max(value = 18, message = "Tuổi kết thúc tối đa 18")
            Integer maxAgeExclusive,
            @NotBlank(message = "Thiếu hình thức tính phí")
            String pricingType,
            BigDecimal feeValue,
            String chargeUnit,
            String beddingCondition,
            Boolean countsTowardFreeQuota
    ) {
    }

    public record CreateRoomRequest(
            @NotBlank(message = "Mã phòng/căn không được để trống")
            String roomCode,
            @NotBlank(message = "Tên phòng/căn không được để trống")
            String roomName,
            String bedType,
            @NotNull(message = "Vui lòng nhập sức chứa")
            @Min(value = 1, message = "Sức chứa phải từ 1 người")
            Integer capacity,
            @NotNull(message = "Vui lòng nhập giá mỗi đêm")
            @DecimalMin(value = "1000", message = "Giá mỗi đêm phải từ 1.000đ")
            BigDecimal pricePerNight,
            @NotNull(message = "Vui lòng nhập số lượng")
            @Min(value = 1, message = "Số lượng tối thiểu là 1")
            Integer availableQuantity,
            String imageUrl,
            String description,
            String roomCategory,
            BigDecimal commissionRateOverride,
            List<Long> amenityIds,
            Integer includedAdults,
            Integer includedChildren,
            Integer maxAdults,
            Integer maxChildren,
            Integer maxOccupancy,
            BigDecimal extraAdultFee,
            Integer maxFreeChildren,
            Integer freeChildMaxAge,
            Integer adultAgeThreshold,
            String childPolicyMode,
            BigDecimal childFeeValue,
            Boolean extraBedAvailable,
            BigDecimal extraBedFee,
            Boolean childPolicyConfigured,
            @Valid List<RoomChildAgeRuleInput> ageRules
    ) {
        public CreateRoomRequest(
                String roomCode,
                String roomName,
                String bedType,
                Integer capacity,
                BigDecimal pricePerNight,
                Integer availableQuantity,
                String imageUrl,
                String description,
                String roomCategory,
                BigDecimal commissionRateOverride,
                List<Long> amenityIds
        ) {
            this(roomCode, roomName, bedType, capacity, pricePerNight, availableQuantity,
                    imageUrl, description, roomCategory, commissionRateOverride, amenityIds,
                    null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        }
    }

    public record UpdateRoomRequest(
            @NotBlank(message = "Tên phòng/căn không được để trống")
            String roomName,
            String bedType,
            @NotNull(message = "Vui lòng nhập sức chứa")
            @Min(value = 1, message = "Sức chứa phải từ 1 người")
            Integer capacity,
            @NotNull(message = "Vui lòng nhập giá mỗi đêm")
            @DecimalMin(value = "1000", message = "Giá mỗi đêm phải từ 1.000đ")
            BigDecimal pricePerNight,
            @NotNull(message = "Vui lòng nhập số lượng")
            @Min(value = 0, message = "Số lượng không hợp lệ")
            Integer availableQuantity,
            String roomCategory,
            String description,
            String imageUrl,
            Integer includedAdults,
            Integer includedChildren,
            Integer maxAdults,
            Integer maxChildren,
            Integer maxOccupancy,
            BigDecimal extraAdultFee,
            Integer maxFreeChildren,
            Integer freeChildMaxAge,
            Integer adultAgeThreshold,
            String childPolicyMode,
            BigDecimal childFeeValue,
            Boolean extraBedAvailable,
            BigDecimal extraBedFee,
            Boolean childPolicyConfigured,
            @Valid List<RoomChildAgeRuleInput> ageRules
    ) {
        public UpdateRoomRequest(
                String roomName,
                String bedType,
                Integer capacity,
                BigDecimal pricePerNight,
                Integer availableQuantity,
                String roomCategory,
                String description,
                String imageUrl
        ) {
            this(roomName, bedType, capacity, pricePerNight, availableQuantity, roomCategory, description, imageUrl,
                    null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        }
    }

    public record UpdateAmenitiesRequest(List<Long> amenityIds) {
    }

    public record RoomChildPolicyRequest(
            Integer includedAdults,
            Integer includedChildren,
            Integer maxAdults,
            Integer maxChildren,
            Integer maxOccupancy,
            BigDecimal extraAdultFee,
            Integer maxFreeChildren,
            Integer freeChildMaxAge,
            Integer adultAgeThreshold,
            String childPolicyMode,
            BigDecimal childFeeValue,
            Boolean extraBedAvailable,
            BigDecimal extraBedFee,
            Boolean childPolicyConfigured,
            @Valid List<RoomChildAgeRuleInput> ageRules
    ) {
    }

    public record PartnerRoomStatusDto(
            Long roomId,
            String roomCode,
            String roomName,
            Long accommodationId,
            String accommodationName,
            String propertyType,
            int platformQuantity,
            int heldOnline,
            int checkedIn,
            int directOccupied,
            int blocked,
            int freeToday,
            boolean availableForBooking,
            BigDecimal pricePerNight,
            String statusLabel
    ) {
        public static PartnerRoomStatusDto from(RoomStatusDto s) {
            return new PartnerRoomStatusDto(
                    s.roomId,
                    s.roomCode,
                    s.roomName,
                    s.accommodationId,
                    s.accommodationName,
                    s.propertyType,
                    s.platformQuantity,
                    s.heldOnline,
                    s.checkedIn,
                    s.directOccupied,
                    s.blocked,
                    s.freeToday,
                    s.availableForBooking,
                    s.pricePerNight,
                    s.getStatusLabel()
            );
        }
    }

    // ─── Bookings & Direct/Block ───────────────────────────────────────────────

    public record PartnerBookingDto(
            Long id,
            String bookingCode,
            Long accommodationId,
            String accommodationName,
            Long roomId,
            String roomCode,
            String roomName,
            String customerName,
            String customerPhone,
            String customerEmail,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            Integer children,
            Integer roomQuantity,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            BigDecimal discountAmount,
            String voucherCode,
            String voucherCostBearer,
            String paymentOption,
            String bookingStatus,
            String paymentStatus,
            String partnerStatus,
            String bookingSource,
            String bookingSourceLabel,
            Long tripOrderId,
            String tripCode,
            Long tourStaySegmentId,
            String tourStaySegmentTitle,
            String remainingPaymentStatus,
            String remainingPaymentNote,
            String note,
            String blockReason,
            BigDecimal commissionAmountSnapshot,
            BigDecimal partnerVoucherAmountSnapshot,
            BigDecimal partnerPayoutSnapshot,
            BigDecimal onsiteAmountSnapshot,
            LocalDateTime createdAt,
            String tourCode,
            String tourName,
            LocalDate tourDepartureDate,
            String tourDepartureTime,
            boolean stayIncludedInTourPrice,
            boolean paidInTripOrder,
            Integer infants,
            List<Integer> childrenAges,
            Integer requestedExtraBeds,
            String pricingPolicySummarySnapshot
    ) {
        public PartnerBookingDto(
                Long id,
                String bookingCode,
                Long accommodationId,
                String accommodationName,
                Long roomId,
                String roomCode,
                String roomName,
                String customerName,
                String customerPhone,
                String customerEmail,
                LocalDate checkIn,
                LocalDate checkOut,
                Integer adults,
                Integer children,
                Integer roomQuantity,
                BigDecimal totalAmount,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                BigDecimal discountAmount,
                String voucherCode,
                String voucherCostBearer,
                String paymentOption,
                String bookingStatus,
                String paymentStatus,
                String partnerStatus,
                String bookingSource,
                String bookingSourceLabel,
                Long tripOrderId,
                String tripCode,
                Long tourStaySegmentId,
                String tourStaySegmentTitle,
                String remainingPaymentStatus,
                String remainingPaymentNote,
                String note,
                String blockReason,
                BigDecimal commissionAmountSnapshot,
                BigDecimal partnerVoucherAmountSnapshot,
                BigDecimal partnerPayoutSnapshot,
                BigDecimal onsiteAmountSnapshot,
                LocalDateTime createdAt
        ) {
            this(id, bookingCode, accommodationId, accommodationName, roomId, roomCode, roomName,
                    customerName, customerPhone, customerEmail, checkIn, checkOut, adults, children,
                    roomQuantity, totalAmount, paidAmount, remainingAmount, discountAmount, voucherCode,
                    voucherCostBearer, paymentOption, bookingStatus, paymentStatus, partnerStatus,
                    bookingSource, bookingSourceLabel, tripOrderId, tripCode, tourStaySegmentId,
                    tourStaySegmentTitle, remainingPaymentStatus, remainingPaymentNote, note, blockReason,
                    commissionAmountSnapshot, partnerVoucherAmountSnapshot, partnerPayoutSnapshot,
                    onsiteAmountSnapshot, createdAt, null, null, null, null, false, false,
                    0, List.of(), 0, null);
        }

        public PartnerBookingDto(
                Long id,
                String bookingCode,
                Long accommodationId,
                String accommodationName,
                Long roomId,
                String roomCode,
                String roomName,
                String customerName,
                String customerPhone,
                String customerEmail,
                LocalDate checkIn,
                LocalDate checkOut,
                Integer adults,
                Integer children,
                Integer roomQuantity,
                BigDecimal totalAmount,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                BigDecimal discountAmount,
                String voucherCode,
                String voucherCostBearer,
                String paymentOption,
                String bookingStatus,
                String paymentStatus,
                String partnerStatus,
                String bookingSource,
                String bookingSourceLabel,
                Long tripOrderId,
                String tripCode,
                Long tourStaySegmentId,
                String tourStaySegmentTitle,
                String remainingPaymentStatus,
                String remainingPaymentNote,
                String note,
                String blockReason,
                BigDecimal commissionAmountSnapshot,
                BigDecimal partnerVoucherAmountSnapshot,
                BigDecimal partnerPayoutSnapshot,
                BigDecimal onsiteAmountSnapshot,
                LocalDateTime createdAt,
                String tourCode,
                String tourName,
                LocalDate tourDepartureDate,
                String tourDepartureTime,
                boolean stayIncludedInTourPrice,
                boolean paidInTripOrder
        ) {
            this(id, bookingCode, accommodationId, accommodationName, roomId, roomCode, roomName,
                    customerName, customerPhone, customerEmail, checkIn, checkOut, adults, children,
                    roomQuantity, totalAmount, paidAmount, remainingAmount, discountAmount, voucherCode,
                    voucherCostBearer, paymentOption, bookingStatus, paymentStatus, partnerStatus,
                    bookingSource, bookingSourceLabel, tripOrderId, tripCode, tourStaySegmentId,
                    tourStaySegmentTitle, remainingPaymentStatus, remainingPaymentNote, note, blockReason,
                    commissionAmountSnapshot, partnerVoucherAmountSnapshot, partnerPayoutSnapshot,
                    onsiteAmountSnapshot, createdAt, tourCode, tourName, tourDepartureDate,
                    tourDepartureTime, stayIncludedInTourPrice, paidInTripOrder,
                    0, List.of(), 0, null);
        }

        public static PartnerBookingDto from(Booking b) {
            String src = b.getBookingSource() != null ? b.getBookingSource().name() : "ONLINE";
            String srcLabel = switch (src) {
                case "TOUR" -> "Tour TravelMate";
                case "COMBO" -> "Combo Tour & Lưu trú";
                case "DIRECT" -> "Khách đặt trực tiếp";
                case "MANUAL_BLOCK" -> "Chặn phòng nội bộ";
                default -> "Đặt phòng Online";
            };
            String tourCode = null;
            String tourName = null;
            LocalDate tourDepartureDate = null;
            String tourDepartureTime = null;
            if (b.getTripOrder() != null && org.hibernate.Hibernate.isInitialized(b.getTripOrder().getTourBookings())) {
                var tbs = b.getTripOrder().getTourBookings();
                if (tbs != null && !tbs.isEmpty()) {
                    var primaryTb = tbs.get(0);
                    tourCode = primaryTb.getTourCodeSnapshot() != null
                            ? primaryTb.getTourCodeSnapshot()
                            : (primaryTb.getTour() != null && org.hibernate.Hibernate.isInitialized(primaryTb.getTour())
                                    ? primaryTb.getTour().getTourCode() : null);
                    tourName = primaryTb.getTourNameSnapshot() != null
                            ? primaryTb.getTourNameSnapshot()
                            : (primaryTb.getTour() != null && org.hibernate.Hibernate.isInitialized(primaryTb.getTour())
                                    ? primaryTb.getTour().getName() : null);
                    tourDepartureDate = primaryTb.getDepartureDate();
                    tourDepartureTime = primaryTb.getDepartureTimeSnapshot();
                }
            }
            boolean includedInTour = Boolean.TRUE.equals(b.getStayIncludedInTourPrice());
            boolean paidViaTripOrder = b.getTripOrder() != null
                    && b.getPaymentStatus() == com.travelmate.entity.enums.PaymentStatus.APPROVED
                    && (b.getPaymentOption() == com.travelmate.entity.enums.PaymentOption.FULL_PAYMENT || includedInTour);

            String segTitle = b.getStaySegmentTitleSnapshot();
            if (segTitle == null && b.getTourStaySegment() != null && org.hibernate.Hibernate.isInitialized(b.getTourStaySegment())) {
                segTitle = b.getTourStaySegment().getTitle();
            }

            return new PartnerBookingDto(
                    b.getId(),
                    b.getBookingCode(),
                    b.getAccommodation() != null ? b.getAccommodation().getId() : null,
                    b.getAccommodation() != null ? b.getAccommodation().getName() : null,
                    b.getRoom() != null ? b.getRoom().getId() : null,
                    b.getRoom() != null ? b.getRoom().getRoomCode() : null,
                    b.getRoom() != null ? b.getRoom().getRoomName() : null,
                    b.getCustomerName(),
                    b.getCustomerPhone(),
                    b.getCustomerEmail(),
                    b.getCheckIn(),
                    b.getCheckOut(),
                    b.getAdults(),
                    b.getChildren(),
                    b.getRoomQuantity(),
                    b.getTotalAmount(),
                    b.getPaidAmount(),
                    b.getRemainingAmount(),
                    b.getDiscountAmount(),
                    b.getVoucherCode(),
                    b.getVoucherCostBearer() != null ? b.getVoucherCostBearer().name() : null,
                    b.getPaymentOption() != null ? b.getPaymentOption().name() : null,
                    b.getBookingStatus() != null ? b.getBookingStatus().name() : null,
                    b.getPaymentStatus() != null ? b.getPaymentStatus().name() : null,
                    b.getPartnerStatus() != null ? b.getPartnerStatus().name() : null,
                    src,
                    srcLabel,
                    b.getTripOrder() != null ? b.getTripOrder().getId() : null,
                    b.getTripOrder() != null ? b.getTripOrder().getTripCode() : null,
                    b.getTourStaySegment() != null ? b.getTourStaySegment().getId() : null,
                    segTitle,
                    b.getRemainingPaymentStatus() != null ? b.getRemainingPaymentStatus().name() : null,
                    b.getRemainingPaymentNote(),
                    b.getNote(),
                    b.getBlockReason(),
                    b.getCommissionAmountSnapshot(),
                    b.getPartnerVoucherAmountSnapshot(),
                    b.getPartnerPayoutSnapshot(),
                    b.getOnsiteAmountSnapshot(),
                    b.getCreatedAt(),
                    tourCode,
                    tourName,
                    tourDepartureDate,
                    tourDepartureTime,
                    includedInTour,
                    paidViaTripOrder,
                    b.getInfants() != null ? b.getInfants() : 0,
                    com.travelmate.service.pricing.PricingDtos.parseAgesJson(b.getChildrenAgesJson()),
                    b.getRequestedExtraBeds() != null ? b.getRequestedExtraBeds() : 0,
                    b.getPricingPolicySummarySnapshot()
            );
        }
    }

    public record PartnerLinkedTourDto(
            Long linkId,
            Long tourId,
            String tourCode,
            String tourName,
            String tourType,
            String tourTypeLabel,
            Long segmentId,
            String segmentTitle,
            Long accommodationId,
            String accommodationName,
            String packageRole,
            BigDecimal comboDiscountPercent,
            boolean recommended,
            boolean active,
            long openDeparturesCount,
            long confirmedStayBookingsCount
    ) {
    }

    public record CheckInConfirmRequest(boolean remainingConfirmed, String remainingNote) {
    }

    public record RemainingConfirmRequest(String paymentNote) {
    }

    public record BookingNoteRequest(@NotBlank(message = "Ghi chú không được để trống") String note) {
    }

    public record DirectBookingRequest(
            @NotNull(message = "Thiếu cơ sở lưu trú") Long accommodationId,
            @NotNull(message = "Thiếu phòng/căn") Long roomId,
            @NotNull(message = "Thiếu ngày nhận") LocalDate checkIn,
            @NotNull(message = "Thiếu ngày trả") LocalDate checkOut,
            int adults,
            int children,
            @Min(value = 1, message = "Số lượng tối thiểu là 1") int roomQuantity,
            String customerName,
            String customerPhone,
            String customerEmail,
            String note,
            List<Integer> childrenAges,
            Integer extraBedCount
    ) {
        public DirectBookingRequest(
                Long accommodationId,
                Long roomId,
                LocalDate checkIn,
                LocalDate checkOut,
                int adults,
                int children,
                int roomQuantity,
                String customerName,
                String customerPhone,
                String customerEmail,
                String note
        ) {
            this(accommodationId, roomId, checkIn, checkOut, adults, children, roomQuantity,
                    customerName, customerPhone, customerEmail, note, null, 0);
        }
    }

    public record BlockRoomRequest(
            @NotNull(message = "Thiếu cơ sở lưu trú") Long accommodationId,
            @NotNull(message = "Thiếu phòng/căn") Long roomId,
            @NotNull(message = "Thiếu ngày bắt đầu") LocalDate checkIn,
            @NotNull(message = "Thiếu ngày kết thúc") LocalDate checkOut,
            @Min(value = 1, message = "Số lượng tối thiểu là 1") int roomQuantity,
            String blockReason
    ) {
    }

    // ─── Finance: Revenue, Settlements, Wallet ─────────────────────────────────

    public record PartnerRevenueResponse(
            PartnerRevenueSummaryDto summary,
            List<RevenueItemDto> items
    ) {
    }

    public record PartnerSettlementDto(
            Long id,
            LocalDate periodStart,
            LocalDate periodEnd,
            BigDecimal grossAmount,
            BigDecimal commissionAmount,
            BigDecimal voucherDeductionAmount,
            BigDecimal payoutAmount,
            LocalDate scheduledPayoutDate,
            String settlementStatus,
            LocalDateTime settlementDate,
            String note,
            LocalDateTime createdAt
    ) {
        public static PartnerSettlementDto from(PartnerSettlement s) {
            return new PartnerSettlementDto(
                    s.getId(),
                    s.getPeriodStart(),
                    s.getPeriodEnd(),
                    s.getGrossAmount(),
                    s.getCommissionAmount(),
                    s.getVoucherDeductionAmount(),
                    s.getPayoutAmount(),
                    s.getScheduledPayoutDate(),
                    s.getSettlementStatus() != null ? s.getSettlementStatus().name() : "PENDING",
                    s.getSettlementDate(),
                    s.getNote(),
                    s.getCreatedAt()
            );
        }
    }

    public record PartnerSettlementsResponse(
            long pendingCount,
            long paidCount,
            BigDecimal totalPending,
            BigDecimal totalPaid,
            List<PartnerSettlementDto> settlements
    ) {
    }

    public record PartnerSettlementDetailResponse(
            PartnerSettlementDto settlement,
            List<SettlementDetailItemDto> breakdown,
            Map<String, BigDecimal> totals
    ) {
    }

    public record PartnerWalletTxDto(
            Long id,
            String transactionCode,
            String transactionType,
            String direction,
            BigDecimal amount,
            BigDecimal balanceBefore,
            BigDecimal balanceAfter,
            String description,
            LocalDateTime createdAt
    ) {
        public static PartnerWalletTxDto from(PartnerWalletTransaction tx) {
            return new PartnerWalletTxDto(
                    tx.getId(),
                    tx.getTransactionCode(),
                    tx.getTransactionType() != null ? tx.getTransactionType().name() : null,
                    tx.getDirection() != null ? tx.getDirection().name() : null,
                    tx.getAmount(),
                    tx.getBalanceBefore(),
                    tx.getBalanceAfter(),
                    tx.getDescription(),
                    tx.getCreatedAt()
            );
        }
    }

    public record PartnerWithdrawalDto(
            Long id,
            String requestCode,
            BigDecimal amount,
            String bankName,
            String bankAccountNumber,
            String maskedBankAccountNumber,
            String bankAccountHolder,
            String bankBranch,
            String withdrawalStatus,
            LocalDateTime requestedAt,
            LocalDateTime processedAt,
            String adminNote
    ) {
        public static PartnerWithdrawalDto from(PartnerWithdrawalRequest w) {
            return new PartnerWithdrawalDto(
                    w.getId(),
                    w.getRequestCode(),
                    w.getAmount(),
                    w.getBankName(),
                    w.getBankAccountNumber(),
                    w.getMaskedBankAccountNumber(),
                    w.getBankAccountHolder(),
                    w.getBankBranch(),
                    w.getWithdrawalStatus() != null ? w.getWithdrawalStatus().name() : "PENDING",
                    w.getRequestedAt(),
                    w.getProcessedAt(),
                    w.getAdminNote()
            );
        }
    }

    public record PartnerWalletOverviewResponse(
            BigDecimal availableBalance,
            BigDecimal pendingWithdrawalAmount,
            BigDecimal totalEarnedAmount,
            BigDecimal totalWithdrawnAmount,
            boolean hasBankInfo,
            String bankName,
            String bankAccountNumber,
            String maskedBankAccountNumber,
            String bankAccountHolder,
            String bankBranch,
            List<PartnerWalletTxDto> transactions,
            List<PartnerWithdrawalDto> withdrawals
    ) {
        public static PartnerWalletOverviewResponse from(PartnerWallet wallet,
                                                         User partner,
                                                         boolean hasBankInfo,
                                                         String maskedAccount,
                                                         List<PartnerWalletTransaction> txs,
                                                         List<PartnerWithdrawalRequest> withdrawals) {
            return new PartnerWalletOverviewResponse(
                    wallet.getAvailableBalance(),
                    wallet.getPendingWithdrawalAmount(),
                    wallet.getTotalEarnedAmount(),
                    wallet.getTotalWithdrawnAmount(),
                    hasBankInfo,
                    partner.getBankName(),
                    partner.getBankAccountNumber(),
                    maskedAccount,
                    partner.getBankAccountHolder(),
                    partner.getBankBranch(),
                    txs.stream().map(PartnerWalletTxDto::from).toList(),
                    withdrawals.stream().map(PartnerWithdrawalDto::from).toList()
            );
        }
    }

    public record UpdateBankInfoRequest(
            @NotBlank(message = "Vui lòng nhập tên ngân hàng") String bankName,
            @NotBlank(message = "Vui lòng nhập số tài khoản")
            @Pattern(regexp = "\\d{6,30}", message = "Số tài khoản chỉ gồm chữ số, 6-30 ký tự")
            String bankAccountNumber,
            @NotBlank(message = "Vui lòng nhập tên chủ tài khoản") String bankAccountHolder,
            String bankBranch
    ) {
    }

    public record WithdrawalCreateRequest(
            @NotNull(message = "Vui lòng nhập số tiền rút")
            @DecimalMin(value = "10000", message = "Số tiền rút tối thiểu là 10.000đ")
            BigDecimal amount
    ) {
    }

    // ─── Vouchers, Reviews, Support, Profile ───────────────────────────────────

    public record PartnerVoucherDto(
            Long id,
            String code,
            String name,
            String description,
            String discountType,
            BigDecimal discountValue,
            BigDecimal maxDiscountAmount,
            BigDecimal minOrderAmount,
            LocalDate startDate,
            LocalDate endDate,
            boolean active,
            String propertyType,
            String costBearer
    ) {
        public static PartnerVoucherDto from(Voucher v) {
            return new PartnerVoucherDto(
                    v.getId(),
                    v.getCode(),
                    v.getName(),
                    v.getDescription(),
                    v.getDiscountType() != null ? v.getDiscountType().name() : null,
                    v.getDiscountValue(),
                    v.getMaxDiscountAmount(),
                    v.getMinOrderAmount(),
                    v.getStartDate(),
                    v.getEndDate(),
                    Boolean.TRUE.equals(v.getActive()),
                    v.getPropertyType() != null ? v.getPropertyType().name() : null,
                    v.getCostBearer() != null ? v.getCostBearer().name() : null
            );
        }
    }

    public record PartnerVoucherAssignmentDto(
            Long id,
            Long voucherId,
            String voucherCode,
            String voucherName,
            String costBearer,
            Long roomId,
            String roomName,
            String accommodationName,
            boolean active,
            LocalDateTime assignedAt
    ) {
        public static PartnerVoucherAssignmentDto from(RoomVoucherAssignment a) {
            Voucher v = a.getVoucher();
            Room r = a.getRoom();
            return new PartnerVoucherAssignmentDto(
                    a.getId(),
                    v != null ? v.getId() : null,
                    v != null ? v.getCode() : null,
                    v != null ? v.getName() : null,
                    v != null && v.getCostBearer() != null ? v.getCostBearer().name() : null,
                    r != null ? r.getId() : null,
                    r != null ? r.getRoomName() : null,
                    r != null && r.getAccommodation() != null ? r.getAccommodation().getName() : null,
                    Boolean.TRUE.equals(a.getActive()),
                    a.getAssignedAt()
            );
        }
    }

    public record PartnerVouchersResponse(
            List<PartnerVoucherDto> catalog,
            List<PartnerVoucherAssignmentDto> assignments,
            List<PartnerRoomDto> approvedRooms
    ) {
    }

    public record AssignVoucherRequest(
            @NotNull(message = "Thiếu mã voucher") Long voucherId,
            @NotNull(message = "Thiếu mã phòng/căn") Long roomId
    ) {
    }

    public record PartnerReviewItemDto(
            Long id,
            String authorName,
            String accommodationName,
            Integer rating,
            String comment,
            boolean hidden,
            LocalDateTime createdAt
    ) {
        public static PartnerReviewItemDto from(Review r) {
            return new PartnerReviewItemDto(
                    r.getId(),
                    r.getUser() != null ? r.getUser().getName() : "Khách hàng",
                    r.getAccommodation() != null ? r.getAccommodation().getName() : null,
                    r.getRating(),
                    r.getComment(),
                    Boolean.TRUE.equals(r.getIsHidden()),
                    r.getCreatedAt()
            );
        }
    }

    public record PartnerReviewsResponse(
            long totalCount,
            double avgRating,
            List<PartnerReviewItemDto> reviews
    ) {
    }

    public record PartnerSupportTicketDto(
            Long id,
            String category,
            String subject,
            String priority,
            String description,
            String status,
            String adminResponse,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static PartnerSupportTicketDto from(SupportTicket t) {
            return new PartnerSupportTicketDto(
                    t.getId(),
                    t.getCategory(),
                    t.getSubject(),
                    t.getPriority(),
                    t.getDescription(),
                    t.getStatus(),
                    t.getAdminResponse(),
                    t.getCreatedAt(),
                    t.getUpdatedAt()
            );
        }
    }

    public record CreateSupportTicketRequest(
            @NotBlank(message = "Vui lòng chọn danh mục") String category,
            @NotBlank(message = "Vui lòng nhập tiêu đề") String subject,
            String priority,
            String description
    ) {
    }

    public record PartnerProfileDto(
            Long id,
            String email,
            String fullName,
            String phone,
            String avatarUrl,
            String partnerPropertyType,
            String status,
            String bankName,
            String bankAccountNumber,
            String bankAccountHolder,
            String bankBranch
    ) {
        public static PartnerProfileDto from(User u) {
            return new PartnerProfileDto(
                    u.getId(),
                    u.getEmail(),
                    u.getName(),
                    u.getPhone(),
                    u.getAvatarUrl(),
                    u.getPartnerPropertyType() != null ? u.getPartnerPropertyType().name() : null,
                    u.getStatus(),
                    u.getBankName(),
                    u.getBankAccountNumber(),
                    u.getBankAccountHolder(),
                    u.getBankBranch()
            );
        }
    }

    public record UpdatePartnerProfileRequest(
            String fullName,
            String phone,
            String bankName,
            String bankAccountNumber,
            String bankAccountHolder,
            String bankBranch
    ) {
    }
}
