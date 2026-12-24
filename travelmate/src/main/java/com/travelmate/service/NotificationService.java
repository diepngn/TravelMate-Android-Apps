package com.travelmate.service;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Notification;
import com.travelmate.entity.Room;
import com.travelmate.entity.Tour;
import com.travelmate.entity.User;
import com.travelmate.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public List<Notification> getNotificationsForUser(User user) {
        return notificationRepository.findByUserOrderByCreatedAtDesc(user);
    }

    public long getUnreadCount(User user) {
        return notificationRepository.countByUserAndIsReadFalse(user);
    }

    @Transactional
    public void markAsRead(Long notificationId, User user) {
        notificationRepository.findById(notificationId).ifPresent(n -> {
            if (Objects.equals(n.getUser().getId(), java.util.Objects.requireNonNull(user.getId()))) {
                n.setIsRead(true);
                notificationRepository.save(n);
            }
        });
    }

    @Transactional
    public void markAllAsRead(User user) {
        notificationRepository.markAllReadByUser(user);
    }

    @Transactional
    public Notification createReviewReminder(User user, Accommodation accommodation, Long bookingId) {
        Notification n = new Notification();
        n.setUser(user);
        n.setType(Notification.Type.REVIEW_REMINDER);
        n.setTitle("Hãy đánh giá kỳ nghỉ tại " + accommodation.getName());
        n.setMessage("Kỳ lưu trú tại " + accommodation.getName()
                + " của bạn đã kết thúc. Hãy chia sẻ trải nghiệm để giúp cộng đồng TravelMate!");
        // Gắn bookingId vào URL để FE auto-scroll và mở form đánh giá đúng booking
        n.setTargetUrl("/my-bookings?tab=COMPLETED&reviewBookingId=" + bookingId);
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    @Transactional
    public Notification createBookingConfirmed(User user, String bookingCode, Accommodation accommodation) {
        Notification n = new Notification();
        n.setUser(user);
        n.setType(Notification.Type.BOOKING_CONFIRMED);
        n.setTitle("Đặt phòng của bạn đã được xác nhận");
        n.setMessage("Booking " + bookingCode + " tại " + accommodation.getName()
                + " đã được TravelMate xác nhận. Chúc bạn có chuyến đi vui vẻ!");
        n.setTargetUrl("/my-bookings?tab=CONFIRMED");
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    @Transactional
    public Notification createLowRatingWarning(User partner, Room room, YearMonth month, double avgRating) {
        if (partner == null || room == null) {
            return null;
        }
        String monthLabel = month != null ? month.format(DateTimeFormatter.ofPattern("MM/yyyy")) : "tháng hiện tại";
        String title = "Cảnh báo điểm thấp " + monthLabel + ": " + room.getRoomName();
        String targetUrl = "/partner/room-status";
        if (notificationRepository.existsByUserAndTitleAndTargetUrl(partner, title, targetUrl)) {
            return null;
        }

        Notification n = new Notification();
        n.setUser(partner);
        n.setType(Notification.Type.SYSTEM);
        n.setTitle(title);
        n.setMessage("Phòng/căn \"" + room.getRoomName() + "\" đang đạt " + formatRating(avgRating)
                + "/5.0 sao trong " + monthLabel + ". Nếu tháng sau vẫn dưới 2.0/5.0 sao, hệ thống sẽ tạm ngừng mở bán.");
        n.setTargetUrl(targetUrl);
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    @Transactional
    public Notification createLowRatingSuspension(User partner, Room room, YearMonth month, double avgRating) {
        if (partner == null || room == null) {
            return null;
        }
        String monthLabel = month != null ? month.format(DateTimeFormatter.ofPattern("MM/yyyy")) : "tháng hiện tại";
        String title = "Tạm ngừng mở bán " + monthLabel + ": " + room.getRoomName();
        String targetUrl = "/partner/room-status";
        if (notificationRepository.existsByUserAndTitleAndTargetUrl(partner, title, targetUrl)) {
            return null;
        }

        Notification n = new Notification();
        n.setUser(partner);
        n.setType(Notification.Type.SYSTEM);
        n.setTitle(title);
        n.setMessage("Phòng/căn \"" + room.getRoomName() + "\" vẫn dưới 2.0/5.0 sao trong " + monthLabel
                + ". Hệ thống đã tạm ngừng mở bán online để partner và admin kiểm tra lại.");
        n.setTargetUrl(targetUrl);
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    /** Notification sau khi giao dịch VNPAY đã được xác minh và hệ thống tự giữ chỗ. */
    @Transactional
    public Notification createPaymentReceived(User user, String bookingCode,
                                              Accommodation accommodation, String paymentOptionLabel) {
        Notification n = new Notification();
        n.setUser(user);
        n.setType(Notification.Type.BOOKING_CONFIRMED);
        n.setTitle("Đã xác nhận " + paymentOptionLabel + " qua VNPAY - " + bookingCode);
        n.setMessage("TravelMate đã tự động xác nhận khoản " + paymentOptionLabel
                + " của bạn cho đặt phòng tại " + accommodation.getName()
                + ". Phòng/căn đã được giữ trên hệ thống.");
        n.setTargetUrl("/my-bookings?tab=CONFIRMED");
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    /**
     * Notification khi admin phản hồi support ticket.
     * Gửi cho user đã đăng nhập (USER role) hoặc partner.
     */
    @Transactional
    public Notification createTicketResponded(User recipient, Long ticketId, String subject) {
        Notification n = new Notification();
        n.setUser(recipient);
        n.setType(Notification.Type.BOOKING_CONFIRMED); // reuse type — hoặc thêm SUPPORT nếu có
        n.setTitle("Yêu cầu hỗ trợ của bạn đã được phản hồi");
        n.setMessage("Admin đã phản hồi ticket \"" + subject + "\". Vào mục Hỗ trợ để xem chi tiết.");
        n.setTargetUrl("/contact");
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    @Transactional
    public Notification createTripOrderPaymentReceived(User user, String tripCode, String tourName, String paymentOptionLabel) {
        if (user == null) {
            return null;
        }
        Notification n = new Notification();
        n.setUser(user);
        n.setType(Notification.Type.BOOKING_CONFIRMED);
        n.setTitle("Đã xác nhận " + paymentOptionLabel + " qua VNPAY - " + tripCode);
        n.setMessage("TravelMate đã xác nhận đơn " + tripCode + " (" + tourName
                + "). Suất tour và các chặng lưu trú liên kết đã được giữ thành công.");
        n.setTargetUrl("/my-bookings?tab=TRIPS");
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    @Transactional
    public Notification createTripOrderCancelled(User user, String tripCode, String note) {
        if (user == null) {
            return null;
        }
        Notification n = new Notification();
        n.setUser(user);
        n.setType(Notification.Type.SYSTEM);
        n.setTitle("Cập nhật hủy đơn " + tripCode);
        n.setMessage(note != null ? note : ("Đơn du lịch " + tripCode + " đã được hủy."));
        n.setTargetUrl("/my-bookings?tab=TRIPS");
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    @Transactional
    public Notification createTourReviewReminder(User user, Tour tour, Long tripOrderId) {
        if (user == null || tour == null) {
            return null;
        }
        Notification n = new Notification();
        n.setUser(user);
        n.setType(Notification.Type.REVIEW_REMINDER);
        n.setTitle("Mời bạn đánh giá tour " + tour.getName());
        n.setMessage("Chuyến đi " + tour.getName() + " đã hoàn tất. Chia sẻ trải nghiệm thực tế trên thang 5.0 sao!");
        n.setTargetUrl("/tours/" + tour.getId() + "?reviewTripOrderId=" + tripOrderId);
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    @Transactional
    public Notification createTourDepartureReminder(User user, String tripCode, String tourName, java.time.LocalDate departureDate) {
        if (user == null) {
            return null;
        }
        Notification n = new Notification();
        n.setUser(user);
        n.setType(Notification.Type.SYSTEM);
        n.setTitle("Nhắc lịch khởi hành " + tripCode);
        n.setMessage("Tour " + tourName + (departureDate != null ? (" sẽ khởi hành ngày " + departureDate) : "")
                + ". Vui lòng kiểm tra điểm đón và hành lý.");
        n.setTargetUrl("/my-bookings?tab=TRIPS");
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    @Transactional
    public Notification createPartnerTourStayConfirmed(User partner, String bookingCode, String tripCode, Accommodation acc) {
        if (partner == null) {
            return null;
        }
        Notification n = new Notification();
        n.setUser(partner);
        n.setType(Notification.Type.BOOKING_CONFIRMED);
        n.setTitle("Chặng lưu trú từ Tour/Combo " + tripCode);
        n.setMessage("Đơn phòng " + bookingCode + " tại " + (acc != null ? acc.getName() : "cơ sở của bạn")
                + " từ " + tripCode + " đã được thanh toán VNPAY và giữ phòng thành công.");
        n.setTargetUrl("/partner/bookings?source=TOUR");
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    @Transactional
    public Notification createPartnerTourStayCancelled(User partner, String bookingCode, String tripCode, Accommodation acc, String reason) {
        if (partner == null) {
            return null;
        }
        Notification n = new Notification();
        n.setUser(partner);
        n.setType(Notification.Type.SYSTEM);
        n.setTitle("Hủy chặng lưu trú Tour " + tripCode);
        n.setMessage("Đơn phòng " + bookingCode + " tại " + (acc != null ? acc.getName() : "cơ sở của bạn")
                + " thuộc " + tripCode + " đã được hủy: " + (reason != null ? reason : "Cập nhật từ hệ thống") + ".");
        n.setTargetUrl("/partner/bookings?source=TOUR");
        n.setIsRead(false);
        return notificationRepository.save(n);
    }

    private String formatRating(double rating) {
        return String.format(java.util.Locale.ROOT, "%.1f", rating);
    }
}
