package com.travelmate.repository;

import com.travelmate.entity.TourItineraryDay;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TourItineraryDayRepository extends JpaRepository<TourItineraryDay, Long> {

    List<TourItineraryDay> findByTour_IdOrderByDayNumberAsc(Long tourId);
}
