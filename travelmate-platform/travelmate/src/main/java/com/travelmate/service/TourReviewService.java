package com.travelmate.service;

import com.travelmate.dto.api.TourDtos.TourReviewDto;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourBooking;
import com.travelmate.entity.TourReview;
import com.travelmate.entity.TripOrder;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.TripOrderStatus;
import com.travelmate.repository.TourBookingRepository;
import com.travelmate.repository.TourRepository;
import com.travelmate.repository.TourReviewRepository;
import com.travelmate.repository.TripOrderRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class TourReviewService {

    private final TourReviewRepository tourReviewRepository;
    private final TourBookingRepository tourBookingRepository;
    private final TripOrderRepository tripOrderRepository;
    private final TourRepository tourRepository;

    public TourReviewService(TourReviewRepository tourReviewRepository,
                             TourBookingRepository tourBookingRepository,
                             TripOrderRepository tripOrderRepository,
                             TourRepository tourRepository) {
        this.tourReviewRepository = tourReviewRepository;
        this.tourBookingRepository = tourBookingRepository;
        this.tripOrderRepository = tripOrderRepository;
        this.tourRepository = tourRepository;
    }

    @Transactional
    public TourReviewDto createReviewForTripOrder(Long tripOrderId, User user, int rating, String comment) {
        if (user == null) {
            throw new IllegalArgumentException("Vui lòng đăng nhập để đánh giá tour.");
        }
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Số sao đánh giá phải từ 1 đến 5.");
        }

        TripOrder order = tripOrderRepository.findById(tripOrderId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đơn du lịch #" + tripOrderId));

        if (order.getUser() == null || !order.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Bạn không có quyền đánh giá đơn du lịch của người khác.");
        }

        List<TourBooking> bookings = tourBookingRepository.findByTripOrder_Id(order.getId());
        if (bookings.isEmpty()) {
            throw new EntityNotFoundException("Đơn du lịch không có hạng mục tour để đánh giá.");
        }
        TourBooking tb = bookings.get(0);

        boolean completed = order.getOrderStatus() == TripOrderStatus.COMPLETED
                || tb.getStatus() == TripOrderStatus.COMPLETED;
        if (!completed) {
            throw new IllegalStateException("Chỉ có thể đánh giá sau khi chuyến đi hoàn thành.");
        }

        if (tourReviewRepository.existsByTourBooking_Id(tb.getId())) {
            throw new IllegalStateException("Bạn đã đánh giá chuyến tour này rồi.");
        }

        Tour tour = tb.getTour();
        TourReview review = new TourReview();
        review.setTour(tour);
        review.setTourBooking(tb);
        review.setUser(user);
        review.setRating(rating);
        review.setComment(comment != null && !comment.isBlank() ? comment.trim() : null);
        review.setIsHidden(false);

        TourReview saved = tourReviewRepository.saveAndFlush(review);
        recalculateTourRating(tour);
        return TourReviewDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<TourReviewDto> getVisibleReviewsForTour(Long tourId) {
        return tourReviewRepository.findByTour_IdAndIsHiddenFalseOrderByCreatedAtDesc(tourId)
                .stream()
                .map(TourReviewDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TourReviewDto> getAllReviewsForAdmin() {
        return getAllReviewsForAdmin(null);
    }

    @Transactional(readOnly = true)
    public List<TourReviewDto> getAllReviewsForAdmin(Long tourId) {
        List<TourReview> rows = (tourId != null)
                ? tourReviewRepository.findByTour_IdOrderByCreatedAtDesc(tourId)
                : tourReviewRepository.findAllByOrderByCreatedAtDesc();
        return rows.stream()
                .map(TourReviewDto::from)
                .toList();
    }

    @Transactional
    public TourReviewDto setReviewHiddenByAdmin(Long reviewId, boolean hidden) {
        TourReview review = tourReviewRepository.findById(reviewId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đánh giá tour #" + reviewId));
        review.setIsHidden(hidden);
        TourReview saved = tourReviewRepository.saveAndFlush(review);
        recalculateTourRating(review.getTour());
        return TourReviewDto.from(saved);
    }

    private void recalculateTourRating(Tour tour) {
        if (tour == null || tour.getId() == null) {
            return;
        }
        List<TourReview> visible = tourReviewRepository.findByTour_IdAndIsHiddenFalse(tour.getId());
        if (visible.isEmpty()) {
            tour.setReviewCount(0);
            tourRepository.save(tour);
            return;
        }
        double avg = visible.stream()
                .mapToInt(TourReview::getRating)
                .average()
                .orElse(5.0);
        BigDecimal rounded = BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP);
        tour.setRating(rounded);
        tour.setReviewCount(visible.size());
        tourRepository.save(tour);
    }
}
