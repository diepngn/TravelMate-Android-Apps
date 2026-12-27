package com.travelmate.service;

import com.travelmate.dto.RoomAvailabilityDto;
import com.travelmate.dto.api.TourLinkDtos.*;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import com.travelmate.service.pricing.PricingDtos.RoomChildPolicyDto;
import com.travelmate.util.DestinationAliasUtil;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TourLinkService {

    private final TourRepository tourRepository;
    private final TourDepartureRepository departureRepository;
    private final TourStaySegmentRepository segmentRepository;
    private final TourAccommodationLinkRepository linkRepository;
    private final AccommodationRepository accommodationRepository;
    private final RoomRepository roomRepository;
    private final TravelDestinationRepository destinationRepository;
    private final AvailabilityService availabilityService;
    private final BookingRepository bookingRepository;
    private RoomChildAgeRuleRepository roomChildAgeRuleRepository;

    @Autowired(required = false)
    public void setRoomChildAgeRuleRepository(RoomChildAgeRuleRepository roomChildAgeRuleRepository) {
        this.roomChildAgeRuleRepository = roomChildAgeRuleRepository;
    }

    public TourLinkService(TourRepository tourRepository,
                           TourDepartureRepository departureRepository,
                           TourStaySegmentRepository segmentRepository,
                           TourAccommodationLinkRepository linkRepository,
                           AccommodationRepository accommodationRepository,
                           RoomRepository roomRepository,
                           TravelDestinationRepository destinationRepository,
                           AvailabilityService availabilityService,
                           BookingRepository bookingRepository) {
        this.tourRepository = tourRepository;
        this.departureRepository = departureRepository;
        this.segmentRepository = segmentRepository;
        this.linkRepository = linkRepository;
        this.accommodationRepository = accommodationRepository;
        this.roomRepository = roomRepository;
        this.destinationRepository = destinationRepository;
        this.availabilityService = availabilityService;
        this.bookingRepository = bookingRepository;
    }

    // ─── Admin: Stay Segments ───────────────────────────────────────────────────

    @Transactional
    public List<TourStaySegmentDto> replaceStaySegments(Long tourId, List<StaySegmentUpsertRequest> requests) {
        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour #" + tourId));
        if (tour.getTourType() == TourType.DAY_TOUR && requests != null && !requests.isEmpty()) {
            throw new IllegalArgumentException("Tour trong ngày không cho phép cấu hình chặng lưu trú qua đêm.");
        }

        List<StaySegmentUpsertRequest> safeRequests = requests != null ? requests : List.of();
        validateSegmentTimeline(tour, safeRequests);

        List<TourStaySegment> existingSegments = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(tourId);
        Map<Integer, TourStaySegment> existingByOrder = new HashMap<>();
        for (TourStaySegment seg : existingSegments) {
            if (seg.getSegmentOrder() != null) {
                existingByOrder.put(seg.getSegmentOrder(), seg);
            }
        }

        List<StaySegmentUpsertRequest> sortedReqs = safeRequests.stream()
                .sorted(Comparator.comparing(StaySegmentUpsertRequest::segmentOrder))
                .toList();
        Set<Integer> requestedOrders = sortedReqs.stream()
                .map(StaySegmentUpsertRequest::segmentOrder)
                .collect(Collectors.toSet());

        List<TourAccommodationLink> existingLinks = linkRepository.findByTour_IdOrderByDisplayOrderAscIdAsc(tourId);
        List<TourStaySegment> toDelete = new ArrayList<>();
        List<TourAccommodationLink> orphanedLinksToDelete = new ArrayList<>();
        for (TourStaySegment seg : existingSegments) {
            if (!requestedOrders.contains(seg.getSegmentOrder())) {
                if (bookingRepository.countByTourStaySegment_Id(seg.getId()) > 0) {
                    throw new IllegalStateException(
                            "Chặng lưu trú '" + seg.getTitle() + "' đã phát sinh đơn đặt phòng, không thể xóa bỏ. "
                                    + "Chỉ được cập nhật nội dung chặng hoặc tạo Tour mới.");
                }
                for (TourAccommodationLink link : existingLinks) {
                    if (link.getSegment() != null && Objects.equals(link.getSegment().getId(), seg.getId())) {
                        orphanedLinksToDelete.add(link);
                    }
                }
                toDelete.add(seg);
            }
        }
        if (!orphanedLinksToDelete.isEmpty()) {
            linkRepository.deleteAllInBatch(orphanedLinksToDelete);
        }
        if (!toDelete.isEmpty()) {
            segmentRepository.deleteAllInBatch(toDelete);
        }

        List<TourStaySegment> saved = new ArrayList<>();
        for (StaySegmentUpsertRequest req : sortedReqs) {
            TravelDestination dest = null;
            if (req.destinationId() != null) {
                dest = destinationRepository.findById(req.destinationId())
                        .orElseThrow(() -> new IllegalArgumentException("Điểm đến #" + req.destinationId() + " không tồn tại."));
            }
            TourStaySegment seg = existingByOrder.getOrDefault(req.segmentOrder(), new TourStaySegment());
            seg.setTour(tour);
            seg.setSegmentOrder(req.segmentOrder());
            seg.setTitle(req.title().trim());
            seg.setDestinationCity(req.destinationCity().trim());
            seg.setDestination(dest);
            seg.setCheckInOffsetDays(req.checkInOffsetDays());
            seg.setNights(req.nights());
            seg.setRequiredStay(req.requiredStay() == null || req.requiredStay());
            seg.setStayIncludedInTourPrice(Boolean.TRUE.equals(req.stayIncludedInTourPrice()));
            seg.setNote(req.note() != null && !req.note().isBlank() ? req.note().trim() : null);
            saved.add(segmentRepository.save(seg));
        }

        return saved.stream().map(s -> toSegmentDto(s, null)).toList();
    }

    // ─── Admin: Link Accommodation ──────────────────────────────────────────────

    @Transactional
    public LinkedAccommodationOptionDto linkAccommodation(Long tourId, LinkAccommodationRequest request) {
        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour #" + tourId));
        Accommodation acc = accommodationRepository.findById(request.accommodationId())
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy cơ sở lưu trú #" + request.accommodationId()));

        if (acc.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new IllegalArgumentException(
                    "Chỉ được liên kết cơ sở lưu trú đã được Admin duyệt (APPROVED). Cơ sở '"
                            + acc.getName() + "' đang ở trạng thái " + acc.getApprovalStatus() + ".");
        }
        if (acc.getOwner() != null && !"ACTIVE".equalsIgnoreCase(acc.getOwner().getStatus())) {
            throw new IllegalArgumentException("Chủ sở hữu cơ sở lưu trú '" + acc.getName() + "' đang bị khóa.");
        }

        TourStaySegment segment = null;
        if (request.segmentId() != null) {
            segment = segmentRepository.findByIdAndTour_Id(request.segmentId(), tourId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Chặng lưu trú #" + request.segmentId() + " không thuộc về tour này."));
            if (!matchesCity(acc.getCity(), segment.getDestinationCity())) {
                throw new IllegalArgumentException(
                        "Cơ sở '" + acc.getName() + "' (" + acc.getCity()
                                + ") không khớp thành phố của chặng (" + segment.getDestinationCity() + ").");
            }
        } else {
            List<TourStaySegment> tourSegments = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(tourId);
            if (!tourSegments.isEmpty()) {
                throw new IllegalArgumentException(
                        "Tour có cấu hình chặng lưu trú: vui lòng chọn cụ thể một chặng lưu trú khi liên kết cơ sở '"
                                + acc.getName() + "'.");
            }
        }

        Room defaultRoom = null;
        if (request.defaultRoomId() != null) {
            defaultRoom = roomRepository.findById(request.defaultRoomId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng #" + request.defaultRoomId()));
            if (defaultRoom.getAccommodation() == null
                    || !Objects.equals(defaultRoom.getAccommodation().getId(), acc.getId())) {
                throw new IllegalArgumentException("Phòng mặc định không thuộc về cơ sở lưu trú đã chọn.");
            }
            if (defaultRoom.getApprovalStatus() != ApprovalStatus.APPROVED
                    || !Boolean.TRUE.equals(defaultRoom.getAvailableForBooking())) {
                throw new IllegalArgumentException("Phòng mặc định chưa được duyệt hoặc đang tạm ngừng mở bán.");
            }
        }

        boolean duplicate = segment != null
                ? linkRepository.existsByTour_IdAndSegment_IdAndAccommodation_Id(tourId, segment.getId(), acc.getId())
                : linkRepository.existsByTour_IdAndSegmentIsNullAndAccommodation_Id(tourId, acc.getId());
        if (duplicate) {
            throw new IllegalArgumentException("Cơ sở '" + acc.getName() + "' đã được liên kết cho vị trí này rồi.");
        }

        BigDecimal discountPct = request.comboDiscountPercent() != null
                ? request.comboDiscountPercent() : BigDecimal.ZERO;

        TourAccommodationLink link = new TourAccommodationLink();
        link.setTour(tour);
        link.setSegment(segment);
        link.setAccommodation(acc);
        link.setDefaultRoom(defaultRoom);
        link.setPackageRole(request.packageRole() != null
                ? request.packageRole()
                : (tour.getTourType() == TourType.DAY_TOUR
                    ? TourAccommodationRole.DAY_USE_SUGGESTION : TourAccommodationRole.STANDARD));
        link.setComboDiscountPercent(discountPct);
        link.setDisplayOrder(request.displayOrder() != null ? request.displayOrder() : 1);
        link.setRecommended(Boolean.TRUE.equals(request.recommended()));
        link.setActive(request.active() == null || request.active());
        link.setSpecialNote(request.specialNote() != null && !request.specialNote().isBlank()
                ? request.specialNote().trim() : null);

        TourAccommodationLink saved = linkRepository.save(link);
        LocalDate previewCheckIn = resolvePreviewDate(tour, segment);
        LocalDate previewCheckOut = resolvePreviewEndDate(segment, previewCheckIn);
        return toLinkedAccommodationOptionDto(saved, previewCheckIn, previewCheckOut);
    }

    @Transactional
    public void unlinkAccommodation(Long tourId, Long linkId) {
        TourAccommodationLink link = linkRepository.findByIdAndTour_Id(linkId, tourId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy liên kết lưu trú #" + linkId));
        linkRepository.delete(link);
    }

    @Transactional(readOnly = true)
    public TourStayOptionsResponse getAdminStayLinksOverview(Long tourId, Long departureId) {
        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour #" + tourId));
        return buildStayOptionsResponse(tour, departureId, false);
    }

    // ─── Public Query 1: Tour -> Linked Accommodations + Real-time Rooms ────────

    @Transactional(readOnly = true)
    public TourStayOptionsResponse getStayOptionsForTour(Long tourId, Long departureId) {
        Tour tour = tourRepository.findById(tourId)
                .filter(Tour::isActive)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour du lịch."));
        LocalDateTime now = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
        boolean hasBookableDep = departureRepository.findByTour_IdOrderByDepartureDateAsc(tour.getId()).stream()
                .anyMatch(d -> d.evaluateAvailability(tour, 1, now).bookable());
        if (!hasBookableDep) {
            throw new EntityNotFoundException("Tour du lịch hiện tạm ngừng hoặc không còn lịch khởi hành khả dụng.");
        }
        return buildStayOptionsResponse(tour, departureId, true);
    }

    // ─── Public Query 2: Accommodation -> Recommended Tours ─────────────────────

    @Transactional(readOnly = true)
    public List<RecommendedTourSuggestionDto> getRecommendedToursForAccommodation(Long accommodationId,
                                                                                   LocalDate checkIn,
                                                                                   LocalDate checkOut) {
        Accommodation acc = accommodationRepository.findById(accommodationId)
                .filter(a -> a.getApprovalStatus() == ApprovalStatus.APPROVED)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy nơi lưu trú."));

        LocalDateTime now = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
        LocalDate today = now.toLocalDate();
        List<TourAccommodationLink> directLinks = linkRepository.findByAccommodation_IdAndActiveTrue(accommodationId);
        Map<Long, TourAccommodationLink> bestDirectLinkByTourId = new LinkedHashMap<>();
        for (TourAccommodationLink link : directLinks) {
            if (link.getTour() != null && link.getTour().isActive()) {
                bestDirectLinkByTourId.putIfAbsent(link.getTour().getId(), link);
            }
        }

        List<Tour> activeTours = tourRepository.findByStatusOrderByFeaturedDescCreatedAtDesc(TourStatus.ACTIVE);
        List<RecommendedTourSuggestionDto> results = new ArrayList<>();

        for (Tour tour : activeTours) {
            String code = tour.getTourCode() != null ? tour.getTourCode().trim().toUpperCase(Locale.ROOT) : "";
            if (code.matches("^TOUR-(SLOT|EXP|ADMCAN|LC-|CP-)\\d+.*")) {
                continue;
            }
            TourAccommodationLink directLink = bestDirectLinkByTourId.get(tour.getId());
            boolean sameCity = matchesCity(acc.getCity(), tour.getDestinationSummary())
                    || matchesCity(acc.getCity(), tour.getDestinationsText());

            if (directLink == null && !(sameCity && (tour.getTourType() == TourType.DAY_TOUR
                    || tour.getTourType() == TourType.COMBO_TOUR_STAY))) {
                continue;
            }

            List<TourDeparture> openDeps = departureRepository
                    .findByTour_IdAndDepartureDateGreaterThanEqualAndStatusInOrderByDepartureDateAsc(
                            tour.getId(), today, List.of(TourDepartureStatus.OPEN))
                    .stream()
                    .filter(d -> d.evaluateAvailability(tour, 1, now).bookable())
                    .toList();

            if (openDeps.isEmpty()) {
                continue;
            }

            List<TourDeparture> dateMatchedDeps = openDeps;
            if (checkIn != null && checkOut != null && !checkOut.isBefore(checkIn)) {
                List<TourDeparture> filtered = openDeps.stream()
                        .filter(d -> !d.getDepartureDate().isBefore(checkIn)
                                && !d.getDepartureDate().isAfter(checkOut))
                        .toList();
                if (!filtered.isEmpty()) {
                    dateMatchedDeps = filtered;
                } else if (directLink == null && tour.getTourType() == TourType.DAY_TOUR) {
                    continue;
                }
            }

            TourDeparture nextDep = dateMatchedDeps.isEmpty() ? null : dateMatchedDeps.get(0);
            BigDecimal startingPrice = openDeps.stream()
                    .map(TourDeparture::getAdultPrice)
                    .min(Comparator.naturalOrder())
                    .orElse(tour.getBaseAdultPrice());

            String relationType;
            String reason;
            BigDecimal comboDiscount = directLink != null && directLink.getComboDiscountPercent() != null
                    ? directLink.getComboDiscountPercent() : BigDecimal.ZERO;
            boolean en = CustomerLocalizationService.isEnLocale();

            if (directLink != null) {
                relationType = tour.getTourType() == TourType.DAY_TOUR ? "LINKED_DAY_TOUR" : "LINKED_STAY_COMBO";
                if (en) {
                    reason = comboDiscount.compareTo(BigDecimal.ZERO) > 0
                            ? "Direct combo partner with " + acc.getName() + " (" + comboDiscount.stripTrailingZeros().toPlainString() + "% room discount)"
                            : "Official linked tour accommodation partner";
                } else {
                    reason = comboDiscount.compareTo(BigDecimal.ZERO) > 0
                            ? "Liên kết trực tiếp với " + acc.getName() + " (ưu đãi phòng " + comboDiscount.stripTrailingZeros().toPlainString() + "%)"
                            : "Cơ sở lưu trú đối tác liên kết chính thức của tour";
                }
            } else {
                relationType = "DESTINATION_SUGGESTION";
                String cityEn = CustomerLocalizationService.translate(acc.getCity());
                if (en) {
                    reason = tour.getTourType() == TourType.DAY_TOUR
                            ? "Recommended day tour in " + cityEn
                            : "Recommended tour & stay package in " + cityEn;
                } else {
                    reason = tour.getTourType() == TourType.DAY_TOUR
                            ? "Tour tham quan trong ngày tại " + acc.getCity()
                            : "Gói tour & nghỉ dưỡng gợi ý tại " + acc.getCity();
                }
            }

            results.add(new RecommendedTourSuggestionDto(
                    tour.getId(),
                    tour.getTourCode(),
                    CustomerLocalizationService.translate(tour.getName()),
                    tour.getSlug(),
                    tour.getTourType().name(),
                    CustomerLocalizationService.translate(tour.getTourType().getDisplayName()),
                    CustomerLocalizationService.translate(tour.getDurationLabel()),
                    CustomerLocalizationService.translate(tour.getDepartureLocation()),
                    CustomerLocalizationService.translate(tour.getDestinationSummary()),
                    tour.getThumbnailUrl(),
                    startingPrice,
                    nextDep != null ? nextDep.getDepartureDate() : null,
                    nextDep != null ? nextDep.getRemainingSlots() : 0,
                    tour.getRating(),
                    tour.getReviewCount(),
                    relationType,
                    reason,
                    comboDiscount
            ));
        }

        // Prioritize direct linked tours first
        results.sort(Comparator
                .comparing((RecommendedTourSuggestionDto dto) ->
                        dto.relationType().startsWith("LINKED") ? 0 : 1)
                .thenComparing(RecommendedTourSuggestionDto::nextDepartureDate,
                        Comparator.nullsLast(Comparator.naturalOrder())));
        return results;
    }

    // ─── User Query 3: Existing Room Booking -> Matching Day Tours ──────────────

    @Transactional(readOnly = true)
    public SuggestedDayToursForBookingResponse getSuggestedDayToursForBooking(Long bookingId, User user) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đơn đặt phòng #" + bookingId));
        if (booking.getUser() == null || !Objects.equals(booking.getUser().getId(), user.getId())) {
            throw new AccessDeniedException("Bạn không có quyền xem gợi ý tour cho đơn đặt phòng này.");
        }
        if (booking.getBookingStatus() != BookingStatus.CONFIRMED
                && booking.getBookingStatus() != BookingStatus.CHECKED_IN) {
            throw new IllegalArgumentException(
                    "Chỉ có thể gợi ý tour trong ngày cho đơn phòng đã xác nhận (CONFIRMED) hoặc đang lưu trú (CHECKED_IN).");
        }

        Accommodation acc = booking.getAccommodation();
        String city = acc != null ? acc.getCity() : "";
        LocalDate checkIn = booking.getCheckIn();
        LocalDate checkOut = booking.getCheckOut();
        int guests = (booking.getAdults() != null ? booking.getAdults() : 1)
                + (booking.getChildren() != null ? booking.getChildren() : 0);
        LocalDateTime now = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
        LocalDate today = now.toLocalDate();

        List<Tour> activeDayTours = tourRepository
                .findByStatusAndTourTypeOrderByFeaturedDescCreatedAtDesc(TourStatus.ACTIVE, TourType.DAY_TOUR);

        List<SuggestedDayTourItemDto> suggested = new ArrayList<>();
        for (Tour tour : activeDayTours) {
            String code = tour.getTourCode() != null ? tour.getTourCode().trim().toUpperCase(Locale.ROOT) : "";
            if (code.matches("^TOUR-(SLOT|EXP|ADMCAN|LC-|CP-)\\d+.*")) {
                continue;
            }
            boolean matchesLoc = matchesCity(city, tour.getDestinationSummary())
                    || matchesCity(city, tour.getDestinationsText())
                    || matchesCity(city, tour.getDepartureLocation());
            if (!matchesLoc) {
                continue;
            }

            List<MatchingDayTourDepartureDto> matchingDeps = departureRepository
                    .findByTour_IdAndDepartureDateGreaterThanEqualAndStatusInOrderByDepartureDateAsc(
                            tour.getId(), today, List.of(TourDepartureStatus.OPEN))
                    .stream()
                    .filter(d -> d.evaluateAvailability(tour, guests, now).bookable())
                    .filter(d -> !d.getDepartureDate().isBefore(checkIn) && !d.getDepartureDate().isAfter(checkOut))
                    .map(d -> new MatchingDayTourDepartureDto(
                            d.getId(),
                            d.getDepartureCode(),
                            d.getDepartureDate(),
                            d.getDepartureTime(),
                            CustomerLocalizationService.translate(d.getMeetingPoint()),
                            d.getAdultPrice(),
                            d.getChildPrice(),
                            d.getRemainingSlots()))
                    .toList();

            if (!matchingDeps.isEmpty()) {
                suggested.add(new SuggestedDayTourItemDto(
                        tour.getId(),
                        tour.getTourCode(),
                        CustomerLocalizationService.translate(tour.getName()),
                        CustomerLocalizationService.translate(tour.getDurationLabel()),
                        CustomerLocalizationService.translate(tour.getHighlights()),
                        CustomerLocalizationService.translate(tour.getTransportMode()),
                        tour.getThumbnailUrl(),
                        tour.getRating(),
                        tour.getReviewCount(),
                        matchingDeps
                ));
            }
        }

        return new SuggestedDayToursForBookingResponse(
                booking.getId(),
                booking.getBookingCode(),
                acc != null ? acc.getId() : null,
                acc != null ? acc.getName() : null,
                CustomerLocalizationService.translate(city),
                checkIn,
                checkOut,
                guests,
                suggested
        );
    }

    // ─── Internal Helpers ───────────────────────────────────────────────────────

    private TourStayOptionsResponse buildStayOptionsResponse(Tour tour, Long departureId, boolean activeOnly) {
        TourDeparture selectedDeparture = null;
        if (departureId != null) {
            selectedDeparture = departureRepository.findById(departureId)
                    .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lịch khởi hành #" + departureId));
            if (selectedDeparture.getTour() == null || !Objects.equals(selectedDeparture.getTour().getId(), tour.getId())) {
                throw new IllegalArgumentException("Lịch khởi hành không thuộc về tour đã chọn.");
            }
        } else {
            LocalDateTime now = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
            selectedDeparture = departureRepository
                    .findByTour_IdAndDepartureDateGreaterThanEqualAndStatusInOrderByDepartureDateAsc(
                            tour.getId(), now.toLocalDate(), List.of(TourDepartureStatus.OPEN))
                    .stream()
                    .filter(d -> d.evaluateAvailability(tour, 1, now).bookable())
                    .findFirst()
                    .orElse(null);
        }

        LocalDate depDate = selectedDeparture != null ? selectedDeparture.getDepartureDate() : LocalDate.now().plusDays(1);
        LocalDate retDate = selectedDeparture != null
                ? selectedDeparture.getReturnDate()
                : depDate.plusDays(Math.max(0, tour.getDays() - 1));

        List<TourStaySegment> segments = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(tour.getId());
        List<TourAccommodationLink> allLinks = activeOnly
                ? linkRepository.findByTour_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(tour.getId())
                : linkRepository.findByTour_IdOrderByDisplayOrderAscIdAsc(tour.getId());

        List<SegmentStayOptionsDto> segmentDtos = new ArrayList<>();
        for (TourStaySegment seg : segments) {
            LocalDate segCheckIn = seg.resolveCheckIn(depDate);
            LocalDate segCheckOut = seg.resolveCheckOut(depDate);

            List<TourAccommodationLink> segCandidates = allLinks.stream()
                    .filter(l -> (l.getSegment() != null && Objects.equals(l.getSegment().getId(), seg.getId()))
                            || (l.getSegment() == null && matchesCity(
                                    l.getAccommodation() != null ? l.getAccommodation().getCity() : null,
                                    seg.getDestinationCity())))
                    .filter(l -> !activeOnly || isApprovedActiveAccommodation(l.getAccommodation()))
                    .toList();

            List<LinkedAccommodationOptionDto> accDtos = deduplicateLinksByAccommodation(segCandidates, seg.getId())
                    .stream()
                    .map(l -> toLinkedAccommodationOptionDto(l, segCheckIn, segCheckOut))
                    .toList();

            segmentDtos.add(new SegmentStayOptionsDto(toSegmentDto(seg, depDate), accDtos));
        }

        List<LinkedAccommodationOptionDto> daySuggestions = List.of();
        if (segments.isEmpty()) {
            List<TourAccommodationLink> dayCandidates = allLinks.stream()
                    .filter(l -> l.getSegment() == null)
                    .filter(l -> !activeOnly || isApprovedActiveAccommodation(l.getAccommodation()))
                    .toList();
            daySuggestions = deduplicateLinksByAccommodation(dayCandidates, null).stream()
                    .map(l -> toLinkedAccommodationOptionDto(l, depDate, depDate.plusDays(1)))
                    .toList();
        }

        return new TourStayOptionsResponse(
                tour.getId(),
                tour.getTourCode(),
                tour.getTourType().name(),
                selectedDeparture != null ? selectedDeparture.getId() : null,
                depDate,
                retDate,
                segmentDtos,
                daySuggestions
        );
    }

    /**
     * Bảo đảm mỗi cơ sở lưu trú (theo accommodationId) chỉ xuất hiện tối đa một lần trong một chặng/danh sách gợi ý,
     * ưu tiên liên kết gắn trực tiếp đúng chặng trước các liên kết legacy segment=null.
     */
    private List<TourAccommodationLink> deduplicateLinksByAccommodation(List<TourAccommodationLink> candidates,
                                                                        Long segmentId) {
        if (candidates == null || candidates.size() <= 1) {
            return candidates == null ? List.of() : candidates;
        }
        Comparator<TourAccommodationLink> priorityOrder = Comparator
                .comparing((TourAccommodationLink l) -> segmentId != null
                        && l.getSegment() != null
                        && Objects.equals(l.getSegment().getId(), segmentId) ? 0 : 1)
                .thenComparing(l -> Boolean.TRUE.equals(l.getActive()) ? 0 : 1)
                .thenComparing(l -> Boolean.TRUE.equals(l.getRecommended()) ? 0 : 1)
                .thenComparing(
                        l -> l.getComboDiscountPercent() != null ? l.getComboDiscountPercent() : BigDecimal.ZERO,
                        Comparator.reverseOrder())
                .thenComparing(TourAccommodationLink::getDisplayOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(TourAccommodationLink::getId, Comparator.nullsLast(Comparator.naturalOrder()));

        Map<Long, TourAccommodationLink> bestByAccId = new LinkedHashMap<>();
        for (TourAccommodationLink link : candidates) {
            if (link.getAccommodation() == null || link.getAccommodation().getId() == null) {
                continue;
            }
            Long accId = link.getAccommodation().getId();
            bestByAccId.merge(accId, link,
                    (existing, incoming) -> priorityOrder.compare(incoming, existing) < 0 ? incoming : existing);
        }
        return List.copyOf(bestByAccId.values());
    }

    private TourStaySegmentDto toSegmentDto(TourStaySegment seg, LocalDate depDate) {
        return new TourStaySegmentDto(
                seg.getId(),
                seg.getTour() != null ? seg.getTour().getId() : null,
                seg.getSegmentOrder(),
                CustomerLocalizationService.translate(seg.getTitle()),
                CustomerLocalizationService.translate(seg.getDestinationCity()),
                seg.getDestination() != null ? seg.getDestination().getId() : null,
                seg.getDestination() != null ? seg.getDestination().getSlug() : null,
                seg.getCheckInOffsetDays(),
                seg.getNights(),
                Boolean.TRUE.equals(seg.getRequiredStay()),
                CustomerLocalizationService.translate(seg.getNote()),
                depDate != null ? seg.resolveCheckIn(depDate) : null,
                depDate != null ? seg.resolveCheckOut(depDate) : null,
                Boolean.TRUE.equals(seg.getStayIncludedInTourPrice())
        );
    }

    private LinkedAccommodationOptionDto toLinkedAccommodationOptionDto(TourAccommodationLink link,
                                                                        LocalDate checkIn,
                                                                        LocalDate checkOut) {
        Accommodation acc = link.getAccommodation();
        BigDecimal discountPct = link.getComboDiscountPercent() != null
                ? link.getComboDiscountPercent() : BigDecimal.ZERO;

        List<Room> approvedSellingRooms = roomRepository
                .findByAccommodationAndApprovalStatus(acc, ApprovalStatus.APPROVED).stream()
                .filter(r -> Boolean.TRUE.equals(r.getAvailableForBooking()))
                .toList();

        Map<Long, Integer> availableMap = (checkIn != null && checkOut != null && checkOut.isAfter(checkIn))
                ? availabilityService.checkAvailabilityForAccommodation(acc, checkIn, checkOut).stream()
                    .collect(Collectors.toMap(
                            RoomAvailabilityDto::getRoomId,
                            RoomAvailabilityDto::getAvailableQuantity,
                            (a, b) -> a))
                : Map.of();

        Long defaultRoomId = link.getDefaultRoom() != null ? link.getDefaultRoom().getId() : null;
        Map<Long, List<RoomChildAgeRule>> rulesByRoomId = loadRulesByRoomId(approvedSellingRooms);
        List<LinkedRoomOptionDto> roomOptions = approvedSellingRooms.stream().map(room -> {
            int fallbackAvail = Math.max(0, room.getAvailableQuantity() != null ? room.getAvailableQuantity() : 0);
            int avail = Math.max(0, availableMap.getOrDefault(room.getId(), fallbackAvail));
            BigDecimal basePrice = room.getPricePerNight();
            BigDecimal effectivePrice = (basePrice != null && basePrice.compareTo(BigDecimal.ZERO) > 0)
                    ? applyComboDiscount(basePrice, discountPct)
                    : null;
            List<RoomChildAgeRule> rules = rulesByRoomId.getOrDefault(room.getId(), List.of());
            return new LinkedRoomOptionDto(
                    room.getId(),
                    room.getRoomCode(),
                    CustomerLocalizationService.translate(room.getRoomName()),
                    CustomerLocalizationService.translate(room.getBedType()),
                    room.getCapacity(),
                    basePrice,
                    effectivePrice,
                    avail,
                    Boolean.TRUE.equals(room.getAvailableForBooking()),
                    room.getImageUrl(),
                    Objects.equals(room.getId(), defaultRoomId),
                    RoomChildPolicyDto.from(room, rules)
            );
        }).toList();

        BigDecimal minRoomPrice = roomOptions.stream()
                .map(LinkedRoomOptionDto::effectiveNightlyPrice)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(null);

        return new LinkedAccommodationOptionDto(
                link.getId(),
                link.getTour() != null ? link.getTour().getId() : null,
                link.getSegment() != null ? link.getSegment().getId() : null,
                acc.getId(),
                acc.getName(),
                acc.getPropertyType() != null ? acc.getPropertyType().name() : null,
                CustomerLocalizationService.translate(acc.getCity()),
                CustomerLocalizationService.isEnLocale()
                        ? CustomerLocalizationService.translate(acc.getAddress())
                        : acc.getAddress(),
                acc.getThumbnailUrl(),
                acc.getRating(),
                acc.getStarRating(),
                acc.getReviewCount(),
                link.getPackageRole() != null ? link.getPackageRole().name() : null,
                link.getPackageRole() != null
                        ? CustomerLocalizationService.translate(link.getPackageRole().getDisplayName())
                        : null,
                discountPct,
                Boolean.TRUE.equals(link.getRecommended()),
                Boolean.TRUE.equals(link.getActive()),
                CustomerLocalizationService.translate(link.getSpecialNote()),
                minRoomPrice,
                roomOptions,
                acc.getLatitude(),
                acc.getLongitude(),
                acc.getEntranceLatitude(),
                acc.getEntranceLongitude(),
                acc.hasUsableCoordinates()
        );
    }

    public static BigDecimal applyComboDiscount(BigDecimal price, BigDecimal discountPercent) {
        if (price == null) {
            return BigDecimal.ZERO;
        }
        if (discountPercent == null || discountPercent.compareTo(BigDecimal.ZERO) <= 0) {
            return price;
        }
        BigDecimal factor = BigDecimal.ONE.subtract(
                discountPercent.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        return price.multiply(factor).setScale(0, RoundingMode.HALF_UP).max(BigDecimal.ZERO);
    }

    private void validateSegmentTimeline(Tour tour, List<StaySegmentUpsertRequest> requests) {
        if (requests.isEmpty()) {
            return;
        }
        Set<Integer> orders = new HashSet<>();
        List<StaySegmentUpsertRequest> sorted = requests.stream()
                .sorted(Comparator.comparing(StaySegmentUpsertRequest::checkInOffsetDays)
                        .thenComparing(StaySegmentUpsertRequest::segmentOrder))
                .toList();

        int tourNights = tour.getNights() != null ? tour.getNights() : 0;
        int prevEndOffset = 0;

        for (StaySegmentUpsertRequest req : sorted) {
            if (!orders.add(req.segmentOrder())) {
                throw new IllegalArgumentException("Bị trùng thứ tự chặng lưu trú số " + req.segmentOrder());
            }
            int startOffset = req.checkInOffsetDays();
            int endOffset = startOffset + req.nights();
            if (endOffset > tourNights) {
                throw new IllegalArgumentException(
                        "Chặng '" + req.title() + "' (ngày +" + startOffset + " đến +" + endOffset
                                + ") vượt quá số đêm của tour (" + tourNights + " đêm).");
            }
            if (startOffset < prevEndOffset) {
                throw new IllegalArgumentException(
                        "Các chặng lưu trú không được trùng chéo ngày nhau (kiểm tra chặng '" + req.title() + "').");
            }
            prevEndOffset = endOffset;
        }
    }

    private boolean isApprovedActiveAccommodation(Accommodation acc) {
        if (acc == null || acc.getApprovalStatus() != ApprovalStatus.APPROVED) {
            return false;
        }
        return acc.getOwner() == null || "ACTIVE".equalsIgnoreCase(acc.getOwner().getStatus());
    }

    private boolean matchesCity(String accCity, String targetCityOrText) {
        if (accCity == null || accCity.isBlank() || targetCityOrText == null || targetCityOrText.isBlank()) {
            return false;
        }
        String normAcc = DestinationAliasUtil.normalizeText(accCity);
        String normTarget = DestinationAliasUtil.normalizeText(targetCityOrText);
        if (normTarget.contains(normAcc) || normAcc.contains(normTarget)) {
            return true;
        }
        String slugAcc = DestinationAliasUtil.normalizeSlug(accCity);
        String slugTarget = DestinationAliasUtil.normalizeSlug(targetCityOrText);
        return !slugAcc.isBlank() && slugAcc.equals(slugTarget);
    }

    private LocalDate resolvePreviewDate(Tour tour, TourStaySegment segment) {
        LocalDate depDate = departureRepository
                .findByTour_IdAndDepartureDateGreaterThanEqualAndStatusInOrderByDepartureDateAsc(
                        tour.getId(), LocalDate.now(), List.of(TourDepartureStatus.OPEN))
                .stream()
                .map(TourDeparture::getDepartureDate)
                .findFirst()
                .orElse(LocalDate.now().plusDays(1));
        return segment != null ? segment.resolveCheckIn(depDate) : depDate;
    }

    private LocalDate resolvePreviewEndDate(TourStaySegment segment, LocalDate previewCheckIn) {
        if (segment != null && segment.getNights() != null && segment.getNights() > 0) {
            return previewCheckIn.plusDays(segment.getNights());
        }
        return previewCheckIn.plusDays(1);
    }

    private Map<Long, List<RoomChildAgeRule>> loadRulesByRoomId(List<Room> rooms) {
        if (rooms == null || rooms.isEmpty() || roomChildAgeRuleRepository == null) {
            return Map.of();
        }
        List<Long> ids = rooms.stream().map(Room::getId).filter(Objects::nonNull).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<RoomChildAgeRule>> map = new HashMap<>();
        for (RoomChildAgeRule rule : roomChildAgeRuleRepository.findByRoom_IdInOrderByRoom_IdAscMinAgeInclusiveAsc(ids)) {
            if (rule.getRoom() != null && rule.getRoom().getId() != null) {
                map.computeIfAbsent(rule.getRoom().getId(), k -> new ArrayList<>()).add(rule);
            }
        }
        return map;
    }
}
