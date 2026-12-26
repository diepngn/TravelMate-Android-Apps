package com.travelmate.service;

import com.travelmate.dto.api.PartnerDtos.RoomChildAgeRuleInput;
import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Amenity;
import com.travelmate.entity.Room;
import com.travelmate.entity.RoomChildAgeRule;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.ChildPricingType;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.entity.enums.RoomCategory;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.AmenityRepository;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.RoomChildAgeRuleRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.service.pricing.PricingPolicyValidator;
import com.travelmate.util.DestinationAliasUtil;
import com.travelmate.util.GeoCoordinateValidator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * AccommodationService — Xử lý nghiệp vụ liên quan đến nơi lưu trú.
 *
 * Chức năng chính:
 *   1. Tìm kiếm khách sạn (theo keyword, loại hình) — User
 *   2. Xem chi tiết khách sạn + danh sách phòng còn trống — User
 *   3. Partner tạo mới Accommodation/Room — PENDING
 *   4. Admin duyệt/từ chối Accommodation
 *   5. Partner xem danh sách accommodation của mình
 */
@SuppressWarnings("null")
@Service
public class AccommodationService {

    private static final List<BookingStatus> ACTIVE_OCCUPY_STATUSES = List.of(
            BookingStatus.PENDING_PAYMENT,
            BookingStatus.PENDING_ADMIN_APPROVAL,
            BookingStatus.CONFIRMED,
            BookingStatus.CHECKED_IN
    );

    private static final Set<String> IMPORTANT_AMENITIES_REQUIRING_REVIEW = Set.of(
            "WiFi miễn phí",
            "Máy lạnh",
            "Phòng tắm riêng",
            "Thang máy",
            "Bãi đỗ xe",
            "Nhà hàng",
            "Hồ bơi chung",
            "Hồ bơi riêng",
            "Spa / Massage",
            "Két an toàn"
    );

    private final AccommodationRepository accommodationRepository;
    private final RoomRepository roomRepository;
    private final AmenityRepository amenityRepository;
    private BookingRepository bookingRepository;
    private RoomChildAgeRuleRepository roomChildAgeRuleRepository;

    public AccommodationService(AccommodationRepository accommodationRepository,
                                 RoomRepository roomRepository,
                                 AmenityRepository amenityRepository) {
        this.accommodationRepository = accommodationRepository;
        this.roomRepository = roomRepository;
        this.amenityRepository = amenityRepository;
    }

    @Autowired(required = false)
    public void setBookingRepository(BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    @Autowired(required = false)
    public void setRoomChildAgeRuleRepository(RoomChildAgeRuleRepository roomChildAgeRuleRepository) {
        this.roomChildAgeRuleRepository = roomChildAgeRuleRepository;
    }

    private static boolean ownerIsActive(Accommodation accommodation) {
        return accommodation.getOwner() == null || "ACTIVE".equals(accommodation.getOwner().getStatus());
    }

    public boolean canManageAccommodation(User partner, Accommodation accommodation) {
        return isManagedByPartner(accommodation, partner);
    }

    private static boolean isManagedByPartner(Accommodation accommodation, User partner) {
        if (accommodation == null || partner == null || partner.getId() == null) {
            return false;
        }
        if (partner.getPartnerPropertyType() == null || accommodation.getPropertyType() == null) {
            return false;
        }
        return accommodation.getOwner() != null
                && accommodation.getOwner().getId() != null
                && accommodation.getOwner().getId().equals(partner.getId())
                && accommodation.getPropertyType() == partner.getPartnerPropertyType();
    }

    private static void validateManagedAccommodation(User partner, Accommodation accommodation) {
        if (accommodation == null || accommodation.getOwner() == null
                || partner == null || partner.getId() == null
                || !accommodation.getOwner().getId().equals(partner.getId())) {
            throw new RuntimeException("Bạn không có quyền thao tác cơ sở lưu trú này!");
        }
        if (partner.getPartnerPropertyType() == null) {
            throw new RuntimeException("Tài khoản partner chưa đăng ký loại lưu trú. Liên hệ Admin.");
        }
        if (accommodation.getPropertyType() != partner.getPartnerPropertyType()) {
            throw new RuntimeException("Tài khoản " + partner.getPartnerPropertyType().name()
                    + " chỉ được quản lý cơ sở loại " + partner.getPartnerPropertyType().name()
                    + ". Cơ sở này đang là "
                    + (accommodation.getPropertyType() != null ? accommodation.getPropertyType().name() : "N/A") + ".");
        }
    }

    private static boolean matchesKeyword(Accommodation accommodation, String keyword) {
        return DestinationAliasUtil.matchesTextOrDestination(accommodation.getName(), keyword)
                || DestinationAliasUtil.matchesTextOrDestination(accommodation.getCity(), keyword)
                || DestinationAliasUtil.matchesTextOrDestination(accommodation.getAddress(), keyword);
    }

    private static boolean isRoomOpenForOnlineBooking(Room room) {
        return room != null && Boolean.TRUE.equals(room.getAvailableForBooking());
    }

    // ─── AMENITIES ────────────────────────────────────────────────────────────

    /** Lấy tất cả tiện nghi, nhóm theo category để render checkbox trên form */
    public List<Amenity> getAllAmenities() {
        return amenityRepository.findAllByOrderByCategoryAscNameAsc();
    }

    /** Cập nhật tiện nghi cho phòng đã có */
    @Transactional
    public Room updateRoomAmenities(User partner, Long roomId, List<Long> amenityIds) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy phòng!"));
        validateManagedAccommodation(partner, room.getAccommodation());
        Set<String> oldAmenityNames = room.getAmenities() == null ? Set.of()
                : room.getAmenities().stream()
                        .map(Amenity::getName)
                        .filter(name -> name != null && !name.isBlank())
                        .collect(java.util.stream.Collectors.toSet());
        List<Amenity> amenities = amenityIds == null ? new ArrayList<>()
                : amenityRepository.findAllById(amenityIds);
        boolean needsAdminReview = room.getApprovalStatus() == ApprovalStatus.APPROVED
                && removesImportantAmenity(oldAmenityNames, amenities);
        room.setAmenities(amenities);
        if (needsAdminReview) {
            room.setApprovalStatus(ApprovalStatus.PENDING);
            room.setAvailableForBooking(false);
        }
        return roomRepository.save(room);
    }

    private boolean removesImportantAmenity(Set<String> oldAmenityNames, List<Amenity> newAmenities) {
        Set<String> newAmenityNames = newAmenities == null ? Set.of()
                : newAmenities.stream()
                        .map(Amenity::getName)
                        .filter(name -> name != null && !name.isBlank())
                        .collect(java.util.stream.Collectors.toSet());
        return IMPORTANT_AMENITIES_REQUIRING_REVIEW.stream()
                .anyMatch(name -> oldAmenityNames.contains(name) && !newAmenityNames.contains(name));
    }

    // ─── USER: Tìm kiếm & xem accommodation ─────────────────────────────────

    /**
     * Tìm kiếm khách sạn đã được duyệt.
     *
     * @param keyword từ khóa tìm kiếm (tên hoặc thành phố), có thể null/rỗng
     * @return danh sách hotel đã APPROVED
     */
    public List<Accommodation> searchHotels(String keyword) {
        return searchByType(PropertyType.HOTEL, keyword);
    }

    /**
     * Lấy chi tiết 1 accommodation theo ID.
     */
    public Optional<Accommodation> getById(Long id) {
        return accommodationRepository.findById(id);
    }

    /**
     * Lấy danh sách phòng đang mở bán và có tồn kho vật lý dương của 1 cơ sở lưu trú.
     * Tính theo tổng phòng thực tế (availableQuantity + activeBookings) vì đơn rải rác
     * ở nhiều ngày khác nhau có thể làm availableQuantity trên bản ghi Room âm.
     */
    public List<Room> getAvailableRooms(Accommodation accommodation) {
        java.util.Map<Long, Integer> activeByRoom = resolveActiveBookingQtyByRoom();
        return getAllApprovedRooms(accommodation)
                .stream()
                .filter(room -> resolveTotalPhysicalQuantity(room, activeByRoom) > 0)
                .toList();
    }

    /**
     * Lấy tất cả phòng APPROVED của 1 accommodation — dùng khi user đã chọn ngày (hiện cả phòng FULL).
     */
    public List<Room> getAllApprovedRooms(Accommodation accommodation) {
        return roomRepository.findByAccommodationAndApprovalStatus(accommodation, ApprovalStatus.APPROVED)
                .stream()
                .filter(AccommodationService::isRoomOpenForOnlineBooking)
                .toList();
    }

    /**
     * Lấy phòng theo ID.
     */
    public Optional<Room> getRoomById(Long roomId) {
        return roomRepository.findById(roomId);
    }

    /**
     * Lấy tất cả phòng APPROVED của partner — dùng khi gắn voucher Admin phát hành.
     */
    public List<Room> getApprovedRoomsForPartner(User partner) {
        return roomRepository.findByAccommodation_OwnerAndApprovalStatus(partner, ApprovalStatus.APPROVED)
                .stream()
                .filter(room -> isManagedByPartner(room.getAccommodation(), partner))
                .toList();
    }

    /**
     * Partner bật/tắt nhanh trạng thái mở bán online của phòng/căn.
     * Không thay đổi availableQuantity để tránh sai lịch sử quota và quyết toán.
     */
    @Transactional
    public Room toggleRoomBookingAvailability(User partner, Long roomId) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy phòng/căn!"));
        validateManagedAccommodation(partner, room.getAccommodation());
        if (room.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new RuntimeException("Chỉ phòng/căn đã được Admin duyệt mới có thể bật/tắt mở bán.");
        }

        boolean currentlyOpen = Boolean.TRUE.equals(room.getAvailableForBooking());
        if (currentlyOpen && bookingRepository != null) {
            long pendingTourHolds = bookingRepository
                    .countByRoom_IdAndTripOrderIsNotNullAndBookingStatusInAndCheckOutGreaterThanEqual(
                            roomId, List.of(BookingStatus.PENDING_PAYMENT), LocalDate.now());
            if (pendingTourHolds > 0) {
                throw new RuntimeException(
                        "Phòng đang có giao dịch giữ chỗ Tour/Combo chờ thanh toán, chưa thể ngừng mở bán lúc này.");
            }
        }
        room.setAvailableForBooking(!currentlyOpen);
        return roomRepository.save(room);
    }

    /**
     * Tìm kiếm nơi lưu trú đã duyệt THEO LOẠI HÌNH.
     */
    public List<Accommodation> searchByType(PropertyType type, String keyword) {
        List<Accommodation> approvedActive = accommodationRepository
                .findByPropertyTypeAndApprovalStatus(type, ApprovalStatus.APPROVED)
                .stream()
                .filter(AccommodationService::ownerIsActive)
                .filter(this::hasUserVisibleRoom)
                .collect(java.util.stream.Collectors.toList());

        String normalizedKeyword = DestinationAliasUtil.normalizeText(keyword);
        if (normalizedKeyword.isBlank()) {
            return approvedActive;
        }

        return approvedActive.stream()
                .filter(a -> matchesKeyword(a, keyword))
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * Tìm kiếm tất cả loại hình lưu trú đã duyệt (HOTEL, RESORT, VILLA, HOMESTAY) theo từ khóa điểm đến.
     */
    public List<Accommodation> searchAllTypes(String keyword) {
        java.util.Map<Long, Accommodation> byId = new java.util.LinkedHashMap<>();
        for (PropertyType type : PropertyType.values()) {
            for (Accommodation acc : searchByType(type, keyword)) {
                if (acc.getId() != null) {
                    byId.putIfAbsent(acc.getId(), acc);
                }
            }
        }
        return byId.values().stream()
                .sorted(java.util.Comparator.comparing(
                        Accommodation::getRating,
                        java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                .toList();
    }

    public boolean hasUserVisibleRoom(Accommodation accommodation) {
        if (accommodation == null) {
            return false;
        }
        return roomRepository.findByAccommodationAndApprovalStatus(accommodation, ApprovalStatus.APPROVED)
                .stream()
                .anyMatch(AccommodationService::isRoomOpenForOnlineBooking);
    }

    // ─── PARTNER: Quản lý accommodation của mình ─────────────────────────────

    /**
     * Lấy tất cả accommodation thuộc 1 partner.
     * Partner xem toàn bộ listing của mình (PENDING, APPROVED, REJECTED).
     */
    public List<Accommodation> getAccommodationsByOwner(User partner) {
        return accommodationRepository.findByOwner(partner).stream()
                .filter(accommodation -> isManagedByPartner(accommodation, partner))
                .toList();
    }

    /**
     * Partner tạo mới Accommodation.
     *
     * Rule:
     *   - approvalStatus = PENDING (chờ quản trị viên duyệt)
     *   - propertyType phải khớp với partner.partnerPropertyType
     *   - owner = partner hiện tại
     *
     * @return Accommodation vừa tạo
     * @throws RuntimeException nếu vi phạm business rule
     */
    @Transactional
    public Accommodation createAccommodation(User partner,
                                              String name, String address, String city,
                                              String description, String thumbnailUrl,
                                              PropertyType propertyType) {
        // Validate: partner phải có partnerPropertyType được set
        if (partner.getPartnerPropertyType() == null) {
            throw new RuntimeException("Tài khoản partner chưa đăng ký loại lưu trú. Liên hệ Admin.");
        }

        // Business rule: partner chỉ tạo đúng loại lưu trú đã đăng ký
        if (propertyType != partner.getPartnerPropertyType()) {
            throw new RuntimeException(
                "Partner chỉ được tạo loại lưu trú đã đăng ký: "
                + partner.getPartnerPropertyType().name()
                + ". Bạn đang cố tạo: " + propertyType.name());
        }

        Accommodation acc = new Accommodation();
        acc.setName(name.trim());
        acc.setAddress(address != null ? address.trim() : "");
        acc.setCity(city != null ? city.trim() : "");
        acc.setDescription(description != null ? description.trim() : "");
        acc.setThumbnailUrl(thumbnailUrl != null ? thumbnailUrl.trim() : "");
        acc.setPropertyType(propertyType);
        acc.setApprovalStatus(ApprovalStatus.PENDING); // chờ quản trị viên duyệt
        acc.setOwner(partner);
        acc.setStarRating(null);
        acc.setRating(0.0);
        acc.setReviewCount(0);

        return accommodationRepository.save(acc);
    }

    /**
     * Partner tạo mới Room cho accommodation đã APPROVED của mình.
     *
     * Rule:
     *   - Accommodation phải thuộc partner (kiểm tra owner)
     *   - Accommodation phải APPROVED — không tạo phòng cho listing chưa duyệt
     *
     * @param roomCategory           Loại phòng (STANDARD/DELUXE/VIP/...), mặc định STANDARD nếu null
     * @param commissionRateOverride Commission riêng (%), null = dùng mặc định theo PropertyType
     * @return Room vừa tạo
     */
    @Transactional
    public Room createRoom(User partner, Long accommodationId,
                           String roomCode, String roomName, String bedType,
                           Integer capacity, BigDecimal pricePerNight,
                           Integer availableQuantity, String imageUrl, String description,
                           RoomCategory roomCategory, BigDecimal commissionRateOverride,
                           List<Long> amenityIds) {

        // Kiểm tra accommodation tồn tại và thuộc partner
        Accommodation acc = accommodationRepository.findByIdAndOwner(accommodationId, partner)
                .orElseThrow(() -> new RuntimeException(
                    "Không tìm thấy cơ sở lưu trú hoặc bạn không có quyền thêm phòng!"));
        validateManagedAccommodation(partner, acc);

        // Accommodation phải APPROVED mới được thêm phòng
        if (acc.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new RuntimeException(
                "Cơ sở lưu trú chưa được Admin duyệt! Vui lòng chờ Admin duyệt trước khi thêm phòng.");
        }

        // Kiểm tra roomCode unique
        if (roomRepository.existsByRoomCode(roomCode.trim())) {
            throw new RuntimeException("Mã phòng '" + roomCode + "' đã tồn tại! Vui lòng dùng mã khác.");
        }

        // Validate commissionRateOverride: 0 <= rate <= 100
        if (commissionRateOverride != null) {
            if (commissionRateOverride.compareTo(BigDecimal.ZERO) < 0
                    || commissionRateOverride.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new RuntimeException("Commission override phải từ 0% đến 100%!");
            }
        }

        Room room = new Room();
        room.setRoomCode(roomCode.trim().toUpperCase());
        room.setRoomName(roomName.trim());
        room.setBedType(bedType != null ? bedType.trim() : "");
        room.setCapacity(capacity);
        room.setPricePerNight(pricePerNight);
        room.setAvailableQuantity(availableQuantity);
        room.setImageUrl(imageUrl != null ? imageUrl.trim() : "");
        room.setDescription(description != null ? description.trim() : "");
        room.setAccommodation(acc);
        room.setApprovalStatus(ApprovalStatus.PENDING); // Partner tạo → chờ Admin duyệt

        // v2: RoomCategory và commissionRateOverride
        room.setRoomCategory(roomCategory != null ? roomCategory : RoomCategory.STANDARD);
        room.setCommissionRateOverride(commissionRateOverride); // null = dùng default

        // Gắn tiện nghi nếu có
        if (amenityIds != null && !amenityIds.isEmpty()) {
            List<Amenity> amenities = amenityRepository.findAllById(amenityIds);
            room.setAmenities(amenities);
        }

        return roomRepository.save(room);
    }

    /**
     * Partner cập nhật cơ sở lưu trú khi đang PENDING hoặc REJECTED (tự chuyển lại PENDING nếu bị từ chối).
     * Cơ sở đã APPROVED cần gửi yêu cầu qua Admin hỗ trợ để tránh sai lệch lịch sử booking.
     */
    @Transactional
    public Accommodation updateAccommodationByPartner(User partner, Long accommodationId,
                                                      String name, String address, String city,
                                                      String description, String thumbnailUrl) {
        Accommodation acc = accommodationRepository.findByIdAndOwner(accommodationId, partner)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy cơ sở lưu trú hoặc bạn không có quyền chỉnh sửa!"));
        validateManagedAccommodation(partner, acc);
        if (acc.getApprovalStatus() == ApprovalStatus.APPROVED) {
            throw new RuntimeException("Cơ sở đã được Admin duyệt. Vui lòng gửi ticket Hỗ trợ nếu cần sửa thông tin cơ bản.");
        }
        if (name == null || name.isBlank()) {
            throw new RuntimeException("Tên cơ sở lưu trú không được để trống.");
        }
        acc.setName(name.trim());
        acc.setAddress(address != null ? address.trim() : "");
        acc.setCity(city != null ? city.trim() : "");
        acc.setDescription(description != null ? description.trim() : "");
        if (thumbnailUrl != null && !thumbnailUrl.isBlank()) {
            acc.setThumbnailUrl(thumbnailUrl.trim());
        }
        if (acc.getApprovalStatus() == ApprovalStatus.REJECTED) {
            acc.setApprovalStatus(ApprovalStatus.PENDING);
        }
        return accommodationRepository.save(acc);
    }

    /**
     * Partner gửi/cập nhật tọa độ GPS thật cho cơ sở lưu trú mình sở hữu.
     * Đặt coordinateVerified = false để Admin kiểm tra/xác thực trước khi bật dẫn đường AR.
     */
    @Transactional
    public Accommodation updateCoordinatesByPartner(User partner, Long accommodationId,
                                                      Double latitude, Double longitude,
                                                      Double entranceLatitude, Double entranceLongitude) {
        Accommodation acc = accommodationRepository.findByIdAndOwner(accommodationId, partner)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy cơ sở lưu trú hoặc bạn không có quyền chỉnh sửa!"));
        validateManagedAccommodation(partner, acc);
        applyValidatedCoordinates(acc, latitude, longitude, entranceLatitude, entranceLongitude, false);
        return accommodationRepository.save(acc);
    }

    /**
     * Admin cập nhật và xác thực tọa độ GPS thật cho cơ sở lưu trú.
     */
    @Transactional
    public Accommodation updateCoordinatesByAdmin(Long accommodationId,
                                                    Double latitude, Double longitude,
                                                    Double entranceLatitude, Double entranceLongitude,
                                                    Boolean verified) {
        Accommodation acc = accommodationRepository.findById(accommodationId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cơ sở lưu trú #" + accommodationId));
        applyValidatedCoordinates(acc, latitude, longitude, entranceLatitude, entranceLongitude, Boolean.TRUE.equals(verified));
        return accommodationRepository.save(acc);
    }

    private static void applyValidatedCoordinates(Accommodation acc,
                                                  Double latitude, Double longitude,
                                                  Double entranceLatitude, Double entranceLongitude,
                                                  boolean verified) {
        GeoCoordinateValidator.validatePairOrBothNull(latitude, longitude, "Tọa độ cơ sở lưu trú");
        GeoCoordinateValidator.validatePairOrBothNull(entranceLatitude, entranceLongitude, "Tọa độ cổng đón");
        acc.setLatitude(latitude);
        acc.setLongitude(longitude);
        acc.setEntranceLatitude(entranceLatitude);
        acc.setEntranceLongitude(entranceLongitude);

        boolean hasNavCoords = GeoCoordinateValidator.isFiniteCoordinate(
                acc.resolveNavigationLatitude(), acc.resolveNavigationLongitude());
        if (verified && !hasNavCoords) {
            throw new IllegalArgumentException("Phải nhập tọa độ GPS hợp lệ trước khi xác thực.");
        }
        acc.setCoordinateVerified(verified && hasNavCoords);
    }

    /**
     * Partner cập nhật thông tin loại phòng / căn của mình (tên, giường, sức chứa, giá, số lượng, phân loại, mô tả).
     */
    @Transactional
    public Room updateRoomByPartner(User partner, Long roomId,
                                    String roomName, String bedType, Integer capacity,
                                    BigDecimal pricePerNight, Integer availableQuantity,
                                    RoomCategory roomCategory, String description, String imageUrl) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy phòng/căn!"));
        validateManagedAccommodation(partner, room.getAccommodation());
        if (roomName == null || roomName.isBlank()) {
            throw new RuntimeException("Tên phòng/căn không được để trống.");
        }
        if (capacity == null || capacity < 1) {
            throw new RuntimeException("Sức chứa tối đa phải từ 1 người trở lên.");
        }
        if (pricePerNight == null || pricePerNight.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("Giá mỗi đêm phải lớn hơn 0.");
        }
        if (availableQuantity == null || availableQuantity < 0) {
            throw new RuntimeException("Số lượng phòng trống không hợp lệ.");
        }

        if (bookingRepository != null && room.getCapacity() != null && capacity < room.getCapacity()) {
            long activeTourRoomBookings = bookingRepository
                    .countByRoom_IdAndTripOrderIsNotNullAndBookingStatusInAndCheckOutGreaterThanEqual(
                            roomId,
                            List.of(BookingStatus.PENDING_PAYMENT, BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN),
                            LocalDate.now());
            if (activeTourRoomBookings > 0) {
                throw new RuntimeException(
                        "Không thể giảm sức chứa phòng xuống dưới " + room.getCapacity()
                                + " người khi đang có " + activeTourRoomBookings + " đơn lưu trú Tour/Combo hiệu lực.");
            }
        }

        int nextAvailableQuantity = availableQuantity;
        if (bookingRepository != null && room.getId() != null) {
            List<BookingStatus> occupyStatuses = List.of(
                    BookingStatus.PENDING_PAYMENT,
                    BookingStatus.PENDING_ADMIN_APPROVAL,
                    BookingStatus.CONFIRMED,
                    BookingStatus.CHECKED_IN
            );
            int occupiedCurrentOrFuture = bookingRepository.sumOverlappingQtyForRoom(
                    roomId,
                    LocalDate.now(),
                    LocalDate.of(2099, 12, 31),
                    occupyStatuses
            );
            if (availableQuantity < occupiedCurrentOrFuture) {
                throw new RuntimeException(
                        "Không thể giảm tổng số phòng xuống " + availableQuantity
                                + " vì đang có " + occupiedCurrentOrFuture + " phòng được giữ chỗ/đặt hiệu lực.");
            }
            int sumAllActive = bookingRepository.sumActiveQtyForRoom(roomId, occupyStatuses);
            nextAvailableQuantity = availableQuantity - sumAllActive;
        }

        room.setRoomName(roomName.trim());
        room.setBedType(bedType != null ? bedType.trim() : "");
        room.setCapacity(capacity);
        room.setPricePerNight(pricePerNight);
        room.setAvailableQuantity(nextAvailableQuantity);
        if (roomCategory != null) {
            room.setRoomCategory(roomCategory);
        }
        room.setDescription(description != null ? description.trim() : "");
        if (imageUrl != null && !imageUrl.isBlank()) {
            room.setImageUrl(imageUrl.trim());
        }
        if (room.getApprovalStatus() == ApprovalStatus.REJECTED) {
            room.setApprovalStatus(ApprovalStatus.PENDING);
        }
        return roomRepository.save(room);
    }

    // ─── ADMIN: Duyệt/từ chối accommodation ──────────────────────────────────

    /**
     * Admin lấy danh sách tất cả accommodation (có thể lọc theo status).
     */
    public List<Accommodation> getAllAccommodationsForAdmin() {
        return accommodationRepository.findAllByOrderByCreatedAtDesc();
    }

    /**
     * Admin lấy danh sách accommodation đang PENDING.
     */
    public List<Accommodation> getPendingAccommodations() {
        return accommodationRepository.findByApprovalStatusOrderByCreatedAtDesc(ApprovalStatus.PENDING);
    }

    /**
     * Admin duyệt accommodation → APPROVED.
     * Sau khi duyệt, User mới thấy listing này trên /accommodations.
     */
    @Transactional
    public Accommodation approveAccommodation(Long id) {
        Accommodation acc = accommodationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy nơi lưu trú!"));
        if (acc.getApprovalStatus() == ApprovalStatus.APPROVED) {
            throw new RuntimeException("Nơi lưu trú này đã được duyệt rồi!");
        }
        acc.setApprovalStatus(ApprovalStatus.APPROVED);
        return accommodationRepository.save(acc);
    }

    /**
     * Admin từ chối accommodation → REJECTED (không lý do).
     */
    @Transactional
    public Accommodation rejectAccommodation(Long id) {
        return rejectAccommodation(id, null);
    }

    /**
     * Admin từ chối accommodation → REJECTED (có lý do).
     * Lưu lý do vào description nếu có.
     */
    @Transactional
    public Accommodation rejectAccommodation(Long id, String rejectReason) {
        Accommodation acc = accommodationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy nơi lưu trú!"));
        acc.setApprovalStatus(ApprovalStatus.REJECTED);
        if (rejectReason != null && !rejectReason.isBlank()) {
            String existing = acc.getDescription() != null ? acc.getDescription() : "";
            acc.setDescription(existing + " [Admin từ chối: " + rejectReason.trim() + "]");
        }
        return accommodationRepository.save(acc);
    }

    /**
     * Thống kê accommodation cho admin.
     */
    public long countPendingAccommodations() {
        return accommodationRepository.countByApprovalStatus(ApprovalStatus.PENDING);
    }

    public long countApprovedAccommodations() {
        return accommodationRepository.countByApprovalStatus(ApprovalStatus.APPROVED);
    }

    public long countRejectedAccommodations() {
        return accommodationRepository.countByApprovalStatus(ApprovalStatus.REJECTED);
    }

    // ─── ADMIN: Duyệt/từ chối Room ────────────────────────────────────────────

    /**
     * Admin lấy tất cả phòng (mọi trạng thái).
     */
    public List<Room> getAllRoomsForAdmin() {
        return roomRepository.findAllWithAccommodationOrderByIdDesc().stream()
                .filter(room -> !isLegacySeedRoom(room))
                .toList();
    }

    private boolean isLegacySeedRoom(Room room) {
        if (room == null) {
            return false;
        }
        String roomCode = room.getRoomCode() != null ? room.getRoomCode().toUpperCase() : "";
        String roomName = room.getRoomName() != null ? room.getRoomName().toUpperCase() : "";
        Accommodation accommodation = room.getAccommodation();
        String accName = accommodation != null && accommodation.getName() != null
                ? accommodation.getName().toUpperCase() : "";
        return roomCode.contains("SEED-WALLET")
                || roomName.contains("SEED STANDARD SETTLEMENT ROOM")
                || accName.contains("[SEED WALLET]")
                || accName.contains("SETTLEMENT HOTEL");
    }

    /**
     * Admin duyệt phòng → APPROVED.
     * Sau khi duyệt, User mới thấy và đặt được phòng này.
     */
    @Transactional
    public Room approveRoom(Long roomId) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy phòng!"));
        if (room.getApprovalStatus() == ApprovalStatus.APPROVED) {
            throw new RuntimeException("Phòng này đã được duyệt rồi!");
        }
        // Guard: accommodation cha phải đã APPROVED mới được duyệt phòng
        if (room.getAccommodation() == null
                || room.getAccommodation().getApprovalStatus() != ApprovalStatus.APPROVED) {
            String parentName = room.getAccommodation() != null && room.getAccommodation().getName() != null
                    ? room.getAccommodation().getName()
                    : "không xác định";
            throw new RuntimeException(
                "Chỉ được duyệt phòng khi cơ sở lưu trú cha đã được Admin duyệt! " +
                "Cơ sở '" + parentName + "' hiện chưa được duyệt.");
        }
        room.setApprovalStatus(ApprovalStatus.APPROVED);
        room.setAvailableForBooking(true);
        return roomRepository.save(room);
    }

    /**
     * Admin từ chối phòng → REJECTED (không lý do).
     */
    @Transactional
    public Room rejectRoom(Long roomId) {
        return rejectRoom(roomId, null);
    }

    /**
     * Admin từ chối phòng → REJECTED (có lý do).
     */
    @Transactional
    public Room rejectRoom(Long roomId, String rejectReason) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy phòng!"));
        room.setApprovalStatus(ApprovalStatus.REJECTED);
        if (rejectReason != null && !rejectReason.isBlank()) {
            String existing = room.getDescription() != null ? room.getDescription() : "";
            room.setDescription(existing + " [Admin từ chối: " + rejectReason.trim() + "]");
        }
        return roomRepository.save(room);
    }

    /**
     * Thống kê phòng cho admin dashboard.
     */
    public long countPendingRooms() {
        return roomRepository.countByApprovalStatus(ApprovalStatus.PENDING);
    }

    public long countApprovedRooms() {
        return roomRepository.countByApprovalStatus(ApprovalStatus.APPROVED);
    }

    @Transactional(readOnly = true)
    public List<RoomChildAgeRule> getRoomChildAgeRules(Room room) {
        if (room == null || room.getId() == null) {
            return List.of();
        }
        if (roomChildAgeRuleRepository != null) {
            return roomChildAgeRuleRepository.findByRoom_IdOrderByMinAgeInclusiveAsc(room.getId());
        }
        return org.hibernate.Hibernate.isInitialized(room.getChildAgeRules()) && room.getChildAgeRules() != null
                ? room.getChildAgeRules()
                : List.of();
    }

    @Transactional(readOnly = true)
    public java.util.Map<Long, List<RoomChildAgeRule>> getRoomChildAgeRulesMap(List<Room> rooms) {
        if (rooms == null || rooms.isEmpty() || roomChildAgeRuleRepository == null) {
            return java.util.Map.of();
        }
        List<Long> ids = rooms.stream().map(Room::getId).filter(java.util.Objects::nonNull).toList();
        if (ids.isEmpty()) {
            return java.util.Map.of();
        }
        java.util.Map<Long, List<RoomChildAgeRule>> map = new java.util.HashMap<>();
        for (RoomChildAgeRule rule : roomChildAgeRuleRepository.findByRoom_IdInOrderByRoom_IdAscMinAgeInclusiveAsc(ids)) {
            if (rule.getRoom() != null && rule.getRoom().getId() != null) {
                map.computeIfAbsent(rule.getRoom().getId(), k -> new ArrayList<>()).add(rule);
            }
        }
        return map;
    }

    @Transactional
    public Room updateRoomChildPolicy(User partner,
                                      Long roomId,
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
                                      List<RoomChildAgeRuleInput> ageRuleInputs) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy phòng/căn!"));
        validateManagedAccommodation(partner, room.getAccommodation());
        applyRoomChildPolicy(room, includedAdults, includedChildren, maxAdults, maxChildren, maxOccupancy,
                extraAdultFee, maxFreeChildren, freeChildMaxAge, adultAgeThreshold, childPolicyMode,
                childFeeValue, extraBedAvailable, extraBedFee, childPolicyConfigured, ageRuleInputs);
        return roomRepository.save(room);
    }

    @Transactional
    public void applyRoomChildPolicy(Room room,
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
                                     List<RoomChildAgeRuleInput> ageRuleInputs) {
        if (room == null) {
            return;
        }
        boolean hasAnyPolicyInput = includedAdults != null || includedChildren != null || maxAdults != null
                || maxChildren != null || maxOccupancy != null || extraAdultFee != null
                || maxFreeChildren != null || freeChildMaxAge != null || adultAgeThreshold != null
                || (childPolicyMode != null && !childPolicyMode.isBlank()) || childFeeValue != null
                || extraBedAvailable != null || extraBedFee != null
                || Boolean.TRUE.equals(childPolicyConfigured)
                || (ageRuleInputs != null);
        if (!hasAnyPolicyInput) {
            return;
        }

        if (maxOccupancy != null) room.setMaxOccupancy(maxOccupancy);
        else if (room.getMaxOccupancy() == null) room.setMaxOccupancy(room.resolveMaxOccupancy());

        if (maxAdults != null) room.setMaxAdults(maxAdults);
        else if (room.getMaxAdults() == null) room.setMaxAdults(room.resolveMaxAdults());

        if (includedAdults != null) room.setIncludedAdults(includedAdults);
        else if (room.getIncludedAdults() == null) room.setIncludedAdults(room.resolveIncludedAdults());

        if (includedChildren != null) room.setIncludedChildren(includedChildren);
        else if (room.getIncludedChildren() == null) room.setIncludedChildren(0);

        if (maxChildren != null) room.setMaxChildren(maxChildren);
        else if (room.getMaxChildren() == null) room.setMaxChildren(room.resolveMaxChildren());

        if (extraAdultFee != null) room.setExtraAdultFee(extraAdultFee);
        if (maxFreeChildren != null) room.setMaxFreeChildren(maxFreeChildren);
        if (freeChildMaxAge != null) room.setFreeChildMaxAge(freeChildMaxAge);
        if (adultAgeThreshold != null) room.setAdultAgeThreshold(adultAgeThreshold);
        else if (room.getAdultAgeThreshold() == null) room.setAdultAgeThreshold(16);

        if (childPolicyMode != null && !childPolicyMode.isBlank()) {
            try {
                room.setChildPolicyMode(ChildPricingType.valueOf(childPolicyMode.trim().toUpperCase()));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Chế độ tính giá trẻ em không hợp lệ: " + childPolicyMode);
            }
        }
        if (childFeeValue != null) room.setChildFeeValue(childFeeValue);
        if (extraBedAvailable != null) room.setExtraBedAvailable(extraBedAvailable);
        if (extraBedFee != null) room.setExtraBedFee(extraBedFee);

        List<RoomChildAgeRule> parsedRules;
        if (ageRuleInputs != null) {
            parsedRules = new ArrayList<>();
            for (RoomChildAgeRuleInput in : ageRuleInputs) {
                RoomChildAgeRule rule = new RoomChildAgeRule();
                rule.setRoom(room);
                rule.setMinAgeInclusive(in.minAgeInclusive());
                rule.setMaxAgeExclusive(in.maxAgeExclusive());
                try {
                    rule.setPricingType(ChildPricingType.valueOf(in.pricingType().trim().toUpperCase()));
                } catch (Exception ex) {
                    throw new IllegalArgumentException("Hình thức tính phí nhóm tuổi không hợp lệ: " + in.pricingType());
                }
                rule.setFeeValue(in.feeValue() != null ? in.feeValue() : BigDecimal.ZERO);
                rule.setChargeUnit(in.chargeUnit() != null && !in.chargeUnit().isBlank()
                        ? in.chargeUnit().trim().toUpperCase() : "PER_NIGHT");
                rule.setBeddingCondition(in.beddingCondition() != null && !in.beddingCondition().isBlank()
                        ? in.beddingCondition().trim().toUpperCase() : "ANY");
                rule.setCountsTowardFreeQuota(Boolean.TRUE.equals(in.countsTowardFreeQuota()));
                parsedRules.add(rule);
            }
        } else {
            parsedRules = getRoomChildAgeRules(room);
        }

        PricingPolicyValidator.validateRoomPolicy(room, parsedRules);

        if (ageRuleInputs != null && room.getId() != null && roomChildAgeRuleRepository != null) {
            roomChildAgeRuleRepository.deleteByRoom_Id(room.getId());
            if (!parsedRules.isEmpty()) {
                roomChildAgeRuleRepository.saveAll(parsedRules);
            }
        }
        if (ageRuleInputs != null) {
            room.getChildAgeRules().clear();
            room.getChildAgeRules().addAll(parsedRules);
        }
        room.setChildPolicyConfigured(childPolicyConfigured != null ? childPolicyConfigured : true);
        int curVer = room.getChildPolicyVersion() != null ? room.getChildPolicyVersion() : 1;
        room.setChildPolicyVersion(curVer + 1);
    }

    public boolean canAccommodationServeGuests(Accommodation acc, int adults, int children, int roomQuantity) {
        if (acc == null) {
            return false;
        }
        return canAccommodationServeGuests(acc, adults, children, roomQuantity, resolveActiveBookingQtyByRoom());
    }

    public List<Accommodation> filterAccommodationsServingGuests(
            List<Accommodation> candidates,
            int adults,
            int children,
            int roomQuantity) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        java.util.Map<Long, Integer> activeByRoom = resolveActiveBookingQtyByRoom();
        return candidates.stream()
                .filter(acc -> canAccommodationServeGuests(acc, adults, children, roomQuantity, activeByRoom))
                .toList();
    }

    private boolean canAccommodationServeGuests(Accommodation acc,
                                                int adults,
                                                int children,
                                                int roomQuantity,
                                                java.util.Map<Long, Integer> activeByRoom) {
        if (acc == null) {
            return false;
        }
        int safeRooms = Math.max(1, roomQuantity);
        int safeAdults = Math.max(1, adults);
        int safeChildren = Math.max(0, children);
        int totalGuests = safeAdults + safeChildren;
        return getAllApprovedRooms(acc).stream().anyMatch(room -> {
            if (safeChildren > 0 && room.getChildPolicyMode() == ChildPricingType.NOT_ALLOWED) {
                return false;
            }
            int maxCap = room.resolveMaxOccupancy() * safeRooms;
            int maxAd = room.resolveMaxAdults() * safeRooms;
            int maxCh = room.resolveMaxChildren() * safeRooms;
            int physicalTotalRooms = resolveTotalPhysicalQuantity(room, activeByRoom);
            return totalGuests <= maxCap
                    && safeAdults <= maxAd
                    && safeChildren <= maxCh
                    && physicalTotalRooms >= safeRooms;
        });
    }

    private java.util.Map<Long, Integer> resolveActiveBookingQtyByRoom() {
        if (bookingRepository == null) {
            return java.util.Map.of();
        }
        java.util.Map<Long, Integer> activeMap = new java.util.HashMap<>();
        for (Object[] row : bookingRepository.sumActiveBookingsByRoom(ACTIVE_OCCUPY_STATUSES)) {
            if (row != null && row.length >= 2 && row[0] instanceof Number rid) {
                int qty = row[1] instanceof Number q ? q.intValue() : 0;
                activeMap.put(rid.longValue(), qty);
            }
        }
        return activeMap;
    }

    private int resolveTotalPhysicalQuantity(Room room, java.util.Map<Long, Integer> activeByRoom) {
        if (room == null) {
            return 0;
        }
        int rawAvailable = room.getAvailableQuantity() != null ? room.getAvailableQuantity() : 0;
        int activeQty = (room.getId() != null && activeByRoom != null)
                ? activeByRoom.getOrDefault(room.getId(), 0)
                : 0;
        return Math.max(0, rawAvailable + activeQty);
    }
}
