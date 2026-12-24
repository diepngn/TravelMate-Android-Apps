package com.travelmate.config;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourAccommodationLink;
import com.travelmate.entity.TourCategory;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.TourItineraryDay;
import com.travelmate.entity.TourStaySegment;
import com.travelmate.entity.TravelDestination;
import com.travelmate.entity.Voucher;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.DiscountType;
import com.travelmate.entity.enums.TourAccommodationRole;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.entity.enums.TourType;
import com.travelmate.entity.enums.VoucherCostBearer;
import com.travelmate.entity.enums.VoucherScope;
import com.travelmate.entity.enums.VoucherTargetType;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.TourAccommodationLinkRepository;
import com.travelmate.repository.TourCategoryRepository;
import com.travelmate.repository.TourDepartureRepository;
import com.travelmate.repository.TourItineraryDayRepository;
import com.travelmate.repository.TourRepository;
import com.travelmate.repository.TourStaySegmentRepository;
import com.travelmate.repository.TravelDestinationRepository;
import com.travelmate.repository.VoucherRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Khởi tạo dữ liệu mẫu Tour du lịch & nhiều lịch khởi hành gắn trực tiếp với
 * bảng travel_destinations hiện có (chạy idempotent sau ApplicationReadyEvent).
 */
@Component
public class TourDataInitializer {

    private static final Logger log = LoggerFactory.getLogger(TourDataInitializer.class);

    private final TourRepository tourRepository;
    private final TourItineraryDayRepository itineraryDayRepository;
    private final TourDepartureRepository departureRepository;
    private final TravelDestinationRepository destinationRepository;
    private final TourStaySegmentRepository staySegmentRepository;
    private final TourAccommodationLinkRepository linkRepository;
    private final AccommodationRepository accommodationRepository;
    private final VoucherRepository voucherRepository;
    private final TourCategoryRepository tourCategoryRepository;
    private final JdbcTemplate jdbcTemplate;

    public TourDataInitializer(TourRepository tourRepository,
                               TourItineraryDayRepository itineraryDayRepository,
                               TourDepartureRepository departureRepository,
                               TravelDestinationRepository destinationRepository,
                               TourStaySegmentRepository staySegmentRepository,
                               TourAccommodationLinkRepository linkRepository,
                               AccommodationRepository accommodationRepository) {
        this(tourRepository, itineraryDayRepository, departureRepository, destinationRepository,
                staySegmentRepository, linkRepository, accommodationRepository, null, null, null);
    }

    public TourDataInitializer(TourRepository tourRepository,
                               TourItineraryDayRepository itineraryDayRepository,
                               TourDepartureRepository departureRepository,
                               TravelDestinationRepository destinationRepository,
                               TourStaySegmentRepository staySegmentRepository,
                               TourAccommodationLinkRepository linkRepository,
                               AccommodationRepository accommodationRepository,
                               VoucherRepository voucherRepository,
                               JdbcTemplate jdbcTemplate) {
        this(tourRepository, itineraryDayRepository, departureRepository, destinationRepository,
                staySegmentRepository, linkRepository, accommodationRepository, voucherRepository, null, jdbcTemplate);
    }

    @Autowired
    public TourDataInitializer(TourRepository tourRepository,
                               TourItineraryDayRepository itineraryDayRepository,
                               TourDepartureRepository departureRepository,
                               TravelDestinationRepository destinationRepository,
                               TourStaySegmentRepository staySegmentRepository,
                               TourAccommodationLinkRepository linkRepository,
                               AccommodationRepository accommodationRepository,
                               VoucherRepository voucherRepository,
                               TourCategoryRepository tourCategoryRepository,
                               JdbcTemplate jdbcTemplate) {
        this.tourRepository = tourRepository;
        this.itineraryDayRepository = itineraryDayRepository;
        this.departureRepository = departureRepository;
        this.destinationRepository = destinationRepository;
        this.staySegmentRepository = staySegmentRepository;
        this.linkRepository = linkRepository;
        this.accommodationRepository = accommodationRepository;
        this.voucherRepository = voucherRepository;
        this.tourCategoryRepository = tourCategoryRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedDefaultToursIfMissing() {
        ensurePaymentSchemaCompatibility();
        seedDefaultTourCategoriesIfMissing();
        int createdCount = 0;

        if (!tourRepository.existsByTourCodeIgnoreCase("TOUR-DL-1D-01")) {
            seedDalatDayTour();
            createdCount++;
        }
        if (!tourRepository.existsByTourCodeIgnoreCase("TOUR-DL-3N2D")) {
            seedDalatThreeDaysStayTour();
            createdCount++;
        }
        if (!tourRepository.existsByTourCodeIgnoreCase("TOUR-DLNT-4N3D")) {
            seedDalatNhaTrangMultiStopTour();
            createdCount++;
        }
        if (!tourRepository.existsByTourCodeIgnoreCase("TOUR-PQ-3N2D-COMBO")) {
            seedPhuQuocComboTour();
            createdCount++;
        }

        syncSampleCategoriesDestinationsAndUpcomingDepartures();
        seedStaySegmentsAndAccommodationLinks();
        cleanupDuplicateTourStayLinksSafely();
        seedDefaultTourChildPoliciesIfUnconfigured();
        migrateLegacyTourInfantAndAdultAge16();
        seedTourVouchersIfMissing();

        if (createdCount > 0) {
            log.info("[TourDataInitializer] Seeded {} sample TravelMate tours with multi-departure schedules.", createdCount);
        }
    }

    private void seedDefaultTourChildPoliciesIfUnconfigured() {
        applyTourChildPolicyIfUnconfigured("TOUR-DL-1D-01",
                BigDecimal.ZERO, com.travelmate.entity.enums.ChildPricingType.FIXED_AMOUNT,
                null, null, 0, 0, 16, false, true);
        applyTourChildPolicyIfUnconfigured("TOUR-DL-3N2D",
                BigDecimal.ZERO, com.travelmate.entity.enums.ChildPricingType.FIXED_AMOUNT,
                null, null, 0, 0, 16, false, true);
        applyTourChildPolicyIfUnconfigured("TOUR-DLNT-4N3D",
                BigDecimal.ZERO, com.travelmate.entity.enums.ChildPricingType.FIXED_AMOUNT,
                null, null, 0, 0, 16, false, true);
        applyTourChildPolicyIfUnconfigured("TOUR-PQ-3N2D-COMBO",
                BigDecimal.ZERO, com.travelmate.entity.enums.ChildPricingType.PERCENTAGE,
                new BigDecimal("70.00"), null, 0, 0, 16, false, true);
    }

    private void migrateLegacyTourInfantAndAdultAge16() {
        List<Tour> tours = tourRepository.findAll();
        for (Tour tour : tours) {
            boolean hasLegacyInfant = (tour.getInfantMaxAge() != null && tour.getInfantMaxAge() > 0)
                    || (tour.getChildMinAge() != null && tour.getChildMinAge() > 0)
                    || (tour.getBaseInfantPrice() != null && tour.getBaseInfantPrice().compareTo(BigDecimal.ZERO) > 0)
                    || tour.getInfantPricePercentage() != null;
            boolean hasLegacyAdult12 = tour.getAdultMinAge() == null || tour.getAdultMinAge() == 12 || tour.getAdultMinAge() == 0;
            if (!hasLegacyInfant && !hasLegacyAdult12) {
                continue;
            }
            tour.setBaseInfantPrice(BigDecimal.ZERO);
            tour.setInfantPricePercentage(null);
            tour.setInfantMaxAge(0);
            tour.setChildMinAge(0);
            if (hasLegacyAdult12) {
                tour.setAdultMinAge(16);
            }
            tour.setInfantConsumesSlot(Boolean.TRUE.equals(tour.getChildConsumesSlot()));
            tourRepository.save(tour);

            List<TourDeparture> deps = departureRepository.findByTour_IdOrderByDepartureDateAsc(tour.getId());
            boolean depDirty = false;
            for (TourDeparture dep : deps) {
                if (dep.getInfantPriceOverride() != null || (dep.getInfantPrice() != null && dep.getInfantPrice().compareTo(BigDecimal.ZERO) != 0)) {
                    dep.setInfantPriceOverride(null);
                    dep.setInfantPrice(BigDecimal.ZERO);
                    depDirty = true;
                }
            }
            if (depDirty) {
                departureRepository.saveAll(deps);
            }
        }
    }

    private void applyTourChildPolicyIfUnconfigured(String tourCode,
                                                    BigDecimal baseInfantPrice,
                                                    com.travelmate.entity.enums.ChildPricingType childPricingType,
                                                    BigDecimal childPricePercentage,
                                                    BigDecimal infantPricePercentage,
                                                    int infantMaxAge,
                                                    int childMinAge,
                                                    int adultMinAge,
                                                    boolean infantConsumesSlot,
                                                    boolean childConsumesSlot) {
        tourRepository.findByTourCodeIgnoreCase(tourCode).ifPresent(tour -> {
            if (Boolean.TRUE.equals(tour.getChildPolicyConfigured())) {
                return;
            }
            tour.setBaseInfantPrice(baseInfantPrice);
            tour.setChildPricingType(childPricingType);
            tour.setChildPricePercentage(childPricePercentage);
            tour.setInfantPricePercentage(infantPricePercentage);
            if (childPricingType == com.travelmate.entity.enums.ChildPricingType.PERCENTAGE
                    && childPricePercentage != null
                    && tour.getBaseAdultPrice() != null) {
                tour.setBaseChildPrice(tour.getBaseAdultPrice()
                        .multiply(childPricePercentage)
                        .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP));
            }
            tour.setInfantMaxAge(infantMaxAge);
            tour.setChildMinAge(childMinAge);
            tour.setAdultMinAge(adultMinAge);
            tour.setInfantConsumesSlot(infantConsumesSlot);
            tour.setChildConsumesSlot(childConsumesSlot);
            tour.setChildPolicyConfigured(true);
            if (tour.getPolicyVersion() == null) {
                tour.setPolicyVersion(1);
            }
            Tour saved = tourRepository.save(tour);

            // Ghi nhận override cho lịch khởi hành có giá khác giá mặc định tour để bảo toàn giá từng đợt đã công bố
            List<TourDeparture> deps = departureRepository.findByTour_IdOrderByDepartureDateAsc(saved.getId());
            for (TourDeparture dep : deps) {
                boolean depChanged = false;
                if (dep.getAdultPriceOverride() == null && dep.getAdultPrice() != null
                        && saved.getBaseAdultPrice() != null
                        && dep.getAdultPrice().compareTo(saved.getBaseAdultPrice()) != 0) {
                    dep.setAdultPriceOverride(dep.getAdultPrice());
                    depChanged = true;
                }
                if (childPricingType == com.travelmate.entity.enums.ChildPricingType.FIXED_AMOUNT
                        && dep.getChildPriceOverride() == null && dep.getChildPrice() != null
                        && saved.getBaseChildPrice() != null
                        && dep.getChildPrice().compareTo(saved.getBaseChildPrice()) != 0) {
                    dep.setChildPriceOverride(dep.getChildPrice());
                    depChanged = true;
                } else if (childPricingType == com.travelmate.entity.enums.ChildPricingType.PERCENTAGE
                        && dep.getChildPriceOverride() == null) {
                    dep.setChildPrice(dep.resolveEffectiveChildPrice(saved));
                    depChanged = true;
                }
                if (dep.getInfantPrice() == null) {
                    dep.setInfantPrice(dep.resolveEffectiveInfantPrice(saved));
                    depChanged = true;
                }
                if (depChanged) {
                    departureRepository.save(dep);
                }
            }
        });
    }

    /**
     * Dọn dẹp an toàn các bản ghi tour_accommodation_links bị trùng trong cùng một chặng
     * (bao gồm các liên kết segment_id = NULL dư thừa trên Tour đã chia chặng),
     * luôn giữ lại liên kết chuẩn gắn trực tiếp với chặng và không xóa booking/khách sạn.
     */
    private void cleanupDuplicateTourStayLinksSafely() {
        List<Tour> tours = tourRepository.findAll();
        List<TourAccommodationLink> toRemove = new ArrayList<>();

        for (Tour tour : tours) {
            List<TourStaySegment> segments = staySegmentRepository.findByTour_IdOrderBySegmentOrderAsc(tour.getId());
            List<TourAccommodationLink> allLinks = linkRepository.findByTour_IdOrderByDisplayOrderAscIdAsc(tour.getId());
            if (allLinks.isEmpty()) {
                continue;
            }

            Set<Long> accsLinkedToConcreteSegments = new HashSet<>();
            Set<String> seenSegmentAccKeys = new HashSet<>();

            // Duyệt ưu tiên: bản ghi có segment != null, active=true, recommended=true, id nhỏ nhất đứng trước
            List<TourAccommodationLink> prioritized = allLinks.stream()
                    .sorted(Comparator
                            .comparing((TourAccommodationLink l) -> l.getSegment() != null ? 0 : 1)
                            .thenComparing(l -> Boolean.TRUE.equals(l.getActive()) ? 0 : 1)
                            .thenComparing(l -> Boolean.TRUE.equals(l.getRecommended()) ? 0 : 1)
                            .thenComparing(TourAccommodationLink::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();

            for (TourAccommodationLink link : prioritized) {
                if (link.getAccommodation() == null || link.getAccommodation().getId() == null) {
                    continue;
                }
                Long accId = link.getAccommodation().getId();
                Long segId = link.getSegment() != null ? link.getSegment().getId() : null;
                if (segId != null) {
                    accsLinkedToConcreteSegments.add(accId);
                    if (!seenSegmentAccKeys.add(segId + ":" + accId)) {
                        toRemove.add(link);
                    }
                } else if (!segments.isEmpty() && accsLinkedToConcreteSegments.contains(accId)) {
                    toRemove.add(link);
                } else if (!seenSegmentAccKeys.add("NULL:" + accId)) {
                    toRemove.add(link);
                }
            }
        }

        if (!toRemove.isEmpty()) {
            try {
                if (jdbcTemplate != null) {
                    jdbcTemplate.execute(
                            "CREATE TABLE IF NOT EXISTS tour_accommodation_links_backup_20261212 AS "
                                    + "SELECT * FROM tour_accommodation_links WHERE 1 = 0");
                    for (TourAccommodationLink dup : toRemove) {
                        jdbcTemplate.update(
                                "INSERT IGNORE INTO tour_accommodation_links_backup_20261212 "
                                        + "SELECT * FROM tour_accommodation_links WHERE id = ?",
                                dup.getId());
                    }
                }
            } catch (Exception ex) {
                log.debug("[TourDataInitializer] Skipped DB backup table step: {}", ex.getMessage());
            }
            linkRepository.deleteAllInBatch(toRemove);
            log.info("[TourDataInitializer] Cleaned {} duplicate tour_accommodation_links rows safely.", toRemove.size());
        }
    }

    private void seedDefaultTourCategoriesIfMissing() {
        if (tourCategoryRepository == null) {
            return;
        }
        upsertCategoryIfMissing("DAY_DISCOVERY", "Khám phá trong ngày", "kham-pha-trong-ngay",
                "Tour tham quan linh hoạt trong ngày, đón trả tại trung tâm hoặc khách sạn.", 1);
        upsertCategoryIfMissing("MULTI_STOP_JOURNEY", "Liên tuyến & Nghỉ dưỡng", "lien-tuyen-nghi-duong",
                "Hành trình dài ngày qua một hoặc nhiều điểm đến với chặng lưu trú liên kết.", 2);
        upsertCategoryIfMissing("RESORT_COMBO", "Combo Tour & Lưu trú", "combo-tour-luu-tru",
                "Gói kết hợp trọn vẹn lịch trình trải nghiệm và phòng nghỉ dưỡng đối tác.", 3);
        upsertCategoryIfMissing("NATURE_CULTURE", "Thiên nhiên & Văn hóa", "thien-nhien-van-hoa",
                "Trải nghiệm cao nguyên, biển đảo, văn hóa địa phương đặc sắc.", 4);
    }

    private void upsertCategoryIfMissing(String code, String name, String slug, String desc, int order) {
        if (tourCategoryRepository.existsByCodeIgnoreCase(code)) {
            return;
        }
        TourCategory cat = new TourCategory();
        cat.setCode(code);
        cat.setName(name);
        cat.setSlug(slug);
        cat.setDescription(desc);
        cat.setDisplayOrder(order);
        cat.setActive(true);
        tourCategoryRepository.save(cat);
    }

    private void syncSampleCategoriesDestinationsAndUpcomingDepartures() {
        TravelDestination dalat = findDestinationBySlug("da-lat");
        TravelDestination nhaTrang = findDestinationBySlug("nha-trang");
        TravelDestination phuQuoc = findDestinationBySlug("phu-quoc");

        assignSampleMetadata("TOUR-DL-1D-01", "DAY_DISCOVERY",
                dalat != null ? List.of(dalat) : List.of(),
                "07:30", "Đón tại các khách sạn trung tâm Đà Lạt", 6);
        assignSampleMetadata("TOUR-DL-3N2D", "MULTI_STOP_JOURNEY",
                dalat != null ? List.of(dalat) : List.of(),
                "06:00", "234 Phạm Ngũ Lão, Quận 1, TP.HCM", 8);

        List<TravelDestination> dlNtStops = new ArrayList<>();
        if (dalat != null) dlNtStops.add(dalat);
        if (nhaTrang != null) dlNtStops.add(nhaTrang);
        assignSampleMetadata("TOUR-DLNT-4N3D", "MULTI_STOP_JOURNEY", dlNtStops,
                "05:30", "Nhà Văn Hóa Thanh Niên, Quận 1, TP.HCM", 10);

        assignSampleMetadata("TOUR-PQ-3N2D-COMBO", "RESORT_COMBO",
                phuQuoc != null ? List.of(phuQuoc) : List.of(),
                "09:00", "Sân bay Quốc tế Phú Quốc (PQC)", 7);

        seedExtendedLuxuryToursIfMissing();
        syncCuratedTourPresentation();
    }

    private void syncCuratedTourPresentation() {
        updateTourPresentation("TOUR-DL-1D-01",
                "Đà Lạt 1 Ngày: Săn Mây Đồi Chè Cầu Đất & Thác Datanla",
                "/assets/images/travel-posts/da-lat-8-things.jpg",
                "/assets/images/travel-posts/da-lat-8-things.jpg|/assets/images/accommodations/homestay/moc-nhien-garden-homestay-da-lat/cover.jpg");
        updateTourPresentation("TOUR-DL-3N2D",
                "Nghỉ Dưỡng Cao Nguyên Đà Lạt 3 Ngày 2 Đêm: Rừng Thông & Hồ Tuyền Lâm",
                "/assets/images/travel-posts/da-lat-guide.jpg",
                "/assets/images/travel-posts/da-lat-guide.jpg|/assets/images/accommodations/villa/pine-hill-villa-da-lat/cover.jpg|/assets/images/homestay-o-da-lat.jpg");
        updateTourPresentation("TOUR-DLNT-4N3D",
                "Liên Tuyến Hoa & Biển: Đà Lạt – Vịnh Nha Trang 4 Ngày 3 Đêm",
                "/assets/images/MienTrung/NhaTrang.jpg",
                "/assets/images/MienTrung/NhaTrang.jpg|/assets/images/travel-posts/nha-trang-island-hopping.jpg|/assets/images/accommodations/amenities/resort/private-beach.jpg");
        updateTourPresentation("TOUR-PQ-3N2D-COMBO",
                "Kỳ Nghỉ Đảo Ngọc Phú Quốc 3 Ngày 2 Đêm: Cano 4 Đảo & Bãi Kem",
                "/assets/images/travel-posts/phu-quoc-guide.jpg",
                "/assets/images/travel-posts/phu-quoc-guide.jpg|/assets/images/travel-posts/phu-quoc-3-days.jpg|/assets/images/accommodations/villa/sunset-beach-villa-phu-quoc/cover.jpg");
        updateTourPresentation("TOUR-HL-2N1D",
                "Vịnh Di Sản Hạ Long 2 Ngày 1 Đêm: Du Thuyền Vịnh Lan Hạ & Bãi Cháy",
                "/assets/images/travel-posts/ha-long-guide.jpg",
                "/assets/images/travel-posts/ha-long-guide.jpg|/assets/images/MienBac/QN.jpg|/assets/images/accommodations/amenities/resort/infinity-pool.jpg");
        updateTourPresentation("TOUR-SP-3N2D",
                "Chạm Mây Tây Bắc Sa Pa 3 Ngày 2 Đêm: Đỉnh Fansipan & Thung Lũng Mường Hoa",
                "/assets/images/travel-posts/fansipan-sapa.jpg",
                "/assets/images/travel-posts/fansipan-sapa.jpg|/assets/images/MienBac/Sapa.jpg|/assets/images/accommodations/homestay/sapa-valley-homestay/cover.jpg");
        updateTourPresentation("TOUR-DNH-3N2D",
                "Hành Trình Di Sản Miền Trung: Đà Nẵng – Bà Nà Hills – Hội An 3 Ngày 2 Đêm",
                "/assets/images/travel-posts/hoi-an-ancient-town.jpg",
                "/assets/images/travel-posts/hoi-an-ancient-town.jpg|/assets/images/travel-posts/da-nang-guide.jpg|/assets/images/MienTrung/DN.jpg");
        updateTourPresentation("TOUR-NB-2N1D",
                "Di Sản Tràng An – Tam Cốc Ninh Bình 2 Ngày 1 Đêm: Du Ngoạn Sông Xanh",
                "/assets/images/travel-posts/ninh-binh-guide.jpg",
                "/assets/images/travel-posts/ninh-binh-guide.jpg|/assets/images/MienBac/NB.jpg|/assets/images/accommodations/homestay/tam-coc-garden-homestay/cover.jpg");
    }

    private void updateTourPresentation(String tourCode, String name, String thumb, String gallery) {
        tourRepository.findByTourCodeIgnoreCase(tourCode).ifPresent(t -> {
            boolean dirty = false;
            if (name != null && !name.equals(t.getName())) {
                t.setName(name);
                dirty = true;
            }
            if (thumb != null && !thumb.equals(t.getThumbnailUrl())) {
                t.setThumbnailUrl(thumb);
                dirty = true;
            }
            if (gallery != null && !gallery.equals(t.getGalleryUrls())) {
                t.setGalleryUrls(gallery);
                dirty = true;
            }
            if (dirty) {
                tourRepository.save(t);
            }
        });
    }

    private void seedExtendedLuxuryToursIfMissing() {
        TravelDestination haLong = findDestinationBySlug("quang-ninh");
        TravelDestination sapa = findDestinationBySlug("sa-pa");
        TravelDestination daNang = findDestinationBySlug("da-nang");
        TravelDestination hoiAn = findDestinationBySlug("hoi-an");
        TravelDestination ninhBinh = findDestinationBySlug("ninh-binh");

        if (!tourRepository.existsByTourCodeIgnoreCase("TOUR-HL-2N1D")) {
            Tour t = new Tour();
            t.setTourCode("TOUR-HL-2N1D");
            t.setName("Vịnh Di Sản Hạ Long 2 Ngày 1 Đêm: Du Thuyền Vịnh Lan Hạ & Bãi Cháy");
            t.setSlug("vinh-di-san-ha-long-2n1d");
            t.setTourType(TourType.COMBO_TOUR_STAY);
            t.setDepartureLocation("Hà Nội");
            t.setDestinationSummary("Quảng Ninh");
            t.setPrimaryDestination(haLong);
            t.setDestinationsText("Hạ Long - Quảng Ninh");
            t.setShortDescription("Trải nghiệm du thuyền vịnh Hạ Long – Lan Hạ kết hợp nghỉ dưỡng khách sạn/resort hướng vịnh sang trọng.");
            t.setDescription("Tham quan hang Sửng Sốt, đảo Ti Tốp, chèo kayak trên vịnh Lan Hạ và nghỉ dưỡng cao cấp bên bờ vịnh.");
            t.setThumbnailUrl("/assets/images/travel-posts/ha-long-guide.jpg");
            t.setGalleryUrls("/assets/images/travel-posts/ha-long-guide.jpg|/assets/images/MienBac/QN.jpg|/assets/images/accommodations/amenities/resort/infinity-pool.jpg");
            t.setDurationLabel("2 ngày 1 đêm");
            t.setDays(2);
            t.setNights(1);
            t.setRequiresAccommodation(true);
            t.setHighlights("Du thuyền Vịnh Hạ Long, hang Sửng Sốt, kayak vịnh Lan Hạ, phố biển Bãi Cháy");
            t.setTransportMode("Limousine Hà Nội – Hạ Long & du thuyền tham quan vịnh");
            t.setOrganizerName("TravelMate Heritage Cruises");
            t.setIncludedServices("Xe đưa đón khứ hồi Hà Nội – Hạ Long, vé vịnh, bữa trưa hải sản trên tàu, HDV.");
            t.setExcludedServices("Chi phí phòng lưu trú lựa chọn theo combo.");
            t.setBaseAdultPrice(new BigDecimal("1950000"));
            t.setBaseChildPrice(new BigDecimal("1350000"));
            t.setDefaultMaxGuests(20);
            t.setCancellationPolicy("Miễn phí hủy trước 72 giờ; hủy muộn hơn áp dụng phí 30%.");
            t.setFreeCancelHoursBefore(72);
            t.setRating(new BigDecimal("4.9"));
            t.setReviewCount(19);
            t.setStatus(TourStatus.ACTIVE);
            t.setFeatured(true);
            Tour saved = tourRepository.save(t);
            itineraryDayRepository.saveAll(List.of(
                    day(saved, 1, "Ngày 1: Hà Nội – Vịnh Hạ Long – Hang Sửng Sốt – Bãi Cháy",
                            "Quảng Ninh", "Cảng Tuần Châu, Hang Sửng Sốt, Đảo Ti Tốp", "Trưa, Tối", "Quảng Ninh",
                            "Khởi hành từ Hà Nội, lên du thuyền tham quan vịnh di sản, chiều nhận phòng bên bờ vịnh."),
                    day(saved, 2, "Ngày 2: Chèo Kayak – Bảo tàng Quảng Ninh – Hà Nội",
                            "Quảng Ninh", "Vịnh Lan Hạ, Chợ hải sản Hạ Long", "Sáng, Trưa", null,
                            "Thư giãn tại khách sạn, dạo biển Bãi Cháy trước khi xe đón về lại Hà Nội.")
            ));
            LocalDate today = LocalDate.now();
            departureRepository.saveAll(List.of(
                    dep(saved, "DEP-HL2N1D-" + compactDate(today.plusDays(4)), today.plusDays(4), 2,
                            "07:30", "Nhà hát Lớn Hà Nội", "1950000", "1350000", 20, 0),
                    dep(saved, "DEP-HL2N1D-" + compactDate(today.plusDays(11)), today.plusDays(11), 2,
                            "07:30", "Nhà hát Lớn Hà Nội", "2100000", "1450000", 20, 0)
            ));
            TourStaySegment seg = staySegmentRepository.save(
                    segment(saved, 1, "Chặng 1: Nghỉ dưỡng 1 đêm tại Hạ Long", "Quảng Ninh", haLong, 0, 1, true,
                            "Nhận phòng ngày 1, trả phòng trưa ngày 2"));
            linkIfApproved(saved, seg, "Legacy Bay Resort Hạ Long", TourAccommodationRole.LUXURY, "8", 1, true, "Resort sát vịnh Hạ Long, ưu đãi combo 8%");
            linkIfApproved(saved, seg, "Hạ Long Marina Hotel", TourAccommodationRole.STANDARD, "5", 2, false, "Trung tâm Bãi Cháy, tiện tham quan");
        }
        assignSampleMetadata("TOUR-HL-2N1D", "RESORT_COMBO",
                haLong != null ? List.of(haLong) : List.of(),
                "07:30", "Nhà hát Lớn Hà Nội", 5);

        if (!tourRepository.existsByTourCodeIgnoreCase("TOUR-SP-3N2D")) {
            Tour t = new Tour();
            t.setTourCode("TOUR-SP-3N2D");
            t.setName("Chạm Mây Tây Bắc Sa Pa 3 Ngày 2 Đêm: Đỉnh Fansipan & Thung Lũng Mường Hoa");
            t.setSlug("cham-may-tay-bac-sa-pa-3n2d");
            t.setTourType(TourType.COMBO_TOUR_STAY);
            t.setDepartureLocation("Hà Nội");
            t.setDestinationSummary("Sa Pa");
            t.setPrimaryDestination(sapa);
            t.setDestinationsText("Sa Pa - Lào Cai");
            t.setShortDescription("Chinh phục Nóc nhà Đông Dương Fansipan, khám phá bản Cát Cát và nghỉ dưỡng giữa thung lũng mây.");
            t.setDescription("Hành trình 3 ngày 2 đêm từ Hà Nội đi Sa Pa bằng xe cabin đôi cao cấp, kết hợp phòng khách sạn hoặc homestay săn mây.");
            t.setThumbnailUrl("/assets/images/travel-posts/fansipan-sapa.jpg");
            t.setGalleryUrls("/assets/images/travel-posts/fansipan-sapa.jpg|/assets/images/MienBac/Sapa.jpg|/assets/images/accommodations/homestay/sapa-valley-homestay/cover.jpg");
            t.setDurationLabel("3 ngày 2 đêm");
            t.setDays(3);
            t.setNights(2);
            t.setRequiresAccommodation(true);
            t.setHighlights("Đỉnh Fansipan 3.143m, bản Cát Cát, Thung lũng Mường Hoa, Cầu Kính Rồng Mây");
            t.setTransportMode("Xe cabin cao cấp Hà Nội – Sa Pa & xe điện tham quan");
            t.setOrganizerName("TravelMate Highland Explorer");
            t.setIncludedServices("Xe cabin khứ hồi, vé cáp treo khứ hồi Fansipan, vé tham quan bản Cát Cát, HDV.");
            t.setExcludedServices("Chi phí lưu trú chọn theo chặng combo.");
            t.setBaseAdultPrice(new BigDecimal("2650000"));
            t.setBaseChildPrice(new BigDecimal("1850000"));
            t.setDefaultMaxGuests(18);
            t.setCancellationPolicy("Miễn phí hủy trước 72 giờ.");
            t.setFreeCancelHoursBefore(72);
            t.setRating(new BigDecimal("4.8"));
            t.setReviewCount(14);
            t.setStatus(TourStatus.ACTIVE);
            t.setFeatured(true);
            Tour saved = tourRepository.save(t);
            itineraryDayRepository.saveAll(List.of(
                    day(saved, 1, "Ngày 1: Hà Nội – Sa Pa – Bản Cát Cát",
                            "Sa Pa", "Bản Cát Cát, Nhà thờ Đá Sa Pa", "Trưa, Tối", "Sa Pa",
                            "Lên đường đến thị trấn sương mù, thăm bản văn hóa người H'Mông và thưởng thức lẩu cá hồi."),
                    day(saved, 2, "Ngày 2: Chinh phục Đỉnh Fansipan – Moana View",
                            "Sa Pa", "Cáp treo Fansipan, Chùa Bích Vân, Moana", "Sáng, Trưa, Tối", "Sa Pa",
                            "Săn mây trên Nóc nhà Đông Dương, ngắm ruộng bậc thang Mường Hoa từ trên cao."),
                    day(saved, 3, "Ngày 3: Chợ Đêm Sa Pa – Hà Nội",
                            "Sa Pa", "Cầu Kính Rồng Mây, Đèo Ô Quy Hồ", "Sáng, Trưa", null,
                            "Ngắm đèo Ô Quy Hồ hùng vĩ trước khi lên xe về Hà Nội.")
            ));
            LocalDate today = LocalDate.now();
            departureRepository.saveAll(List.of(
                    dep(saved, "DEP-SP3N2D-" + compactDate(today.plusDays(6)), today.plusDays(6), 3,
                            "06:30", "162 Trần Quang Khải, Hoàn Kiếm, Hà Nội", "2650000", "1850000", 18, 0),
                    dep(saved, "DEP-SP3N2D-" + compactDate(today.plusDays(13)), today.plusDays(13), 3,
                            "06:30", "162 Trần Quang Khải, Hoàn Kiếm, Hà Nội", "2850000", "1990000", 18, 0)
            ));
            TourStaySegment seg = staySegmentRepository.save(
                    segment(saved, 1, "Chặng 1: Lưu trú 2 đêm tại Sa Pa", "Sa Pa", sapa, 0, 2, true,
                            "Nhận phòng ngày 1, trả phòng trưa ngày 3"));
            linkIfApproved(saved, seg, "Sapa Cloud Valley Hotel", TourAccommodationRole.DELUXE, "5", 1, true, "Tầm nhìn thung lũng săn mây");
            linkIfApproved(saved, seg, "Sapa Valley Homestay", TourAccommodationRole.STANDARD, "0", 2, false, "Homestay ấm cúng gần trung tâm");
        }
        assignSampleMetadata("TOUR-SP-3N2D", "NATURE_CULTURE",
                sapa != null ? List.of(sapa) : List.of(),
                "06:30", "162 Trần Quang Khải, Hoàn Kiếm, Hà Nội", 6);

        if (!tourRepository.existsByTourCodeIgnoreCase("TOUR-DNH-3N2D")) {
            Tour t = new Tour();
            t.setTourCode("TOUR-DNH-3N2D");
            t.setName("Hành Trình Di Sản Miền Trung: Đà Nẵng – Bà Nà Hills – Hội An 3 Ngày 2 Đêm");
            t.setSlug("hanh-trinh-di-san-mien-trung-3n2d");
            t.setTourType(TourType.MULTI_DAY_STAY);
            t.setDepartureLocation("TP. Hồ Chí Minh");
            t.setDestinationSummary("Đà Nẵng – Hội An");
            t.setPrimaryDestination(hoiAn != null ? hoiAn : daNang);
            t.setDestinationsText("Đà Nẵng – Phố cổ Hội An");
            t.setShortDescription("Check-in Cầu Vàng Bà Nà Hills, tắm biển Mỹ Khê và dạo phố cổ Hội An lung linh đèn lồng.");
            t.setDescription("Hành trình 3 ngày 2 đêm nối liền hai điểm đến nổi tiếng miền Trung với 1 đêm resort biển Đà Nẵng và 1 đêm phố cổ Hội An.");
            t.setThumbnailUrl("/assets/images/travel-posts/hoi-an-ancient-town.jpg");
            t.setGalleryUrls("/assets/images/travel-posts/hoi-an-ancient-town.jpg|/assets/images/travel-posts/da-nang-guide.jpg|/assets/images/MienTrung/DN.jpg");
            t.setDurationLabel("3 ngày 2 đêm");
            t.setDays(3);
            t.setNights(2);
            t.setRequiresAccommodation(true);
            t.setHighlights("Cầu Vàng Bà Nà Hills, Biển Mỹ Khê, Ngũ Hành Sơn, Phố cổ Hội An về đêm");
            t.setTransportMode("Xe du lịch đời mới đón tiễn sân bay Đà Nẵng");
            t.setOrganizerName("TravelMate Heritage Central");
            t.setIncludedServices("Xe du lịch suốt tuyến, vé cáp treo Bà Nà Hills, vé tham quan Hội An, HDV bản địa.");
            t.setExcludedServices("Vé máy bay và tiền phòng lựa chọn theo từng chặng.");
            t.setBaseAdultPrice(new BigDecimal("2890000"));
            t.setBaseChildPrice(new BigDecimal("1990000"));
            t.setDefaultMaxGuests(22);
            t.setCancellationPolicy("Miễn phí hủy trước 72 giờ.");
            t.setFreeCancelHoursBefore(72);
            t.setRating(new BigDecimal("4.9"));
            t.setReviewCount(24);
            t.setStatus(TourStatus.ACTIVE);
            t.setFeatured(false);
            Tour saved = tourRepository.save(t);
            itineraryDayRepository.saveAll(List.of(
                    day(saved, 1, "Ngày 1: Đà Nẵng – Bán đảo Sơn Trà – Biển Mỹ Khê",
                            "Đà Nẵng", "Chùa Linh Ứng, Cầu Rồng, Biển Mỹ Khê", "Trưa, Tối", "Đà Nẵng",
                            "Đón tại sân bay Đà Nẵng, dạo bán đảo Sơn Trà, nhận phòng resort sát biển Mỹ Khê."),
                    day(saved, 2, "Ngày 2: Bà Nà Hills Cầu Vàng – Phố Cổ Hội An",
                            "Hội An", "Cầu Vàng, Làng Pháp, Chùa Cầu Hội An", "Sáng, Trưa, Tối", "Hội An",
                            "Tham quan Bà Nà Hills buổi sáng, chiều di chuyển vào Hội An thả đèn hoa đăng sông Hoài."),
                    day(saved, 3, "Ngày 3: Rừng Dừa Bảy Mẫu – Tiễn Sân Bay",
                            "Đà Nẵng", "Rừng dừa Cẩm Thanh, Ngũ Hành Sơn", "Sáng, Trưa", null,
                            "Trải nghiệm thúng chai Rừng dừa Bảy Mẫu và mua sắm đặc sản trước khi ra sân bay.")
            ));
            LocalDate today = LocalDate.now();
            departureRepository.saveAll(List.of(
                    dep(saved, "DEP-DNH3N2D-" + compactDate(today.plusDays(5)), today.plusDays(5), 3,
                            "08:00", "Sân bay Quốc tế Đà Nẵng (DAD)", "2890000", "1990000", 22, 0),
                    dep(saved, "DEP-DNH3N2D-" + compactDate(today.plusDays(12)), today.plusDays(12), 3,
                            "08:00", "Sân bay Quốc tế Đà Nẵng (DAD)", "3090000", "2150000", 22, 0)
            ));
            TourStaySegment seg1 = staySegmentRepository.save(
                    segment(saved, 1, "Chặng 1: Lưu trú 1 đêm tại Đà Nẵng", "Đà Nẵng", daNang, 0, 1, true,
                            "Nhận phòng ngày 1, trả phòng sáng ngày 2"));
            linkIfApproved(saved, seg1, "Furama Resort Đà Nẵng", TourAccommodationRole.LUXURY, "5", 1, true, "Resort biển Mỹ Khê 5 sao");
            linkIfApproved(saved, seg1, "Novotel Đà Nẵng Premier", TourAccommodationRole.STANDARD, "0", 2, false, "View sông Hàn trung tâm");
            TourStaySegment seg2 = staySegmentRepository.save(
                    segment(saved, 2, "Chặng 2: Lưu trú 1 đêm tại Hội An", "Hội An", hoiAn, 1, 1, true,
                            "Nhận phòng ngày 2, trả phòng trưa ngày 3"));
            linkIfApproved(saved, seg2, "La Siesta Hội An Resort & Spa", TourAccommodationRole.DELUXE, "5", 1, true, "Resort boutique gần phố cổ");
            linkIfApproved(saved, seg2, "Hoa Lư Riverside Homestay", TourAccommodationRole.STANDARD, "0", 2, false, "Homestay yên tĩnh ven sông");
        }
        List<TravelDestination> dnhStops = new ArrayList<>();
        if (daNang != null) dnhStops.add(daNang);
        if (hoiAn != null) dnhStops.add(hoiAn);
        assignSampleMetadata("TOUR-DNH-3N2D", "MULTI_STOP_JOURNEY", dnhStops,
                "08:00", "Sân bay Quốc tế Đà Nẵng (DAD)", 6);

        if (!tourRepository.existsByTourCodeIgnoreCase("TOUR-NB-2N1D")) {
            Tour t = new Tour();
            t.setTourCode("TOUR-NB-2N1D");
            t.setName("Di Sản Tràng An – Tam Cốc Ninh Bình 2 Ngày 1 Đêm: Du Ngoạn Sông Xanh");
            t.setSlug("di-san-trang-an-tam-coc-ninh-binh-2n1d");
            t.setTourType(TourType.COMBO_TOUR_STAY);
            t.setDepartureLocation("Hà Nội");
            t.setDestinationSummary("Ninh Bình");
            t.setPrimaryDestination(ninhBinh);
            t.setDestinationsText("Tràng An – Tam Cốc – Hang Múa");
            t.setShortDescription("Ngồi thuyền nan xuôi dòng Ngô Đồng qua Tam Cốc, chinh phục Hang Múa và nghỉ dưỡng giữa thung lũng núi đá vôi.");
            t.setDescription("Chuyến đi thư giãn cuối tuần từ Hà Nội đến vùng đất Cố đô Hoa Lư, hòa mình vào thiên nhiên Tràng An và Tam Cốc.");
            t.setThumbnailUrl("/assets/images/travel-posts/ninh-binh-guide.jpg");
            t.setGalleryUrls("/assets/images/travel-posts/ninh-binh-guide.jpg|/assets/images/MienBac/NB.jpg|/assets/images/accommodations/homestay/tam-coc-garden-homestay/cover.jpg");
            t.setDurationLabel("2 ngày 1 đêm");
            t.setDays(2);
            t.setNights(1);
            t.setRequiresAccommodation(true);
            t.setHighlights("Danh thắng Tràng An, Đỉnh Hang Múa, Cố đô Hoa Lư, Thuyền nan Tam Cốc");
            t.setTransportMode("Xe Limousine Hà Nội – Ninh Bình & xe đạp dạo làng quê");
            t.setOrganizerName("TravelMate Eco Discovery");
            t.setIncludedServices("Xe khứ hồi, vé thuyền Tràng An, vé Hang Múa, đặc sản cơm cháy dê núi.");
            t.setExcludedServices("Chi phí lưu trú tùy chọn tại homestay/villa Ninh Bình.");
            t.setBaseAdultPrice(new BigDecimal("1490000"));
            t.setBaseChildPrice(new BigDecimal("990000"));
            t.setDefaultMaxGuests(16);
            t.setCancellationPolicy("Miễn phí hủy trước 48 giờ.");
            t.setFreeCancelHoursBefore(48);
            t.setRating(new BigDecimal("4.8"));
            t.setReviewCount(16);
            t.setStatus(TourStatus.ACTIVE);
            t.setFeatured(false);
            Tour saved = tourRepository.save(t);
            itineraryDayRepository.saveAll(List.of(
                    day(saved, 1, "Ngày 1: Hà Nội – Cố Đô Hoa Lư – Đỉnh Hang Múa",
                            "Ninh Bình", "Cố đô Hoa Lư, Hang Múa", "Trưa, Tối", "Ninh Bình",
                            "Tham quan đền Vua Đinh – Vua Lê, leo 486 bậc đá Hang Múa ngắm toàn cảnh Tam Cốc."),
                    day(saved, 2, "Ngày 2: Quần Thể Danh Thắng Tràng An – Hà Nội",
                            "Ninh Bình", "Khu du lịch Tràng An, Chùa Bái Đính", "Sáng, Trưa", null,
                            "Ngồi thuyền khám phá hệ thống hang động Tràng An kỳ vĩ trước khi xe đưa về Hà Nội.")
            ));
            LocalDate today = LocalDate.now();
            departureRepository.saveAll(List.of(
                    dep(saved, "DEP-NB2N1D-" + compactDate(today.plusDays(4)), today.plusDays(4), 2,
                            "07:30", "Phố cổ Hà Nội", "1490000", "990000", 16, 0),
                    dep(saved, "DEP-NB2N1D-" + compactDate(today.plusDays(10)), today.plusDays(10), 2,
                            "07:30", "Phố cổ Hà Nội", "1590000", "1090000", 16, 0)
            ));
            TourStaySegment seg = staySegmentRepository.save(
                    segment(saved, 1, "Chặng 1: Lưu trú 1 đêm tại Ninh Bình", "Ninh Bình", ninhBinh, 0, 1, true,
                            "Nhận phòng ngày 1, trả phòng trưa ngày 2"));
            linkIfApproved(saved, seg, "Tam Cốc Garden Homestay", TourAccommodationRole.DELUXE, "5", 1, true, "Homestay sinh thái giữa cánh đồng Tam Cốc");
            linkIfApproved(saved, seg, "Tràng An River Villa", TourAccommodationRole.STANDARD, "5", 2, false, "Villa ven sông yên bình gần Tràng An");
        }
        assignSampleMetadata("TOUR-NB-2N1D", "NATURE_CULTURE",
                ninhBinh != null ? List.of(ninhBinh) : List.of(),
                "07:30", "Phố cổ Hà Nội", 5);
    }

    private void assignSampleMetadata(String tourCode,
                                      String categoryCode,
                                      List<TravelDestination> stops,
                                      String depTime,
                                      String meetingPoint,
                                      int minUpcomingLeadDays) {
        tourRepository.findByTourCodeIgnoreCase(tourCode).ifPresent(tour -> {
            boolean dirty = false;
            if (tourCategoryRepository != null && tour.getCategory() == null) {
                TourCategory cat = tourCategoryRepository.findByCodeIgnoreCase(categoryCode).orElse(null);
                if (cat != null) {
                    tour.setCategory(cat);
                    dirty = true;
                }
            }
            if ((tour.getDestinations() == null || tour.getDestinations().isEmpty()) && !stops.isEmpty()) {
                tour.setDestinations(new ArrayList<>(stops));
                dirty = true;
            }
            if (dirty) {
                tourRepository.save(tour);
            }

            LocalDate today = LocalDate.now();
            List<TourDeparture> existing = departureRepository.findByTour_IdOrderByDepartureDateAsc(tour.getId());
            boolean hasFutureSafeDeparture = existing.stream().anyMatch(d ->
                    d.getStatus() == TourDepartureStatus.OPEN
                            && d.getDepartureDate() != null
                            && !d.getDepartureDate().isBefore(today.plusDays(Math.max(4, minUpcomingLeadDays)))
                            && d.getRemainingSlots() >= 4);
            if (!hasFutureSafeDeparture) {
                LocalDate targetDate = today.plusDays(minUpcomingLeadDays + 2L);
                String depCode = "DEP-" + tourCode.replaceAll("[^A-Za-z0-9]", "") + "-" + compactDate(targetDate);
                boolean codeExists = existing.stream()
                        .anyMatch(d -> depCode.equalsIgnoreCase(d.getDepartureCode()));
                if (!codeExists) {
                    int days = tour.getDays() != null ? tour.getDays() : 1;
                    int cap = tour.getDefaultMaxGuests() != null ? tour.getDefaultMaxGuests() : 16;
                    departureRepository.save(dep(
                            tour,
                            depCode,
                            targetDate,
                            days,
                            depTime,
                            meetingPoint,
                            tour.getBaseAdultPrice().toPlainString(),
                            tour.getBaseChildPrice().toPlainString(),
                            cap,
                            0
                    ));
                }
            }
        });
    }

    private void ensurePaymentSchemaCompatibility() {
        if (jdbcTemplate == null) {
            return;
        }
        try {
            jdbcTemplate.execute("ALTER TABLE payments MODIFY COLUMN booking_id BIGINT NULL");
        } catch (Exception ex) {
            log.debug("[TourDataInitializer] Skipped payments.booking_id nullable alter: {}", ex.getMessage());
        }
    }

    private void seedTourVouchersIfMissing() {
        if (voucherRepository == null) {
            return;
        }
        if (voucherRepository.findByCode("TOUR10").isEmpty()) {
            Voucher v = new Voucher();
            v.setCode("TOUR10");
            v.setName("Ưu đãi Tour Du Lịch TravelMate -10%");
            v.setDescription("Giảm 10% (tối đa 300.000đ) khi đặt Tour du lịch TravelMate.");
            v.setDiscountType(DiscountType.PERCENT);
            v.setDiscountValue(new BigDecimal("10"));
            v.setMaxDiscountAmount(new BigDecimal("300000"));
            v.setMinOrderAmount(new BigDecimal("500000"));
            v.setVoucherScope(VoucherScope.USER_GLOBAL);
            v.setTargetType(VoucherTargetType.TOUR_ONLY);
            v.setCostBearer(VoucherCostBearer.ADMIN);
            v.setStartDate(LocalDate.now().minusDays(1));
            v.setEndDate(LocalDate.now().plusYears(1));
            v.setActive(true);
            voucherRepository.save(v);
        }
        if (voucherRepository.findByCode("COMBO15").isEmpty()) {
            Voucher v = new Voucher();
            v.setCode("COMBO15");
            v.setName("Ưu đãi Combo Tour & Lưu Trú -15%");
            v.setDescription("Giảm 15% (tối đa 500.000đ) cho gói Combo Tour & Khách sạn/Resort TravelMate.");
            v.setDiscountType(DiscountType.PERCENT);
            v.setDiscountValue(new BigDecimal("15"));
            v.setMaxDiscountAmount(new BigDecimal("500000"));
            v.setMinOrderAmount(new BigDecimal("1500000"));
            v.setVoucherScope(VoucherScope.USER_GLOBAL);
            v.setTargetType(VoucherTargetType.TOUR_AND_COMBO);
            v.setCostBearer(VoucherCostBearer.ADMIN);
            v.setStartDate(LocalDate.now().minusDays(1));
            v.setEndDate(LocalDate.now().plusYears(1));
            v.setActive(true);
            voucherRepository.save(v);
        }
    }

    private void seedDalatDayTour() {
        TravelDestination dalat = findDestinationBySlug("da-lat");
        Tour tour = new Tour();
        tour.setTourCode("TOUR-DL-1D-01");
        tour.setName("Tour Đà Lạt Trong Ngày: Săn Mây, Thác Datanla & Đường Hầm Điêu Khắc");
        tour.setSlug("tour-da-lat-trong-ngay-datanla");
        tour.setTourType(TourType.DAY_TOUR);
        tour.setDepartureLocation("Đà Lạt");
        tour.setDestinationSummary("Đà Lạt");
        tour.setPrimaryDestination(dalat);
        tour.setDestinationsText("Đà Lạt");
        tour.setShortDescription("Hành trình trong ngày khám phá điểm nhấn thiên nhiên và kiến trúc đặc sắc tại Đà Lạt, có thể ghép cùng khách đang lưu trú sẵn.");
        tour.setDescription("Phù hợp cho khách du lịch đang nghỉ dưỡng tại khách sạn/homestay ở Đà Lạt muốn đi trọn các điểm nổi bật trong ngày mà không cần đổi chỗ ở.");
        tour.setThumbnailUrl("/assets/images/homestay-o-da-lat.jpg");
        tour.setGalleryUrls("/assets/images/homestay-o-da-lat.jpg|/assets/images/accommodations/lata/cover/room-hero.jpg");
        tour.setDurationLabel("1 ngày");
        tour.setDays(1);
        tour.setNights(0);
        tour.setRequiresAccommodation(false);
        tour.setHighlights("Đồi chè Cầu Đất, Thác Datanla, Đường Hầm Điêu Khắc, Hồ Tuyền Lâm");
        tour.setTransportMode("Xe du lịch 16 chỗ đón trả tận khách sạn trung tâm");
        tour.setOrganizerName("TravelMate Experience");
        tour.setIncludedServices("Xe đưa đón nội thành Đà Lạt, hướng dẫn viên, vé tham quan theo chương trình, bữa trưa cơm lam gà nướng, nước suối.");
        tour.setExcludedServices("Chi phí máng trượt thác Datanla khứ hồi, đồ uống cá nhân, lưu trú qua đêm.");
        tour.setBaseAdultPrice(new BigDecimal("650000"));
        tour.setBaseChildPrice(new BigDecimal("420000"));
        tour.setDefaultMaxGuests(16);
        tour.setCancellationPolicy("Miễn phí hủy trước giờ khởi hành 24 giờ; hủy sát giờ phụ thu 50% giá vé.");
        tour.setFreeCancelHoursBefore(24);
        tour.setRating(new BigDecimal("4.8"));
        tour.setReviewCount(12);
        tour.setStatus(TourStatus.ACTIVE);
        tour.setFeatured(true);

        Tour saved = tourRepository.save(tour);
        itineraryDayRepository.saveAll(List.of(
                day(saved, 1, "Ngày 1: Cầu Đất - Thác Datanla - Đường Hầm Điêu Khắc",
                        "Đà Lạt", "Đồi chè Cầu Đất, Thác Datanla, Hồ Tuyền Lâm, Đường Hầm Điêu Khắc",
                        "Trưa", null,
                        "07:30 đón khách tại trung tâm Đà Lạt hoặc khách sạn thuộc hệ thống TravelMate. Chiều 17:00 đưa khách về lại điểm đón.")
        ));

        LocalDate today = LocalDate.now();
        departureRepository.saveAll(List.of(
                dep(saved, "DEP-DL1D-" + compactDate(today.plusDays(3)), today.plusDays(3), 1,
                        "07:30", "Đón tại các khách sạn trung tâm Đà Lạt", "650000", "420000", 16, 4),
                dep(saved, "DEP-DL1D-" + compactDate(today.plusDays(6)), today.plusDays(6), 1,
                        "07:30", "Đón tại các khách sạn trung tâm Đà Lạt", "720000", "480000", 16, 0),
                dep(saved, "DEP-DL1D-" + compactDate(today.plusDays(12)), today.plusDays(12), 1,
                        "07:30", "Quảng trường Lâm Viên / đón tận khách sạn", "650000", "420000", 12, 10)
        ));
    }

    private void seedDalatThreeDaysStayTour() {
        TravelDestination dalat = findDestinationBySlug("da-lat");
        Tour tour = new Tour();
        tour.setTourCode("TOUR-DL-3N2D");
        tour.setName("Tour Đà Lạt 3 Ngày 2 Đêm: Cao Nguyên Hoa & Nghỉ Dưỡng Trung Tâm");
        tour.setSlug("tour-da-lat-3n2d-nghi-duong");
        tour.setTourType(TourType.MULTI_DAY_STAY);
        tour.setDepartureLocation("TP. Hồ Chí Minh");
        tour.setDestinationSummary("Đà Lạt");
        tour.setPrimaryDestination(dalat);
        tour.setDestinationsText("Đà Lạt");
        tour.setShortDescription("Trọn gói 3N2Đ từ TP.HCM đi Đà Lạt, liên kết trực tiếp quỹ phòng thực tế tại các khách sạn, villa và homestay đối tác ở Đà Lạt.");
        tour.setDescription("Lịch trình cân đối giữa trải nghiệm Langbiang, Hồ Xuân Hương, vườn hoa và thời gian thư giãn tại cơ sở lưu trú chuẩn TravelMate.");
        tour.setThumbnailUrl("/assets/images/homestay-o-da-lat.jpg");
        tour.setGalleryUrls("/assets/images/homestay-o-da-lat.jpg|/assets/images/accommodations/amenities/villa/panoramic-view.jpg");
        tour.setDurationLabel("3 ngày 2 đêm");
        tour.setDays(3);
        tour.setNights(2);
        tour.setRequiresAccommodation(true);
        tour.setHighlights("Đỉnh Langbiang, Chợ đêm Đà Lạt, Vườn ánh sáng Lumiere, Thung lũng Tình Yêu");
        tour.setTransportMode("Xe giường nằm Limousine khứ hồi + xe tham quan tại Đà Lạt");
        tour.setOrganizerName("TravelMate Experience");
        tour.setIncludedServices("Xe vận chuyển khứ hồi, hướng dẫn viên, vé vào cổng các điểm tham quan, 02 bữa sáng & 03 bữa chính.");
        tour.setExcludedServices("Chi phí phòng lưu trú tính theo hạng phòng khách chọn từ danh sách liên kết, chi phí cá nhân.");
        tour.setBaseAdultPrice(new BigDecimal("2150000"));
        tour.setBaseChildPrice(new BigDecimal("1450000"));
        tour.setDefaultMaxGuests(24);
        tour.setCancellationPolicy("Miễn phí hủy trước ngày khởi hành 72 giờ; hủy trong 24-72 giờ thu 30% giá trị đơn.");
        tour.setFreeCancelHoursBefore(72);
        tour.setRating(new BigDecimal("4.9"));
        tour.setReviewCount(19);
        tour.setStatus(TourStatus.ACTIVE);
        tour.setFeatured(true);

        Tour saved = tourRepository.save(tour);
        itineraryDayRepository.saveAll(List.of(
                day(saved, 1, "Ngày 1: TP.HCM - Đà Lạt - Check-in Lưu Trú - Chợ Đêm",
                        "Đà Lạt", "Quảng trường Lâm Viên, Hồ Xuân Hương, Chợ đêm Đà Lạt",
                        "Trưa, Tối", "Đà Lạt",
                        "Khởi hành buổi sáng lên cao nguyên Lâm Viên, nhận phòng tại khách sạn liên kết ở Đà Lạt và khám phá ẩm thực chợ đêm."),
                day(saved, 2, "Ngày 2: Săn Mây Cầu Đất - Đỉnh Langbiang - Giao Lưu Cồng Chiêng",
                        "Đà Lạt", "Đồi chè Cầu Đất, Khu du lịch Langbiang, Làng hoa Vạn Thành",
                        "Sáng, Trưa, Tối", "Đà Lạt",
                        "Trải nghiệm thiên nhiên cao nguyên trọn ngày, tối tự do nghỉ dưỡng tại khách sạn ở Đà Lạt."),
                day(saved, 3, "Ngày 3: Trả Phòng - Thiền Viện Trúc Lâm - Về TP.HCM",
                        "Đà Lạt", "Thiền viện Trúc Lâm, Hồ Tuyền Lâm, Mua sắm đặc sản",
                        "Sáng, Trưa", null,
                        "Trả phòng khách sạn buổi sáng, viếng Thiền viện Trúc Lâm rồi khởi hành về lại TP. Hồ Chí Minh.")
        ));

        LocalDate today = LocalDate.now();
        departureRepository.saveAll(List.of(
                dep(saved, "DEP-DL3N2D-" + compactDate(today.plusDays(7)), today.plusDays(7), 3,
                        "06:00", "234 Phạm Ngũ Lão, Quận 1, TP.HCM", "2150000", "1450000", 24, 6),
                dep(saved, "DEP-DL3N2D-" + compactDate(today.plusDays(14)), today.plusDays(14), 3,
                        "06:00", "234 Phạm Ngũ Lão, Quận 1, TP.HCM", "2390000", "1600000", 20, 2),
                dep(saved, "DEP-DL3N2D-" + compactDate(today.plusDays(21)), today.plusDays(21), 3,
                        "06:00", "Bến xe Miền Tây / Quận 1, TP.HCM", "2150000", "1450000", 24, 0)
        ));
    }

    private void seedDalatNhaTrangMultiStopTour() {
        TravelDestination dalat = findDestinationBySlug("da-lat");
        Tour tour = new Tour();
        tour.setTourCode("TOUR-DLNT-4N3D");
        tour.setName("Hành Trình Hoa & Biển: Đà Lạt – Nha Trang 4 Ngày 3 Đêm");
        tour.setSlug("hanh-trinh-hoa-va-bien-da-lat-nha-trang-4n3d");
        tour.setTourType(TourType.MULTI_DAY_STAY);
        tour.setDepartureLocation("TP. Hồ Chí Minh");
        tour.setDestinationSummary("Đà Lạt - Nha Trang");
        tour.setPrimaryDestination(dalat);
        tour.setDestinationsText("Đà Lạt, Nha Trang");
        tour.setShortDescription("Tour liên tuyến 2 điểm đến nổi bật: 2 đêm nghỉ tại Đà Lạt mát lành và 1 đêm nghỉ dưỡng resort/khách sạn ven biển Nha Trang.");
        tour.setDescription("Thiết kế theo mô hình nhiều chặng lưu trú: Ngày 1-3 lưu trú Đà Lạt (2 đêm), Ngày 3-4 di chuyển qua đèo Khánh Lê lưu trú tại Nha Trang (1 đêm).");
        tour.setThumbnailUrl("/assets/images/MienTrung/NhaTrang.jpg");
        tour.setGalleryUrls("/assets/images/homestay-o-da-lat.jpg|/assets/images/MienTrung/NhaTrang.jpg|/assets/images/accommodations/amenities/resort/private-beach.jpg");
        tour.setDurationLabel("4 ngày 3 đêm");
        tour.setDays(4);
        tour.setNights(3);
        tour.setRequiresAccommodation(true);
        tour.setHighlights("Đà Lạt ngàn hoa, Đèo Khánh Lê, Tháp Bà Ponagar, Vịnh Nha Trang");
        tour.setTransportMode("Xe du lịch Universe 29 chỗ suốt tuyến");
        tour.setOrganizerName("TravelMate Experience");
        tour.setIncludedServices("Xe du lịch máy lạnh suốt tuyến, hướng dẫn viên, vé tham quan, 04 bữa ăn chính.");
        tour.setExcludedServices("Chi phí phòng tại chặng Đà Lạt & chặng Nha Trang theo hạng phòng khách chọn, dịch vụ lặn biển.");
        tour.setBaseAdultPrice(new BigDecimal("3290000"));
        tour.setBaseChildPrice(new BigDecimal("2190000"));
        tour.setDefaultMaxGuests(25);
        tour.setCancellationPolicy("Miễn phí hủy trước 5 ngày (120 giờ); hủy trước 48-120 giờ tính 30% phí.");
        tour.setFreeCancelHoursBefore(120);
        tour.setRating(new BigDecimal("4.9"));
        tour.setReviewCount(8);
        tour.setStatus(TourStatus.ACTIVE);
        tour.setFeatured(true);

        Tour saved = tourRepository.save(tour);
        itineraryDayRepository.saveAll(List.of(
                day(saved, 1, "Ngày 1: TP.HCM - Đà Lạt - Check-in Chặng 1",
                        "Đà Lạt", "Thác Datanla, Quảng trường Lâm Viên", "Trưa, Tối", "Đà Lạt",
                        "Khởi hành đến Đà Lạt, nhận phòng chặng 1 tại Đà Lạt và tham quan thành phố về đêm."),
                day(saved, 2, "Ngày 2: Khám Phá Đà Lạt - Làng Hoa & Cao Nguyên",
                        "Đà Lạt", "Đỉnh Langbiang, Vườn hoa Thành Phố, Crazy House", "Sáng, Trưa", "Đà Lạt",
                        "Tham quan trọn ngày tại Đà Lạt, tiếp tục nghỉ đêm thứ 2 tại Đà Lạt."),
                day(saved, 3, "Ngày 3: Trả Phòng Đà Lạt - Đèo Khánh Lê - Check-in Nha Trang",
                        "Nha Trang", "Đèo Khánh Lê, Tháp Bà Ponagar, Bãi biển Trần Phú", "Sáng, Trưa, Tối", "Nha Trang",
                        "Sáng check-out khách sạn Đà Lạt, di chuyển xuống phố biển Nha Trang nhận phòng chặng 2."),
                day(saved, 4, "Ngày 4: Du Ngoạn Vịnh Nha Trang - Trả Phòng - Kết Thúc",
                        "Nha Trang", "Hòn Mun / Vịnh Nha Trang, Chợ Đầm", "Sáng, Trưa", null,
                        "Tham quan vịnh biển Nha Trang, trả phòng trước 12:00 và kết thúc hành trình.")
        ));

        LocalDate today = LocalDate.now();
        departureRepository.saveAll(List.of(
                dep(saved, "DEP-DLNT-" + compactDate(today.plusDays(10)), today.plusDays(10), 4,
                        "05:30", "Nhà Văn Hóa Thanh Niên, Quận 1, TP.HCM", "3290000", "2190000", 25, 5),
                dep(saved, "DEP-DLNT-" + compactDate(today.plusDays(18)), today.plusDays(18), 4,
                        "05:30", "Nhà Văn Hóa Thanh Niên, Quận 1, TP.HCM", "3550000", "2350000", 20, 0)
        ));
    }

    private void seedPhuQuocComboTour() {
        TravelDestination pq = findDestinationBySlug("phu-quoc");
        Tour tour = new Tour();
        tour.setTourCode("TOUR-PQ-3N2D-COMBO");
        tour.setName("Kỳ Nghỉ Đảo Ngọc Phú Quốc 3 Ngày 2 Đêm: Cano 4 Đảo & Bãi Kem");
        tour.setSlug("combo-tour-resort-phu-quoc-3n2d");
        tour.setTourType(TourType.COMBO_TOUR_STAY);
        tour.setDepartureLocation("TP. Hồ Chí Minh");
        tour.setDestinationSummary("Phú Quốc");
        tour.setPrimaryDestination(pq);
        tour.setDestinationsText("Phú Quốc");
        tour.setShortDescription("Gói combo trọn vẹn tour đảo ngọc Phú Quốc kết hợp đặt phòng resort/villa trên hệ thống TravelMate chỉ trong 1 lần thanh toán.");
        tour.setDescription("Khách tự do lựa chọn cơ sở lưu trú và hạng phòng phù hợp trong danh sách resort/villa đối tác tại Phú Quốc.");
        tour.setThumbnailUrl("/assets/images/travel-posts/phu-quoc-guide.jpg");
        tour.setGalleryUrls("/assets/images/travel-posts/phu-quoc-guide.jpg|/assets/images/travel-posts/phu-quoc-3-days.jpg|/assets/images/accommodations/villa/sunset-beach-villa-phu-quoc/cover.jpg");
        tour.setDurationLabel("3 ngày 2 đêm");
        tour.setDays(3);
        tour.setNights(2);
        tour.setRequiresAccommodation(true);
        tour.setHighlights("Tour cano 4 đảo An Thới, Cầu Hôn Sunset Town, Grand World");
        tour.setTransportMode("Đón tiễn sân bay Phú Quốc + cano cao tốc 4 đảo");
        tour.setOrganizerName("TravelMate Island Partner");
        tour.setIncludedServices("Xe đón tiễn sân bay, cano tham quan 4 đảo, bữa trưa hải sản trên đảo, chụp ảnh flycam.");
        tour.setExcludedServices("Vé máy bay khứ hồi, tiền phòng chọn theo combo lưu trú.");
        tour.setBaseAdultPrice(new BigDecimal("1850000"));
        tour.setBaseChildPrice(new BigDecimal("1150000"));
        tour.setDefaultMaxGuests(18);
        tour.setCancellationPolicy("Miễn phí hủy trước 96 giờ; hủy trễ hơn giữ 30% giá trị combo.");
        tour.setFreeCancelHoursBefore(96);
        tour.setRating(new BigDecimal("4.7"));
        tour.setReviewCount(15);
        tour.setStatus(TourStatus.ACTIVE);
        tour.setFeatured(false);

        Tour saved = tourRepository.save(tour);
        itineraryDayRepository.saveAll(List.of(
                day(saved, 1, "Ngày 1: Đến Phú Quốc - Check-in Resort - Sunset Town",
                        "Phú Quốc", "Thị trấn Hoàng Hôn, Cầu Hôn", "Tối", "Phú Quốc",
                        "Đón khách tại sân bay Phú Quốc về nhận phòng resort, chiều ngắm hoàng hôn tại Sunset Town."),
                day(saved, 2, "Ngày 2: Tour Cano 4 Đảo Nam Phú Quốc - Lặn Ngắm San Hô",
                        "Phú Quốc", "Hòn Móng Tay, Hòn Gầm Ghì, Hòn Mây Rút", "Sáng, Trưa", "Phú Quốc",
                        "Khởi hành cảng An Thới khám phá 4 đảo đẹp nhất phía Nam đảo ngọc."),
                day(saved, 3, "Ngày 3: Grand World - Trả Phòng - Tiễn Sân Bay",
                        "Phú Quốc", "Grand World, Làng chài Hàm Ninh", "Sáng", null,
                        "Thư giãn tại resort, làm thủ tục trả phòng và xe tiễn khách ra sân bay Phú Quốc.")
        ));

        LocalDate today = LocalDate.now();
        departureRepository.saveAll(List.of(
                dep(saved, "DEP-PQ3N2D-" + compactDate(today.plusDays(5)), today.plusDays(5), 3,
                        "09:00", "Sân bay Quốc tế Phú Quốc (PQC)", "1850000", "1150000", 18, 2),
                dep(saved, "DEP-PQ3N2D-" + compactDate(today.plusDays(15)), today.plusDays(15), 3,
                        "09:00", "Sân bay Quốc tế Phú Quốc (PQC)", "2050000", "1290000", 18, 0)
        ));
    }

    private void seedStaySegmentsAndAccommodationLinks() {
        TravelDestination dalat = findDestinationBySlug("da-lat");
        TravelDestination nhaTrang = findDestinationBySlug("nha-trang");
        TravelDestination phuQuoc = findDestinationBySlug("phu-quoc");

        // 1. Tour Đà Lạt trong ngày: gợi ý lưu trú kết hợp
        tourRepository.findByTourCodeIgnoreCase("TOUR-DL-1D-01").ifPresent(tour -> {
            if (linkRepository.findByTour_IdOrderByDisplayOrderAscIdAsc(tour.getId()).isEmpty()) {
                linkIfApproved(tour, null, "LATA Hotel & Apartments", TourAccommodationRole.DAY_USE_SUGGESTION, "0", 1, true, "Đón trả tận sảnh khách sạn");
                linkIfApproved(tour, null, "Mộc Nhiên Garden Homestay Đà Lạt", TourAccommodationRole.DAY_USE_SUGGESTION, "0", 2, false, "Phù hợp nhóm bạn & gia đình");
            }
        });

        // 2. Tour Đà Lạt 3N2Đ: 1 chặng 2 đêm tại Đà Lạt
        tourRepository.findByTourCodeIgnoreCase("TOUR-DL-3N2D").ifPresent(tour -> {
            TourStaySegment seg = staySegmentRepository.findByTour_IdOrderBySegmentOrderAsc(tour.getId())
                    .stream().findFirst().orElseGet(() -> staySegmentRepository.save(
                            segment(tour, 1, "Chặng 1: Lưu trú 2 đêm tại Đà Lạt", "Đà Lạt", dalat, 0, 2, true,
                                    "Nhận phòng ngày 1, trả phòng sáng ngày 3")));
            if (linkRepository.findByTour_IdOrderByDisplayOrderAscIdAsc(tour.getId()).isEmpty()) {
                linkIfApproved(tour, seg, "LATA Hotel & Apartments", TourAccommodationRole.STANDARD, "5", 1, true, "Gần chợ đêm Đà Lạt, ưu đãi combo 5%");
                linkIfApproved(tour, seg, "Tulip Hotel 2 Dalat", TourAccommodationRole.STANDARD, "0", 2, false, "Khách sạn trung tâm tiện di chuyển");
                linkIfApproved(tour, seg, "Pine Hill Villa Đà Lạt", TourAccommodationRole.LUXURY, "8", 3, true, "Villa nguyên căn đồi thông, ưu đãi combo 8%");
                linkIfApproved(tour, seg, "Mộc Nhiên Garden Homestay Đà Lạt", TourAccommodationRole.DELUXE, "5", 4, false, "Không gian sân vườn ấm cúng");
            }
        });

        // 3. Tour liên tuyến Đà Lạt - Nha Trang 4N3Đ: Chặng 1 (2 đêm Đà Lạt) + Chặng 2 (1 đêm Nha Trang)
        tourRepository.findByTourCodeIgnoreCase("TOUR-DLNT-4N3D").ifPresent(tour -> {
            List<TourStaySegment> existing = staySegmentRepository.findByTour_IdOrderBySegmentOrderAsc(tour.getId());
            TourStaySegment seg1;
            TourStaySegment seg2;
            if (existing.size() < 2) {
                if (!existing.isEmpty()) {
                    staySegmentRepository.deleteAllInBatch(existing);
                }
                seg1 = staySegmentRepository.save(segment(tour, 1, "Chặng 1: 2 đêm nghỉ tại Đà Lạt", "Đà Lạt", dalat, 0, 2, true,
                        "Check-in ngày 1, check-out sáng ngày 3 để di chuyển Nha Trang"));
                seg2 = staySegmentRepository.save(segment(tour, 2, "Chặng 2: 1 đêm nghỉ tại Nha Trang", "Nha Trang", nhaTrang, 2, 1, true,
                        "Check-in ngày 3 tại Nha Trang, check-out ngày 4"));
            } else {
                seg1 = existing.get(0);
                seg2 = existing.get(1);
            }
            if (linkRepository.findByTour_IdOrderByDisplayOrderAscIdAsc(tour.getId()).isEmpty()) {
                linkIfApproved(tour, seg1, "LATA Hotel & Apartments", TourAccommodationRole.STANDARD, "5", 1, true, "Chặng Đà Lạt tiêu chuẩn");
                linkIfApproved(tour, seg1, "Tulip Hotel 2 Dalat", TourAccommodationRole.STANDARD, "0", 2, false, "Chặng Đà Lạt trung tâm");
                linkIfApproved(tour, seg1, "TravelMate Grand Hotel", TourAccommodationRole.DELUXE, "5", 3, false, "Chặng Đà Lạt cao cấp");
                linkIfApproved(tour, seg2, "Vinpearl Resort & Spa Nha Trang", TourAccommodationRole.LUXURY, "10", 4, true, "Nghỉ dưỡng resort biển Nha Trang, ưu đãi 10%");
                linkIfApproved(tour, seg2, "InterContinental Nha Trang", TourAccommodationRole.DELUXE, "5", 5, false, "Khách sạn 5 sao mặt biển Trần Phú");
                linkIfApproved(tour, seg2, "The Anam Villa Nha Trang", TourAccommodationRole.LUXURY, "8", 6, false, "Villa riêng tư ven biển Nha Trang");
            }
        });

        // 4. Combo Phú Quốc 3N2Đ
        tourRepository.findByTourCodeIgnoreCase("TOUR-PQ-3N2D-COMBO").ifPresent(tour -> {
            TourStaySegment seg = staySegmentRepository.findByTour_IdOrderBySegmentOrderAsc(tour.getId())
                    .stream().findFirst().orElseGet(() -> staySegmentRepository.save(
                            segment(tour, 1, "Chặng 1: 2 đêm nghỉ dưỡng Phú Quốc", "Phú Quốc", phuQuoc, 0, 2, true,
                                    "Nghỉ dưỡng trọn gói theo lịch bay/cano")));
            if (linkRepository.findByTour_IdOrderByDisplayOrderAscIdAsc(tour.getId()).isEmpty()) {
                linkIfApproved(tour, seg, "Sunset Pearl Resort Phú Quốc", TourAccommodationRole.LUXURY, "10", 1, true, "Resort biển Phú Quốc giảm 10% khi đi kèm combo");
                linkIfApproved(tour, seg, "Sunset Beach Villa Phú Quốc", TourAccommodationRole.LUXURY, "8", 2, false, "Villa sát biển cho gia đình & nhóm bạn");
            }
        });
    }

    private TourStaySegment segment(Tour tour, int order, String title, String city,
                                    TravelDestination dest, int offsetDays, int nights,
                                    boolean requiredStay, String note) {
        TourStaySegment s = new TourStaySegment();
        s.setTour(tour);
        s.setSegmentOrder(order);
        s.setTitle(title);
        s.setDestinationCity(city);
        s.setDestination(dest);
        s.setCheckInOffsetDays(offsetDays);
        s.setNights(nights);
        s.setRequiredStay(requiredStay);
        s.setNote(note);
        return s;
    }

    private void linkIfApproved(Tour tour,
                                TourStaySegment seg,
                                String accommodationName,
                                TourAccommodationRole role,
                                String comboDiscountPercent,
                                int order,
                                boolean recommended,
                                String note) {
        accommodationRepository.findFirstByNameIgnoreCase(accommodationName).ifPresent(acc -> {
            if (acc.getApprovalStatus() != ApprovalStatus.APPROVED) {
                return;
            }
            boolean exists = seg != null
                    ? linkRepository.existsByTour_IdAndSegment_IdAndAccommodation_Id(tour.getId(), seg.getId(), acc.getId())
                    : linkRepository.existsByTour_IdAndSegmentIsNullAndAccommodation_Id(tour.getId(), acc.getId());
            if (exists) {
                return;
            }
            TourAccommodationLink link = new TourAccommodationLink();
            link.setTour(tour);
            link.setSegment(seg);
            link.setAccommodation(acc);
            link.setPackageRole(role);
            link.setComboDiscountPercent(new BigDecimal(comboDiscountPercent));
            link.setDisplayOrder(order);
            link.setRecommended(recommended);
            link.setActive(true);
            link.setSpecialNote(note);
            linkRepository.save(link);
        });
    }

    private TravelDestination findDestinationBySlug(String slug) {
        Optional<TravelDestination> opt = destinationRepository.findBySlug(slug);
        return opt.orElse(null);
    }

    private TourItineraryDay day(Tour tour,
                                 int dayNumber,
                                 String title,
                                 String destCity,
                                 String attractions,
                                 String meals,
                                 String stayCity,
                                 String description) {
        TourItineraryDay d = new TourItineraryDay();
        d.setTour(tour);
        d.setDayNumber(dayNumber);
        d.setTitle(title);
        d.setDestinationCity(destCity);
        d.setAttractions(attractions);
        d.setMeals(meals);
        d.setStayCity(stayCity);
        d.setDescription(description);
        return d;
    }

    private TourDeparture dep(Tour tour,
                              String code,
                              LocalDate departureDate,
                              int days,
                              String time,
                              String meetingPoint,
                              String adultPrice,
                              String childPrice,
                              int maxCap,
                              int bookedGuests) {
        TourDeparture dep = new TourDeparture();
        dep.setTour(tour);
        dep.setDepartureCode(code);
        dep.setDepartureDate(departureDate);
        dep.setReturnDate(departureDate.plusDays(Math.max(0, days - 1)));
        dep.setDepartureTime(time);
        dep.setMeetingPoint(meetingPoint);
        dep.setAdultPrice(new BigDecimal(adultPrice));
        dep.setChildPrice(new BigDecimal(childPrice));
        dep.setMaxCapacity(maxCap);
        dep.setBookedGuests(bookedGuests);
        dep.syncStatusFromCapacity();
        return dep;
    }

    private String compactDate(LocalDate d) {
        return String.format("%04d%02d%02d", d.getYear(), d.getMonthValue(), d.getDayOfMonth());
    }
}
