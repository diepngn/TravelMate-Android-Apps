package com.travelmate.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tour_itinerary_days",
       uniqueConstraints = {
           @UniqueConstraint(name = "uk_tour_itinerary_day", columnNames = {"tour_id", "day_number"})
       },
       indexes = {
           @Index(name = "idx_itinerary_tour_day", columnList = "tour_id, day_number")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TourItineraryDay {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tour_id", nullable = false)
    private Tour tour;

    @Column(name = "day_number", nullable = false)
    private Integer dayNumber;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "destination_city", length = 120)
    private String destinationCity;

    @Column(length = 500)
    private String attractions;

    @Column(length = 120)
    private String meals;

    @Column(name = "stay_city", length = 120)
    private String stayCity;

    @Column(columnDefinition = "TEXT")
    private String description;
}
