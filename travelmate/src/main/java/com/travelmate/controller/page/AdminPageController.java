package com.travelmate.controller.page;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelmate.dto.AdminDashboardDto;
import com.travelmate.dto.AdminRevenueSummaryDto;
import com.travelmate.dto.EcosystemRevenueSummaryDto;
import com.travelmate.dto.RevenueItemDto;
import com.travelmate.dto.RoomAvailabilityDto;
import com.travelmate.dto.SettlementDetailItemDto;
import com.travelmate.dto.api.TourDtos;
import com.travelmate.dto.api.TourLinkDtos;
import com.travelmate.dto.api.TripOrderDtos;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.BookingSource;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.DiscountType;
import com.travelmate.entity.enums.PaymentStatus;
import com.travelmate.entity.enums.PartnerWithdrawalStatus;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.entity.enums.TourAccommodationRole;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.entity.enums.TourType;
import com.travelmate.entity.enums.TripOrderStatus;
import com.travelmate.entity.enums.VoucherCostBearer;
import com.travelmate.entity.enums.VoucherScope;
import com.travelmate.entity.enums.VoucherTargetType;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.AdminActionLogRepository;
import com.travelmate.repository.PaymentRepository;
import com.travelmate.repository.TourRepository;
import com.travelmate.repository.TravelDestinationRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.service.*;
import com.travelmate.entity.TravelPost;
import com.travelmate.service.CommissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.servlet.http.HttpServletResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminPageController {

    private static final Logger log = LoggerFactory.getLogger(AdminPageController.class);

    private final BookingService bookingService;
    private final AccommodationService accommodationService;
    private final ReviewService reviewService;
    private final RevenueService revenueService;
    private final VoucherService voucherService;
    private final SettlementService settlementService;
    private final SupportTicketService supportTicketService;
    private final UserRepository userRepository;
    private final UserService userService;
    private final AdminActionLogRepository actionLogRepository;
    private final PaymentRepository paymentRepository;
    private final AvailabilityService availabilityService;
    private final CommissionService commissionService;
    private final TravelPostService travelPostService;
    private final PartnerWalletService partnerWalletService;
    private final ExcelExportService excelExportService;
    private final RoomImageService roomImageService;
    private final FileStorageService fileStorageService;

    private TourService tourService;
    private TourLinkService tourLinkService;
    private TourReviewService tourReviewService;
    private TripBookingService tripBookingService;
    private TravelDestinationRepository destinationRepository;
    private AccommodationRepository accommodationRepository;
    private AdminDashboardService adminDashboardService;
    private ObjectMapper objectMapper;

    @Autowired(required = false)
    public void setTourDependencies(TourService tourService,
                                    TourLinkService tourLinkService,
                                    TourReviewService tourReviewService,
                                    TripBookingService tripBookingService,
                                    TravelDestinationRepository destinationRepository,
                                    AccommodationRepository accommodationRepository) {
        this.tourService = tourService;
        this.tourLinkService = tourLinkService;
        this.tourReviewService = tourReviewService;
        this.tripBookingService = tripBookingService;
        this.destinationRepository = destinationRepository;
        this.accommodationRepository = accommodationRepository;
    }

    @Autowired(required = false)
    public void setDashboardDependencies(AdminDashboardService adminDashboardService,
                                         ObjectMapper objectMapper) {
        this.adminDashboardService = adminDashboardService;
        this.objectMapper = objectMapper;
    }

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    public AdminPageController(BookingService bookingService,
                               AccommodationService accommodationService,
                               ReviewService reviewService,
                               RevenueService revenueService,
                               VoucherService voucherService,
                               SettlementService settlementService,
                               SupportTicketService supportTicketService,
                               UserRepository userRepository,
                               UserService userService,
                               AdminActionLogRepository actionLogRepository,
                               PaymentRepository paymentRepository,
                               AvailabilityService availabilityService,
                               CommissionService commissionService,
                               TravelPostService travelPostService,
                               PartnerWalletService partnerWalletService,
                               ExcelExportService excelExportService,
                               RoomImageService roomImageService,
                               FileStorageService fileStorageService) {
        this.bookingService = bookingService;
        this.accommodationService = accommodationService;
        this.reviewService = reviewService;
        this.revenueService = revenueService;
        this.voucherService = voucherService;
        this.settlementService = settlementService;
        this.supportTicketService = supportTicketService;
        this.userRepository = userRepository;
        this.userService = userService;
        this.actionLogRepository = actionLogRepository;
        this.paymentRepository = paymentRepository;
        this.availabilityService = availabilityService;
        this.commissionService = commissionService;
        this.travelPostService = travelPostService;
        this.partnerWalletService = partnerWalletService;
        this.excelExportService = excelExportService;
        this.roomImageService = roomImageService;
        this.fileStorageService = fileStorageService;
    }

    /** Helper: ghi audit log */
    private void logAction(Authentication auth, String actionType, String targetType,
                           Long targetId, String description, String note) {
        String email = auth != null ? auth.getName() : "admin";
        actionLogRepository.save(new AdminActionLog(email, actionType, targetType, targetId, description, note));
    }

    private User getCurrentAdmin(Authentication auth) {
        if (auth == null || auth.getName() == null) {
            throw new IllegalArgumentException("Không xác định được tài khoản admin!");
        }
        return userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản admin!"));
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        long totalBookings = bookingService.getAllBookingsForAdmin().size();
        long pendingBookings = bookingService.countByStatus(BookingStatus.PENDING_ADMIN_APPROVAL);
        long confirmedBookings = bookingService.countByStatus(BookingStatus.CONFIRMED);
        long checkedInBookings = bookingService.countByStatus(BookingStatus.CHECKED_IN);
        long noShowBookings = bookingService.countByStatus(BookingStatus.NO_SHOW);
        long completedBookings = bookingService.countByStatus(BookingStatus.COMPLETED);

        model.addAttribute("totalBookings", totalBookings);
        model.addAttribute("pendingBookings", pendingBookings);
        model.addAttribute("confirmedBookings", confirmedBookings);
        model.addAttribute("checkedInBookings", checkedInBookings);
        model.addAttribute("noShowBookings", noShowBookings);
        model.addAttribute("completedBookings", completedBookings);

        model.addAttribute("totalApprovedHotels", bookingService.countApprovedAccommodations());
        model.addAttribute("totalAvailableRooms", bookingService.countTotalAvailableRooms());
        model.addAttribute("approvedRevenue", bookingService.calculateApprovedRevenue());

        // Thống kê accommodation & room chờ duyệt
        model.addAttribute("pendingAccommodations", accommodationService.countPendingAccommodations());
        model.addAttribute("pendingRooms", accommodationService.countPendingRooms());

        // Thống kê người dùng từ MySQL
        List<User> allUsers = userRepository.findAll();
        long totalUsers    = allUsers.stream().filter(u -> u.getRole() == User.Role.USER).count();
        long totalPartners = allUsers.stream().filter(u -> u.getRole() == User.Role.PARTNER).count();
        model.addAttribute("totalUsers",    totalUsers);
        model.addAttribute("totalPartners", totalPartners);

        // Thống kê support ticket
        List<SupportTicket> allTickets = supportTicketService.getAllTicketsForAdmin();
        long openTickets = allTickets.stream().filter(t -> "OPEN".equals(t.getStatus())).count();
        model.addAttribute("openSupportTickets", openTickets);

        // Thống kê review
        model.addAttribute("totalReviews", reviewService.countAllReviews());
        model.addAttribute("pendingWithdrawals", partnerWalletService.countPendingWithdrawals());

        // Thống kê Tour & TripOrder
        if (tourService != null && tripBookingService != null) {
            List<TourDtos.TourSummaryDto> adminTours = tourService.getAllToursForAdmin();
            List<TripOrderDtos.TripOrderSummaryDto> adminTrips = tripBookingService.getAllTripOrdersForAdmin(null);
            model.addAttribute("totalToursCount", (long) adminTours.size());
            model.addAttribute("activeToursCount", adminTours.stream().filter(t -> "ACTIVE".equals(t.status())).count());
            model.addAttribute("totalTripOrdersCount", (long) adminTrips.size());
            model.addAttribute("confirmedTripOrdersCount", adminTrips.stream().filter(t -> "CONFIRMED".equals(t.orderStatus()) || "COMPLETED".equals(t.orderStatus())).count());
        } else {
            model.addAttribute("totalToursCount", 0L);
            model.addAttribute("activeToursCount", 0L);
            model.addAttribute("totalTripOrdersCount", 0L);
            model.addAttribute("confirmedTripOrdersCount", 0L);
        }
        if (revenueService != null) {
            model.addAttribute("ecosystemSummary", revenueService.calculateEcosystemRevenueSummary());
        }

        if (adminDashboardService != null) {
            AdminDashboardDto dash = adminDashboardService.buildDashboard();
            model.addAttribute("dash", dash);
            String chartJson = "{}";
            if (objectMapper != null) {
                try {
                    chartJson = objectMapper.writeValueAsString(dash.getChartPeriods())
                            .replace("</", "<\\/");
                } catch (Exception ignored) {
                    chartJson = "{}";
                }
            }
            model.addAttribute("chartPeriodsJson", chartJson);
        } else {
            model.addAttribute("dash", new AdminDashboardDto());
            model.addAttribute("chartPeriodsJson", "{}");
        }

        return "admin/dashboard";
    }

    /** GET /admin/bookings — danh sách tất cả booking với thống kê. */
    @GetMapping("/bookings")
    public String bookings(Model model) {
        List<Booking> bookings;
        try {
            bookings = bookingService.getAllBookingsForAdmin();
        } catch (Exception e) {
            model.addAttribute("bookings", java.util.Collections.emptyList());
            model.addAttribute("errorMessage", "❌ Lỗi khi tải danh sách đặt phòng: " + e.getMessage());
            model.addAttribute("totalCount", 0L);
            model.addAttribute("pendingCount", 0L);
            model.addAttribute("pendingPaymentCount", 0L);
            model.addAttribute("confirmedCount", 0L);
            model.addAttribute("completedCount", 0L);
            model.addAttribute("noShowCount", 0L);
            model.addAttribute("checkedInCount", 0L);
            model.addAttribute("cancelledCount", 0L);
            model.addAttribute("refundPendingCount", 0L);
            model.addAttribute("refundedCount", 0L);
            model.addAttribute("directCount", 0L);
            model.addAttribute("blockCount", 0L);
            return "admin/bookings";
        }
        model.addAttribute("bookings", bookings);
        model.addAttribute("totalCount",          (long) bookings.size());
        model.addAttribute("pendingPaymentCount", bookings.stream().filter(b -> b.getBookingStatus() == BookingStatus.PENDING_PAYMENT).count());
        model.addAttribute("pendingCount",        bookings.stream().filter(b -> b.getBookingStatus() == BookingStatus.PENDING_ADMIN_APPROVAL).count());
        model.addAttribute("confirmedCount",      bookings.stream().filter(b -> b.getBookingStatus() == BookingStatus.CONFIRMED).count());
        model.addAttribute("checkedInCount",      bookings.stream().filter(b -> b.getBookingStatus() == BookingStatus.CHECKED_IN).count());
        model.addAttribute("completedCount",      bookings.stream().filter(b -> b.getBookingStatus() == BookingStatus.COMPLETED).count());
        model.addAttribute("noShowCount",         bookings.stream().filter(b -> b.getBookingStatus() == BookingStatus.NO_SHOW).count());
        model.addAttribute("cancelledCount",      bookings.stream().filter(b -> b.getBookingStatus() == BookingStatus.CANCELLED).count());
        model.addAttribute("refundPendingCount",  bookings.stream().filter(b -> b.getPaymentStatus() == PaymentStatus.REFUND_PENDING).count());
        model.addAttribute("refundedCount",       bookings.stream().filter(b -> b.getPaymentStatus() == PaymentStatus.REFUNDED).count());
        model.addAttribute("directCount",         bookings.stream().filter(b -> b.getBookingSource() == BookingSource.DIRECT).count());
        model.addAttribute("blockCount",          bookings.stream().filter(b -> b.getBookingSource() == BookingSource.MANUAL_BLOCK).count());
        return "admin/bookings";
    }

    /** GET /admin/bookings/{id} — Chi tiết booking */
    @GetMapping("/bookings/{id}")
    public String bookingDetail(@PathVariable Long id, Model model, RedirectAttributes ra) {
        try {
            Booking booking = bookingService.findById(id);
            Payment payment = paymentRepository.findByBooking(booking).orElse(null);
            List<AdminActionLog> logs = actionLogRepository
                    .findByTargetTypeAndTargetIdOrderByCreatedAtDesc("BOOKING", id);
            model.addAttribute("booking", booking);
            model.addAttribute("payment", payment);
            model.addAttribute("actionLogs", logs);

            if (booking.getBookingStatus() == BookingStatus.NO_SHOW) {
                BigDecimal forfeited = booking.getPaidAmount() != null ? booking.getPaidAmount() : BigDecimal.ZERO;
                BigDecimal commissionBase = resolveNoShowCommissionBase(booking, forfeited);
                BigDecimal rateDecimal = resolveNoShowCommissionRate(booking);
                BigDecimal commission = resolveNoShowCommission(booking, commissionBase, rateDecimal);
                BigDecimal partnerVoucher = resolveNoShowPartnerVoucher(booking);
                BigDecimal partnerPayout = forfeited.subtract(commission).subtract(partnerVoucher);
                BigDecimal ratePercent = rateDecimal.multiply(BigDecimal.valueOf(100))
                        .setScale(1, java.math.RoundingMode.HALF_UP);
                boolean isRoomOverride = "ROOM_OVERRIDE".equals(booking.getCommissionSourceSnapshot())
                        || commissionService.isRoomOverride(booking.getRoom());
                model.addAttribute("noShowForfeited", forfeited);
                model.addAttribute("noShowCommissionBase", commissionBase);
                model.addAttribute("noShowCommission", commission);
                model.addAttribute("noShowPartnerVoucher", partnerVoucher);
                model.addAttribute("noShowPartnerPayout", partnerPayout);
                model.addAttribute("noShowCommissionRate", ratePercent);
                model.addAttribute("noShowIsRoomOverride", isRoomOverride);
            }

            return "admin/booking-detail";
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/admin/bookings";
        }
    }

    private BigDecimal resolveNoShowCommissionBase(Booking booking, BigDecimal fallback) {
        BigDecimal snapshot = positiveOrNull(booking.getCommissionBaseAmount());
        if (snapshot != null) return snapshot;
        BigDecimal beforeDiscount = positiveOrNull(booking.getTotalBeforeDiscount());
        if (beforeDiscount != null) return beforeDiscount;
        BigDecimal total = positiveOrNull(booking.getTotalAmount());
        return total != null ? total : fallback;
    }

    private BigDecimal resolveNoShowCommissionRate(Booking booking) {
        return booking.getCommissionRateSnapshot() != null
                ? booking.getCommissionRateSnapshot()
                : commissionService.getEffectiveCommissionRate(booking.getRoom());
    }

    private BigDecimal resolveNoShowCommission(Booking booking,
                                               BigDecimal commissionBase,
                                               BigDecimal rateDecimal) {
        BigDecimal snapshot = positiveOrNull(booking.getCommissionAmountSnapshot());
        if (snapshot != null) return snapshot;
        return commissionBase.multiply(rateDecimal).setScale(0, java.math.RoundingMode.HALF_UP);
    }

    private BigDecimal resolveNoShowPartnerVoucher(Booking booking) {
        if (booking.getPartnerVoucherAmountSnapshot() != null) {
            return booking.getPartnerVoucherAmountSnapshot();
        }
        return booking.getVoucherCostBearer() == VoucherCostBearer.PARTNER
                && booking.getDiscountAmount() != null
                ? booking.getDiscountAmount() : BigDecimal.ZERO;
    }

    private BigDecimal positiveOrNull(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) > 0 ? value : null;
    }

    @PostMapping("/bookings/{id}/approve")
    public String approveBooking(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            Booking b = bookingService.approveBookingByAdmin(id);
            logAction(auth, "APPROVE_BOOKING", "BOOKING", id,
                    "Ghi nhận thanh toán booking " + b.getBookingCode(), null);
            ra.addFlashAttribute("successMessage",
                    "✅ Đã ghi nhận thanh toán booking. TravelMate đã giữ phòng/căn trên hệ thống; Partner có thể check-in khi khách đến.");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/bookings";
    }

    @PostMapping("/bookings/{id}/reject")
    public String rejectBooking(@PathVariable Long id,
                                @RequestParam(required = false) String rejectReason,
                                Authentication auth, RedirectAttributes ra) {
        try {
            Booking b = bookingService.rejectBookingByAdmin(id, rejectReason);
            logAction(auth, "REJECT_BOOKING", "BOOKING", id,
                    "Từ chối ghi nhận thanh toán booking " + b.getBookingCode(), rejectReason);
            ra.addFlashAttribute("successMessage", "Đã từ chối ghi nhận thanh toán. Booking đã bị hủy và quota phòng đã được mở lại.");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/bookings";
    }

    @PostMapping("/bookings/{id}/check-in")
    public String checkInBooking(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            Booking b = bookingService.checkInBookingByAdmin(id);
            logAction(auth, "ADMIN_OVERRIDE_CHECK_IN", "BOOKING", id,
                    "[Override] Admin ghi đè check-in: " + b.getBookingCode(),
                    "Admin override — Partner không thao tác được hoặc can thiệp khẩn");
            ra.addFlashAttribute("successMessage", "✅ [Override] Đã ghi đè check-in thành công!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/bookings/{id}".replace("{id}", id.toString());
    }

    @PostMapping("/bookings/{id}/complete")
    public String completeBooking(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            Booking b = bookingService.completeBookingByAdmin(id);
            logAction(auth, "ADMIN_OVERRIDE_CHECK_OUT", "BOOKING", id,
                    "[Override] Admin ghi đè check-out: " + b.getBookingCode(),
                    "Admin override — Partner không thao tác được hoặc can thiệp khẩn");
            ra.addFlashAttribute("successMessage", "✅ [Override] Đã ghi đè hoàn tất đơn!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/bookings/{id}".replace("{id}", id.toString());
    }

    @PostMapping("/bookings/{id}/mark-no-show")
    public String markNoShow(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            Booking b = bookingService.markNoShow(id);
            logAction(auth, "ADMIN_OVERRIDE_NO_SHOW", "BOOKING", id,
                    "[Override] Admin xử lý no-show: " + b.getBookingCode(),
                    "Admin override — Partner báo cáo không đến hoặc can thiệp khẩn");
            ra.addFlashAttribute("successMessage",
                "✅ [Override] Đã xử lý no-show. Kiểm tra chi tiết booking để xem kết quả.");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/bookings/{id}".replace("{id}", id.toString());
    }

    /** POST /admin/bookings/{id}/handle-partner-cancelled — Admin xử lý khi đối tác không thể tiếp nhận khách */
    @PostMapping("/bookings/{id}/handle-partner-cancelled")
    public String handlePartnerCancelled(@PathVariable Long id,
                                         @RequestParam(required = false) String reason,
                                         Authentication auth, RedirectAttributes ra) {
        try {
            Booking b = bookingService.handlePartnerCancelledByAdmin(id, reason);
            logAction(auth, "PARTNER_CANCELLED_RESOLVED", "BOOKING", id,
                    "Hủy đơn do đối tác báo không thể tiếp nhận khách: " + b.getBookingCode(), reason);
            ra.addFlashAttribute("successMessage",
                "✅ Đã hủy đơn và trả lại phòng do đối tác không thể tiếp nhận khách!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/bookings";
    }

    /** POST /admin/bookings/{id}/expire-payment — Admin hủy giữ phòng PENDING_PAYMENT để demo/khẩn cấp */
    @PostMapping("/bookings/{id}/expire-payment")
    public String expirePendingPayment(@PathVariable Long id,
                                       Authentication auth,
                                       RedirectAttributes ra) {
        try {
            Booking b = bookingService.expirePendingPaymentByAdmin(id);
            logAction(auth, "EXPIRE_PENDING_PAYMENT", "BOOKING", id,
                    "Hủy giữ phòng tạm do quá hạn thanh toán: " + b.getBookingCode(), null);
            ra.addFlashAttribute("successMessage",
                    "✅ Đã hủy giữ phòng tạm cho đơn " + b.getBookingCode() + " và mở lại số phòng.");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/bookings";
    }

    /** POST /admin/bookings/{id}/mark-refunded — Admin ghi nhận đã xử lý hoàn tiền ngoài hệ thống */
    @PostMapping("/bookings/{id}/mark-refunded")
    public String markRefunded(@PathVariable Long id,
                               @RequestParam(required = false) String note,
                               Authentication auth, RedirectAttributes ra) {
        try {
            Booking b = bookingService.markRefundedByAdmin(id, note);
            logAction(auth, "REFUND_CONFIRMED", "BOOKING", id,
                    "Ghi nhận xử lý hoàn tiền: " + b.getBookingCode(), note);
            ra.addFlashAttribute("successMessage",
                "✅ Đã ghi nhận xử lý hoàn tiền cho đơn " + b.getBookingCode() + "!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/bookings/" + id;
    }

    // ─── Accommodation Management ────────────────────────────────────────────
    @GetMapping("/accommodations")
    public String accommodations(Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        List<Accommodation> accommodations = accommodationService.getAllAccommodationsForAdmin();
        model.addAttribute("accommodations", accommodations);
        model.addAttribute("totalCount",    (long) accommodations.size());
        model.addAttribute("pendingCount",  accommodationService.countPendingAccommodations());
        model.addAttribute("approvedCount", accommodationService.countApprovedAccommodations());
        model.addAttribute("rejectedCount", accommodationService.countRejectedAccommodations());
        return "admin/accommodations";
    }

    /**
     * POST /admin/accommodations/{id}/approve — Admin duyệt accommodation.
     * Sau khi duyệt, User mới thấy listing này trên /accommodations.
     */
    @PostMapping("/accommodations/{id}/approve")
    public String approveAccommodation(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            Accommodation a = accommodationService.approveAccommodation(id);
            logAction(auth, "APPROVE_LISTING", "ACCOMMODATION", id,
                    "Duyệt listing: " + a.getName(), null);
            ra.addFlashAttribute("successMessage", "✅ Đã duyệt nơi lưu trú thành công!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/accommodations";
    }

    @PostMapping("/accommodations/{id}/reject")
    public String rejectAccommodation(@PathVariable Long id,
                                      @RequestParam(required = false) String rejectReason,
                                      Authentication auth, RedirectAttributes ra) {
        try {
            Accommodation a = accommodationService.rejectAccommodation(id, rejectReason);
            logAction(auth, "REJECT_LISTING", "ACCOMMODATION", id,
                    "Từ chối listing: " + a.getName(), rejectReason);
            ra.addFlashAttribute("successMessage", "Đã từ chối nơi lưu trú.");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/accommodations";
    }

    @PostMapping("/accommodations/{id}/coordinates")
    public String updateAccommodationCoordinates(@PathVariable Long id,
                                                 @RequestParam(required = false) Double latitude,
                                                 @RequestParam(required = false) Double longitude,
                                                 @RequestParam(required = false) Double entranceLatitude,
                                                 @RequestParam(required = false) Double entranceLongitude,
                                                 @RequestParam(defaultValue = "false") boolean verified,
                                                 Authentication auth,
                                                 RedirectAttributes ra) {
        try {
            Accommodation updated = accommodationService.updateCoordinatesByAdmin(
                    id, latitude, longitude, entranceLatitude, entranceLongitude, verified);
            logAction(auth, "ADMIN_UPDATE_COORDINATES", "ACCOMMODATION", id,
                    "Cập nhật tọa độ AR (" + updated.hasUsableCoordinates() + "): " + updated.getName(), null);
            ra.addFlashAttribute("successMessage",
                    "✅ Đã cập nhật tọa độ GPS cho \"" + updated.getName() + "\"!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/accommodations";
    }

    @GetMapping("/users")
    public String users(Model model) {
        List<User> users = userRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
        long totalUsers    = users.stream().filter(u -> u.getRole() == User.Role.USER).count();
        long totalPartners = users.stream().filter(u -> u.getRole() == User.Role.PARTNER).count();
        long totalAdmins   = users.stream().filter(u -> u.getRole() == User.Role.ADMIN).count();
        model.addAttribute("users",         users);
        model.addAttribute("totalUsers",    totalUsers);
        model.addAttribute("totalPartners", totalPartners);
        model.addAttribute("totalAdmins",   totalAdmins);
        return "admin/users";
    }

    /** POST /admin/users/{id}/lock — Admin khóa tài khoản (không khóa được Admin) */
    @PostMapping("/users/{id}/lock")
    public String lockUser(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            User u = userService.lockUser(id);
            logAction(auth, "LOCK_USER", "USER", id,
                    "Khóa tài khoản: " + u.getEmail(), null);
            ra.addFlashAttribute("successMessage", "🔒 Đã khóa tài khoản #" + id + "!");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/unlock")
    public String unlockUser(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            User u = userService.unlockUser(id);
            logAction(auth, "UNLOCK_USER", "USER", id,
                    "Mở khóa tài khoản: " + u.getEmail(), null);
            ra.addFlashAttribute("successMessage", "🔓 Đã mở khóa tài khoản #" + id + "!");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @GetMapping("/listings")
    public String listings() {
        return "redirect:/admin/accommodations";
    }

    @GetMapping("/rooms")
    public String rooms(Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        List<Room> rooms = accommodationService.getAllRoomsForAdmin();
        long pendingCount  = rooms.stream()
                .filter(r -> r.getApprovalStatus() == ApprovalStatus.PENDING).count();
        long approvedCount = rooms.stream()
                .filter(r -> r.getApprovalStatus() == ApprovalStatus.APPROVED).count();
        long rejectedCount = rooms.stream()
                .filter(r -> r.getApprovalStatus() == ApprovalStatus.REJECTED).count();

        model.addAttribute("rooms",         rooms);
        model.addAttribute("totalCount",    (long) rooms.size());
        model.addAttribute("pendingCount",  pendingCount);
        model.addAttribute("approvedCount", approvedCount);
        model.addAttribute("rejectedCount", rejectedCount);
        model.addAttribute("roomImagesMap", roomImageService.getImagesForRooms(rooms));
        return "admin/rooms";
    }

    /** POST /admin/rooms/{id}/approve — Admin duyệt phòng */
    @PostMapping("/rooms/{id}/approve")
    public String approveRoom(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            Room r = accommodationService.approveRoom(id);
            logAction(auth, "APPROVE_ROOM", "ROOM", id,
                    "Duyệt phòng: " + r.getRoomCode(), null);
            ra.addFlashAttribute("successMessage", "✅ Đã duyệt phòng thành công!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/rooms";
    }

    @PostMapping("/rooms/{id}/reject")
    public String rejectRoom(@PathVariable Long id,
                             @RequestParam(required = false) String rejectReason,
                             Authentication auth, RedirectAttributes ra) {
        try {
            Room r = accommodationService.rejectRoom(id, rejectReason);
            logAction(auth, "REJECT_ROOM", "ROOM", id,
                    "Từ chối phòng: " + r.getRoomCode(), rejectReason);
            ra.addFlashAttribute("successMessage", "Đã từ chối phòng.");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/rooms";
    }

    /** POST /admin/rooms/{id}/images - Admin duyệt và cập nhật bộ ảnh hiển thị. */
    @PostMapping("/rooms/{id}/images")
    public String updateRoomImages(@PathVariable Long id,
                                   @RequestParam(name = "imageUrls", required = false) List<String> imageUrls,
                                   @RequestParam(name = "captions", required = false) List<String> captions,
                                   @RequestParam(name = "imageFiles", required = false) MultipartFile[] imageFiles,
                                   @RequestParam(defaultValue = "0") int primaryIndex,
                                   Authentication auth, RedirectAttributes ra) {
        try {
            List<String> mergedUrls = new ArrayList<>();
            List<String> mergedCaptions = new ArrayList<>();
            if (imageUrls != null) {
                for (int i = 0; i < imageUrls.size(); i++) {
                    String url = imageUrls.get(i);
                    if (url != null && !url.isBlank()) {
                        mergedUrls.add(url);
                        mergedCaptions.add(captions != null && i < captions.size() ? captions.get(i) : null);
                    }
                }
            }
            if (imageFiles != null) {
                for (MultipartFile file : imageFiles) {
                    String storedUrl = fileStorageService.storeRoomImage(file);
                    if (storedUrl != null) {
                        mergedUrls.add(storedUrl);
                        mergedCaptions.add("Ảnh phòng/căn do Admin upload");
                    }
                }
            }

            List<RoomImage> images = roomImageService.replaceImagesByAdmin(id, mergedUrls, mergedCaptions, primaryIndex);
            logAction(auth, "UPDATE_ROOM_IMAGES", "ROOM", id,
                    "Cập nhật " + images.size() + " ảnh hiển thị đã duyệt", null);
            ra.addFlashAttribute("successMessage", "Đã cập nhật bộ ảnh phòng/căn hiển thị cho khách hàng.");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Không thể lưu ảnh: " + e.getMessage());
        }
        return "redirect:/admin/rooms";
    }

    @GetMapping("/vouchers")
    public String vouchers(Model model) {
        List<Voucher> vouchers = voucherService.getAllVouchersForAdmin();
        long totalCount  = vouchers.size();
        long activeCount = vouchers.stream().filter(v -> Boolean.TRUE.equals(v.getActive())).count();
        long inactiveCount = totalCount - activeCount;
        model.addAttribute("vouchers", vouchers);
        model.addAttribute("totalCount",    totalCount);
        model.addAttribute("activeCount",   activeCount);
        model.addAttribute("inactiveCount", inactiveCount);
        return "admin/vouchers";
    }

    /** POST /admin/vouchers/create - Admin tạo voucher trong kho tập trung. */
    @PostMapping("/vouchers/create")
    public String createVoucher(
            @RequestParam String code,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String description,
            @RequestParam String discountType,
            @RequestParam BigDecimal discountValue,
            @RequestParam(required = false) BigDecimal maxDiscountAmount,
            @RequestParam(required = false) BigDecimal minOrderAmount,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "USER_GLOBAL") String voucherScope,
            @RequestParam(defaultValue = "ADMIN") String costBearer,
            @RequestParam(required = false) String propertyType,
            @RequestParam(defaultValue = "ALL") String targetType,
            @RequestParam(value = "imageFile", required = false) org.springframework.web.multipart.MultipartFile imageFile,
            Authentication auth, RedirectAttributes ra) {
        try {
            LocalDate start = (startDate != null && !startDate.isBlank()) ? LocalDate.parse(startDate) : null;
            LocalDate end   = (endDate   != null && !endDate.isBlank())   ? LocalDate.parse(endDate)   : null;
            VoucherTargetType resolvedTarget = VoucherTargetType.ALL;
            try {
                resolvedTarget = VoucherTargetType.valueOf(targetType.trim().toUpperCase());
            } catch (Exception ignored) {
            }
            Voucher v = voucherService.createAdminVoucher(code, name, description,
                    DiscountType.valueOf(discountType), discountValue,
                    maxDiscountAmount, minOrderAmount, start, end,
                    VoucherScope.valueOf(voucherScope), VoucherCostBearer.valueOf(costBearer),
                    propertyType != null && !propertyType.isBlank() ? PropertyType.valueOf(propertyType) : null,
                    resolvedTarget);
            if (imageFile != null && !imageFile.isEmpty()) {
                String storedUrl = fileStorageService.storeVoucherImage(imageFile);
                if (storedUrl != null) {
                    voucherService.updateVoucherImage(v.getId(), storedUrl);
                }
            }
            logAction(auth, "CREATE_VOUCHER", "VOUCHER", v.getId(),
                    "Tạo voucher '" + code + "' (" + v.getVoucherScope() + ", " + v.getCostBearer() + " chịu, " + resolvedTarget + ")", null);
            ra.addFlashAttribute("successMessage", "✅ Tạo voucher '" + code + "' thành công!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/vouchers";
    }

    /** POST /admin/vouchers/{id}/image — Admin cập nhật ảnh banner cho voucher */
    @PostMapping("/vouchers/{id}/image")
    public String updateVoucherImage(
            @PathVariable Long id,
            @RequestParam("imageFile") org.springframework.web.multipart.MultipartFile imageFile,
            Authentication auth, RedirectAttributes ra) {
        try {
            String storedUrl = fileStorageService.storeVoucherImage(imageFile);
            if (storedUrl == null) {
                throw new IllegalArgumentException("Vui lòng chọn file ảnh hợp lệ.");
            }
            Voucher v = voucherService.updateVoucherImage(id, storedUrl);
            logAction(auth, "UPDATE_VOUCHER_IMAGE", "VOUCHER", id,
                    "Cập nhật ảnh banner cho voucher '" + v.getCode() + "'", null);
            ra.addFlashAttribute("successMessage", "✅ Đã cập nhật ảnh banner cho voucher '" + v.getCode() + "'!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/vouchers";
    }

    /** POST /admin/vouchers/{id}/toggle — bật/tắt voucher */
    @PostMapping("/vouchers/{id}/toggle")
    public String toggleVoucher(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            Voucher v = voucherService.toggleActive(id);
            boolean isActive = Boolean.TRUE.equals(v.getActive());
            logAction(auth, "TOGGLE_VOUCHER", "VOUCHER", id,
                    (isActive ? "Bật" : "Tắt") + " voucher '" + v.getCode() + "'", null);
            ra.addFlashAttribute("successMessage",
                    (isActive ? "✅ Đã bật" : "⏸ Đã tắt") + " voucher '" + v.getCode() + "'");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/vouchers";
    }

    @GetMapping("/revenue")
    public String revenue(Model model) {
        AdminRevenueSummaryDto summary = revenueService.calculateAdminRevenueSummary();
        List<RevenueItemDto> items     = revenueService.getRevenueItemsForAdmin();
        model.addAttribute("summary", summary);
        model.addAttribute("revenueItems", items);
        model.addAttribute("ecosystemSummary", revenueService.calculateEcosystemRevenueSummary());
        return "admin/revenue";
    }

    // ─── Settlements ──────────────────────────────────────────────────────────

    @GetMapping("/settlements")
    public String settlements(Model model) {
        List<PartnerSettlement> settlements = settlementService.getAllSettlementsForAdmin();
        long pendingCount = settlements.stream().filter(s -> s.getSettlementStatus().name().equals("PENDING")).count();
        long paidCount    = settlements.stream().filter(s -> s.getSettlementStatus().name().equals("PAID")).count();
        model.addAttribute("settlements",  settlements);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("paidCount",    paidCount);
        return "admin/settlements";
    }

    /** GET /admin/settlements/{id} — Trang chi tiết từng booking trong settlement */
    @GetMapping("/settlements/{id}")
    public String settlementDetail(@PathVariable Long id, Model model, RedirectAttributes ra) {
        try {
            PartnerSettlement settlement = settlementService.findById(id);
            List<SettlementDetailItemDto> breakdown = settlementService.getBreakdownForSettlement(settlement);
            var detailTotals = settlementService.calculateBreakdownTotals(breakdown);
            model.addAttribute("settlement", settlement);
            model.addAttribute("breakdown", breakdown);
            model.addAttribute("detailTotals", detailTotals);
            return "admin/settlement-detail";
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
            return "redirect:/admin/settlements";
        }
    }

    /** GET /admin/settlements/{id}/export-excel — Xuất file đối soát settlement */
    @GetMapping("/settlements/{id}/export-excel")
    public ResponseEntity<byte[]> exportSettlementExcel(@PathVariable Long id) {
        try {
            PartnerSettlement settlement = settlementService.findById(id);
            List<SettlementDetailItemDto> breakdown = settlementService.getBreakdownForSettlement(settlement);
            byte[] bytes = excelExportService.exportSettlementDetail(settlement, breakdown);

            return ResponseEntity.ok()
                    .contentType(XLSX_MEDIA_TYPE)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"settlement-" + id + ".xlsx\"")
                    .body(bytes);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            log.warn("Không thể xuất Excel settlement id={}: {}", id, e.getMessage(), e);
            return ResponseEntity.notFound().build();
        }
    }

    /** POST /admin/settlements/generate-monthly — Tạo settlement cho tất cả partner trong tháng trước */
    @PostMapping("/settlements/generate-monthly")
    public String generateMonthlySettlements(Authentication auth, RedirectAttributes ra) {
        try {
            List<PartnerSettlement> created = settlementService.generateMonthlySettlements();
            if (created.isEmpty()) {
                ra.addFlashAttribute("successMessage",
                        "ℹ️ Không có partner nào có doanh thu đủ điều kiện quyết toán trong tháng trước, hoặc settlement đã được tạo rồi.");
            } else {
                logAction(auth, "GENERATE_SETTLEMENT", "SETTLEMENT", null,
                        "Generate monthly settlement: tạo " + created.size() + " settlement mới cho tháng trước", null);
                ra.addFlashAttribute("successMessage",
                        "✅ Đã tạo " + created.size() + " settlement mới cho tháng trước!");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/settlements";
    }

    /** POST /admin/settlements/{id}/mark-paid — Admin đánh dấu đã thanh toán */
    @PostMapping("/settlements/{id}/mark-paid")
    public String markSettlementPaid(
            @PathVariable Long id,
            @RequestParam(required = false) String note,
            @RequestParam(required = false) String transactionCode,
            @RequestParam(required = false) String transferDate,
            Authentication auth, RedirectAttributes ra) {
        try {
            // Tổng hợp ghi chú từ các trường nhập
            String combinedNote = buildSettlementNote(note, transactionCode, transferDate);
            User admin = getCurrentAdmin(auth);
            PartnerSettlement s = settlementService.markSettlementPaid(id, combinedNote, admin);
            logAction(auth, "MARK_SETTLEMENT_PAID", "SETTLEMENT", id,
                    "Ghi nhận chi trả quyết toán #" + id + " cho đối tác: " + s.getPartner().getName(), combinedNote);
            ra.addFlashAttribute("successMessage", "✅ Đã ghi nhận chi trả settlement #" + id + " và cộng tiền vào ví nội bộ đối tác!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/settlements";
    }

    /** Helper: xây dựng ghi chú quyết toán từ form nhập */
    private String buildSettlementNote(String note, String transactionCode, String transferDate) {
        StringBuilder sb = new StringBuilder();
        if (transactionCode != null && !transactionCode.isBlank()) {
            sb.append("Mã GD: ").append(transactionCode.trim());
        }
        if (transferDate != null && !transferDate.isBlank()) {
            if (!sb.isEmpty()) sb.append(" | ");
            sb.append("Ngày CK: ").append(transferDate.trim());
        }
        if (note != null && !note.isBlank()) {
            if (!sb.isEmpty()) sb.append(" | ");
            sb.append(note.trim());
        }
        return sb.isEmpty() ? "Admin ghi nhận đã xử lý chi trả ngoài hệ thống." : sb.toString();
    }

    // ─── Partner Withdrawals ─────────────────────────────────────────────────

    @GetMapping("/withdrawals")
    public String withdrawals(Model model) {
        List<PartnerWithdrawalRequest> withdrawals = partnerWalletService.getAllWithdrawalsForAdmin();
        long pendingCount = withdrawals.stream()
                .filter(w -> w.getWithdrawalStatus() == PartnerWithdrawalStatus.PENDING).count();
        long paidCount = withdrawals.stream()
                .filter(w -> w.getWithdrawalStatus() == PartnerWithdrawalStatus.PAID).count();
        long rejectedCount = withdrawals.stream()
                .filter(w -> w.getWithdrawalStatus() == PartnerWithdrawalStatus.REJECTED).count();
        BigDecimal pendingAmount = withdrawals.stream()
                .filter(w -> w.getWithdrawalStatus() == PartnerWithdrawalStatus.PENDING)
                .map(w -> w.getAmount() != null ? w.getAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        model.addAttribute("withdrawals", withdrawals);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("paidCount", paidCount);
        model.addAttribute("rejectedCount", rejectedCount);
        model.addAttribute("pendingAmount", pendingAmount);
        return "admin/withdrawals";
    }

    /** GET /admin/withdrawals/export-excel — Xuất danh sách yêu cầu rút tiền */
    @GetMapping("/withdrawals/export-excel")
    public ResponseEntity<byte[]> exportWithdrawalsExcel() {
        try {
            List<PartnerWithdrawalRequest> withdrawals = partnerWalletService.getAllWithdrawalsForAdmin();
            byte[] bytes = excelExportService.exportWithdrawals(withdrawals);

            return ResponseEntity.ok()
                    .contentType(XLSX_MEDIA_TYPE)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"partner-withdrawals.xlsx\"")
                    .body(bytes);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @PostMapping("/withdrawals/{id}/mark-paid")
    public String markWithdrawalPaid(@PathVariable Long id,
                                     @RequestParam(required = false) String adminNote,
                                     Authentication auth,
                                     RedirectAttributes ra) {
        try {
            User admin = getCurrentAdmin(auth);
            PartnerWithdrawalRequest request = partnerWalletService.markWithdrawalPaid(id, admin, adminNote);
            logAction(auth, "MARK_WITHDRAWAL_PAID", "WITHDRAWAL", id,
                    "Ghi nhận đã xử lý yêu cầu rút " + request.getRequestCode(), adminNote);
            ra.addFlashAttribute("successMessage",
                    "✅ Đã ghi nhận xử lý yêu cầu rút " + request.getRequestCode() + "!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/withdrawals";
    }

    @PostMapping("/withdrawals/{id}/reject")
    public String rejectWithdrawal(@PathVariable Long id,
                                   @RequestParam(required = false) String adminNote,
                                   Authentication auth,
                                   RedirectAttributes ra) {
        try {
            User admin = getCurrentAdmin(auth);
            PartnerWithdrawalRequest request = partnerWalletService.rejectWithdrawal(id, admin, adminNote);
            logAction(auth, "REJECT_WITHDRAWAL", "WITHDRAWAL", id,
                    "Từ chối yêu cầu rút " + request.getRequestCode(), adminNote);
            ra.addFlashAttribute("successMessage",
                    "✅ Đã từ chối yêu cầu " + request.getRequestCode() + " và hoàn tiền về ví Partner!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/withdrawals";
    }

    // ─── Travel Posts Management ──────────────────────────────────────────────

    /**
     * GET /admin/travel-posts — Trang quản lý nội dung du lịch (CMS mini).
     * Admin xem toàn bộ bài viết (cả ẩn), có thể thêm/ẩn/xóa.
     * User/Guest không thấy trang này — bảo vệ bởi Spring Security.
     */
    @GetMapping("/travel-posts")
    public String travelPosts(Model model) {
        List<TravelPost> posts = travelPostService.getAllForAdmin();
        long visibleCount = posts.stream()
                .filter(p -> p.getStatus() == TravelPost.Status.VISIBLE).count();
        long hiddenCount  = posts.stream()
                .filter(p -> p.getStatus() == TravelPost.Status.HIDDEN).count();

        model.addAttribute("posts",        posts);
        model.addAttribute("totalCount",   (long) posts.size());
        model.addAttribute("visibleCount", visibleCount);
        model.addAttribute("hiddenCount",  hiddenCount);
        return "admin/travel-posts";
    }

    @GetMapping("/places")
    public String places() {
        return "redirect:/admin/dashboard";
    }

    @GetMapping("/support")
    public String support(@RequestParam(required = false, defaultValue = "all") String tab,
                          Model model) {
        List<SupportTicket> allTickets = supportTicketService.getAllTicketsForAdmin();

        // Tab filter
        List<SupportTicket> tickets = switch (tab) {
            case "partner"   -> supportTicketService.getTicketsByRole("PARTNER");
            case "user"      -> {
                List<SupportTicket> u = new java.util.ArrayList<>();
                u.addAll(supportTicketService.getTicketsByRole("USER"));
                u.addAll(supportTicketService.getTicketsByRole("GUEST"));
                u.sort(java.util.Comparator.comparing(SupportTicket::getCreatedAt).reversed());
                yield u;
            }
            case "open"      -> allTickets.stream().filter(t -> "OPEN".equals(t.getStatus())).toList();
            case "responded" -> allTickets.stream().filter(t -> "RESPONDED".equals(t.getStatus())).toList();
            case "closed"    -> allTickets.stream().filter(t -> "CLOSED".equals(t.getStatus())).toList();
            default          -> allTickets;
        };

        long openCount       = allTickets.stream().filter(t -> "OPEN".equals(t.getStatus())).count();
        long respondedCount  = allTickets.stream().filter(t -> "RESPONDED".equals(t.getStatus())).count();
        long closedCount     = allTickets.stream().filter(t -> "CLOSED".equals(t.getStatus())).count();
        long partnerCount    = allTickets.stream().filter(t -> "PARTNER".equals(t.getRequesterRole())).count();
        long userGuestCount  = allTickets.stream().filter(t -> !"PARTNER".equals(t.getRequesterRole())).count();

        model.addAttribute("tickets",        tickets);
        model.addAttribute("allCount",       (long) allTickets.size());
        model.addAttribute("openCount",      openCount);
        model.addAttribute("respondedCount", respondedCount);
        model.addAttribute("closedCount",    closedCount);
        model.addAttribute("partnerCount",   partnerCount);
        model.addAttribute("userGuestCount", userGuestCount);
        model.addAttribute("activeTab",      tab);
        return "admin/support";
    }

    /** POST /admin/support/{id}/respond — Admin phản hồi ticket */
    @PostMapping("/support/{id}/respond")
    public String respondToTicket(@PathVariable Long id,
                                  @RequestParam String adminResponse,
                                  Authentication auth,
                                  RedirectAttributes ra) {
        try {
            supportTicketService.respondToTicket(id, adminResponse);
            logAction(auth, "RESPOND_TICKET", "TICKET", id, "Phản hồi ticket #" + id, null);
            ra.addFlashAttribute("successMessage", "✅ Đã gửi phản hồi cho ticket #" + id + "!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/support";
    }


    /** POST /admin/support/{id}/close — Admin đóng ticket */
    @PostMapping("/support/{id}/close")
    public String closeTicket(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            supportTicketService.closeTicket(id);
            logAction(auth, "CLOSE_TICKET", "TICKET", id, "Đóng ticket #" + id, null);
            ra.addFlashAttribute("successMessage", "✅ Đã đóng ticket #" + id + "!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/support";
    }

    /** POST /admin/support/{id}/reopen — Admin mở lại ticket đã đóng */
    @PostMapping("/support/{id}/reopen")
    public String reopenTicket(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            supportTicketService.reopenTicket(id);
            logAction(auth, "REOPEN_TICKET", "TICKET", id, "Mở lại ticket #" + id, null);
            ra.addFlashAttribute("successMessage", "🔄 Đã mở lại ticket #" + id + "!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/support";
    }

    // ─── Review Management ────────────────────────────────────────────────────

    @GetMapping("/reviews")
    public String reviews(Model model) {
        List<Review> reviews = reviewService.getAllReviewsForAdmin();
        long visibleCount = reviews.stream().filter(r -> !Boolean.TRUE.equals(r.getIsHidden())).count();
        long hiddenCount  = reviews.stream().filter(r ->  Boolean.TRUE.equals(r.getIsHidden())).count();
        double avgRating  = reviews.stream().filter(r -> !Boolean.TRUE.equals(r.getIsHidden()))
                .mapToInt(Review::getRating).average().orElse(0.0);
        model.addAttribute("reviews",      reviews);
        model.addAttribute("totalCount",   (long) reviews.size());
        model.addAttribute("visibleCount", visibleCount);
        model.addAttribute("hiddenCount",  hiddenCount);
        model.addAttribute("avgRating",    Math.round(avgRating * 10.0) / 10.0);
        return "admin/reviews";
    }

    @PostMapping("/reviews/{id}/delete")
    public String deleteReview(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            reviewService.hideReview(id);
            logAction(auth, "HIDE_REVIEW", "REVIEW", id, "Ẩn đánh giá #" + id, null);
            ra.addFlashAttribute("successMessage", "✅ Đã ẩn đánh giá thành công!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/reviews";
    }

    @PostMapping("/reviews/{id}/unhide")
    public String unhideReview(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            reviewService.unhideReview(id);
            logAction(auth, "UNHIDE_REVIEW", "REVIEW", id, "Hiện lại đánh giá #" + id, null);
            ra.addFlashAttribute("successMessage", "✅ Đã hiện lại đánh giá!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/reviews";
    }

    // ─── Audit Log ────────────────────────────────────────────────────────────

    @GetMapping("/audit-log")
    public String auditLog(Model model) {
        List<AdminActionLog> logs = actionLogRepository.findAllByOrderByCreatedAtDesc();
        model.addAttribute("logs", logs);
        model.addAttribute("totalCount", (long) logs.size());
        return "admin/audit-log";
    }

    // ─── Availability ─────────────────────────────────────────────────────────

    @GetMapping("/availability")
    public String availability(
            @RequestParam(required = false) String checkIn,
            @RequestParam(required = false) String checkOut,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String propertyType,
            @RequestParam(required = false) Long ownerId,
            Model model) {

        LocalDate ciDate = null;
        LocalDate coDate = null;
        List<RoomAvailabilityDto> results = null;
        AvailabilityService.AvailabilitySummary summary = null;
        String errorMsg = null;

        if (checkIn != null && !checkIn.isBlank() && checkOut != null && !checkOut.isBlank()) {
            try {
                ciDate = LocalDate.parse(checkIn);
                coDate = LocalDate.parse(checkOut);
                if (!coDate.isAfter(ciDate)) {
                    errorMsg = "Ngày trả phòng phải sau ngày nhận phòng!";
                } else {
                    results = availabilityService.checkAvailabilityForAdmin(
                            ciDate, coDate, city, propertyType, ownerId);
                    summary = availabilityService.buildSummary(results);
                }
            } catch (Exception e) {
                errorMsg = "Ngày không hợp lệ. Vui lòng chọn lại!";
            }
        }

        // Danh sách partner cho bộ lọc
        List<User> partners = userRepository.findAll().stream()
                .filter(u -> u.getRole() == User.Role.PARTNER)
                .sorted((a, b) -> {
                    String na = a.getName() != null ? a.getName() : a.getEmail();
                    String nb = b.getName() != null ? b.getName() : b.getEmail();
                    return na.compareToIgnoreCase(nb);
                })
                .collect(java.util.stream.Collectors.toList());

        long pendingCount = bookingService.countByStatus(BookingStatus.PENDING_ADMIN_APPROVAL);

        model.addAttribute("checkIn",      checkIn);
        model.addAttribute("checkOut",     checkOut);
        model.addAttribute("city",         city);
        model.addAttribute("propertyType", propertyType);
        model.addAttribute("ownerId",      ownerId);
        model.addAttribute("results",      results);
        model.addAttribute("summary",      summary);
        model.addAttribute("errorMsg",     errorMsg);
        model.addAttribute("partners",     partners);
        model.addAttribute("pendingCount", pendingCount);
        return "admin/availability";
    }

    // ─── Quản lý Tour, Danh mục, Lịch trình, Điểm tập trung & Chặng lưu trú ──

    @GetMapping("/tours")
    public String adminTours(Model model) {
        List<TourDtos.TourSummaryDto> tours = tourService != null ? tourService.getAllToursForAdmin() : List.of();
        List<TourDtos.TourCategoryDto> categories = tourService != null ? tourService.getAllCategoriesForAdmin() : List.of();
        List<TravelDestination> destinations = destinationRepository != null
                ? destinationRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc()
                : List.of();

        model.addAttribute("tours", tours);
        model.addAttribute("categories", categories);
        model.addAttribute("destinations", destinations);
        model.addAttribute("totalTours", (long) tours.size());
        model.addAttribute("activeTours", tours.stream().filter(t -> "ACTIVE".equals(t.status())).count());
        model.addAttribute("comboTours", tours.stream().filter(t -> !"DAY_TOUR".equals(t.tourType())).count());
        model.addAttribute("dayTours", tours.stream().filter(t -> "DAY_TOUR".equals(t.tourType())).count());
        return "admin/tours";
    }

    @PostMapping("/tour-categories/create")
    public String createTourCategory(
            @RequestParam String code,
            @RequestParam String name,
            @RequestParam(required = false) String description,
            @RequestParam(defaultValue = "10") Integer displayOrder,
            Authentication auth, RedirectAttributes ra) {
        try {
            TourDtos.TourCategoryDto created = tourService.createCategory(
                    new TourDtos.TourCategoryUpsertRequest(code, name, description, displayOrder, true));
            logAction(auth, "CREATE_TOUR_CATEGORY", "TOUR_CATEGORY", created.id(),
                    "Tạo danh mục tour " + created.code(), null);
            ra.addFlashAttribute("successMessage", "✅ Đã tạo danh mục Tour: " + created.name());
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours";
    }

    @PostMapping("/tour-categories/{id}/toggle")
    public String toggleTourCategory(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            TourDtos.TourCategoryDto cat = tourService.toggleCategory(id);
            logAction(auth, "TOGGLE_TOUR_CATEGORY", "TOUR_CATEGORY", id,
                    "Đổi trạng thái danh mục " + cat.code() + " → " + (cat.active() ? "ACTIVE" : "OFF"), null);
            ra.addFlashAttribute("successMessage", "✅ Cập nhật danh mục " + cat.name());
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours";
    }

    @PostMapping("/tours/create")
    public String createTourFromWeb(
            @RequestParam String tourCode,
            @RequestParam String name,
            @RequestParam TourType tourType,
            @RequestParam(required = false) Long categoryId,
            @RequestParam String departureLocation,
            @RequestParam String destinationSummary,
            @RequestParam(required = false) Long primaryDestinationId,
            @RequestParam(required = false) List<Long> destinationIds,
            @RequestParam Integer days,
            @RequestParam Integer nights,
            @RequestParam BigDecimal baseAdultPrice,
            @RequestParam(required = false) BigDecimal baseChildPrice,
            @RequestParam(required = false) BigDecimal baseInfantPrice,
            @RequestParam(required = false) String childPricingType,
            @RequestParam(required = false) BigDecimal childPricePercentage,
            @RequestParam(required = false) BigDecimal infantPricePercentage,
            @RequestParam(required = false) Integer infantMaxAge,
            @RequestParam(required = false) Integer childMinAge,
            @RequestParam(required = false) Integer adultMinAge,
            @RequestParam(defaultValue = "false") boolean infantConsumesSlot,
            @RequestParam(defaultValue = "true") boolean childConsumesSlot,
            @RequestParam Integer defaultMaxGuests,
            @RequestParam(defaultValue = "72") Integer freeCancelHoursBefore,
            @RequestParam(defaultValue = "ACTIVE") TourStatus status,
            @RequestParam(required = false) String transportMode,
            @RequestParam(required = false) String thumbnailUrl,
            @RequestParam(required = false) String shortDescription,
            @RequestParam(required = false) String cancellationPolicy,
            @RequestParam(required = false) String includedServices,
            @RequestParam(required = false) String excludedServices,
            @RequestParam(required = false) String firstDepartureDate,
            @RequestParam(required = false) String firstDepartureTime,
            @RequestParam(required = false) String firstMeetingPoint,
            Authentication auth, RedirectAttributes ra) {
        try {
            com.travelmate.entity.enums.ChildPricingType parsedChildType = parseChildPricingType(childPricingType);
            List<TourDtos.TourDepartureUpsertRequest> initialDeps = new ArrayList<>();
            if (firstDepartureDate != null && !firstDepartureDate.isBlank()) {
                initialDeps.add(new TourDtos.TourDepartureUpsertRequest(
                        null,
                        LocalDate.parse(firstDepartureDate),
                        firstDepartureTime != null && !firstDepartureTime.isBlank() ? firstDepartureTime : "06:30",
                        firstMeetingPoint != null && !firstMeetingPoint.isBlank() ? firstMeetingPoint : departureLocation,
                        baseAdultPrice,
                        baseChildPrice,
                        defaultMaxGuests,
                        TourDepartureStatus.OPEN,
                        null,
                        null, null, null,
                        baseInfantPrice, null, null, null, null, Boolean.TRUE
                ));
            }
            TourDtos.TourUpsertRequest req = new TourDtos.TourUpsertRequest(
                    tourCode, name, null, tourType, departureLocation, destinationSummary,
                    primaryDestinationId, destinationSummary, shortDescription, shortDescription,
                    thumbnailUrl, List.of(), null, days, nights, tourType != TourType.DAY_TOUR,
                    null, transportMode, "TravelMate Experience", includedServices, excludedServices,
                    baseAdultPrice, baseChildPrice, defaultMaxGuests, cancellationPolicy,
                    freeCancelHoursBefore, status, false, List.of(), initialDeps, categoryId, destinationIds,
                    baseInfantPrice, parsedChildType, childPricePercentage, infantPricePercentage,
                    infantMaxAge, childMinAge, adultMinAge, infantConsumesSlot, childConsumesSlot, Boolean.TRUE
            );
            TourDtos.TourDetailDto created = tourService.createTour(req);
            logAction(auth, "CREATE_TOUR", "TOUR", created.id(), "Tạo tour " + created.tourCode(), null);
            ra.addFlashAttribute("successMessage", "✅ Tạo tour " + created.tourCode() + " thành công!");
            return "redirect:/admin/tours/" + created.id();
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
            return "redirect:/admin/tours";
        }
    }

    @GetMapping("/tours/{id}")
    public String adminTourDetail(@PathVariable Long id, Model model, RedirectAttributes ra) {
        try {
            TourDtos.TourDetailDto tour = tourService.getTourDetailForAdmin(id);
            TourLinkDtos.TourStayOptionsResponse stayOverview = tourLinkService.getAdminStayLinksOverview(id, null);
            List<TourDtos.TourCategoryDto> categories = tourService.getAllCategoriesForAdmin();
            List<TravelDestination> destinations = destinationRepository != null
                    ? destinationRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc()
                    : List.of();
            List<Accommodation> approvedAccs = accommodationRepository != null
                    ? accommodationRepository.findAll().stream()
                        .filter(a -> a.getApprovalStatus() == ApprovalStatus.APPROVED)
                        .toList()
                    : List.of();
            java.util.Set<Long> selectedDestIds = new java.util.HashSet<>();
            if (tour.destinations() != null) {
                tour.destinations().forEach(d -> selectedDestIds.add(d.id()));
            }

            model.addAttribute("tour", tour);
            model.addAttribute("stayOverview", stayOverview);
            model.addAttribute("categories", categories);
            model.addAttribute("destinations", destinations);
            model.addAttribute("approvedAccommodations", approvedAccs);
            model.addAttribute("selectedDestinationIds", selectedDestIds);
            return "admin/tour-detail";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
            return "redirect:/admin/tours";
        }
    }

    @PostMapping("/tours/{id}/update")
    public String updateTourFromWeb(
            @PathVariable Long id,
            @RequestParam String tourCode,
            @RequestParam String name,
            @RequestParam TourType tourType,
            @RequestParam(required = false) Long categoryId,
            @RequestParam String departureLocation,
            @RequestParam String destinationSummary,
            @RequestParam(required = false) Long primaryDestinationId,
            @RequestParam(required = false) List<Long> destinationIds,
            @RequestParam Integer days,
            @RequestParam Integer nights,
            @RequestParam BigDecimal baseAdultPrice,
            @RequestParam(required = false) BigDecimal baseChildPrice,
            @RequestParam(required = false) BigDecimal baseInfantPrice,
            @RequestParam(required = false) String childPricingType,
            @RequestParam(required = false) BigDecimal childPricePercentage,
            @RequestParam(required = false) BigDecimal infantPricePercentage,
            @RequestParam(required = false) Integer infantMaxAge,
            @RequestParam(required = false) Integer childMinAge,
            @RequestParam(required = false) Integer adultMinAge,
            @RequestParam(defaultValue = "false") boolean infantConsumesSlot,
            @RequestParam(defaultValue = "true") boolean childConsumesSlot,
            @RequestParam Integer defaultMaxGuests,
            @RequestParam(defaultValue = "72") Integer freeCancelHoursBefore,
            @RequestParam TourStatus status,
            @RequestParam(required = false) String transportMode,
            @RequestParam(required = false) String thumbnailUrl,
            @RequestParam(defaultValue = "false") boolean featured,
            @RequestParam(required = false) String shortDescription,
            @RequestParam(required = false) String cancellationPolicy,
            @RequestParam(required = false) String includedServices,
            @RequestParam(required = false) String excludedServices,
            Authentication auth, RedirectAttributes ra) {
        try {
            TourDtos.TourDetailDto existing = tourService.getTourDetailForAdmin(id);
            com.travelmate.entity.enums.ChildPricingType parsedChildType = parseChildPricingType(childPricingType);
            TourDtos.TourUpsertRequest req = new TourDtos.TourUpsertRequest(
                    tourCode, name, existing.slug(), tourType, departureLocation, destinationSummary,
                    primaryDestinationId, destinationSummary, shortDescription, existing.description(),
                    thumbnailUrl, existing.galleryUrls(), null, days, nights, tourType != TourType.DAY_TOUR,
                    existing.highlights(), transportMode, existing.organizerName(), includedServices, excludedServices,
                    baseAdultPrice, baseChildPrice, defaultMaxGuests, cancellationPolicy,
                    freeCancelHoursBefore, status, featured, List.of(), List.of(), categoryId, destinationIds,
                    baseInfantPrice, parsedChildType, childPricePercentage, infantPricePercentage,
                    infantMaxAge, childMinAge, adultMinAge, infantConsumesSlot, childConsumesSlot, Boolean.TRUE
            );
            tourService.updateTour(id, req);
            logAction(auth, "UPDATE_TOUR", "TOUR", id, "Cập nhật thông tin tour " + tourCode, null);
            ra.addFlashAttribute("successMessage", "✅ Đã lưu cập nhật thông tin Tour.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours/" + id;
    }

    private com.travelmate.entity.enums.ChildPricingType parseChildPricingType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return com.travelmate.entity.enums.ChildPricingType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @PostMapping("/tours/{id}/status")
    public String updateTourStatusFromWeb(
            @PathVariable Long id,
            @RequestParam TourStatus status,
            Authentication auth, RedirectAttributes ra) {
        try {
            TourDtos.TourSummaryDto updated = tourService.updateTourStatus(id, status);
            logAction(auth, "UPDATE_TOUR_STATUS", "TOUR", id, "Đổi trạng thái tour → " + status.name(), null);
            ra.addFlashAttribute("successMessage", "✅ Tour " + updated.tourCode() + " → " + status.name());
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours";
    }

    @PostMapping("/tours/{id}/delete")
    public String deleteOrDeactivateTourFromWeb(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            boolean deleted = tourService.deleteTourOrDeactivate(id);
            String msg = deleted ? "Đã xóa Tour chưa phát sinh giao dịch."
                    : "Tour đã có giao dịch — đã ngừng mở bán (INACTIVE) để bảo toàn lịch sử.";
            logAction(auth, deleted ? "DELETE_TOUR" : "DEACTIVATE_TOUR", "TOUR", id, msg, null);
            ra.addFlashAttribute("successMessage", "✅ " + msg);
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours";
    }

    @PostMapping("/tours/{id}/itinerary")
    public String replaceTourItineraryFromWeb(
            @PathVariable Long id,
            @RequestParam(required = false) List<Integer> dayNumber,
            @RequestParam(required = false) List<String> title,
            @RequestParam(required = false) List<String> destinationCity,
            @RequestParam(required = false) List<String> attractions,
            @RequestParam(required = false) List<String> meals,
            @RequestParam(required = false) List<String> stayCity,
            @RequestParam(required = false) List<String> description,
            Authentication auth, RedirectAttributes ra) {
        try {
            List<TourDtos.TourItineraryDayInput> rows = new ArrayList<>();
            if (dayNumber != null && title != null) {
                for (int i = 0; i < dayNumber.size(); i++) {
                    if (title.get(i) == null || title.get(i).isBlank()) {
                        continue;
                    }
                    rows.add(new TourDtos.TourItineraryDayInput(
                            dayNumber.get(i),
                            title.get(i),
                            destinationCity != null && i < destinationCity.size() ? destinationCity.get(i) : null,
                            attractions != null && i < attractions.size() ? attractions.get(i) : null,
                            meals != null && i < meals.size() ? meals.get(i) : null,
                            stayCity != null && i < stayCity.size() ? stayCity.get(i) : null,
                            description != null && i < description.size() ? description.get(i) : null
                    ));
                }
            }
            tourService.replaceItineraryDaysForTour(id, rows);
            logAction(auth, "UPDATE_TOUR_ITINERARY", "TOUR", id, "Cập nhật " + rows.size() + " ngày lịch trình", null);
            ra.addFlashAttribute("successMessage", "✅ Đã lưu lịch trình (" + rows.size() + " ngày).");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours/" + id;
    }

    @PostMapping("/tours/{tourId}/departures/create")
    public String createTourDepartureFromWeb(
            @PathVariable Long tourId,
            @RequestParam String departureDate,
            @RequestParam(required = false) String departureTime,
            @RequestParam String meetingPoint,
            @RequestParam(required = false) Double meetingLatitude,
            @RequestParam(required = false) Double meetingLongitude,
            @RequestParam(required = false) BigDecimal adultPrice,
            @RequestParam(required = false) BigDecimal childPrice,
            @RequestParam(required = false) BigDecimal infantPrice,
            @RequestParam(required = false) BigDecimal adultPriceOverride,
            @RequestParam(required = false) BigDecimal childPriceOverride,
            @RequestParam(required = false) BigDecimal infantPriceOverride,
            @RequestParam(required = false) BigDecimal childPricePercentageOverride,
            @RequestParam(defaultValue = "false") boolean inheritTourPrices,
            @RequestParam Integer maxCapacity,
            Authentication auth, RedirectAttributes ra) {
        try {
            boolean verified = meetingLatitude != null && meetingLongitude != null;
            TourDtos.TourDepartureDto dep = tourService.createDeparture(tourId, new TourDtos.TourDepartureUpsertRequest(
                    null, LocalDate.parse(departureDate), departureTime, meetingPoint,
                    adultPrice, childPrice, maxCapacity, TourDepartureStatus.OPEN, null,
                    meetingLatitude, meetingLongitude, verified,
                    infantPrice, adultPriceOverride, childPriceOverride, infantPriceOverride,
                    childPricePercentageOverride, inheritTourPrices));
            logAction(auth, "CREATE_TOUR_DEPARTURE", "TOUR_DEPARTURE", dep.id(),
                    "Thêm lịch khởi hành " + dep.departureCode(), null);
            ra.addFlashAttribute("successMessage", "✅ Đã thêm lịch khởi hành " + dep.departureCode());
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours/" + tourId;
    }

    @PostMapping("/tours/{tourId}/departures/{departureId}/update")
    public String updateTourDepartureFromWeb(
            @PathVariable Long tourId,
            @PathVariable Long departureId,
            @RequestParam String departureDate,
            @RequestParam(required = false) String departureTime,
            @RequestParam String meetingPoint,
            @RequestParam(required = false) Double meetingLatitude,
            @RequestParam(required = false) Double meetingLongitude,
            @RequestParam(required = false) BigDecimal adultPrice,
            @RequestParam(required = false) BigDecimal childPrice,
            @RequestParam(required = false) BigDecimal infantPrice,
            @RequestParam(required = false) BigDecimal adultPriceOverride,
            @RequestParam(required = false) BigDecimal childPriceOverride,
            @RequestParam(required = false) BigDecimal infantPriceOverride,
            @RequestParam(required = false) BigDecimal childPricePercentageOverride,
            @RequestParam(defaultValue = "false") boolean inheritTourPrices,
            @RequestParam Integer maxCapacity,
            @RequestParam TourDepartureStatus status,
            Authentication auth, RedirectAttributes ra) {
        try {
            boolean verified = meetingLatitude != null && meetingLongitude != null;
            TourDtos.TourDepartureDto dep = tourService.updateDeparture(departureId, new TourDtos.TourDepartureUpsertRequest(
                    null, LocalDate.parse(departureDate), departureTime, meetingPoint,
                    adultPrice, childPrice, maxCapacity, status, null,
                    meetingLatitude, meetingLongitude, verified,
                    infantPrice, adultPriceOverride, childPriceOverride, infantPriceOverride,
                    childPricePercentageOverride, inheritTourPrices));
            logAction(auth, "UPDATE_TOUR_DEPARTURE", "TOUR_DEPARTURE", departureId,
                    "Cập nhật lịch khởi hành " + dep.departureCode(), null);
            ra.addFlashAttribute("successMessage", "✅ Đã cập nhật lịch khởi hành " + dep.departureCode());
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours/" + tourId;
    }

    @PostMapping("/tours/{tourId}/departures/{departureId}/cancel")
    public String cancelDepartureFromWeb(
            @PathVariable Long tourId,
            @PathVariable Long departureId,
            Authentication auth, RedirectAttributes ra) {
        try {
            int count = tripBookingService.cancelDepartureAndAffectedOrdersByAdmin(
                    departureId, "Ban điều hành hủy đợt khởi hành (hoàn 100%)");
            logAction(auth, "CANCEL_TOUR_DEPARTURE", "TOUR_DEPARTURE", departureId,
                    "Hủy lịch khởi hành & hoàn 100% cho " + count + " đơn", null);
            ra.addFlashAttribute("successMessage", "✅ Đã hủy lịch khởi hành và xử lý " + count + " đơn liên quan.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours/" + tourId;
    }

    @PostMapping("/tours/{tourId}/departures/{departureId}/delete")
    public String deleteDepartureFromWeb(
            @PathVariable Long tourId,
            @PathVariable Long departureId,
            Authentication auth, RedirectAttributes ra) {
        try {
            tourService.deleteDepartureIfUnused(departureId);
            logAction(auth, "DELETE_TOUR_DEPARTURE", "TOUR_DEPARTURE", departureId,
                    "Xóa lịch khởi hành chưa có giao dịch", null);
            ra.addFlashAttribute("successMessage", "✅ Đã xóa lịch khởi hành.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours/" + tourId;
    }

    @PostMapping("/tours/{tourId}/segments")
    public String saveStaySegmentsFromWeb(
            @PathVariable Long tourId,
            @RequestParam(required = false) List<Integer> segmentOrder,
            @RequestParam(required = false) List<String> title,
            @RequestParam(required = false) List<String> destinationCity,
            @RequestParam(required = false) List<Integer> checkInOffsetDays,
            @RequestParam(required = false) List<Integer> nights,
            @RequestParam(required = false) List<Boolean> requiredStay,
            @RequestParam(required = false) List<Boolean> stayIncludedInTourPrice,
            @RequestParam(required = false) List<String> note,
            Authentication auth, RedirectAttributes ra) {
        try {
            List<TourLinkDtos.StaySegmentUpsertRequest> segs = new ArrayList<>();
            if (segmentOrder != null && title != null && destinationCity != null) {
                for (int i = 0; i < segmentOrder.size(); i++) {
                    if (title.get(i) == null || title.get(i).isBlank() || destinationCity.get(i) == null || destinationCity.get(i).isBlank()) {
                        continue;
                    }
                    segs.add(new TourLinkDtos.StaySegmentUpsertRequest(
                            segmentOrder.get(i),
                            title.get(i),
                            destinationCity.get(i),
                            null,
                            checkInOffsetDays != null && i < checkInOffsetDays.size() ? checkInOffsetDays.get(i) : 0,
                            nights != null && i < nights.size() ? nights.get(i) : 1,
                            requiredStay != null && i < requiredStay.size() ? requiredStay.get(i) : true,
                            note != null && i < note.size() ? note.get(i) : null,
                            stayIncludedInTourPrice != null && i < stayIncludedInTourPrice.size() ? stayIncludedInTourPrice.get(i) : false
                    ));
                }
            }
            tourLinkService.replaceStaySegments(tourId, segs);
            logAction(auth, "UPDATE_TOUR_SEGMENTS", "TOUR", tourId,
                    "Cập nhật " + segs.size() + " chặng lưu trú", null);
            ra.addFlashAttribute("successMessage", "✅ Đã lưu cấu hình " + segs.size() + " chặng lưu trú.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours/" + tourId;
    }

    @PostMapping("/tours/{tourId}/links/add")
    public String addAccommodationLinkFromWeb(
            @PathVariable Long tourId,
            @RequestParam(required = false) Long segmentId,
            @RequestParam Long accommodationId,
            @RequestParam(defaultValue = "STANDARD") TourAccommodationRole packageRole,
            @RequestParam(defaultValue = "0") BigDecimal comboDiscountPercent,
            @RequestParam(required = false) String specialNote,
            Authentication auth, RedirectAttributes ra) {
        try {
            tourLinkService.linkAccommodation(tourId, new TourLinkDtos.LinkAccommodationRequest(
                    segmentId, accommodationId, null, packageRole, comboDiscountPercent,
                    1, false, true, specialNote));
            logAction(auth, "LINK_TOUR_ACCOMMODATION", "TOUR", tourId,
                    "Liên kết cơ sở #" + accommodationId + " vào tour #" + tourId, null);
            ra.addFlashAttribute("successMessage", "✅ Đã liên kết cơ sở lưu trú vào Tour.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours/" + tourId;
    }

    @PostMapping("/tours/{tourId}/links/{linkId}/delete")
    public String removeAccommodationLinkFromWeb(
            @PathVariable Long tourId,
            @PathVariable Long linkId,
            Authentication auth, RedirectAttributes ra) {
        try {
            tourLinkService.unlinkAccommodation(tourId, linkId);
            logAction(auth, "UNLINK_TOUR_ACCOMMODATION", "TOUR", tourId,
                    "Gỡ liên kết link #" + linkId, null);
            ra.addFlashAttribute("successMessage", "✅ Đã gỡ liên kết cơ sở lưu trú.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tours/" + tourId;
    }

    // ─── Quản lý Đơn Tổng TripOrder & Hoàn tiền ───────────────────────────────

    @GetMapping("/trip-orders")
    public String adminTripOrders(@RequestParam(required = false) String status, Model model) {
        List<TripOrderDtos.TripOrderSummaryDto> allOrders = tripBookingService != null
                ? tripBookingService.getAllTripOrdersForAdmin(null) : List.of();
        List<TripOrderDtos.TripOrderSummaryDto> filtered = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status))
                ? tripBookingService.getAllTripOrdersForAdmin(status)
                : allOrders;

        model.addAttribute("tripOrders", filtered);
        model.addAttribute("statusFilter", status);
        model.addAttribute("totalOrders", (long) allOrders.size());
        model.addAttribute("pendingCount", allOrders.stream().filter(o -> "PENDING_PAYMENT".equals(o.orderStatus())).count());
        model.addAttribute("confirmedCount", allOrders.stream().filter(o -> "CONFIRMED".equals(o.orderStatus())).count());
        model.addAttribute("completedCount", allOrders.stream().filter(o -> "COMPLETED".equals(o.orderStatus())).count());
        model.addAttribute("refundPendingCount", allOrders.stream().filter(o -> "REFUND_PENDING".equals(o.paymentStatus())).count());
        return "admin/trip-orders";
    }

    @GetMapping("/trip-orders/{id}")
    public String adminTripOrderDetail(@PathVariable Long id, Model model, RedirectAttributes ra) {
        try {
            TripOrderDtos.TripOrderDetailDto order = tripBookingService.getTripOrderDetailForAdmin(id);
            List<AdminActionLog> logs = actionLogRepository
                    .findByTargetTypeAndTargetIdOrderByCreatedAtDesc("TRIP_ORDER", id);
            model.addAttribute("order", order);
            model.addAttribute("actionLogs", logs);
            return "admin/trip-order-detail";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
            return "redirect:/admin/trip-orders";
        }
    }

    @PostMapping("/trip-orders/{id}/complete")
    public String completeTripOrderFromWeb(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            TripOrderDtos.TripOrderDetailDto res = tripBookingService.markTripOrderCompleted(id);
            logAction(auth, "COMPLETE_TRIP_ORDER", "TRIP_ORDER", id, "Hoàn thành đơn " + res.tripCode(), null);
            ra.addFlashAttribute("successMessage", "✅ Đã đánh dấu hoàn thành đơn " + res.tripCode());
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/trip-orders/" + id;
    }

    @PostMapping("/trip-orders/{id}/cancel")
    public String cancelTripOrderFromWeb(
            @PathVariable Long id,
            @RequestParam(required = false) String reason,
            @RequestParam(defaultValue = "true") boolean fullRefund,
            Authentication auth, RedirectAttributes ra) {
        try {
            TripOrderDtos.TripOrderDetailDto res = tripBookingService.cancelTripOrderByAdmin(id, reason, fullRefund);
            logAction(auth, "CANCEL_TRIP_ORDER", "TRIP_ORDER", id,
                    "Admin hủy đơn " + res.tripCode() + (fullRefund ? " (hoàn 100%)" : " (theo chính sách)"), reason);
            ra.addFlashAttribute("successMessage", "✅ Đã hủy đơn " + res.tripCode());
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/trip-orders/" + id;
    }

    @PostMapping("/trip-orders/{id}/mark-refunded")
    public String markTripOrderRefundedFromWeb(
            @PathVariable Long id,
            @RequestParam(required = false) String note,
            Authentication auth, RedirectAttributes ra) {
        try {
            TripOrderDtos.TripOrderDetailDto res = tripBookingService.markTripOrderRefundedByAdmin(id, note);
            logAction(auth, "MARK_TRIP_ORDER_REFUNDED", "TRIP_ORDER", id, "Xác nhận hoàn tiền " + res.tripCode(), note);
            ra.addFlashAttribute("successMessage", "✅ Đã ghi nhận hoàn tiền cho " + res.tripCode());
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/trip-orders/" + id;
    }

    // ─── Quản lý Đánh giá Tour ────────────────────────────────────────────────

    @GetMapping("/tour-reviews")
    public String adminTourReviews(Model model) {
        List<TourDtos.TourReviewDto> reviews = tourReviewService != null
                ? tourReviewService.getAllReviewsForAdmin(null) : List.of();
        long total = reviews.size();
        long hidden = reviews.stream().filter(TourDtos.TourReviewDto::hidden).count();
        long visible = total - hidden;
        double avg = reviews.stream().filter(r -> !r.hidden() && r.rating() != null)
                .mapToInt(TourDtos.TourReviewDto::rating).average().orElse(0.0);

        model.addAttribute("reviews", reviews);
        model.addAttribute("totalCount", total);
        model.addAttribute("visibleCount", visible);
        model.addAttribute("hiddenCount", hidden);
        model.addAttribute("avgRating", String.format(java.util.Locale.ROOT, "%.1f", avg));
        return "admin/tour-reviews";
    }

    @PostMapping("/tour-reviews/{id}/hide")
    public String hideTourReviewFromWeb(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            tourReviewService.setReviewHiddenByAdmin(id, true);
            logAction(auth, "HIDE_TOUR_REVIEW", "TOUR_REVIEW", id, "Ẩn đánh giá tour #" + id, null);
            ra.addFlashAttribute("successMessage", "✅ Đã ẩn đánh giá tour.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tour-reviews";
    }

    @PostMapping("/tour-reviews/{id}/unhide")
    public String unhideTourReviewFromWeb(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            tourReviewService.setReviewHiddenByAdmin(id, false);
            logAction(auth, "UNHIDE_TOUR_REVIEW", "TOUR_REVIEW", id, "Hiện lại đánh giá tour #" + id, null);
            ra.addFlashAttribute("successMessage", "✅ Đã hiện lại đánh giá tour.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "❌ " + e.getMessage());
        }
        return "redirect:/admin/tour-reviews";
    }
}
