package com.travelmate.rmi;

import com.travelmate.entity.TourDeparture;
import com.travelmate.repository.TourDepartureRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Đọc số suất tour còn lại thực tế đã commit trong MySQL để phục vụ Java RMI Coordinator.
 */
@Component
public class SpringTourDepartureInventoryReader implements TourDepartureInventoryReader {

    private final TourDepartureRepository departureRepository;

    public SpringTourDepartureInventoryReader(TourDepartureRepository departureRepository) {
        this.departureRepository = departureRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public int getAvailableTourSlots(Long departureId) {
        if (departureId == null) {
            return 0;
        }
        TourDeparture dep = departureRepository.findById(departureId).orElse(null);
        if (dep == null || dep.getTour() == null || !dep.getTour().isActive()) {
            return 0;
        }
        return dep.isBookableAt(1, LocalDateTime.now(TourDeparture.VIETNAM_ZONE)) ? dep.getRemainingSlots() : 0;
    }
}
