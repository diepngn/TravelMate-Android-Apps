package com.travelmate.entity;

import com.travelmate.entity.enums.ChildPricingType;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.entity.enums.TourType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "tours",
       indexes = {
           @Index(name = "idx_tour_code", columnList = "tour_code", unique = true),
           @Index(name = "idx_tour_slug", columnList = "slug", unique = true),
           @Index(name = "idx_tour_status_type", columnList = "status, tour_type"),
           @Index(name = "idx_tour_primary_dest", columnList = "primary_destination_id")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Tour {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tour_code", nullable = false, unique = true, length = 30)
    private String tourCode;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, unique = true, length = 220)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(name = "tour_type", nullable = false, length = 30)
    private TourType tourType = TourType.MULTI_DAY_STAY;

    @Column(name = "departure_location", nullable = false, length = 120)
    private String departureLocation;

    @Column(name = "destination_summary", nullable = false, length = 200)
    private String destinationSummary;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "primary_destination_id")
    private TravelDestination primaryDestination;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private TourCategory category;

    @ManyToMany
    @JoinTable(
            name = "tour_destinations",
            joinColumns = @JoinColumn(name = "tour_id"),
            inverseJoinColumns = @JoinColumn(name = "destination_id")
    )
    @OrderColumn(name = "stop_order")
    private List<TravelDestination> destinations = new ArrayList<>();

    @Column(name = "destinations_text", length = 500)
    private String destinationsText;

    @Column(name = "short_description", length = 500)
    private String shortDescription;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "thumbnail_url", length = 500)
    private String thumbnailUrl;

    @Column(name = "gallery_urls", columnDefinition = "TEXT")
    private String galleryUrls;

    @Column(name = "duration_label", nullable = false, length = 60)
    private String durationLabel;

    @Column(nullable = false)
    private Integer days = 1;

    @Column(nullable = false)
    private Integer nights = 0;

    @Column(name = "requires_accommodation", nullable = false)
    private Boolean requiresAccommodation = false;

    @Column(columnDefinition = "TEXT")
    private String highlights;

    @Column(name = "transport_mode", length = 150)
    private String transportMode;

    @Column(name = "organizer_name", length = 150)
    private String organizerName = "TravelMate Experience";

    @Column(name = "included_services", columnDefinition = "TEXT")
    private String includedServices;

    @Column(name = "excluded_services", columnDefinition = "TEXT")
    private String excludedServices;

    @Column(name = "base_adult_price", nullable = false, precision = 15, scale = 0)
    private BigDecimal baseAdultPrice = BigDecimal.ZERO;

    @Column(name = "base_child_price", nullable = false, precision = 15, scale = 0)
    private BigDecimal baseChildPrice = BigDecimal.ZERO;

    @Column(name = "base_infant_price", precision = 15, scale = 0)
    private BigDecimal baseInfantPrice = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "child_pricing_type", nullable = false, length = 30)
    private ChildPricingType childPricingType = ChildPricingType.FIXED_AMOUNT;

    @Column(name = "child_price_percentage", precision = 5, scale = 2)
    private BigDecimal childPricePercentage;

    @Column(name = "infant_price_percentage", precision = 5, scale = 2)
    private BigDecimal infantPricePercentage;

    @Column(name = "infant_max_age", nullable = false)
    private Integer infantMaxAge = 0;

    @Column(name = "child_min_age", nullable = false)
    private Integer childMinAge = 0;

    @Column(name = "adult_min_age", nullable = false)
    private Integer adultMinAge = 16;

    @Column(name = "infant_consumes_slot", nullable = false)
    private Boolean infantConsumesSlot = false;

    @Column(name = "child_consumes_slot", nullable = false)
    private Boolean childConsumesSlot = true;

    @Column(name = "child_policy_configured", nullable = false)
    private Boolean childPolicyConfigured = false;

    @Column(name = "policy_version", nullable = false)
    private Integer policyVersion = 1;

    @Column(name = "default_max_guests", nullable = false)
    private Integer defaultMaxGuests = 20;

    @Column(name = "cancellation_policy", columnDefinition = "TEXT")
    private String cancellationPolicy;

    @Column(name = "free_cancel_hours_before", nullable = false)
    private Integer freeCancelHoursBefore = 72;

    @Column(precision = 3, scale = 1)
    private BigDecimal rating = BigDecimal.valueOf(5.0);

    @Column(name = "review_count", nullable = false)
    private Integer reviewCount = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TourStatus status = TourStatus.ACTIVE;

    @Column(nullable = false)
    private Boolean featured = false;

    @OneToMany(mappedBy = "tour", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dayNumber ASC")
    private List<TourItineraryDay> itineraryDays = new ArrayList<>();

    @OneToMany(mappedBy = "tour", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("departureDate ASC")
    private List<TourDeparture> departures = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public List<String> resolveGalleryList() {
        if (galleryUrls == null || galleryUrls.isBlank()) {
            return (thumbnailUrl != null && !thumbnailUrl.isBlank())
                    ? List.of(thumbnailUrl)
                    : List.of();
        }
        return Arrays.stream(galleryUrls.split("[|\\r\\n]+"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .distinct()
                .toList();
    }

    public boolean isActive() {
        return status == TourStatus.ACTIVE;
    }
}
