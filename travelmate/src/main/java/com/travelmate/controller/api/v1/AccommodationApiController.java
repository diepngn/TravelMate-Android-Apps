package com.travelmate.controller.api.v1;

import com.travelmate.dto.RoomAvailabilityDto;
import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.TravelDtos.AccommodationDetailDto;
import com.travelmate.dto.api.TravelDtos.AccommodationSummaryDto;
import com.travelmate.dto.api.TravelDtos.AmenityDto;
import com.travelmate.dto.api.TravelDtos.GalleryImageDto;
import com.travelmate.dto.api.TravelDtos.ReviewDto;
import com.travelmate.dto.api.TravelDtos.RoomDto;
import com.travelmate.dto.api.TravelDtos.RoomImageDto;
import com.travelmate.dto.api.TravelDtos.TravelPostDto;
import com.travelmate.dto.api.TourLinkDtos.RecommendedTourSuggestionDto;
import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Room;
import com.travelmate.entity.RoomChildAgeRule;
import com.travelmate.entity.RoomImage;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.service.AccommodationService;
import com.travelmate.service.AvailabilityService;
import com.travelmate.service.ReviewService;
import com.travelmate.service.RoomImageService;
import com.travelmate.service.TourLinkService;
import com.travelmate.service.TravelPostService;
import com.travelmate.service.pricing.PricingDtos.RoomChildPolicyDto;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/accommodations")
public class AccommodationApiController {

    private static final int MAX_ROOM_IMAGES = 3;
    private static final int DETAIL_GALLERY_SIZE = 5;
    private static final String LATA_HOTEL_NAME = "LATA Hotel & Apartments";
    private static final List<GalleryImageDto> LATA_GALLERY = List.of(
            new GalleryImageDto("/assets/images/accommodations/lata/cover/room-hero.jpg", "LATA Hotel & Apartments - phòng ngủ"),
            new GalleryImageDto("/assets/images/accommodations/lata/shared/main-lounge.jpg", "LATA Hotel & Apartments - khu lounge"),
            new GalleryImageDto("/assets/images/accommodations/lata/shared/dining-area.jpg", "LATA Hotel & Apartments - khu ăn uống"),
            new GalleryImageDto("/assets/images/accommodations/lata/shared/open-kitchen.jpg", "LATA Hotel & Apartments - bếp chung"),
            new GalleryImageDto("/assets/images/accommodations/lata/rooms/standard-king/interior.jpg", "LATA Hotel & Apartments - phòng Standard King")
    );
    private static final Map<PropertyType, List<String>> FALLBACK_GALLERY = Map.of(
            PropertyType.HOTEL, List.of(
                    "/assets/images/accommodations/catalog/hotel-exterior.jpg",
                    "/assets/images/accommodations/amenities/hotel/lobby.jpg",
                    "/assets/images/accommodations/amenities/hotel/bedroom.jpg",
                    "/assets/images/accommodations/amenities/hotel/pool.jpg",
                    "/assets/images/accommodations/amenities/hotel/restaurant.jpg"),
            PropertyType.VILLA, List.of(
                    "/assets/images/accommodations/catalog/villa-exterior.jpg",
                    "/assets/images/accommodations/amenities/villa/bedroom.jpg",
                    "/assets/images/accommodations/amenities/villa/private-pool.jpg",
                    "/assets/images/accommodations/amenities/villa/kitchen.jpg",
                    "/assets/images/accommodations/amenities/villa/panoramic-view.jpg"),
            PropertyType.HOMESTAY, List.of(
                    "/assets/images/accommodations/catalog/homestay-exterior.jpg",
                    "/assets/images/accommodations/amenities/homestay/bedroom.jpg",
                    "/assets/images/accommodations/amenities/homestay/garden.jpg",
                    "/assets/images/accommodations/amenities/homestay/shared-kitchen.jpg",
                    "/assets/images/accommodations/amenities/homestay/breakfast.jpg"),
            PropertyType.RESORT, List.of(
                    "/assets/images/accommodations/catalog/resort-exterior.jpg",
                    "/assets/images/accommodations/catalog/resort-room.jpg",
                    "/assets/images/accommodations/amenities/resort/private-beach.jpg",
                    "/assets/images/accommodations/amenities/resort/infinity-pool.jpg",
                    "/assets/images/accommodations/amenities/resort/spa.jpg")
    );

    private final AccommodationService accommodationService;
    private final AvailabilityService availabilityService;
    private final RoomImageService roomImageService;
    private final ReviewService reviewService;
    private final TravelPostService travelPostService;
    private final TourLinkService tourLinkService;

    public AccommodationApiController(AccommodationService accommodationService,
                                      AvailabilityService availabilityService,
                                      RoomImageService roomImageService,
                                      ReviewService reviewService,
                                      TravelPostService travelPostService,
                                      TourLinkService tourLinkService) {
        this.accommodationService = accommodationService;
        this.availabilityService = availabilityService;
        this.roomImageService = roomImageService;
        this.reviewService = reviewService;
        this.travelPostService = travelPostService;
        this.tourLinkService = tourLinkService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<AccommodationSummaryDto>>> search(
            @RequestParam(required = false) String type,
            @RequestParam(required = false, defaultValue = "") String keyword,
            @RequestParam(required = false) Integer adults,
            @RequestParam(required = false) Integer children,
            @RequestParam(required = false) Integer rooms) {
        List<Accommodation> results;
        if (type != null && !type.isBlank() && !"ALL".equalsIgnoreCase(type)) {
            PropertyType propertyType;
            try {
                propertyType = PropertyType.valueOf(type.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Loại lưu trú không hợp lệ: " + type);
            }
            results = accommodationService.searchByType(propertyType, keyword);
        } else {
            results = accommodationService.searchHotels(keyword);
        }

        if (adults != null || children != null || rooms != null) {
            int reqAdults = adults != null ? Math.max(1, adults) : 2;
            int reqChildren = children != null ? Math.max(0, children) : 0;
            int reqRooms = rooms != null ? Math.max(1, rooms) : 1;
            results = results.stream()
                    .filter(acc -> accommodationService.canAccommodationServeGuests(acc, reqAdults, reqChildren, reqRooms))
                    .toList();
        }

        List<AccommodationSummaryDto> dtos = results.stream()
                .map(acc -> AccommodationSummaryDto.from(acc, buildCardImages(acc)))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(dtos));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AccommodationDetailDto>> detail(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut) {
        Optional<Accommodation> optAcc = accommodationService.getById(id);
        if (optAcc.isEmpty() || optAcc.get().getApprovalStatus() != ApprovalStatus.APPROVED) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.fail("Không tìm thấy nơi lưu trú."));
        }

        Accommodation acc = optAcc.get();
        List<Room> galleryRooms = accommodationService.getAllApprovedRooms(acc);
        List<Room> rooms = galleryRooms;
        Map<Long, List<RoomImage>> roomImagesMap = roomImageService.getImagesForRooms(galleryRooms);
        List<GalleryImageDto> galleryImages = buildDetailGallery(acc, galleryRooms, roomImagesMap);

        LocalDate effectiveCheckIn = checkIn != null ? checkIn : LocalDate.now().plusDays(1);
        LocalDate effectiveCheckOut = (checkOut != null && checkOut.isAfter(effectiveCheckIn))
                ? checkOut
                : effectiveCheckIn.plusDays(1);

        Map<Long, Integer> availableByRoomId = availabilityService
                .checkAvailabilityForAccommodation(acc, effectiveCheckIn, effectiveCheckOut)
                .stream()
                .collect(Collectors.toMap(
                        RoomAvailabilityDto::getRoomId,
                        RoomAvailabilityDto::getAvailableQuantity,
                        (a, b) -> a
                ));

        Map<Long, List<RoomChildAgeRule>> rulesMap = accommodationService.getRoomChildAgeRulesMap(rooms);
        List<RoomDto> roomDtos = rooms.stream().map(room -> {
            List<AmenityDto> amenities = room.getAmenities() != null
                    ? room.getAmenities().stream().map(AmenityDto::from).toList()
                    : List.of();
            List<RoomImageDto> images = roomImagesMap.getOrDefault(room.getId(), List.of()).stream()
                    .limit(MAX_ROOM_IMAGES)
                    .map(RoomImageDto::from)
                    .toList();
            int fallbackQty = Math.max(0, room.getAvailableQuantity() != null ? room.getAvailableQuantity() : 0);
            Integer availInRange = Math.max(0, availableByRoomId.getOrDefault(room.getId(), fallbackQty));
            List<RoomChildAgeRule> rules = rulesMap.getOrDefault(room.getId(), List.of());
            return new RoomDto(
                    room.getId(),
                    room.getRoomCode(),
                    room.getRoomName(),
                    room.getBedType(),
                    room.getCapacity(),
                    room.getPricePerNight(),
                    room.getAvailableQuantity(),
                    availInRange,
                    Boolean.TRUE.equals(room.getAvailableForBooking()),
                    room.getImageUrl(),
                    room.getDescription(),
                    room.getRoomCategory() != null ? room.getRoomCategory().name() : null,
                    amenities,
                    images,
                    RoomChildPolicyDto.from(room, rules)
            );
        }).toList();

        List<ReviewDto> reviewDtos = reviewService.getReviewsByAccommodation(acc).stream()
                .map(ReviewDto::from)
                .toList();

        List<TravelPostDto> travelSuggestions = travelPostService.getTopVisibleByDestination(acc.getCity())
                .stream().map(TravelPostDto::from).toList();

        AccommodationDetailDto detailDto = new AccommodationDetailDto(
                AccommodationSummaryDto.from(acc, buildCardImages(acc)),
                galleryImages,
                roomDtos,
                reviewDtos,
                travelSuggestions
        );
        return ResponseEntity.ok(ApiResponse.ok(detailDto));
    }

    @GetMapping("/{id}/recommended-tours")
    public ResponseEntity<ApiResponse<List<RecommendedTourSuggestionDto>>> recommendedTours(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut) {
        return ResponseEntity.ok(ApiResponse.ok(
                tourLinkService.getRecommendedToursForAccommodation(id, checkIn, checkOut)));
    }

    private List<String> buildCardImages(Accommodation acc) {
        Set<String> urls = new LinkedHashSet<>();
        List<Room> approvedRooms = accommodationService.getAllApprovedRooms(acc);
        Map<Long, List<RoomImage>> roomImagesMap = roomImageService.getImagesForRooms(approvedRooms);
        for (Room room : approvedRooms) {
            for (RoomImage img : roomImagesMap.getOrDefault(room.getId(), List.of())) {
                if (img.getImageUrl() != null && !img.getImageUrl().isBlank()) {
                    urls.add(img.getImageUrl().trim());
                }
                if (urls.size() >= MAX_ROOM_IMAGES) return List.copyOf(urls);
            }
        }
        if (acc.getThumbnailUrl() != null && !acc.getThumbnailUrl().isBlank()) {
            urls.add(acc.getThumbnailUrl().trim());
        }
        PropertyType type = acc.getPropertyType() != null ? acc.getPropertyType() : PropertyType.HOTEL;
        for (String fallback : FALLBACK_GALLERY.getOrDefault(type, List.of())) {
            if (urls.size() >= MAX_ROOM_IMAGES) break;
            urls.add(fallback);
        }
        return List.copyOf(urls);
    }

    private List<GalleryImageDto> buildDetailGallery(Accommodation hotel,
                                                     List<Room> galleryRooms,
                                                     Map<Long, List<RoomImage>> roomImagesMap) {
        if (LATA_HOTEL_NAME.equalsIgnoreCase(hotel.getName())) {
            return LATA_GALLERY;
        }
        List<GalleryImageDto> gallery = new ArrayList<>();
        Set<String> used = new LinkedHashSet<>();
        for (Room room : galleryRooms) {
            for (RoomImage image : roomImagesMap.getOrDefault(room.getId(), List.of())) {
                if (gallery.size() >= DETAIL_GALLERY_SIZE) return gallery;
                String url = image.getImageUrl();
                if (url != null && !url.isBlank() && used.add(url.trim())) {
                    String alt = (image.getCaption() == null || image.getCaption().isBlank())
                            ? hotel.getName() + " - " + room.getRoomName()
                            : image.getCaption();
                    gallery.add(new GalleryImageDto(url.trim(), alt));
                }
            }
        }
        if (hotel.getThumbnailUrl() != null && !hotel.getThumbnailUrl().isBlank() && used.add(hotel.getThumbnailUrl().trim())) {
            gallery.add(new GalleryImageDto(hotel.getThumbnailUrl().trim(), hotel.getName()));
        }
        PropertyType type = hotel.getPropertyType() != null ? hotel.getPropertyType() : PropertyType.HOTEL;
        for (String fallback : FALLBACK_GALLERY.getOrDefault(type, List.of())) {
            if (gallery.size() >= DETAIL_GALLERY_SIZE) break;
            if (used.add(fallback)) {
                gallery.add(new GalleryImageDto(fallback, hotel.getName()));
            }
        }
        return gallery;
    }
}
