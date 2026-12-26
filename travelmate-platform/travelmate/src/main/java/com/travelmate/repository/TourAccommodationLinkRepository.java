package com.travelmate.repository;

import com.travelmate.entity.TourAccommodationLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TourAccommodationLinkRepository extends JpaRepository<TourAccommodationLink, Long> {

    List<TourAccommodationLink> findByTour_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(Long tourId);

    List<TourAccommodationLink> findByTour_IdOrderByDisplayOrderAscIdAsc(Long tourId);

    List<TourAccommodationLink> findBySegment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(Long segmentId);

    List<TourAccommodationLink> findByAccommodation_IdAndActiveTrue(Long accommodationId);

    List<TourAccommodationLink> findByAccommodation_IdInAndActiveTrue(Collection<Long> accommodationIds);

    boolean existsByTour_IdAndSegment_IdAndAccommodation_Id(Long tourId, Long segmentId, Long accommodationId);

    boolean existsByTour_IdAndSegmentIsNullAndAccommodation_Id(Long tourId, Long accommodationId);

    Optional<TourAccommodationLink> findByIdAndTour_Id(Long id, Long tourId);
}
