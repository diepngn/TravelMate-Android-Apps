package com.travelmate.repository;

import com.travelmate.entity.TourBooking;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.TripOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TourBookingRepository extends JpaRepository<TourBooking, Long> {

    List<TourBooking> findByTripOrder_Id(Long tripOrderId);

    List<TourBooking> findByUserOrderByCreatedAtDesc(User user);

    List<TourBooking> findByDeparture_IdAndStatusIn(Long departureId, List<TripOrderStatus> statuses);

    List<TourBooking> findByLinkedExistingBooking_IdAndStatusNot(Long bookingId, TripOrderStatus excludedStatus);

    Optional<TourBooking> findByTourBookingCodeIgnoreCase(String code);

    boolean existsByTour_Id(Long tourId);

    boolean existsByDeparture_Id(Long departureId);
}
