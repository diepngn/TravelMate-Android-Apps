package com.travelmate.repository;

import com.travelmate.entity.TourPassenger;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TourPassengerRepository extends JpaRepository<TourPassenger, Long> {

    List<TourPassenger> findByTourBooking_IdOrderByIdAsc(Long tourBookingId);
}
