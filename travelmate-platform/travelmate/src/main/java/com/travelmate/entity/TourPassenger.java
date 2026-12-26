package com.travelmate.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "tour_passengers",
       indexes = {
           @Index(name = "idx_passenger_tour_booking", columnList = "tour_booking_id")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TourPassenger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tour_booking_id", nullable = false)
    private TourBooking tourBooking;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "passenger_type", nullable = false, length = 20)
    private String passengerType = "ADULT";

    @Column(length = 20)
    private String gender;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "age_at_service")
    private Integer ageAtService;

    @Column(name = "identity_number", length = 40)
    private String identityNumber;

    @Column(length = 30)
    private String phone;

    @Column(length = 300)
    private String note;
}
