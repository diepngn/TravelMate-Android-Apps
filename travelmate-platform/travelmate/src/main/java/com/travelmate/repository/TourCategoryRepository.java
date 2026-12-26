package com.travelmate.repository;

import com.travelmate.entity.TourCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TourCategoryRepository extends JpaRepository<TourCategory, Long> {

    List<TourCategory> findAllByOrderByDisplayOrderAscNameAsc();

    List<TourCategory> findByActiveTrueOrderByDisplayOrderAscNameAsc();

    Optional<TourCategory> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsBySlugIgnoreCase(String slug);
}
