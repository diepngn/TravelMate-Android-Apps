package com.travelmate.controller.api.v1;

import com.travelmate.dto.PartnerRevenueSummaryDto;
import com.travelmate.dto.RevenueItemDto;
import com.travelmate.dto.RoomAvailabilityDto;
import com.travelmate.dto.SettlementDetailItemDto;
import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.PartnerDtos.*;
import com.travelmate.dto.api.TravelDtos.AmenityDto;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.AdminActionLogRepository;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.TourAccommodationLinkRepository;
import com.travelmate.repository.TourDepartureRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.*;
import com.travelmate.service.AvailabilityService.RoomStatusDto;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/partner")
public class PartnerApiController {

    private static final String BANK_ACCOUNT_PATTERN = "\\d{6,30}";

    private final BookingService bookingService;
    private final AccommodationService accommodationService;
    private final UserRepository userRepository;
    private final RevenueService revenueService;
    private final ReviewService reviewService;
    private final VoucherService voucherService;
    private final SettlementService settlementService;
    private final SupportTicketService supportTicketService;
    private final FileStorageService fileStorageService;
    private final RoomImageService roomImageService;
    private final AvailabilityService availabilityService;
    private final AdminActionLogRepository actionLogRepository;
    private final CommissionService commissionService;
    private final PartnerWalletService partnerWalletService;
    private final TourAccommodationLinkRepository tourLinkRepository;
    private final TourDepartureRepository tourDepartureRepository;
    private final BookingRepository bookingRepository;

    public PartnerApiController(BookingService bookingService,
                                AccommodationService accommodationService,
                                UserRepository userRepository,
                                RevenueService revenueService,
                                ReviewService reviewService,
                                VoucherService voucherService,
                                SettlementService settlementService,
                                SupportTicketService supportTicketService,
                                FileStorageService fileStorageService,
                                RoomImageService roomImageService,
                                AvailabilityService availabilityService,
                                AdminActionLogRepository actionLogRepository,
                                CommissionService commissionService,
                                PartnerWalletService partnerWalletService) {
        this(bookingService, accommodationService, userRepository, revenueService, reviewService,
                voucherService, settlementService, supportTicketService, fileStorageService,
                roomImageService, availabilityService, actionLogRepository, commissionService,
                partnerWalletService, null, null, null);
    }

    @Autowired
    public PartnerApiController(BookingService bookingService,
                                AccommodationService accommodationService,
                                UserRepository userRepository,
                                RevenueService revenueService,
                                ReviewService reviewService,
                                VoucherService voucherService,
                                SettlementService settlementService,
                                SupportTicketService supportTicketService,
                                FileStorageService fileStorageService,
                                RoomImageService roomImageService,
                                AvailabilityService availabilityService,
                                AdminActionLogRepository actionLogRepository,
                                CommissionService commissionService,
                                PartnerWalletService partnerWalletService,
                                TourAccommodationLinkRepository tourLinkRepository,
                                TourDepartureRepository tourDepartureRepository,
                                BookingRepository bookingRepository) {
        this.bookingService = bookingService;
        this.accommodationService = accommodationService;
        this.userRepository = userRepository;
        this.revenueService = revenueService;
        this.reviewService = reviewService;
        this.voucherService = voucherService;
        this.settlementService = settlementService;
        this.supportTicketService = supportTicketService;
        this.fileStorageService = fileStorageService;
        this.roomImageService = roomImageService;
        this.availabilityService = availabilityService;
        this.actionLogRepository = actionLogRepository;
        this.commissionService = commissionService;
        this.partnerWalletService = partnerWalletService;
        this.tourLinkRepository = tourLinkRepository;
        this.tourDepartureRepository = tourDepartureRepository;
        this.bookingRepository = bookingRepository;
    }

    private User getPartner(CustomUserDetails principal) {
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản Partner."));
    }

    private void logAction(User partner, String actionType, String targetType,
                           Long targetId, String description, String note) {
        String email = partner != null ? partner.getEmail() : "partner";
        actionLogRepository.save(new AdminActionLog(email, actionType, targetType, targetId, description, note));
    }

    private static final List<BookingStatus> ACTIVE_OCCUPYING_STATUSES = List.of(
            BookingStatus.PENDING_PAYMENT,
            BookingStatus.PENDING_ADMIN_APPROVAL,
            BookingStatus.CONFIRMED,
            BookingStatus.CHECKED_IN
    );

    private PartnerRoomDto toPartnerRoomDto(Room room, Map<Long, List<RoomImage>> imagesMap) {
        List<RoomImage> imgs = imagesMap != null ? imagesMap.getOrDefault(room.getId(), List.of()) : List.of();
        BigDecimal rate = commissionService.getEffectiveCommissionRate(room);
        int baseAvail = room.getAvailableQuantity() != null ? room.getAvailableQuantity() : 0;
        int active = (bookingRepository != null && room.getId() != null)
                ? bookingRepository.sumActiveQtyForRoom(room.getId(), ACTIVE_OCCUPYING_STATUSES)
                : 0;
        int totalQty = Math.max(0, baseAvail + active);
        List<RoomChildAgeRule> rules = accommodationService.getRoomChildAgeRules(room);
        return PartnerRoomDto.from(room, imgs, rate, totalQty, rules);
    }

    private PartnerAccommodationDto toPartnerAccommodationDto(Accommodation acc) {
        List<Room> rooms = acc.getRooms() != null ? acc.getRooms() : List.of();
        Map<Long, List<RoomImage>> imagesMap = roomImageService.getImagesForRooms(rooms);
        List<PartnerRoomDto> roomDtos = rooms.stream()
                .map(r -> toPartnerRoomDto(r, imagesMap))
                .toList();
        return PartnerAccommodationDto.from(acc, roomDtos);
    }

    private void hydrateTripOrderMetadata(List<Booking> bookings) {
        if (bookings == null) {
            return;
        }
        for (Booking b : bookings) {
            hydrateTripOrderMetadata(b);
        }
    }

    private void hydrateTripOrderMetadata(Booking b) {
        if (b == null) {
            return;
        }
        if (b.getTourStaySegment() != null) {
            b.getTourStaySegment().getTitle();
        }
        if (b.getTripOrder() != null) {
            List<TourBooking> tbs = b.getTripOrder().getTourBookings();
            if (tbs != null && !tbs.isEmpty()) {
                TourBooking primaryTb = tbs.get(0);
                if (primaryTb.getTour() != null) {
                    primaryTb.getTour().getName();
                }
            }
        }
    }

    // ─── Dashboard ─────────────────────────────────────────────────────────────

    @GetMapping("/dashboard")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerDashboardDto>> dashboard(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        List<Booking> visibleBookings = bookingService.getAllBookingsForPartner(partner);
        List<Booking> revenueBookings = bookingService.getBookingsForPartner(partner);
        List<Accommodation> accommodations = accommodationService.getAccommodationsByOwner(partner);

        long totalBookings = revenueBookings.size();
        long pendingConfirmCount = revenueBookings.stream()
                .filter(b -> b.getPartnerStatus() == PartnerBookingStatus.PENDING_PARTNER_CONFIRMATION)
                .count();
        long confirmedCount = revenueBookings.stream()
                .filter(b -> b.getPartnerStatus() == PartnerBookingStatus.PARTNER_CONFIRMED)
                .count();
        long completedCount = revenueBookings.stream()
                .filter(b -> b.getBookingStatus() == BookingStatus.COMPLETED)
                .count();
        long noShowCount = revenueBookings.stream()
                .filter(b -> b.getBookingStatus() == BookingStatus.NO_SHOW)
                .count();

        long onlineCount = visibleBookings.stream()
                .filter(b -> b.getBookingSource() == null || b.getBookingSource().isPlatformOnline())
                .count();
        long directCount = visibleBookings.stream()
                .filter(b -> b.getBookingSource() == BookingSource.DIRECT)
                .count();
        long blockCount = visibleBookings.stream()
                .filter(b -> b.getBookingSource() == BookingSource.MANUAL_BLOCK)
                .count();

        LocalDate today = LocalDate.now();
        long checkinToday = visibleBookings.stream()
                .filter(b -> b.getBookingStatus() == BookingStatus.CONFIRMED
                        && today.equals(b.getCheckIn())
                        && b.getBookingSource() != BookingSource.MANUAL_BLOCK)
                .count();
        long checkoutToday = visibleBookings.stream()
                .filter(b -> b.getBookingStatus() == BookingStatus.CHECKED_IN
                        && today.equals(b.getCheckOut()))
                .count();
        long depositPendingCollect = visibleBookings.stream()
                .filter(b -> b.getBookingStatus() == BookingStatus.CHECKED_IN
                        && b.getPaymentOption() == PaymentOption.DEPOSIT_30
                        && (b.getRemainingPaymentStatus() == null
                        || b.getRemainingPaymentStatus() != RemainingPaymentStatus.PAID_AT_PROPERTY))
                .count();

        long approvedAccom = accommodations.stream()
                .filter(a -> a.getApprovalStatus() == ApprovalStatus.APPROVED).count();
        long pendingAccom = accommodations.stream()
                .filter(a -> a.getApprovalStatus() == ApprovalStatus.PENDING).count();
        long rejectedAccom = accommodations.stream()
                .filter(a -> a.getApprovalStatus() == ApprovalStatus.REJECTED).count();

        YearMonth thisMonth = YearMonth.now();
        BigDecimal monthlyRevenue = revenueService.getRevenueItemsForPartner(partner).stream()
                .filter(item -> item.getCreatedAt() != null && YearMonth.from(item.getCreatedAt()).equals(thisMonth))
                .map(RevenueItemDto::getPartnerNetAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<PartnerSettlement> settlements = settlementService.getSettlementsForPartner(partner);
        long pendingSettlementCount = settlements.stream()
                .filter(s -> s.getSettlementStatus() == SettlementStatus.PENDING).count();
        BigDecimal pendingSettlementAmount = settlements.stream()
                .filter(s -> s.getSettlementStatus() == SettlementStatus.PENDING)
                .map(s -> s.getPayoutAmount() != null ? s.getPayoutAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        PartnerWallet wallet = partnerWalletService.ensureWalletWithPaidSettlements(partner);

        List<RoomStatusDto> roomStatuses = availabilityService.buildRoomStatusForPartner(partner);
        int dashTotalRooms = roomStatuses.stream().mapToInt(r -> r.platformQuantity).sum();
        int dashFreeRooms = roomStatuses.stream().mapToInt(r -> r.freeToday).sum();
        int dashCheckedIn = roomStatuses.stream().mapToInt(r -> r.checkedIn).sum();
        int dashHeldOnline = roomStatuses.stream().mapToInt(r -> r.heldOnline).sum();
        int dashBlocked = roomStatuses.stream().mapToInt(r -> r.blocked + r.directOccupied).sum();

        List<Booking> recentEntities = visibleBookings.stream().limit(5).toList();
        hydrateTripOrderMetadata(recentEntities);
        List<PartnerBookingDto> recent = recentEntities.stream()
                .map(PartnerBookingDto::from)
                .toList();

        return ResponseEntity.ok(ApiResponse.ok(new PartnerDashboardDto(
                partner.getName(),
                partner.getPartnerPropertyType() != null ? partner.getPartnerPropertyType().name() : null,
                totalBookings,
                pendingConfirmCount,
                confirmedCount,
                completedCount,
                noShowCount,
                onlineCount,
                directCount,
                blockCount,
                checkinToday,
                checkoutToday,
                depositPendingCollect,
                accommodations.size(),
                approvedAccom,
                pendingAccom,
                rejectedAccom,
                monthlyRevenue,
                pendingSettlementCount,
                pendingSettlementAmount,
                wallet.getAvailableBalance(),
                wallet.getPendingWithdrawalAmount(),
                wallet.getTotalEarnedAmount(),
                dashTotalRooms,
                dashFreeRooms,
                dashCheckedIn,
                dashHeldOnline,
                dashBlocked,
                recent
        )));
    }

    // ─── Accommodations & Rooms & Amenities ───────────────────────────────────

    @GetMapping("/accommodations")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<PartnerAccommodationDto>>> accommodations(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        List<PartnerAccommodationDto> list = accommodationService.getAccommodationsByOwner(partner).stream()
                .map(this::toPartnerAccommodationDto)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @GetMapping("/accommodations/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PartnerAccommodationDto>> accommodationDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Accommodation acc = accommodationService.getById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cơ sở lưu trú."));
        if (!accommodationService.canManageAccommodation(partner, acc)) {
            throw new IllegalArgumentException("Bạn không có quyền xem cơ sở lưu trú này.");
        }
        return ResponseEntity.ok(ApiResponse.ok(toPartnerAccommodationDto(acc)));
    }

    @PostMapping("/accommodations")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerAccommodationDto>> createAccommodation(
            @Valid @RequestBody CreateAccommodationRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        PropertyType type = request.propertyType() != null && !request.propertyType().isBlank()
                ? PropertyType.valueOf(request.propertyType().trim().toUpperCase())
                : partner.getPartnerPropertyType();
        if (type == null) {
            throw new IllegalArgumentException("Tài khoản partner chưa được gán loại hình lưu trú.");
        }
        Accommodation created = accommodationService.createAccommodation(
                partner,
                request.name(),
                request.address(),
                request.city(),
                request.description(),
                request.thumbnailUrl(),
                type
        );
        logAction(partner, "PARTNER_CREATE_ACCOMMODATION", "ACCOMMODATION", created.getId(),
                "Partner đăng ký cơ sở lưu trú mới: " + created.getName(), null);
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã gửi đăng ký cơ sở lưu trú mới! Vui lòng chờ Admin duyệt.",
                toPartnerAccommodationDto(created)
        ));
    }

    @PutMapping("/accommodations/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerAccommodationDto>> updateAccommodation(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAccommodationRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Accommodation updated = accommodationService.updateAccommodationByPartner(
                partner,
                id,
                request.name(),
                request.address(),
                request.city(),
                request.description(),
                request.thumbnailUrl()
        );
        logAction(partner, "PARTNER_UPDATE_ACCOMMODATION", "ACCOMMODATION", updated.getId(),
                "Partner cập nhật cơ sở: " + updated.getName(), null);
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật cơ sở lưu trú.", toPartnerAccommodationDto(updated)));
    }

    @PatchMapping("/accommodations/{id}/coordinates")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerAccommodationDto>> updateAccommodationCoordinates(
            @PathVariable Long id,
            @RequestBody UpdateCoordinatesRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Accommodation updated = accommodationService.updateCoordinatesByPartner(
                partner,
                id,
                request.latitude(),
                request.longitude(),
                request.entranceLatitude(),
                request.entranceLongitude()
        );
        logAction(partner, "PARTNER_UPDATE_COORDINATES", "ACCOMMODATION", updated.getId(),
                "Partner gửi tọa độ cơ sở: " + updated.getName(), null);
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã lưu tọa độ GPS cơ sở lưu trú (chờ Admin xác thực).",
                toPartnerAccommodationDto(updated)));
    }

    @GetMapping("/amenities")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<AmenityDto>>> amenities() {
        List<AmenityDto> list = accommodationService.getAllAmenities().stream()
                .map(AmenityDto::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @GetMapping("/rooms")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<PartnerRoomDto>>> rooms(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        List<Accommodation> accs = accommodationService.getAccommodationsByOwner(partner);
        List<Room> allRooms = accs.stream()
                .flatMap(a -> a.getRooms() != null ? a.getRooms().stream() : java.util.stream.Stream.empty())
                .toList();
        Map<Long, List<RoomImage>> imagesMap = roomImageService.getImagesForRooms(allRooms);
        List<PartnerRoomDto> list = allRooms.stream()
                .map(r -> toPartnerRoomDto(r, imagesMap))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @PostMapping("/accommodations/{id}/rooms")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerRoomDto>> createRoom(
            @PathVariable Long id,
            @Valid @RequestBody CreateRoomRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        RoomCategory category = RoomCategory.STANDARD;
        if (request.roomCategory() != null && !request.roomCategory().isBlank()) {
            try {
                category = RoomCategory.valueOf(request.roomCategory().trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
                category = RoomCategory.STANDARD;
            }
        }
        Room room = accommodationService.createRoom(
                partner,
                id,
                request.roomCode(),
                request.roomName(),
                request.bedType(),
                request.capacity(),
                request.pricePerNight(),
                request.availableQuantity(),
                request.imageUrl(),
                request.description(),
                category,
                request.commissionRateOverride(),
                request.amenityIds()
        );
        accommodationService.applyRoomChildPolicy(
                room,
                request.includedAdults(),
                request.includedChildren(),
                request.maxAdults(),
                request.maxChildren(),
                request.maxOccupancy(),
                request.extraAdultFee(),
                request.maxFreeChildren(),
                request.freeChildMaxAge(),
                request.adultAgeThreshold(),
                request.childPolicyMode(),
                request.childFeeValue(),
                request.extraBedAvailable(),
                request.extraBedFee(),
                request.childPolicyConfigured(),
                request.ageRules()
        );
        if (request.imageUrl() != null && !request.imageUrl().isBlank()) {
            roomImageService.replaceImagesByAdmin(
                    room.getId(),
                    List.of(request.imageUrl().trim()),
                    List.of("Ảnh " + room.getRoomName()),
                    0
            );
        }
        logAction(partner, "PARTNER_CREATE_ROOM", "ROOM", room.getId(),
                "Partner thêm phòng/căn: " + room.getRoomName(), null);
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã thêm loại phòng/căn mới! Chờ Admin duyệt để mở bán.",
                toPartnerRoomDto(room, roomImageService.getImagesForRooms(List.of(room)))
        ));
    }

    @PutMapping("/rooms/{roomId}")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerRoomDto>> updateRoom(
            @PathVariable Long roomId,
            @Valid @RequestBody UpdateRoomRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        RoomCategory category = null;
        if (request.roomCategory() != null && !request.roomCategory().isBlank()) {
            try {
                category = RoomCategory.valueOf(request.roomCategory().trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
                category = null;
            }
        }
        Room updated = accommodationService.updateRoomByPartner(
                partner,
                roomId,
                request.roomName(),
                request.bedType(),
                request.capacity(),
                request.pricePerNight(),
                request.availableQuantity(),
                category,
                request.description(),
                request.imageUrl()
        );
        accommodationService.applyRoomChildPolicy(
                updated,
                request.includedAdults(),
                request.includedChildren(),
                request.maxAdults(),
                request.maxChildren(),
                request.maxOccupancy(),
                request.extraAdultFee(),
                request.maxFreeChildren(),
                request.freeChildMaxAge(),
                request.adultAgeThreshold(),
                request.childPolicyMode(),
                request.childFeeValue(),
                request.extraBedAvailable(),
                request.extraBedFee(),
                request.childPolicyConfigured(),
                request.ageRules()
        );
        logAction(partner, "PARTNER_UPDATE_ROOM", "ROOM", updated.getId(),
                "Partner cập nhật thông tin phòng/căn: " + updated.getRoomName(), null);
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã cập nhật thông tin phòng/căn.",
                toPartnerRoomDto(updated, roomImageService.getImagesForRooms(List.of(updated)))
        ));
    }

    @PutMapping("/rooms/{roomId}/child-policy")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerRoomDto>> updateRoomChildPolicy(
            @PathVariable Long roomId,
            @Valid @RequestBody RoomChildPolicyRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Room updated = accommodationService.updateRoomChildPolicy(
                partner,
                roomId,
                request.includedAdults(),
                request.includedChildren(),
                request.maxAdults(),
                request.maxChildren(),
                request.maxOccupancy(),
                request.extraAdultFee(),
                request.maxFreeChildren(),
                request.freeChildMaxAge(),
                request.adultAgeThreshold(),
                request.childPolicyMode(),
                request.childFeeValue(),
                request.extraBedAvailable(),
                request.extraBedFee(),
                request.childPolicyConfigured() != null ? request.childPolicyConfigured() : Boolean.TRUE,
                request.ageRules()
        );
        logAction(partner, "PARTNER_UPDATE_ROOM_CHILD_POLICY", "ROOM", updated.getId(),
                "Partner cập nhật chính sách trẻ em phòng/căn: " + updated.getRoomName(), null);
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã cập nhật chính sách trẻ em & sức chứa phòng/căn.",
                toPartnerRoomDto(updated, roomImageService.getImagesForRooms(List.of(updated)))
        ));
    }

    @PostMapping("/rooms/{roomId}/toggle-selling")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerRoomDto>> toggleRoomSelling(
            @PathVariable Long roomId,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Room room = accommodationService.toggleRoomBookingAvailability(partner, roomId);
        boolean open = Boolean.TRUE.equals(room.getAvailableForBooking());
        logAction(partner,
                open ? "PARTNER_REOPEN_ROOM_SELLING" : "PARTNER_STOP_ROOM_SELLING",
                "ROOM",
                room.getId(),
                (open ? "Partner mở bán lại: " : "Partner tạm ngừng bán: ") + room.getRoomName(),
                null);
        return ResponseEntity.ok(ApiResponse.ok(
                open ? "Đã mở bán lại phòng/căn." : "Đã tạm ngừng bán phòng/căn.",
                toPartnerRoomDto(room, roomImageService.getImagesForRooms(List.of(room)))
        ));
    }

    @PutMapping("/rooms/{roomId}/amenities")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerRoomDto>> updateRoomAmenities(
            @PathVariable Long roomId,
            @RequestBody UpdateAmenitiesRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        List<Long> ids = request != null ? request.amenityIds() : List.of();
        Room updated = accommodationService.updateRoomAmenities(partner, roomId, ids);
        String msg = updated.getApprovalStatus() == ApprovalStatus.PENDING
                ? "Đã cập nhật tiện nghi quan trọng; phòng/căn chuyển sang chờ Admin duyệt lại."
                : "Đã cập nhật tiện nghi phòng/căn thành công.";
        return ResponseEntity.ok(ApiResponse.ok(
                msg,
                toPartnerRoomDto(updated, roomImageService.getImagesForRooms(List.of(updated)))
        ));
    }

    @PostMapping("/upload-image")
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "accommodations") String type) {
        try {
            String url = "rooms".equalsIgnoreCase(type)
                    ? fileStorageService.storeRoomImage(file)
                    : fileStorageService.storeThumbnail(file);
            if (url == null || url.isBlank()) {
                throw new IllegalArgumentException("Không có file ảnh được gửi lên.");
            }
            return ResponseEntity.ok(ApiResponse.ok("Tải ảnh lên thành công", Map.of("url", url)));
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Không thể lưu ảnh: " + e.getMessage());
        }
    }

    // ─── Room Status & Availability ───────────────────────────────────────────

    @GetMapping("/room-status")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<PartnerRoomStatusDto>>> roomStatus(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        List<PartnerRoomStatusDto> list = availabilityService.buildRoomStatusForPartner(partner).stream()
                .map(PartnerRoomStatusDto::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @GetMapping("/availability")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<RoomAvailabilityDto>>> availability(
            @RequestParam LocalDate checkIn,
            @RequestParam LocalDate checkOut,
            @AuthenticationPrincipal CustomUserDetails principal) {
        if (!checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException("Ngày trả phòng phải sau ngày nhận phòng.");
        }
        User partner = getPartner(principal);
        return ResponseEntity.ok(ApiResponse.ok(
                availabilityService.checkAvailabilityForPartner(partner, checkIn, checkOut)
        ));
    }

    // ─── Bookings & Direct/Block Operations ───────────────────────────────────

    @GetMapping("/bookings")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<PartnerBookingDto>>> bookings(
            @RequestParam(required = false) String source,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        BookingSource sourceFilter = null;
        if (source != null && !source.isBlank() && !"ALL".equalsIgnoreCase(source)) {
            try {
                sourceFilter = BookingSource.valueOf(source.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Nguồn booking không hợp lệ: " + source);
            }
        }
        final BookingSource resolvedSource = sourceFilter;
        List<Booking> matching = bookingService.getAllBookingsForPartner(partner).stream()
                .filter(b -> {
                    if (b.getBookingSource() == null || b.getBookingSource().isPlatformOnline()) {
                        return b.getBookingStatus() == BookingStatus.CONFIRMED
                                || b.getBookingStatus() == BookingStatus.CHECKED_IN
                                || b.getBookingStatus() == BookingStatus.COMPLETED
                                || b.getBookingStatus() == BookingStatus.NO_SHOW
                                || b.getBookingStatus() == BookingStatus.CANCELLED;
                    }
                    return true;
                })
                .filter(b -> resolvedSource == null
                        || (b.getBookingSource() != null ? b.getBookingSource() : BookingSource.ONLINE) == resolvedSource)
                .toList();
        hydrateTripOrderMetadata(matching);
        List<PartnerBookingDto> list = matching.stream()
                .map(PartnerBookingDto::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @GetMapping("/linked-tours")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<PartnerLinkedTourDto>>> linkedTours(
            @AuthenticationPrincipal CustomUserDetails principal) {
        if (tourLinkRepository == null) {
            return ResponseEntity.ok(ApiResponse.ok(List.of()));
        }
        User partner = getPartner(principal);
        List<Accommodation> managed = accommodationService.getAccommodationsByOwner(partner).stream()
                .filter(a -> a.getApprovalStatus() == ApprovalStatus.APPROVED)
                .toList();
        if (managed.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.ok(List.of()));
        }
        List<Long> accIds = managed.stream().map(Accommodation::getId).toList();
        List<TourAccommodationLink> links = tourLinkRepository.findByAccommodation_IdInAndActiveTrue(accIds);

        List<Booking> allPartnerBookings = bookingService.getAllBookingsForPartner(partner).stream()
                .filter(b -> b.getBookingSource() == BookingSource.TOUR || b.getBookingSource() == BookingSource.COMBO)
                .filter(b -> b.getBookingStatus() == BookingStatus.CONFIRMED
                        || b.getBookingStatus() == BookingStatus.CHECKED_IN
                        || b.getBookingStatus() == BookingStatus.COMPLETED)
                .toList();

        java.time.LocalDateTime nowDateTime = java.time.LocalDateTime.now(com.travelmate.entity.TourDeparture.VIETNAM_ZONE);
        LocalDate today = nowDateTime.toLocalDate();
        List<PartnerLinkedTourDto> result = links.stream()
                .filter(l -> l.getTour() != null && l.getTour().isActive())
                .map(link -> {
                    Tour tour = link.getTour();
                    long openDeps = tourDepartureRepository != null
                            ? tourDepartureRepository.findByTour_IdAndDepartureDateGreaterThanEqualAndStatusInOrderByDepartureDateAsc(
                                    tour.getId(), today, List.of(TourDepartureStatus.OPEN)).stream()
                                    .filter(d -> d.evaluateAvailability(tour, 1, nowDateTime).bookable())
                                    .count()
                            : 0L;
                    long stayedCount = allPartnerBookings.stream()
                            .filter(b -> b.getAccommodation() != null
                                    && b.getAccommodation().getId().equals(link.getAccommodation().getId()))
                            .filter(b -> link.getSegment() == null
                                    || (b.getTourStaySegment() != null && b.getTourStaySegment().getId().equals(link.getSegment().getId())))
                            .count();
                    return new PartnerLinkedTourDto(
                            link.getId(),
                            tour.getId(),
                            tour.getTourCode(),
                            tour.getName(),
                            tour.getTourType() != null ? tour.getTourType().name() : null,
                            tour.getTourType() != null ? tour.getTourType().getDisplayName() : null,
                            link.getSegment() != null ? link.getSegment().getId() : null,
                            link.getSegment() != null ? link.getSegment().getTitle() : null,
                            link.getAccommodation().getId(),
                            link.getAccommodation().getName(),
                            link.getPackageRole() != null ? link.getPackageRole().name() : null,
                            link.getComboDiscountPercent(),
                            Boolean.TRUE.equals(link.getRecommended()),
                            Boolean.TRUE.equals(link.getActive()),
                            openDeps,
                            stayedCount
                    );
                })
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    private PartnerBookingDto toPartnerBookingDto(Booking b) {
        hydrateTripOrderMetadata(b);
        return PartnerBookingDto.from(b);
    }

    @GetMapping("/bookings/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PartnerBookingDto>> bookingDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Booking b = bookingService.getVisibleBookingForPartner(id, partner);
        return ResponseEntity.ok(ApiResponse.ok(toPartnerBookingDto(b)));
    }

    @PostMapping("/bookings/{id}/confirm-hold")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> confirmHold(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Booking b = bookingService.confirmBookingHoldByPartner(id, partner);
        logAction(partner, "PARTNER_CONFIRM_HOLD", "BOOKING", id, "Đối tác xác nhận giữ: " + b.getBookingCode(), null);
        return ResponseEntity.ok(ApiResponse.ok("Đã xác nhận giữ phòng/căn.", toPartnerBookingDto(b)));
    }

    @PostMapping("/bookings/{id}/check-in")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> checkIn(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Booking b = bookingService.checkInByPartner(id, partner);
        logAction(partner, "PARTNER_CHECK_IN", "BOOKING", id,
                "Partner check-in khách: " + b.getBookingCode() + " — " + b.getCustomerName(), null);
        return ResponseEntity.ok(ApiResponse.ok("Đã check-in thành công.", toPartnerBookingDto(b)));
    }

    @PostMapping("/bookings/{id}/check-in-with-confirm")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> checkInWithConfirm(
            @PathVariable Long id,
            @RequestBody(required = false) CheckInConfirmRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        boolean confirmed = request != null && request.remainingConfirmed();
        String note = request != null ? request.remainingNote() : null;
        Booking b = bookingService.checkInWithRemainingConfirmByPartner(id, partner, confirmed, note);
        logAction(partner, "PARTNER_CHECK_IN", "BOOKING", id,
                "Partner check-in" + (confirmed ? " + xác nhận thu 70%" : "") + ": " + b.getBookingCode(), note);
        String msg = confirmed
                ? "Đã check-in và xác nhận thu đủ 70% còn lại tại cơ sở."
                : "Đã check-in thành công.";
        return ResponseEntity.ok(ApiResponse.ok(msg, toPartnerBookingDto(b)));
    }

    @PostMapping("/bookings/{id}/confirm-remaining")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> confirmRemaining(
            @PathVariable Long id,
            @RequestBody(required = false) RemainingConfirmRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        String note = request != null ? request.paymentNote() : null;
        Booking b = bookingService.confirmRemainingPaymentByPartner(id, partner, note);
        logAction(partner, "PARTNER_CONFIRM_REMAINING", "BOOKING", id,
                "Đối tác xác nhận thu 70% tại cơ sở: " + b.getBookingCode(), note);
        return ResponseEntity.ok(ApiResponse.ok("Đã xác nhận thu đủ phần còn lại tại cơ sở.", toPartnerBookingDto(b)));
    }

    @PostMapping("/bookings/{id}/check-out")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> checkOut(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Booking b = bookingService.markCompletedByPartner(id, partner);
        logAction(partner, "PARTNER_CHECK_OUT", "BOOKING", id,
                "Partner check-out / hoàn tất: " + b.getBookingCode(), null);
        return ResponseEntity.ok(ApiResponse.ok("Check-out & hoàn tất đơn thành công.", toPartnerBookingDto(b)));
    }

    @PostMapping("/bookings/{id}/report-no-show")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> reportNoShow(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Booking b = bookingService.markNoShowByPartner(id, partner);
        logAction(partner, "PARTNER_REPORT_NO_SHOW", "BOOKING", id,
                "Partner báo no-show: " + b.getBookingCode(), null);
        return ResponseEntity.ok(ApiResponse.ok("Đã ghi nhận khách không đến (No-show) và mở lại quota.", toPartnerBookingDto(b)));
    }

    @PostMapping("/bookings/{id}/cancel-hold")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> cancelHold(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Booking b = bookingService.cancelByPartner(id, partner);
        logAction(partner, "PARTNER_REJECT_HOLD", "BOOKING", id,
                "Partner hủy giữ phòng/căn: " + b.getBookingCode(), null);
        return ResponseEntity.ok(ApiResponse.ok("Đã ghi nhận yêu cầu từ chối giữ phòng. Admin đã được thông báo để xử lý đơn.", toPartnerBookingDto(b)));
    }

    @PostMapping("/bookings/{id}/note")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> addNote(
            @PathVariable Long id,
            @Valid @RequestBody BookingNoteRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Booking b = bookingService.addPartnerNote(id, partner, request.note());
        return ResponseEntity.ok(ApiResponse.ok("Đã lưu ghi chú cho đơn.", toPartnerBookingDto(b)));
    }

    @PostMapping("/direct-booking")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> createDirectBooking(
            @Valid @RequestBody DirectBookingRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Accommodation acc = accommodationService.getById(request.accommodationId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cơ sở lưu trú."));
        Room room = accommodationService.getRoomById(request.roomId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng/căn."));
        if (request.children() < 0) {
            throw new IllegalArgumentException("Số trẻ em không được âm!");
        }
        Booking b = bookingService.createDirectBooking(
                partner,
                room,
                acc,
                request.customerName(),
                request.customerPhone(),
                request.customerEmail(),
                request.checkIn(),
                request.checkOut(),
                Math.max(1, request.adults()),
                request.children(),
                request.roomQuantity(),
                request.note(),
                request.childrenAges(),
                request.extraBedCount()
        );
        logAction(partner, "PARTNER_CREATE_DIRECT_BOOKING", "BOOKING", b.getId(),
                "Partner tạo booking trực tiếp: " + b.getBookingCode(), request.note());
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo booking trực tiếp " + b.getBookingCode(), PartnerBookingDto.from(b)));
    }

    @PostMapping("/block-room")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> blockRoom(
            @Valid @RequestBody BlockRoomRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Accommodation acc = accommodationService.getById(request.accommodationId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cơ sở lưu trú."));
        Room room = accommodationService.getRoomById(request.roomId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng/căn."));
        Booking b = bookingService.blockRoom(
                partner,
                room,
                acc,
                request.checkIn(),
                request.checkOut(),
                request.roomQuantity(),
                request.blockReason()
        );
        logAction(partner, "PARTNER_BLOCK_ROOM", "BOOKING", b.getId(),
                "Partner chặn phòng/căn: " + b.getBookingCode(), request.blockReason());
        return ResponseEntity.ok(ApiResponse.ok("Đã chặn phòng/căn thành công.", PartnerBookingDto.from(b)));
    }

    @PostMapping("/bookings/{id}/cancel-block")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> cancelBlock(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Booking b = bookingService.cancelBlock(id, partner);
        logAction(partner, "PARTNER_CANCEL_BLOCK", "BOOKING", id,
                "Partner hủy chặn phòng/căn: " + b.getBookingCode(), null);
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy chặn phòng/căn.", PartnerBookingDto.from(b)));
    }

    @PostMapping("/bookings/{id}/cancel-direct")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerBookingDto>> cancelDirectBooking(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        Booking b = bookingService.cancelDirectBooking(id, partner);
        logAction(partner, "PARTNER_CANCEL_DIRECT", "BOOKING", id,
                "Partner hủy booking trực tiếp: " + b.getBookingCode(), null);
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy booking trực tiếp.", PartnerBookingDto.from(b)));
    }

    // ─── Finance: Revenue, Settlements from Admin, Wallet & Withdrawals ────────

    @GetMapping("/revenue")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PartnerRevenueResponse>> revenue(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        PartnerRevenueSummaryDto summary = revenueService.calculatePartnerRevenueSummary(partner);
        List<RevenueItemDto> items = revenueService.getRevenueItemsForPartner(partner);
        return ResponseEntity.ok(ApiResponse.ok(new PartnerRevenueResponse(summary, items)));
    }

    @GetMapping("/settlements")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PartnerSettlementsResponse>> settlements(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        List<PartnerSettlement> raw = settlementService.getSettlementsForPartner(partner);
        long pendingCount = raw.stream().filter(s -> s.getSettlementStatus() == SettlementStatus.PENDING).count();
        long paidCount = raw.stream().filter(s -> s.getSettlementStatus() == SettlementStatus.PAID).count();
        BigDecimal totalPending = raw.stream()
                .filter(s -> s.getSettlementStatus() == SettlementStatus.PENDING)
                .map(s -> s.getPayoutAmount() != null ? s.getPayoutAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalPaid = raw.stream()
                .filter(s -> s.getSettlementStatus() == SettlementStatus.PAID)
                .map(s -> s.getPayoutAmount() != null ? s.getPayoutAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<PartnerSettlementDto> list = raw.stream().map(PartnerSettlementDto::from).toList();
        return ResponseEntity.ok(ApiResponse.ok(new PartnerSettlementsResponse(
                pendingCount, paidCount, totalPending, totalPaid, list
        )));
    }

    @GetMapping("/settlements/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PartnerSettlementDetailResponse>> settlementDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        PartnerSettlement settlement = settlementService.getSettlementsForPartner(partner).stream()
                .filter(s -> s.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kỳ quyết toán."));
        List<SettlementDetailItemDto> breakdown = settlementService.getBreakdownForSettlement(settlement);
        Map<String, BigDecimal> totals = settlementService.calculateBreakdownTotals(breakdown);
        return ResponseEntity.ok(ApiResponse.ok(new PartnerSettlementDetailResponse(
                PartnerSettlementDto.from(settlement), breakdown, totals
        )));
    }

    @GetMapping("/wallet")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerWalletOverviewResponse>> wallet(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        PartnerWallet wallet = partnerWalletService.ensureWalletWithPaidSettlements(partner);
        List<PartnerWalletTransaction> txs = partnerWalletService.getTransactions(partner);
        List<PartnerWithdrawalRequest> withdrawals = partnerWalletService.getWithdrawalsForPartner(partner);
        return ResponseEntity.ok(ApiResponse.ok(PartnerWalletOverviewResponse.from(
                wallet,
                partner,
                hasPartnerBankInfo(partner),
                maskBankAccount(partner.getBankAccountNumber()),
                txs,
                withdrawals
        )));
    }

    @PutMapping("/wallet/bank")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerWalletOverviewResponse>> updateBankInfo(
            @Valid @RequestBody UpdateBankInfoRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        partner.setBankName(request.bankName().trim());
        partner.setBankAccountNumber(request.bankAccountNumber().trim());
        partner.setBankAccountHolder(request.bankAccountHolder().trim());
        partner.setBankBranch(request.bankBranch() != null && !request.bankBranch().isBlank()
                ? request.bankBranch().trim() : null);
        userRepository.save(partner);
        return wallet(principal);
    }

    @PostMapping("/wallet/withdrawals")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerWithdrawalDto>> requestWithdrawal(
            @Valid @RequestBody WithdrawalCreateRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        PartnerWithdrawalRequest wr = partnerWalletService.requestWithdrawal(partner, request.amount());
        logAction(partner, "PARTNER_REQUEST_WITHDRAWAL", "WITHDRAWAL", wr.getId(),
                "Partner gửi yêu cầu rút tiền " + wr.getRequestCode(), null);
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã gửi yêu cầu rút tiền " + wr.getRequestCode() + ". Admin sẽ kiểm tra và chuyển khoản.",
                PartnerWithdrawalDto.from(wr)
        ));
    }

    // ─── Vouchers, Reviews, Support, Profile ──────────────────────────────────

    @GetMapping("/vouchers")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PartnerVouchersResponse>> vouchers(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        List<Room> approvedRooms = accommodationService.getApprovedRoomsForPartner(partner);
        Map<Long, List<RoomImage>> imagesMap = roomImageService.getImagesForRooms(approvedRooms);
        List<PartnerVoucherDto> catalog = voucherService.getPartnerRoomCatalog(partner).stream()
                .map(PartnerVoucherDto::from).toList();
        List<PartnerVoucherAssignmentDto> assignments = voucherService.getAssignmentsForPartner(partner).stream()
                .map(PartnerVoucherAssignmentDto::from).toList();
        List<PartnerRoomDto> roomDtos = approvedRooms.stream()
                .map(r -> toPartnerRoomDto(r, imagesMap)).toList();
        return ResponseEntity.ok(ApiResponse.ok(new PartnerVouchersResponse(catalog, assignments, roomDtos)));
    }

    @PostMapping("/vouchers/assign")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerVoucherAssignmentDto>> assignVoucher(
            @Valid @RequestBody AssignVoucherRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        RoomVoucherAssignment assignment = voucherService.assignVoucherToRoom(
                partner, request.voucherId(), request.roomId());
        logAction(partner, "ASSIGN_VOUCHER", "ROOM", request.roomId(),
                "Gắn voucher " + assignment.getVoucher().getCode() + " vào " + assignment.getRoom().getRoomName(), null);
        return ResponseEntity.ok(ApiResponse.ok("Đã gắn voucher vào phòng/căn.", PartnerVoucherAssignmentDto.from(assignment)));
    }

    @DeleteMapping("/vouchers/assignments/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<Void>> removeVoucherAssignment(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        voucherService.removeAssignment(partner, id);
        logAction(partner, "REMOVE_VOUCHER_ASSIGNMENT", "VOUCHER_ASSIGNMENT", id,
                "Ngừng áp dụng voucher trên phòng/căn", null);
        return ResponseEntity.ok(ApiResponse.ok("Đã ngừng áp dụng voucher cho phòng/căn.", null));
    }

    @GetMapping("/reviews")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PartnerReviewsResponse>> reviews(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        List<Review> list = reviewService.getReviewsForPartner(partner);
        double avg = list.stream().mapToInt(Review::getRating).average().orElse(0.0);
        double rounded = Math.round(avg * 10.0) / 10.0;
        return ResponseEntity.ok(ApiResponse.ok(new PartnerReviewsResponse(
                list.size(),
                rounded,
                list.stream().map(PartnerReviewItemDto::from).toList()
        )));
    }

    @GetMapping("/support")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<PartnerSupportTicketDto>>> supportTickets(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        List<PartnerSupportTicketDto> list = supportTicketService.getTicketsForPartner(partner).stream()
                .map(PartnerSupportTicketDto::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @PostMapping("/support")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerSupportTicketDto>> createSupportTicket(
            @Valid @RequestBody CreateSupportTicketRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        SupportTicket ticket = supportTicketService.createTicket(
                partner,
                request.category(),
                request.subject(),
                request.priority(),
                request.description()
        );
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã gửi yêu cầu hỗ trợ tới Admin.",
                PartnerSupportTicketDto.from(ticket)
        ));
    }

    @GetMapping("/profile")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PartnerProfileDto>> profile(
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(ApiResponse.ok(PartnerProfileDto.from(getPartner(principal))));
    }

    @PutMapping("/profile")
    @Transactional
    public ResponseEntity<ApiResponse<PartnerProfileDto>> updateProfile(
            @RequestBody UpdatePartnerProfileRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User partner = getPartner(principal);
        if (request.fullName() != null && !request.fullName().isBlank()) {
            String trimmed = request.fullName().trim();
            partner.setName(trimmed);
            partner.setShortName(trimmed);
        }
        if (request.phone() != null) {
            partner.setPhone(request.phone().trim());
        }
        if (request.bankAccountNumber() != null && !request.bankAccountNumber().isBlank()) {
            String acc = request.bankAccountNumber().trim();
            if (!acc.matches(BANK_ACCOUNT_PATTERN)) {
                throw new IllegalArgumentException("Số tài khoản chỉ gồm chữ số, 6-30 ký tự.");
            }
            partner.setBankAccountNumber(acc);
        }
        if (request.bankName() != null) {
            partner.setBankName(request.bankName().trim());
        }
        if (request.bankAccountHolder() != null) {
            partner.setBankAccountHolder(request.bankAccountHolder().trim());
        }
        if (request.bankBranch() != null) {
            partner.setBankBranch(request.bankBranch().trim());
        }
        User saved = userRepository.save(partner);
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật hồ sơ Partner.", PartnerProfileDto.from(saved)));
    }

    private boolean hasPartnerBankInfo(User partner) {
        return partner.getBankName() != null && !partner.getBankName().isBlank()
                && partner.getBankAccountNumber() != null
                && partner.getBankAccountNumber().trim().matches(BANK_ACCOUNT_PATTERN)
                && partner.getBankAccountHolder() != null && !partner.getBankAccountHolder().isBlank();
    }

    private String maskBankAccount(String accountNumber) {
        if (accountNumber == null || accountNumber.isBlank()) {
            return "—";
        }
        String cleaned = accountNumber.trim();
        return cleaned.length() <= 4 ? cleaned : "****" + cleaned.substring(cleaned.length() - 4);
    }
}
