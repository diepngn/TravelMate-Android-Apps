package com.travelmate.dto.api;

import com.travelmate.dto.api.TourDtos.TourSummaryDto;
import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Amenity;
import com.travelmate.entity.Review;
import com.travelmate.entity.RoomImage;
import com.travelmate.entity.TravelDestination;
import com.travelmate.entity.TravelPost;
import com.travelmate.entity.Voucher;
import com.travelmate.service.pricing.PricingDtos.RoomChildPolicyDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class TravelDtos {

    private TravelDtos() {
    }

    public record DestinationDto(
            Long id,
            String name,
            String slug,
            String region,
            String imageUrl,
            String shortDescription
    ) {
        public static DestinationDto from(TravelDestination d) {
            return new DestinationDto(
                    d.getId(),
                    d.getName(),
                    d.getSlug(),
                    d.getRegion() != null ? d.getRegion().name() : null,
                    d.getImageUrl(),
                    d.getShortDescription()
            );
        }
    }

    public record VoucherDto(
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
            String voucherScope,
            String imageUrl,
            String targetType,
            boolean currentlyValid
    ) {
        public VoucherDto(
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
                String voucherScope,
                String imageUrl
        ) {
            this(id, code, name, description, discountType, discountValue, maxDiscountAmount, minOrderAmount,
                    startDate, endDate, voucherScope, imageUrl, null, true);
        }

        public static VoucherDto from(Voucher v) {
            return new VoucherDto(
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
                    v.getVoucherScope() != null ? v.getVoucherScope().name() : null,
                    v.resolveBannerUrl(),
                    v.resolveTargetType() != null ? v.resolveTargetType().name() : null,
                    v.isCurrentlyValid()
            );
        }
    }

    public record AmenityDto(Long id, String name, String icon, String category) {
        public static AmenityDto from(Amenity a) {
            return new AmenityDto(a.getId(), a.getName(), a.getIcon(), a.getCategory());
        }
    }

    public record RoomImageDto(Long id, String imageUrl, String caption, boolean primary) {
        public static RoomImageDto from(RoomImage img) {
            return new RoomImageDto(
                    img.getId(),
                    img.getImageUrl(),
                    img.getCaption(),
                    Boolean.TRUE.equals(img.getPrimaryImage())
            );
        }
    }

    public record GalleryImageDto(String src, String alt) {
    }

    public record RoomDto(
            Long id,
            String roomCode,
            String roomName,
            String bedType,
            Integer capacity,
            BigDecimal pricePerNight,
            Integer availableQuantity,
            Integer availableInRange,
            boolean availableForBooking,
            String imageUrl,
            String description,
            String roomCategory,
            List<AmenityDto> amenities,
            List<RoomImageDto> images,
            RoomChildPolicyDto childPolicy
    ) {
        public RoomDto(
                Long id,
                String roomCode,
                String roomName,
                String bedType,
                Integer capacity,
                BigDecimal pricePerNight,
                Integer availableQuantity,
                Integer availableInRange,
                boolean availableForBooking,
                String imageUrl,
                String description,
                String roomCategory,
                List<AmenityDto> amenities,
                List<RoomImageDto> images
        ) {
            this(id, roomCode, roomName, bedType, capacity, pricePerNight, availableQuantity, availableInRange,
                    availableForBooking, imageUrl, description, roomCategory, amenities, images, null);
        }
    }

    public record ReviewDto(
            Long id,
            String authorName,
            String authorAvatarUrl,
            Integer rating,
            String comment,
            LocalDateTime createdAt
    ) {
        public static ReviewDto from(Review r) {
            return new ReviewDto(
                    r.getId(),
                    r.getUser() != null ? r.getUser().getName() : "Khách hàng",
                    r.getUser() != null ? r.getUser().getAvatarUrl() : null,
                    r.getRating(),
                    r.getComment(),
                    r.getCreatedAt()
            );
        }
    }

    public record TravelPostDto(
            Long id,
            String title,
            String destinationName,
            String destinationSlug,
            String summary,
            String thumbnailUrl,
            String sourceUrl,
            String sourceName,
            String content,
            String category,
            String categoryDisplay,
            LocalDateTime createdAt
    ) {
        public static TravelPostDto from(TravelPost p) {
            return new TravelPostDto(
                    p.getId(),
                    p.getTitle(),
                    p.getDestinationName(),
                    p.getDestinationSlug(),
                    p.getSummary(),
                    p.getThumbnailUrl(),
                    p.getSourceUrl(),
                    p.getSourceName(),
                    p.getContent(),
                    p.getCategory() != null ? p.getCategory().name() : null,
                    p.getCategory() != null ? p.getCategory().getDisplayName() : null,
                    p.getCreatedAt()
            );
        }
    }

    public record AccommodationSummaryDto(
            Long id,
            String name,
            String address,
            String city,
            String description,
            String propertyType,
            String thumbnailUrl,
            Double rating,
            Integer reviewCount,
            Integer starRating,
            Double minPrice,
            List<String> cardImages,
            Double latitude,
            Double longitude,
            Double entranceLatitude,
            Double entranceLongitude,
            boolean coordinateVerified
    ) {
        public AccommodationSummaryDto(
                Long id,
                String name,
                String address,
                String city,
                String description,
                String propertyType,
                String thumbnailUrl,
                Double rating,
                Integer reviewCount,
                Integer starRating,
                Double minPrice,
                List<String> cardImages
        ) {
            this(id, name, address, city, description, propertyType, thumbnailUrl,
                    rating, reviewCount, starRating, minPrice, cardImages,
                    null, null, null, null, false);
        }

        public static AccommodationSummaryDto from(Accommodation a) {
            return from(a, List.of());
        }

        public static AccommodationSummaryDto from(Accommodation a, List<String> cardImages) {
            return new AccommodationSummaryDto(
                    a.getId(),
                    a.getName(),
                    a.getAddress(),
                    a.getCity(),
                    a.getDescription(),
                    a.getPropertyType() != null ? a.getPropertyType().name() : null,
                    a.getThumbnailUrl(),
                    a.getRating(),
                    a.getReviewCount(),
                    a.getStarRating(),
                    a.getMinPrice(),
                    cardImages,
                    a.getLatitude(),
                    a.getLongitude(),
                    a.getEntranceLatitude(),
                    a.getEntranceLongitude(),
                    a.hasUsableCoordinates()
            );
        }
    }

    public record AccommodationDetailDto(
            AccommodationSummaryDto accommodation,
            List<GalleryImageDto> galleryImages,
            List<RoomDto> rooms,
            List<ReviewDto> reviews,
            List<TravelPostDto> travelSuggestions
    ) {
    }

    public record HomeResponse(
            VoucherDto heroVoucher,
            List<VoucherDto> vouchers,
            List<DestinationDto> northDestinations,
            List<DestinationDto> centralDestinations,
            List<DestinationDto> southDestinations,
            List<AccommodationSummaryDto> featuredAccommodations,
            List<TourSummaryDto> featuredTours
    ) {
        public HomeResponse(
                VoucherDto heroVoucher,
                List<VoucherDto> vouchers,
                List<DestinationDto> northDestinations,
                List<DestinationDto> centralDestinations,
                List<DestinationDto> southDestinations,
                List<AccommodationSummaryDto> featuredAccommodations) {
            this(heroVoucher, vouchers, northDestinations, centralDestinations, southDestinations,
                    featuredAccommodations, List.of());
        }
    }

    public record TravelPageResponse(
            boolean destinationMode,
            String destination,
            String destinationLabel,
            List<TravelPostDto> destinationPosts,
            List<TravelPostDto> guidePosts,
            List<TravelPostDto> attractionPosts,
            List<TravelPostDto> essentialPosts,
            List<TourSummaryDto> recommendedTours,
            List<AccommodationSummaryDto> recommendedAccommodations
    ) {
        public TravelPageResponse(
                boolean destinationMode,
                String destination,
                String destinationLabel,
                List<TravelPostDto> destinationPosts,
                List<TravelPostDto> guidePosts,
                List<TravelPostDto> attractionPosts,
                List<TravelPostDto> essentialPosts) {
            this(destinationMode, destination, destinationLabel, destinationPosts,
                    guidePosts, attractionPosts, essentialPosts, List.of(), List.of());
        }
    }

    public record TravelEcosystemResponse(
            String destinationSlug,
            String destinationLabel,
            List<TravelPostDto> posts,
            List<TourSummaryDto> tours,
            List<TourSummaryDto> combos,
            List<AccommodationSummaryDto> accommodations
    ) {
    }

    public record NewsPageResponse(
            boolean filtered,
            String filterLabel,
            TravelPostDto featuredPost,
            List<TravelPostDto> sidebarPosts,
            List<TravelPostDto> gridPosts,
            List<String> locations
    ) {
    }
}
