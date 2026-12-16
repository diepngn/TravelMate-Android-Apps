package com.travelmate.repository;

import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.enums.TourDepartureStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TourDepartureRepository extends JpaRepository<TourDeparture, Long> {

    List<TourDeparture> findByTour_IdOrderByDepartureDateAsc(Long tourId);

    List<TourDeparture> findByTour_IdAndDepartureDateGreaterThanEqualAndStatusInOrderByDepartureDateAsc(
            Long tourId, LocalDate fromDate, Collection<TourDepartureStatus> statuses);

    List<TourDeparture> findByTour_IdInAndDepartureDateGreaterThanEqualOrderByDepartureDateAsc(
            Collection<Long> tourIds, LocalDate fromDate);

    boolean existsByDepartureCodeIgnoreCase(String departureCode);

    Optional<TourDeparture> findByDepartureCodeIgnoreCase(String departureCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM TourDeparture d JOIN FETCH d.tour WHERE d.id = :id")
    Optional<TourDeparture> findByIdForUpdate(@Param("id") Long id);
}
