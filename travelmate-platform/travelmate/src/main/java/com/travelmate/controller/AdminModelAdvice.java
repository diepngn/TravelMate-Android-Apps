package com.travelmate.controller;

import com.travelmate.controller.page.AdminPageController;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.PartnerWithdrawalStatus;
import com.travelmate.entity.enums.PaymentStatus;
import com.travelmate.entity.enums.SettlementStatus;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.PartnerSettlementRepository;
import com.travelmate.repository.PartnerWithdrawalRequestRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.repository.SupportTicketRepository;
import com.travelmate.repository.TripOrderRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Cung cấp thông tin điều hướng và số lượng tồn đọng dùng chung cho toàn bộ Admin Web.
 * Giới hạn phạm vi chỉ cho AdminPageController để không ảnh hưởng Customer Web hay Partner Web.
 */
@ControllerAdvice(assignableTypes = AdminPageController.class)
public class AdminModelAdvice {

    private final BookingRepository bookingRepository;
    private final AccommodationRepository accommodationRepository;
    private final RoomRepository roomRepository;
    private final PartnerSettlementRepository settlementRepository;
    private final PartnerWithdrawalRequestRepository withdrawalRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final TripOrderRepository tripOrderRepository;
    private final UserRepository userRepository;

    public AdminModelAdvice(BookingRepository bookingRepository,
                            AccommodationRepository accommodationRepository,
                            RoomRepository roomRepository,
                            PartnerSettlementRepository settlementRepository,
                            PartnerWithdrawalRequestRepository withdrawalRepository,
                            SupportTicketRepository supportTicketRepository,
                            TripOrderRepository tripOrderRepository,
                            UserRepository userRepository) {
        this.bookingRepository = bookingRepository;
        this.accommodationRepository = accommodationRepository;
        this.roomRepository = roomRepository;
        this.settlementRepository = settlementRepository;
        this.withdrawalRepository = withdrawalRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.tripOrderRepository = tripOrderRepository;
        this.userRepository = userRepository;
    }

    @ModelAttribute("adminIdentity")
    public Map<String, String> adminIdentity(Authentication authentication) {
        String email = authentication != null && authentication.getName() != null
                ? authentication.getName()
                : "admin@travelmate.vn";
        String displayName = "Quản trị viên";
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails cud) {
            if (cud.getFullName() != null && !cud.getFullName().isBlank()) {
                displayName = cud.getFullName();
            } else {
                displayName = displayNameFromEmail(email);
            }
        } else {
            try {
                displayName = userRepository.findByEmail(email)
                        .map(u -> u.getName() != null && !u.getName().isBlank() ? u.getName() : displayNameFromEmail(email))
                        .orElseGet(() -> displayNameFromEmail(email));
            } catch (Exception ignored) {
                displayName = displayNameFromEmail(email);
            }
        }
        return Map.of(
                "name", displayName,
                "email", email,
                "initials", computeInitials(displayName),
                "roleLabel", "Quản trị viên"
        );
    }

    @ModelAttribute("adminNavCounts")
    public Map<String, Long> adminNavCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        try {
            long pendingBookings = bookingRepository.countByBookingStatus(BookingStatus.PENDING_ADMIN_APPROVAL);
            long pendingAccom = accommodationRepository.countByApprovalStatus(ApprovalStatus.PENDING);
            long pendingRooms = roomRepository.countByApprovalStatus(ApprovalStatus.PENDING);
            long pendingSettlements = settlementRepository.countBySettlementStatus(SettlementStatus.PENDING);
            long pendingWithdrawals = withdrawalRepository.countByWithdrawalStatus(PartnerWithdrawalStatus.PENDING);
            long openTickets = supportTicketRepository.countByStatus("OPEN");
            long refundBookings = bookingRepository.countByPaymentStatus(PaymentStatus.REFUND_PENDING)
                    + tripOrderRepository.countByPaymentStatus(PaymentStatus.REFUND_PENDING);

            counts.put("ordersPending", pendingBookings + refundBookings);
            counts.put("staysPending", pendingAccom + pendingRooms);
            counts.put("pendingAccommodations", pendingAccom);
            counts.put("pendingRooms", pendingRooms);
            counts.put("financePending", pendingSettlements + pendingWithdrawals);
            counts.put("pendingSettlements", pendingSettlements);
            counts.put("pendingWithdrawals", pendingWithdrawals);
            counts.put("openTickets", openTickets);
            counts.put("totalAlerts", pendingBookings + refundBookings + pendingAccom + pendingRooms + pendingWithdrawals + openTickets);
        } catch (Exception ignored) {
            counts.put("ordersPending", 0L);
            counts.put("staysPending", 0L);
            counts.put("pendingAccommodations", 0L);
            counts.put("pendingRooms", 0L);
            counts.put("financePending", 0L);
            counts.put("pendingSettlements", 0L);
            counts.put("pendingWithdrawals", 0L);
            counts.put("openTickets", 0L);
            counts.put("totalAlerts", 0L);
        }
        return counts;
    }

    private String displayNameFromEmail(String email) {
        if (email == null || !email.contains("@")) return "Quản trị viên";
        String local = email.substring(0, email.indexOf('@'));
        return local.isBlank() ? "Quản trị viên" : local;
    }

    private String computeInitials(String name) {
        if (name == null || name.isBlank()) return "TM";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        String first = parts[0].substring(0, 1);
        String last = parts[parts.length - 1].substring(0, 1);
        return (first + last).toUpperCase(Locale.ROOT);
    }
}
