package com.travelmate.repository;

import com.travelmate.entity.TripOrder;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.PaymentStatus;
import com.travelmate.entity.enums.TripOrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TripOrderRepository extends JpaRepository<TripOrder, Long> {

    List<TripOrder> findByUserOrderByCreatedAtDesc(User user);

    List<TripOrder> findAllByOrderByCreatedAtDesc();

    List<TripOrder> findByOrderStatusOrderByCreatedAtDesc(TripOrderStatus status);

    long countByPaymentStatus(PaymentStatus status);

    Optional<TripOrder> findByTripCodeIgnoreCase(String tripCode);

    Optional<TripOrder> findByIdempotencyKeyAndUser_Id(String idempotencyKey, Long userId);

    Optional<TripOrder> findByIdempotencyKey(String idempotencyKey);

    @Query("SELECT o FROM TripOrder o WHERE o.orderStatus = :status AND o.expireAt < :now")
    List<TripOrder> findExpiredPendingOrders(
            @Param("status") TripOrderStatus status,
            @Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM TripOrder o WHERE o.id = :id")
    Optional<TripOrder> findByIdForUpdate(@Param("id") Long id);
}
