package com.travelmate.service;

import com.travelmate.dto.api.TourDtos.*;
import com.travelmate.dto.api.TourLinkDtos.TourStaySegmentDto;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourCategory;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.TourItineraryDay;
import com.travelmate.entity.TourStaySegment;
import com.travelmate.entity.TravelDestination;
import com.travelmate.entity.enums.ChildPricingType;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.entity.enums.TourType;
import com.travelmate.repository.TourAccommodationLinkRepository;
import com.travelmate.repository.TourBookingRepository;
import com.travelmate.repository.TourCategoryRepository;
import com.travelmate.repository.TourDepartureRepository;
import com.travelmate.repository.TourItineraryDayRepository;
import com.travelmate.repository.TourRepository;
import com.travelmate.repository.TourStaySegmentRepository;
import com.travelmate.repository.TravelDestinationRepository;
import com.travelmate.service.pricing.PricingPolicyValidator;
import com.travelmate.util.DestinationAliasUtil;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TourService {

    private static final DateTimeFormatter DEP_CODE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final TourRepository tourRepository;
    private final TourItineraryDayRepository itineraryDayRepository;
    private final TourDepartureRepository departureRepository;
    private final TravelDestinationRepository destinationRepository;
    private final TourStaySegmentRepository staySegmentRepository;
    private final TourCategoryRepository tourCategoryRepository;
    private final TourBookingRepository tourBookingRepository;
    private TourAccommodationLinkRepository linkRepository;

    @Autowired(required = false)
    public void setLinkRepository(TourAccommodationLinkRepository linkRepository) {
        this.linkRepository = linkRepository;
    }

    public TourService(TourRepository tourRepository,
                       TourItineraryDayRepository itineraryDayRepository,
                       TourDepartureRepository departureRepository,
                       TravelDestinationRepository destinationRepository) {
        this(tourRepository, itineraryDayRepository, departureRepository, destinationRepository, null, null, null);
    }

    public TourService(TourRepository tourRepository,
                       TourItineraryDayRepository itineraryDayRepository,
                       TourDepartureRepository departureRepository,
                       TravelDestinationRepository destinationRepository,
                       TourStaySegmentRepository staySegmentRepository) {
        this(tourRepository, itineraryDayRepository, departureRepository, destinationRepository, staySegmentRepository, null, null);
    }

    @Autowired
    public TourService(TourRepository tourRepository,
                       TourItineraryDayRepository itineraryDayRepository,
                       TourDepartureRepository departureRepository,
                       TravelDestinationRepository destinationRepository,
                       TourStaySegmentRepository staySegmentRepository,
                       TourCategoryRepository tourCategoryRepository,
                       TourBookingRepository tourBookingRepository) {
        this.tourRepository = tourRepository;
        this.itineraryDayRepository = itineraryDayRepository;
        this.departureRepository = departureRepository;
        this.destinationRepository = destinationRepository;
        this.staySegmentRepository = staySegmentRepository;
        this.tourCategoryRepository = tourCategoryRepository;
        this.tourBookingRepository = tourBookingRepository;
    }

    // ─── Public Query / Search / Filter ─────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TourSummaryDto> searchActiveTours(TourSearchCriteria criteria) {
        LocalDate today = LocalDate.now(TourDeparture.VIETNAM_ZONE);
        LocalDateTime nowDateTime = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
        List<Tour> activeTours = tourRepository.findByStatusOrderByFeaturedDescCreatedAtDesc(TourStatus.ACTIVE);
        if (activeTours.isEmpty()) {
            return List.of();
        }

        Map<Long, List<TourDeparture>> departuresByTourId = loadDeparturesByTourIds(
                activeTours.stream().map(Tour::getId).toList());
        Map<Long, List<TourItineraryDay>> itineraryByTourId = loadItineraryByTourIds(
                activeTours.stream().map(Tour::getId).toList());

        TravelDestination resolvedDestinationFilter = resolveDestinationFilter(criteria);

        return activeTours.stream()
                .filter(tour -> matchesCriteria(
                        tour,
                        departuresByTourId.getOrDefault(tour.getId(), List.of()),
                        itineraryByTourId.getOrDefault(tour.getId(), List.of()),
                        criteria,
                        resolvedDestinationFilter,
                        nowDateTime))
                .map(tour -> TourSummaryDto.from(
                        tour,
                        departuresByTourId.getOrDefault(tour.getId(), List.of()),
                        today))
                .sorted(buildComparator(criteria != null ? criteria.sortBy() : null))
                .toList();
    }

    @Transactional(readOnly = true)
    public TourDetailDto getActiveTourDetail(Long tourId) {
        Tour tour = tourRepository.findById(tourId)
                .filter(Tour::isActive)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour du lịch."));
        return toDetailDto(tour, true);
    }

    @Transactional(readOnly = true)
    public List<TourDepartureDto> getActiveTourDepartures(Long tourId,
                                                          LocalDate fromDate,
                                                          Integer guests,
                                                          boolean availableOnly) {
        Tour tour = tourRepository.findById(tourId)
                .filter(Tour::isActive)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour du lịch."));
        LocalDateTime now = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
        LocalDate today = now.toLocalDate();
        LocalDate effectiveFrom = (fromDate != null && !fromDate.isBefore(today))
                ? fromDate : today;
        int requiredGuests = guests != null && guests > 0 ? guests : 1;

        return departureRepository.findByTour_IdOrderByDepartureDateAsc(tour.getId()).stream()
                .filter(d -> d.getDepartureDate() != null && !d.getDepartureDate().isBefore(effectiveFrom))
                .filter(d -> isCustomerVisibleDeparture(tour, d, requiredGuests, availableOnly, now))
                .map(d -> TourDepartureDto.from(d, now))
                .toList();
    }

    // ─── Admin Query & CRUD ─────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TourSummaryDto> getAllToursForAdmin() {
        LocalDate today = LocalDate.now();
        List<Tour> tours = tourRepository.findAllByOrderByFeaturedDescCreatedAtDesc();
        Map<Long, List<TourDeparture>> departuresByTourId = loadDeparturesByTourIds(
                tours.stream().map(Tour::getId).toList());
        return tours.stream()
                .map(t -> TourSummaryDto.from(t, departuresByTourId.getOrDefault(t.getId(), List.of()), today))
                .toList();
    }

    @Transactional(readOnly = true)
    public TourDetailDto getTourDetailForAdmin(Long tourId) {
        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour #" + tourId));
        return toDetailDto(tour);
    }

    @Transactional
    public TourDetailDto createTour(TourUpsertRequest request) {
        String code = normalizeCode(request.tourCode(), "Mã tour không được để trống.");
        if (tourRepository.existsByTourCodeIgnoreCase(code)) {
            throw new IllegalArgumentException("Mã tour '" + code + "' đã tồn tại.");
        }

        Tour tour = new Tour();
        applyTourRequest(tour, request, code, true);
        Tour saved = tourRepository.save(tour);

        if (request.itineraryDays() != null) {
            replaceItineraryDays(saved, request.itineraryDays());
        }
        if (request.departures() != null) {
            for (TourDepartureUpsertRequest depReq : request.departures()) {
                createDepartureInternal(saved, depReq);
            }
        }
        return toDetailDto(saved);
    }

    @Transactional
    public TourDetailDto updateTour(Long tourId, TourUpsertRequest request) {
        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour #" + tourId));
        String code = normalizeCode(request.tourCode(), "Mã tour không được để trống.");
        tourRepository.findByTourCodeIgnoreCase(code).ifPresent(existing -> {
            if (!existing.getId().equals(tour.getId())) {
                throw new IllegalArgumentException("Mã tour '" + code + "' đã thuộc về tour khác.");
            }
        });

        applyTourRequest(tour, request, code, false);
        Tour saved = tourRepository.save(tour);
        syncInheritedDepartures(saved);

        if (request.itineraryDays() != null) {
            replaceItineraryDays(saved, request.itineraryDays());
        }
        return toDetailDto(saved);
    }

    @Transactional
    public TourSummaryDto updateTourStatus(Long tourId, TourStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Trạng thái tour không hợp lệ.");
        }
        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour #" + tourId));
        tour.setStatus(status);
        Tour saved = tourRepository.save(tour);
        List<TourDeparture> deps = departureRepository.findByTour_IdOrderByDepartureDateAsc(saved.getId());
        return TourSummaryDto.from(saved, deps, LocalDate.now());
    }

    @Transactional
    public TourDepartureDto createDeparture(Long tourId, TourDepartureUpsertRequest request) {
        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour #" + tourId));
        TourDeparture saved = createDepartureInternal(tour, request);
        return TourDepartureDto.from(saved);
    }

    @Transactional
    public TourDepartureDto updateDeparture(Long departureId, TourDepartureUpsertRequest request) {
        TourDeparture dep = departureRepository.findById(departureId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lịch khởi hành #" + departureId));

        if (request.departureCode() != null && !request.departureCode().isBlank()) {
            String nextCode = request.departureCode().trim().toUpperCase(Locale.ROOT);
            departureRepository.findByDepartureCodeIgnoreCase(nextCode).ifPresent(existing -> {
                if (!existing.getId().equals(dep.getId())) {
                    throw new IllegalArgumentException("Mã lịch khởi hành '" + nextCode + "' đã tồn tại.");
                }
            });
            dep.setDepartureCode(nextCode);
        }

        int alreadyBooked = dep.getBookedGuests() != null ? dep.getBookedGuests() : 0;
        if (alreadyBooked > 0 && request.departureDate() != null
                && !Objects.equals(dep.getDepartureDate(), request.departureDate())) {
            throw new IllegalStateException(
                    "Lịch khởi hành " + dep.getDepartureCode() + " đã có " + alreadyBooked
                            + " khách giữ/đặt, không được đổi ngày khởi hành. Hãy tạo lịch mới hoặc hủy lịch theo quy trình hoàn tiền.");
        }
        if (request.maxCapacity() < alreadyBooked) {
            throw new IllegalArgumentException(
                    "Sức chứa mới (" + request.maxCapacity() + ") không thể nhỏ hơn số khách đã giữ/đặt ("
                            + alreadyBooked + ").");
        }

        dep.setDepartureDate(request.departureDate());
        dep.setReturnDate(computeReturnDate(dep.getTour(), request.departureDate()));
        if (request.departureTime() != null && !request.departureTime().isBlank()) {
            dep.setDepartureTime(request.departureTime().trim());
        }
        dep.setMeetingPoint(request.meetingPoint() != null ? request.meetingPoint().trim() : null);
        applyDepartureCoordinates(dep, request);
        applyDeparturePricingFields(dep.getTour(), dep, request);
        dep.setMaxCapacity(request.maxCapacity());
        if (request.status() != null) {
            if (request.status() == TourDepartureStatus.OPEN && request.maxCapacity() <= alreadyBooked) {
                throw new IllegalArgumentException("Lịch khởi hành đã kín chỗ, không thể chuyển sang trạng thái OPEN.");
            }
            dep.setStatus(request.status());
        }
        dep.syncStatusFromCapacity();
        dep.setNote(request.note());

        return TourDepartureDto.from(departureRepository.save(dep));
    }

    @Transactional
    public void deleteTourOrDeactivate(Long tourId, boolean hardDeleteIfUnused) {
        if (hardDeleteIfUnused) {
            boolean hasBookings = tourBookingRepository != null && tourBookingRepository.existsByTour_Id(tourId);
            if (hasBookings) {
                Tour tour = tourRepository.findById(tourId)
                        .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour #" + tourId));
                throw new IllegalStateException(
                        "Tour " + tour.getTourCode() + " đã phát sinh đơn đặt, không thể xóa cứng. "
                                + "Hệ thống chỉ cho phép chuyển sang trạng thái Ngừng kinh doanh (INACTIVE).");
            }
            deleteTourOrDeactivate(tourId);
            return;
        }
        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour #" + tourId));
        tour.setStatus(TourStatus.INACTIVE);
        tourRepository.save(tour);
    }

    @Transactional
    public boolean deleteTourOrDeactivate(Long tourId) {
        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour #" + tourId));
        boolean hasBookings = tourBookingRepository != null && tourBookingRepository.existsByTour_Id(tourId);
        if (hasBookings) {
            tour.setStatus(TourStatus.INACTIVE);
            tourRepository.save(tour);
            return false;
        }
        if (linkRepository != null) {
            var links = linkRepository.findByTour_IdOrderByDisplayOrderAscIdAsc(tourId);
            if (!links.isEmpty()) {
                linkRepository.deleteAll(links);
            }
        }
        if (staySegmentRepository != null) {
            List<TourStaySegment> segs = staySegmentRepository.findByTour_IdOrderBySegmentOrderAsc(tourId);
            if (!segs.isEmpty()) {
                staySegmentRepository.deleteAll(segs);
            }
        }
        List<TourDeparture> deps = departureRepository.findByTour_IdOrderByDepartureDateAsc(tourId);
        if (!deps.isEmpty()) {
            departureRepository.deleteAll(deps);
        }
        List<TourItineraryDay> days = itineraryDayRepository.findByTour_IdOrderByDayNumberAsc(tourId);
        if (!days.isEmpty()) {
            itineraryDayRepository.deleteAll(days);
        }
        tourRepository.delete(tour);
        tourRepository.flush();
        return true;
    }

    @Transactional
    public TourDetailDto replaceItineraryDaysForTour(Long tourId, List<TourItineraryDayInput> inputs) {
        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour #" + tourId));
        replaceItineraryDays(tour, inputs != null ? inputs : List.of());
        return toDetailDto(tour);
    }

    @Transactional
    public void deleteDepartureIfUnused(Long departureId) {
        TourDeparture dep = departureRepository.findById(departureId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lịch khởi hành #" + departureId));
        boolean hasBookings = (dep.getBookedGuests() != null && dep.getBookedGuests() > 0)
                || (tourBookingRepository != null && tourBookingRepository.existsByDeparture_Id(departureId));
        if (hasBookings) {
            throw new IllegalStateException(
                    "Lịch khởi hành " + dep.getDepartureCode() + " đã có giao dịch, không thể xóa cứng. "
                            + "Vui lòng dùng chức năng Hủy lịch khởi hành để xử lý hoàn tiền cho khách.");
        }
        departureRepository.delete(dep);
    }

    // ─── Tour Category Management ───────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TourCategoryDto> getAllCategoriesForAdmin() {
        if (tourCategoryRepository == null) {
            return List.of();
        }
        List<Tour> allTours = tourRepository.findAll();
        Map<Long, Long> counts = allTours.stream()
                .filter(t -> t.getCategory() != null && t.getCategory().getId() != null)
                .collect(Collectors.groupingBy(t -> t.getCategory().getId(), Collectors.counting()));
        return tourCategoryRepository.findAllByOrderByDisplayOrderAscNameAsc().stream()
                .map(c -> TourCategoryDto.from(c, counts.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TourCategoryDto> getActiveCategories() {
        if (tourCategoryRepository == null) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
        List<Tour> activeTours = tourRepository.findByStatusOrderByFeaturedDescCreatedAtDesc(TourStatus.ACTIVE);
        Map<Long, List<TourDeparture>> departuresByTourId = loadDeparturesByTourIds(
                activeTours.stream().map(Tour::getId).toList());
        Map<Long, Long> counts = activeTours.stream()
                .filter(t -> t.getCategory() != null && t.getCategory().getId() != null)
                .filter(t -> isCustomerVisibleTour(t, departuresByTourId.getOrDefault(t.getId(), List.of()), now))
                .collect(Collectors.groupingBy(t -> t.getCategory().getId(), Collectors.counting()));
        return tourCategoryRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc().stream()
                .map(c -> TourCategoryDto.from(c, counts.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> getActiveDepartureLocations() {
        LocalDateTime now = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
        List<Tour> activeTours = tourRepository.findByStatusOrderByFeaturedDescCreatedAtDesc(TourStatus.ACTIVE);
        if (activeTours.isEmpty()) {
            return List.of();
        }
        Map<Long, List<TourDeparture>> departuresByTourId = loadDeparturesByTourIds(
                activeTours.stream().map(Tour::getId).toList());
        return activeTours.stream()
                .filter(t -> isCustomerVisibleTour(t, departuresByTourId.getOrDefault(t.getId(), List.of()), now))
                .map(Tour::getDepartureLocation)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    @Transactional
    public TourCategoryDto createCategory(TourCategoryUpsertRequest request) {
        if (tourCategoryRepository == null) {
            throw new IllegalStateException("TourCategoryRepository chưa sẵn sàng.");
        }
        String code = normalizeCode(request.code(), "Mã danh mục không được để trống.");
        if (tourCategoryRepository.existsByCodeIgnoreCase(code)) {
            throw new IllegalArgumentException("Mã danh mục '" + code + "' đã tồn tại.");
        }
        TourCategory cat = new TourCategory();
        cat.setCode(code);
        cat.setName(request.name().trim());
        cat.setSlug(toUrlSlug(request.name() + "-" + code));
        cat.setDescription(trimOrNull(request.description()));
        cat.setDisplayOrder(request.displayOrder() != null ? request.displayOrder() : 10);
        cat.setActive(request.active() == null || request.active());
        TourCategory saved = tourCategoryRepository.save(cat);
        return TourCategoryDto.from(saved, 0L);
    }

    @Transactional
    public TourCategoryDto updateCategory(Long categoryId, TourCategoryUpsertRequest request) {
        if (tourCategoryRepository == null) {
            throw new IllegalStateException("TourCategoryRepository chưa sẵn sàng.");
        }
        TourCategory cat = tourCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy danh mục tour #" + categoryId));
        String code = normalizeCode(request.code(), "Mã danh mục không được để trống.");
        tourCategoryRepository.findByCodeIgnoreCase(code).ifPresent(existing -> {
            if (!existing.getId().equals(cat.getId())) {
                throw new IllegalArgumentException("Mã danh mục '" + code + "' đã thuộc về danh mục khác.");
            }
        });
        cat.setCode(code);
        cat.setName(request.name().trim());
        cat.setSlug(toUrlSlug(request.name() + "-" + code));
        cat.setDescription(trimOrNull(request.description()));
        if (request.displayOrder() != null) {
            cat.setDisplayOrder(request.displayOrder());
        }
        if (request.active() != null) {
            cat.setActive(request.active());
        }
        TourCategory saved = tourCategoryRepository.save(cat);
        long count = tourRepository.findAll().stream()
                .filter(t -> t.getCategory() != null && Objects.equals(t.getCategory().getId(), saved.getId()))
                .count();
        return TourCategoryDto.from(saved, count);
    }

    @Transactional
    public TourCategoryDto toggleCategory(Long categoryId) {
        if (tourCategoryRepository == null) {
            throw new IllegalStateException("TourCategoryRepository chưa sẵn sàng.");
        }
        TourCategory cat = tourCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy danh mục tour #" + categoryId));
        cat.setActive(!Boolean.TRUE.equals(cat.getActive()));
        TourCategory saved = tourCategoryRepository.save(cat);
        return TourCategoryDto.from(saved, 0L);
    }

    // ─── Internal Helpers ───────────────────────────────────────────────────────

    private boolean isCustomerVisibleTour(Tour tour,
                                          List<TourDeparture> departures,
                                          LocalDateTime now) {
        if (tour == null || !tour.isActive()) {
            return false;
        }
        String code = tour.getTourCode() != null ? tour.getTourCode().trim().toUpperCase(Locale.ROOT) : "";
        if (code.matches("^TOUR-(SLOT|EXP|ADMCAN|LC-)\\d+.*")) {
            return false;
        }
        if (departures == null || departures.isEmpty()) {
            return false;
        }
        return departures.stream().anyMatch(d -> isCustomerVisibleDeparture(tour, d, 1, false, now));
    }

    private boolean isCustomerVisibleDeparture(Tour tour,
                                               TourDeparture d,
                                               int requiredGuests,
                                               boolean requireBookableNow,
                                               LocalDateTime now) {
        TourDeparture.AvailabilityEvaluation eval = d.evaluateAvailability(tour, requiredGuests, now);
        if (eval.code() == TourDeparture.AvailabilityCode.ENDED
                || eval.code() == TourDeparture.AvailabilityCode.BOOKING_DEADLINE_PASSED
                || eval.code() == TourDeparture.AvailabilityCode.CLOSED
                || eval.code() == TourDeparture.AvailabilityCode.CANCELLED
                || eval.code() == TourDeparture.AvailabilityCode.TOUR_INACTIVE
                || eval.code() == TourDeparture.AvailabilityCode.TOUR_NOT_PUBLISHED) {
            return false;
        }
        return !requireBookableNow || eval.bookable();
    }

    private TourDetailDto toDetailDto(Tour tour) {
        return toDetailDto(tour, false);
    }

    private TourDetailDto toDetailDto(Tour tour, boolean customerBookableOnly) {
        LocalDateTime now = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
        LocalDate today = now.toLocalDate();
        List<TourItineraryDay> days = itineraryDayRepository.findByTour_IdOrderByDayNumberAsc(tour.getId());
        List<TourDeparture> allDeps = departureRepository.findByTour_IdOrderByDepartureDateAsc(tour.getId());
        List<TourDeparture> visibleDeps = customerBookableOnly
                ? allDeps.stream().filter(d -> isCustomerVisibleDeparture(tour, d, 1, false, now)).toList()
                : allDeps;

        LocalDate previewDepDate = visibleDeps.stream()
                .filter(d -> d.evaluateAvailability(tour, 1, now).bookable())
                .map(TourDeparture::getDepartureDate)
                .findFirst()
                .orElse(null);

        List<TourStaySegmentDto> segments = staySegmentRepository == null ? List.of()
                : staySegmentRepository.findByTour_IdOrderBySegmentOrderAsc(tour.getId()).stream()
                    .map(s -> new TourStaySegmentDto(
                            s.getId(),
                            tour.getId(),
                            s.getSegmentOrder(),
                            s.getTitle(),
                            s.getDestinationCity(),
                            s.getDestination() != null ? s.getDestination().getId() : null,
                            s.getDestination() != null ? s.getDestination().getSlug() : null,
                            s.getCheckInOffsetDays(),
                            s.getNights(),
                            Boolean.TRUE.equals(s.getRequiredStay()),
                            s.getNote(),
                            previewDepDate != null ? s.resolveCheckIn(previewDepDate) : null,
                            previewDepDate != null ? s.resolveCheckOut(previewDepDate) : null,
                            Boolean.TRUE.equals(s.getStayIncludedInTourPrice())))
                    .toList();
        return TourDetailDto.from(tour, days, visibleDeps, segments, today);
    }

    private void applyTourRequest(Tour tour, TourUpsertRequest request, String code, boolean isCreate) {
        TourType type = request.tourType();
        int days = request.days();
        int nights = request.nights();
        validateDurationRules(type, days, nights);

        boolean requiresAccom = switch (type) {
            case DAY_TOUR -> false;
            case MULTI_DAY_STAY -> true;
            case COMBO_TOUR_STAY -> request.requiresAccommodation() != null
                    ? request.requiresAccommodation()
                    : nights >= 1;
        };

        String slugCandidate = (request.slug() != null && !request.slug().isBlank())
                ? toUrlSlug(request.slug())
                : toUrlSlug(request.name() + "-" + code);
        tourRepository.findBySlugIgnoreCase(slugCandidate).ifPresent(existing -> {
            if (isCreate || !existing.getId().equals(tour.getId())) {
                throw new IllegalArgumentException("Slug tour '" + slugCandidate + "' đã tồn tại.");
            }
        });

        TravelDestination primaryDest = null;
        if (request.primaryDestinationId() != null) {
            primaryDest = destinationRepository.findById(request.primaryDestinationId())
                    .orElseThrow(() -> new IllegalArgumentException("Điểm đến chính không tồn tại."));
        }

        TourCategory category = null;
        if (request.categoryId() != null) {
            if (tourCategoryRepository == null) {
                throw new IllegalStateException("TourCategoryRepository chưa sẵn sàng.");
            }
            category = tourCategoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new IllegalArgumentException("Danh mục tour không tồn tại."));
        }

        tour.setTourCode(code);
        tour.setName(request.name().trim());
        tour.setSlug(slugCandidate);
        tour.setTourType(type);
        tour.setCategory(category);
        tour.setDepartureLocation(request.departureLocation().trim());
        tour.setDestinationSummary(request.destinationSummary().trim());
        tour.setPrimaryDestination(primaryDest);
        if (request.destinationIds() != null) {
            List<TravelDestination> resolvedStops = new ArrayList<>();
            Set<Long> seenDestIds = new LinkedHashSet<>();
            for (Long destId : request.destinationIds()) {
                if (destId == null || !seenDestIds.add(destId)) {
                    continue;
                }
                TravelDestination stop = destinationRepository.findById(destId)
                        .orElseThrow(() -> new IllegalArgumentException("Điểm đến ID " + destId + " không tồn tại."));
                resolvedStops.add(stop);
            }
            tour.setDestinations(resolvedStops);
        } else if (isCreate && primaryDest != null) {
            tour.setDestinations(new ArrayList<>(List.of(primaryDest)));
        }
        tour.setDestinationsText(
                request.destinationsText() != null && !request.destinationsText().isBlank()
                        ? request.destinationsText().trim()
                        : request.destinationSummary().trim());
        tour.setShortDescription(trimOrNull(request.shortDescription()));
        tour.setDescription(trimOrNull(request.description()));
        tour.setThumbnailUrl(trimOrNull(request.thumbnailUrl()));
        if (request.galleryUrls() != null) {
            tour.setGalleryUrls(request.galleryUrls().stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .collect(Collectors.joining("|")));
        }
        tour.setDurationLabel(
                request.durationLabel() != null && !request.durationLabel().isBlank()
                        ? request.durationLabel().trim()
                        : formatDurationLabel(days, nights));
        tour.setDays(days);
        tour.setNights(nights);
        tour.setRequiresAccommodation(requiresAccom);
        tour.setHighlights(trimOrNull(request.highlights()));
        tour.setTransportMode(trimOrNull(request.transportMode()));
        tour.setOrganizerName(
                request.organizerName() != null && !request.organizerName().isBlank()
                        ? request.organizerName().trim()
                        : "TravelMate Experience");
        tour.setIncludedServices(trimOrNull(request.includedServices()));
        tour.setExcludedServices(trimOrNull(request.excludedServices()));
        tour.setBaseAdultPrice(request.baseAdultPrice());
        ChildPricingType childType = request.childPricingType() != null
                ? request.childPricingType()
                : (tour.getChildPricingType() != null ? tour.getChildPricingType() : ChildPricingType.FIXED_AMOUNT);
        tour.setChildPricingType(childType);
        tour.setChildPricePercentage(request.childPricePercentage());
        tour.setInfantPricePercentage(request.infantPricePercentage());
        if (request.infantMaxAge() != null) {
            tour.setInfantMaxAge(request.infantMaxAge());
        } else if (tour.getInfantMaxAge() == null) {
            tour.setInfantMaxAge(2);
        }
        if (request.childMinAge() != null) {
            tour.setChildMinAge(request.childMinAge());
        } else if (tour.getChildMinAge() == null) {
            tour.setChildMinAge(tour.getInfantMaxAge());
        }
        if (request.adultMinAge() != null) {
            tour.setAdultMinAge(request.adultMinAge());
        } else if (tour.getAdultMinAge() == null) {
            tour.setAdultMinAge(12);
        }
        if (request.infantConsumesSlot() != null) {
            tour.setInfantConsumesSlot(request.infantConsumesSlot());
        }
        if (request.childConsumesSlot() != null) {
            tour.setChildConsumesSlot(request.childConsumesSlot());
        }

        BigDecimal resolvedChildPrice;
        if (childType == ChildPricingType.FREE) {
            resolvedChildPrice = BigDecimal.ZERO;
        } else if (childType == ChildPricingType.ADULT_RATE) {
            resolvedChildPrice = request.baseAdultPrice();
        } else if (childType == ChildPricingType.PERCENTAGE && request.childPricePercentage() != null) {
            resolvedChildPrice = request.baseAdultPrice()
                    .multiply(request.childPricePercentage())
                    .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP);
        } else if (request.baseChildPrice() != null) {
            resolvedChildPrice = request.baseChildPrice();
        } else if (tour.getBaseChildPrice() != null) {
            resolvedChildPrice = tour.getBaseChildPrice();
        } else {
            throw new IllegalArgumentException("Thiếu giá trẻ em mặc định.");
        }
        tour.setBaseChildPrice(resolvedChildPrice);

        if (request.baseInfantPrice() != null) {
            tour.setBaseInfantPrice(request.baseInfantPrice());
        } else if (request.infantPricePercentage() != null && request.baseAdultPrice() != null) {
            tour.setBaseInfantPrice(request.baseAdultPrice()
                    .multiply(request.infantPricePercentage())
                    .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP));
        } else if (isCreate && tour.getBaseInfantPrice() == null) {
            tour.setBaseInfantPrice(BigDecimal.ZERO);
        }

        boolean explicitPolicySent = request.childPolicyConfigured() != null
                || request.baseInfantPrice() != null
                || request.childPricingType() != null
                || request.childPricePercentage() != null
                || request.infantMaxAge() != null
                || request.childMinAge() != null
                || request.adultMinAge() != null
                || request.infantConsumesSlot() != null
                || request.childConsumesSlot() != null;
        if (request.childPolicyConfigured() != null) {
            tour.setChildPolicyConfigured(request.childPolicyConfigured());
        } else if (explicitPolicySent || isCreate) {
            tour.setChildPolicyConfigured(true);
        }

        if (!isCreate) {
            int ver = tour.getPolicyVersion() != null ? tour.getPolicyVersion() : 1;
            tour.setPolicyVersion(ver + 1);
        } else if (tour.getPolicyVersion() == null) {
            tour.setPolicyVersion(1);
        }
        PricingPolicyValidator.validateTourPolicy(tour);
        tour.setDefaultMaxGuests(request.defaultMaxGuests());
        tour.setCancellationPolicy(trimOrNull(request.cancellationPolicy()));
        tour.setFreeCancelHoursBefore(request.freeCancelHoursBefore() != null
                ? Math.max(0, request.freeCancelHoursBefore())
                : 72);
        if (request.status() != null) {
            tour.setStatus(request.status());
        } else if (isCreate) {
            tour.setStatus(TourStatus.ACTIVE);
        }
        tour.setFeatured(Boolean.TRUE.equals(request.featured()));
    }

    private void syncInheritedDepartures(Tour tour) {
        if (tour == null || tour.getId() == null) {
            return;
        }
        List<TourDeparture> deps = departureRepository.findByTour_IdOrderByDepartureDateAsc(tour.getId());
        boolean changed = false;
        for (TourDeparture dep : deps) {
            BigDecimal nextAdult = dep.resolveEffectiveAdultPrice(tour);
            BigDecimal nextChild = dep.resolveEffectiveChildPrice(tour);
            BigDecimal nextInfant = dep.resolveEffectiveInfantPrice(tour);
            if (dep.getAdultPriceOverride() == null && !Objects.equals(dep.getAdultPrice(), nextAdult)) {
                dep.setAdultPrice(nextAdult);
                changed = true;
            }
            if (dep.getChildPriceOverride() == null && !Objects.equals(dep.getChildPrice(), nextChild)) {
                dep.setChildPrice(nextChild);
                changed = true;
            }
            if (dep.getInfantPriceOverride() == null && !Objects.equals(dep.getInfantPrice(), nextInfant)) {
                dep.setInfantPrice(nextInfant);
                changed = true;
            }
        }
        if (changed) {
            departureRepository.saveAll(deps);
        }
    }

    private void replaceItineraryDays(Tour tour, List<TourItineraryDayInput> inputs) {
        List<TourItineraryDay> existing = itineraryDayRepository.findByTour_IdOrderByDayNumberAsc(tour.getId());
        if (!existing.isEmpty()) {
            itineraryDayRepository.deleteAllInBatch(existing);
        }
        Set<Integer> seenDays = new HashSet<>();
        List<TourItineraryDay> created = new ArrayList<>();
        for (TourItineraryDayInput input : inputs) {
            if (input.dayNumber() > tour.getDays()) {
                throw new IllegalArgumentException(
                        "Ngày lịch trình (" + input.dayNumber() + ") vượt quá tổng số ngày của tour ("
                                + tour.getDays() + ").");
            }
            if (!seenDays.add(input.dayNumber())) {
                throw new IllegalArgumentException("Bị trùng ngày lịch trình số " + input.dayNumber());
            }
            TourItineraryDay day = new TourItineraryDay();
            day.setTour(tour);
            day.setDayNumber(input.dayNumber());
            day.setTitle(input.title().trim());
            day.setDestinationCity(trimOrNull(input.destinationCity()));
            day.setAttractions(trimOrNull(input.attractions()));
            day.setMeals(trimOrNull(input.meals()));
            day.setStayCity(trimOrNull(input.stayCity()));
            day.setDescription(trimOrNull(input.description()));
            created.add(day);
        }
        itineraryDayRepository.saveAll(created);
    }

    private TourDeparture createDepartureInternal(Tour tour, TourDepartureUpsertRequest request) {
        if (request.departureDate() == null) {
            throw new IllegalArgumentException("Ngày khởi hành không được để trống.");
        }
        String depCode;
        if (request.departureCode() != null && !request.departureCode().isBlank()) {
            depCode = request.departureCode().trim().toUpperCase(Locale.ROOT);
            if (departureRepository.existsByDepartureCodeIgnoreCase(depCode)) {
                throw new IllegalArgumentException("Mã lịch khởi hành '" + depCode + "' đã tồn tại.");
            }
        } else {
            depCode = generateUniqueDepartureCode(tour, request.departureDate());
        }

        TourDeparture dep = new TourDeparture();
        dep.setTour(tour);
        dep.setDepartureCode(depCode);
        dep.setDepartureDate(request.departureDate());
        dep.setReturnDate(computeReturnDate(tour, request.departureDate()));
        dep.setDepartureTime(
                request.departureTime() != null && !request.departureTime().isBlank()
                        ? request.departureTime().trim()
                        : "07:30");
        dep.setMeetingPoint(trimOrNull(request.meetingPoint()));
        applyDepartureCoordinates(dep, request);
        applyDeparturePricingFields(tour, dep, request);
        dep.setMaxCapacity(request.maxCapacity());
        dep.setBookedGuests(0);
        dep.setStatus(request.status() != null ? request.status() : TourDepartureStatus.OPEN);
        dep.syncStatusFromCapacity();
        dep.setNote(trimOrNull(request.note()));
        return departureRepository.save(dep);
    }

    private void applyDeparturePricingFields(Tour tour, TourDeparture dep, TourDepartureUpsertRequest request) {
        if (Boolean.TRUE.equals(request.inheritTourPrices())) {
            dep.setAdultPriceOverride(null);
            dep.setChildPriceOverride(null);
            dep.setInfantPriceOverride(null);
            dep.setChildPricePercentageOverride(null);
            dep.setAdultPrice(tour != null && tour.getBaseAdultPrice() != null ? tour.getBaseAdultPrice() : BigDecimal.ZERO);
            dep.setChildPrice(dep.resolveEffectiveChildPrice(tour));
            dep.setInfantPrice(dep.resolveEffectiveInfantPrice(tour));
        } else {
            BigDecimal tourBaseAdult = tour != null ? tour.getBaseAdultPrice() : null;
            BigDecimal effectiveAdultOverride = request.adultPriceOverride();
            if (effectiveAdultOverride == null && request.adultPrice() != null
                    && (tourBaseAdult == null || request.adultPrice().compareTo(tourBaseAdult) != 0)) {
                effectiveAdultOverride = request.adultPrice();
            }
            dep.setAdultPriceOverride(effectiveAdultOverride);

            BigDecimal tourBaseChild = tour != null ? tour.getBaseChildPrice() : null;
            BigDecimal effectiveChildOverride = request.childPriceOverride();
            if (effectiveChildOverride == null && request.childPricePercentageOverride() == null
                    && request.childPrice() != null
                    && (tourBaseChild == null || request.childPrice().compareTo(tourBaseChild) != 0)) {
                effectiveChildOverride = request.childPrice();
            }
            dep.setChildPriceOverride(effectiveChildOverride);

            BigDecimal tourBaseInfant = tour != null && tour.getBaseInfantPrice() != null
                    ? tour.getBaseInfantPrice() : BigDecimal.ZERO;
            BigDecimal effectiveInfantOverride = request.infantPriceOverride();
            if (effectiveInfantOverride == null && request.infantPrice() != null
                    && request.infantPrice().compareTo(tourBaseInfant) != 0) {
                effectiveInfantOverride = request.infantPrice();
            }
            dep.setInfantPriceOverride(effectiveInfantOverride);
            dep.setChildPricePercentageOverride(request.childPricePercentageOverride());

            BigDecimal effAdult = request.adultPriceOverride() != null
                    ? request.adultPriceOverride()
                    : (request.adultPrice() != null ? request.adultPrice() : (tour != null ? tour.getBaseAdultPrice() : BigDecimal.ZERO));
            dep.setAdultPrice(effAdult != null ? effAdult : BigDecimal.ZERO);

            BigDecimal effChild;
            if (request.childPriceOverride() != null) {
                effChild = request.childPriceOverride();
            } else if (request.childPricePercentageOverride() != null) {
                effChild = dep.getAdultPrice().multiply(request.childPricePercentageOverride())
                        .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP);
            } else if (request.childPrice() != null) {
                effChild = request.childPrice();
            } else {
                effChild = dep.resolveEffectiveChildPrice(tour);
            }
            dep.setChildPrice(effChild != null ? effChild : BigDecimal.ZERO);

            BigDecimal effInfant = request.infantPriceOverride() != null
                    ? request.infantPriceOverride()
                    : (request.infantPrice() != null ? request.infantPrice() : dep.resolveEffectiveInfantPrice(tour));
            dep.setInfantPrice(effInfant != null ? effInfant : BigDecimal.ZERO);
        }
        PricingPolicyValidator.validateDepartureOverrides(dep);
    }

    private static void applyDepartureCoordinates(TourDeparture dep, TourDepartureUpsertRequest request) {
        com.travelmate.util.GeoCoordinateValidator.validatePairOrBothNull(
                request.meetingLatitude(),
                request.meetingLongitude(),
                "Tọa độ điểm tập trung tour"
        );
        dep.setMeetingLatitude(request.meetingLatitude());
        dep.setMeetingLongitude(request.meetingLongitude());
        boolean hasCoords = com.travelmate.util.GeoCoordinateValidator.isFiniteCoordinate(
                request.meetingLatitude(), request.meetingLongitude());
        boolean requestedVerify = Boolean.TRUE.equals(request.meetingCoordinateVerified());
        if (requestedVerify && !hasCoords) {
            throw new IllegalArgumentException("Phải nhập tọa độ điểm tập trung trước khi xác thực.");
        }
        dep.setMeetingCoordinateVerified(requestedVerify && hasCoords);
    }

    private String generateUniqueDepartureCode(Tour tour, LocalDate departureDate) {
        String base = "DEP-" + tour.getTourCode() + "-" + departureDate.format(DEP_CODE_DATE_FMT);
        if (!departureRepository.existsByDepartureCodeIgnoreCase(base)) {
            return base;
        }
        for (int i = 2; i < 100; i++) {
            String candidate = base + "-" + i;
            if (!departureRepository.existsByDepartureCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        return base + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase(Locale.ROOT);
    }

    private void validateDurationRules(TourType type, int days, int nights) {
        if (days < 1 || nights < 0 || nights > days) {
            throw new IllegalArgumentException("Số ngày/đêm của tour không hợp lệ.");
        }
        if (type == TourType.DAY_TOUR && (days != 1 || nights != 0)) {
            throw new IllegalArgumentException("Tour trong ngày phải có thời lượng 1 ngày 0 đêm.");
        }
        if (type == TourType.MULTI_DAY_STAY && (days < 2 || nights < 1)) {
            throw new IllegalArgumentException("Tour nhiều ngày có lưu trú phải có ít nhất 2 ngày 1 đêm.");
        }
    }

    private LocalDate computeReturnDate(Tour tour, LocalDate departureDate) {
        int days = tour != null && tour.getDays() != null && tour.getDays() > 0 ? tour.getDays() : 1;
        return departureDate.plusDays(days - 1L);
    }

    private TravelDestination resolveDestinationFilter(TourSearchCriteria criteria) {
        if (criteria == null || criteria.destinationId() == null) {
            return null;
        }
        return destinationRepository.findById(criteria.destinationId()).orElse(null);
    }

    private boolean matchesCriteria(Tour tour,
                                    List<TourDeparture> departures,
                                    List<TourItineraryDay> itineraryDays,
                                    TourSearchCriteria criteria,
                                    TravelDestination resolvedDestination,
                                    LocalDateTime nowDateTime) {
        if (!isCustomerVisibleTour(tour, departures, nowDateTime)) {
            return false;
        }
        if (criteria == null) {
            return true;
        }

        if (criteria.tourType() != null && tour.getTourType() != criteria.tourType()) {
            return false;
        }

        if (criteria.categoryId() != null) {
            if (tour.getCategory() == null || !Objects.equals(criteria.categoryId(), tour.getCategory().getId())) {
                return false;
            }
        }
        if (criteria.categoryCode() != null && !criteria.categoryCode().isBlank()) {
            if (tour.getCategory() == null || tour.getCategory().getCode() == null
                    || !tour.getCategory().getCode().equalsIgnoreCase(criteria.categoryCode().trim())) {
                return false;
            }
        }

        if (criteria.hasAccommodation() != null
                && !Objects.equals(Boolean.TRUE.equals(tour.getRequiresAccommodation()), criteria.hasAccommodation())) {
            return false;
        }

        if (criteria.minDays() != null && (tour.getDays() == null || tour.getDays() < criteria.minDays())) {
            return false;
        }
        if (criteria.maxDays() != null && (tour.getDays() == null || tour.getDays() > criteria.maxDays())) {
            return false;
        }

        if (criteria.minRating() != null) {
            BigDecimal r = tour.getRating() != null ? tour.getRating() : BigDecimal.ZERO;
            if (r.compareTo(criteria.minRating()) < 0) {
                return false;
            }
        }

        if (criteria.destinationId() != null) {
            boolean matchesPrimaryId = tour.getPrimaryDestination() != null
                    && Objects.equals(tour.getPrimaryDestination().getId(), criteria.destinationId());
            boolean matchesStopId = tour.getDestinations() != null && tour.getDestinations().stream()
                    .anyMatch(d -> d != null && Objects.equals(d.getId(), criteria.destinationId()));
            if (!matchesPrimaryId && !matchesStopId) {
                if (resolvedDestination == null
                        || !matchesDestinationText(tour, itineraryDays, resolvedDestination.getName())
                        && !matchesDestinationText(tour, itineraryDays, resolvedDestination.getSlug())) {
                    return false;
                }
            }
        }

        if (criteria.destination() != null && !criteria.destination().isBlank()) {
            if (!matchesDestinationText(tour, itineraryDays, criteria.destination())) {
                return false;
            }
        }

        if (criteria.departureLocation() != null && !criteria.departureLocation().isBlank()) {
            String normDep = DestinationAliasUtil.normalizeText(criteria.departureLocation());
            String tourDep = DestinationAliasUtil.normalizeText(tour.getDepartureLocation());
            if (!normDep.isBlank() && (tourDep.isBlank() || (!tourDep.contains(normDep) && !normDep.contains(tourDep)))) {
                return false;
            }
        }

        if (criteria.keyword() != null && !criteria.keyword().isBlank()) {
            if (!matchesKeyword(tour, itineraryDays, criteria.keyword())) {
                return false;
            }
        }

        int guestNeed = criteria.guests() != null && criteria.guests() > 0 ? criteria.guests() : 1;
        boolean checkCapacity = Boolean.TRUE.equals(criteria.availableOnly())
                || (criteria.guests() != null && criteria.guests() > 0)
                || criteria.departureDate() != null;

        List<TourDeparture> openUpcoming = departures.stream()
                .filter(d -> d.evaluateAvailability(tour, 1, nowDateTime).bookable())
                .toList();

        if (checkCapacity) {
            boolean hasMatchingDeparture = departures.stream().anyMatch(d -> {
                if (!d.evaluateAvailability(tour, guestNeed, nowDateTime).bookable()) {
                    return false;
                }
                if (criteria.departureDate() != null) {
                    return !d.getDepartureDate().isBefore(criteria.departureDate());
                }
                return true;
            });
            if (!hasMatchingDeparture) {
                return false;
            }
        }

        BigDecimal effectivePrice = openUpcoming.stream()
                .map(TourDeparture::getAdultPrice)
                .min(Comparator.naturalOrder())
                .orElse(tour.getBaseAdultPrice());

        if (criteria.minPrice() != null && effectivePrice.compareTo(criteria.minPrice()) < 0) {
            return false;
        }
        if (criteria.maxPrice() != null && effectivePrice.compareTo(criteria.maxPrice()) > 0) {
            return false;
        }

        return true;
    }

    private boolean matchesDestinationText(Tour tour, List<TourItineraryDay> itineraryDays, String target) {
        String normalizedTarget = DestinationAliasUtil.normalizeText(target);
        if (normalizedTarget.isBlank()) {
            return true;
        }
        String targetSlug = DestinationAliasUtil.normalizeSlug(target);
        Set<String> candidates = new LinkedHashSet<>();
        if (tour.getDestinationSummary() != null) candidates.add(tour.getDestinationSummary());
        if (tour.getDestinationsText() != null) candidates.add(tour.getDestinationsText());
        if (tour.getPrimaryDestination() != null) {
            candidates.add(tour.getPrimaryDestination().getName());
            candidates.add(tour.getPrimaryDestination().getSlug());
        }
        if (tour.getDestinations() != null) {
            for (TravelDestination dest : tour.getDestinations()) {
                if (dest != null) {
                    candidates.add(dest.getName());
                    candidates.add(dest.getSlug());
                }
            }
        }
        for (TourItineraryDay day : itineraryDays) {
            if (day.getDestinationCity() != null) candidates.add(day.getDestinationCity());
            if (day.getStayCity() != null) candidates.add(day.getStayCity());
        }

        for (String candidate : candidates) {
            String normCandidate = DestinationAliasUtil.normalizeText(candidate);
            if (normCandidate.contains(normalizedTarget) || normalizedTarget.contains(normCandidate) && !normCandidate.isBlank()) {
                return true;
            }
            String candidateSlug = DestinationAliasUtil.normalizeSlug(candidate);
            if (!targetSlug.isBlank() && candidateSlug.equals(targetSlug)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesKeyword(Tour tour, List<TourItineraryDay> itineraryDays, String keyword) {
        String normKw = DestinationAliasUtil.normalizeText(keyword);
        if (normKw.isBlank()) {
            return true;
        }
        StringBuilder haystack = new StringBuilder();
        appendNorm(haystack, tour.getTourCode());
        appendNorm(haystack, tour.getName());
        appendNorm(haystack, tour.getDepartureLocation());
        appendNorm(haystack, tour.getDestinationSummary());
        appendNorm(haystack, tour.getDestinationsText());
        appendNorm(haystack, tour.getShortDescription());
        appendNorm(haystack, tour.getHighlights());
        if (tour.getCategory() != null) {
            appendNorm(haystack, tour.getCategory().getName());
            appendNorm(haystack, tour.getCategory().getCode());
        }
        if (tour.getPrimaryDestination() != null) {
            appendNorm(haystack, tour.getPrimaryDestination().getName());
        }
        if (tour.getDestinations() != null) {
            for (TravelDestination dest : tour.getDestinations()) {
                if (dest != null) {
                    appendNorm(haystack, dest.getName());
                }
            }
        }
        for (TourItineraryDay day : itineraryDays) {
            appendNorm(haystack, day.getTitle());
            appendNorm(haystack, day.getDestinationCity());
            appendNorm(haystack, day.getAttractions());
        }
        return haystack.toString().contains(normKw);
    }

    private void appendNorm(StringBuilder sb, String raw) {
        if (raw != null && !raw.isBlank()) {
            sb.append(' ').append(DestinationAliasUtil.normalizeText(raw));
        }
    }

    private Comparator<TourSummaryDto> buildComparator(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return Comparator.comparing(TourSummaryDto::featured).reversed()
                    .thenComparing(TourSummaryDto::nextDepartureDate, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(TourSummaryDto::id);
        }
        return switch (sortBy.trim().toUpperCase(Locale.ROOT)) {
            case "PRICE_ASC" -> Comparator.comparing(TourSummaryDto::startingAdultPrice)
                    .thenComparing(TourSummaryDto::id);
            case "PRICE_DESC" -> Comparator.comparing(TourSummaryDto::startingAdultPrice).reversed()
                    .thenComparing(TourSummaryDto::id);
            case "RATING_DESC" -> Comparator.comparing(TourSummaryDto::rating, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(TourSummaryDto::reviewCount, Comparator.nullsLast(Comparator.reverseOrder()));
            case "DURATION_ASC" -> Comparator.comparing(TourSummaryDto::days)
                    .thenComparing(TourSummaryDto::startingAdultPrice);
            case "DURATION_DESC" -> Comparator.comparing(TourSummaryDto::days).reversed()
                    .thenComparing(TourSummaryDto::startingAdultPrice);
            case "NEXT_DEPARTURE_ASC" -> Comparator
                    .comparing(TourSummaryDto::nextDepartureDate, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(TourSummaryDto::id);
            default -> Comparator.comparing(TourSummaryDto::featured).reversed()
                    .thenComparing(TourSummaryDto::nextDepartureDate, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(TourSummaryDto::id);
        };
    }

    private Map<Long, List<TourDeparture>> loadDeparturesByTourIds(List<Long> tourIds) {
        if (tourIds == null || tourIds.isEmpty()) {
            return Map.of();
        }
        return departureRepository.findAll().stream()
                .filter(d -> d.getTour() != null && tourIds.contains(d.getTour().getId()))
                .sorted(Comparator.comparing(TourDeparture::getDepartureDate, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.groupingBy(d -> d.getTour().getId()));
    }

    private Map<Long, List<TourItineraryDay>> loadItineraryByTourIds(List<Long> tourIds) {
        if (tourIds == null || tourIds.isEmpty()) {
            return Map.of();
        }
        return itineraryDayRepository.findAll().stream()
                .filter(d -> d.getTour() != null && tourIds.contains(d.getTour().getId()))
                .sorted(Comparator.comparing(TourItineraryDay::getDayNumber, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.groupingBy(d -> d.getTour().getId()));
    }

    private String normalizeCode(String raw, String emptyMessage) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(emptyMessage);
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private String trimOrNull(String raw) {
        return (raw == null || raw.isBlank()) ? null : raw.trim();
    }

    private String formatDurationLabel(int days, int nights) {
        if (days == 1 && nights == 0) {
            return "1 ngày";
        }
        return days + " ngày " + nights + " đêm";
    }

    private String toUrlSlug(String input) {
        String norm = DestinationAliasUtil.normalizeText(input);
        String slug = norm.replace(' ', '-').replaceAll("-+", "-").replaceAll("^-|-$", "");
        return slug.isBlank() ? "tour-" + System.currentTimeMillis() : slug;
    }
}
