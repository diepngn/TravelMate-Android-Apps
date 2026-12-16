package com.travelmate.repository;

import com.travelmate.entity.TourReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TourReviewRepository extends JpaRepository<TourReview, Long> {

    boolean existsByTourBooking_Id(Long tourBookingId);

    List<TourReview> findByTour_IdAndIsHiddenFalseOrderByCreatedAtDesc(Long tourId);

    List<TourReview> findByTour_IdAndIsHiddenFalse(Long tourId);

    List<TourReview> findAllByOrderByCreatedAtDesc();

    List<TourReview> findByTour_IdOrderByCreatedAtDesc(Long tourId);
}
