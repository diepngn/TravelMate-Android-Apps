package com.travelmate.repository;

import com.travelmate.entity.TourStaySegment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TourStaySegmentRepository extends JpaRepository<TourStaySegment, Long> {

    List<TourStaySegment> findByTour_IdOrderBySegmentOrderAsc(Long tourId);

    Optional<TourStaySegment> findByIdAndTour_Id(Long id, Long tourId);
}
