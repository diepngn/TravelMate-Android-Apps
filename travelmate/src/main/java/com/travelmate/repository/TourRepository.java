package com.travelmate.repository;

import com.travelmate.entity.Tour;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.entity.enums.TourType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TourRepository extends JpaRepository<Tour, Long> {

    Optional<Tour> findByTourCodeIgnoreCase(String tourCode);

    Optional<Tour> findBySlugIgnoreCase(String slug);

    boolean existsByTourCodeIgnoreCase(String tourCode);

    boolean existsBySlugIgnoreCase(String slug);

    List<Tour> findByStatusOrderByFeaturedDescCreatedAtDesc(TourStatus status);

    List<Tour> findByStatusAndTourTypeOrderByFeaturedDescCreatedAtDesc(TourStatus status, TourType tourType);

    List<Tour> findByPrimaryDestination_IdAndStatusOrderByFeaturedDescCreatedAtDesc(
            Long destinationId, TourStatus status);

    List<Tour> findAllByOrderByFeaturedDescCreatedAtDesc();
}
