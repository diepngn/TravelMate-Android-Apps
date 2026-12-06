package com.travelmate.scheduler;

import com.travelmate.entity.TripOrder;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.PaymentStatus;
import com.travelmate.entity.enums.TripOrderStatus;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.PaymentRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.repository.TripOrderRepository;
import com.travelmate.service.PaymentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * BookingExpiryScheduler — Tự động hủy booking và TripOrder PENDING_PAYMENT đã quá hạn.
 */
@Component
@Slf4j
public class BookingExpiryScheduler {

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final RoomRepository roomRepository;
    private final PaymentService paymentService;
    private final TripOrderRepository tripOrderRepository;

    public BookingExpiryScheduler(BookingRepository bookingRepository,
                                  PaymentRepository paymentRepository,
                                  RoomRepository roomRepository,
                                  PaymentService paymentService) {
        this(bookingRepository, paymentRepository, roomRepository, paymentService, null);
    }

    @Autowired
    public BookingExpiryScheduler(BookingRepository bookingRepository,
                                  PaymentRepository paymentRepository,
                                  RoomRepository roomRepository,
                                  PaymentService paymentService,
                                  TripOrderRepository tripOrderRepository) {
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.roomRepository = roomRepository;
        this.paymentService = paymentService;
        this.tripOrderRepository = tripOrderRepository;
    }

    /**
     * Chạy mỗi 60 giây.
     */
    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void cancelExpiredPendingPaymentBookings() {
        LocalDateTime now = LocalDateTime.now();

        if (tripOrderRepository != null) {
            List<TripOrder> expiredTrips = tripOrderRepository.findExpiredPendingOrders(
                    TripOrderStatus.PENDING_PAYMENT, now);
            for (TripOrder order : expiredTrips) {
                try {
                    paymentService.expireTripOrder(order.getId());
                } catch (Exception e) {
                    log.error("Lỗi khi hủy TripOrder {} hết hạn: {}", order.getTripCode(), e.getMessage());
                }
            }
        }

        List<com.travelmate.entity.Booking> expiredBookings =
                bookingRepository.findExpiredPendingPaymentBookings(
                        BookingStatus.PENDING_PAYMENT, now);

        if (expiredBookings.isEmpty()) return;

        for (com.travelmate.entity.Booking booking : expiredBookings) {
            if (booking.getTripOrder() != null) {
                continue;
            }
            try {
                // Tìm payment tương ứng
                paymentRepository.findByBooking(booking).ifPresentOrElse(
                    payment -> {
                        if (payment.getPaymentStatus() == PaymentStatus.PENDING_PAYMENT) {
                            paymentService.expirePayment(payment);
                        }
                    },
                    () -> {
                        // Không có payment → chỉ hủy booking
                        booking.setBookingStatus(BookingStatus.CANCELLED);
                        booking.setPaymentStatus(PaymentStatus.EXPIRED);
                        booking.setNote("Tự động hủy: quá hạn thanh toán VNPAY.");
                        booking.setExpireAt(null);
                        if (booking.getRoom() != null) {
                            int currentAvailable = booking.getRoom().getAvailableQuantity() != null
                                    ? booking.getRoom().getAvailableQuantity()
                                    : 0;
                            int restoreQuantity = booking.getRoomQuantity() != null ? booking.getRoomQuantity() : 1;
                            booking.getRoom().setAvailableQuantity(currentAvailable + restoreQuantity);
                            roomRepository.save(booking.getRoom());
                        }
                        bookingRepository.save(booking);
                        log.warn("Booking {} không có payment, chỉ hủy booking", booking.getBookingCode());
                    }
                );
            } catch (Exception e) {
                log.error("Lỗi khi hủy booking {} hết hạn: {}", booking.getBookingCode(), e.getMessage());
            }
        }
    }
}
