package com.travelmate.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "user_travel_preferences",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_travel_preferences_user", columnNames = "user_id")
)
@Getter
@Setter
@NoArgsConstructor
public class UserTravelPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "preferred_star_ratings", length = 50)
    private String preferredStarRatings;

    @Column(name = "preferred_travel_styles", length = 255)
    private String preferredTravelStyles;

    @Column(name = "preferred_property_types", length = 120)
    private String preferredPropertyTypes;

    @Column(name = "preferred_companions", length = 120)
    private String preferredCompanions;

    @Column(name = "preferred_amenity_ids", length = 255)
    private String preferredAmenityIds;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
