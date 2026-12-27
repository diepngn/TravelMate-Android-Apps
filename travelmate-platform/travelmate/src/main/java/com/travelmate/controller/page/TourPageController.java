package com.travelmate.controller.page;

import com.travelmate.dto.api.TourDtos.TourCategoryDto;
import com.travelmate.dto.api.TourDtos.TourDepartureDto;
import com.travelmate.dto.api.TourDtos.TourDetailDto;
import com.travelmate.dto.api.TourDtos.TourReviewDto;
import com.travelmate.dto.api.TourDtos.TourSearchCriteria;
import com.travelmate.dto.api.TourDtos.TourSummaryDto;
import com.travelmate.dto.api.TourLinkDtos.TourStayOptionsResponse;
import com.travelmate.dto.api.TripOrderDtos.TripOrderDetailDto;
import com.travelmate.entity.Booking;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.TourType;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.CustomerLocalizationService;
import com.travelmate.service.TourLinkService;
import com.travelmate.service.TourReviewService;
import com.travelmate.service.TourService;
import com.travelmate.service.TripBookingService;
import com.travelmate.service.VnpayService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Controller phục vụ Customer Web Thymeleaf (localhost:8080) cho phân hệ Tour & TripOrder:
 *   GET /tours
 *   GET /tours/{tourId}
 *   GET /tour-booking
 *   GET /trip-orders/{tripOrderId}
 */
@Controller
@RequiredArgsConstructor
public class TourPageController {

    private static final int CATALOG_PAGE_SIZE = 9;

    private final TourService tourService;
    private final TourLinkService tourLinkService;
    private final TripBookingService tripBookingService;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;

    private TourReviewService tourReviewService;
    private VnpayService vnpayService;

    @Autowired(required = false)
    public void setTourReviewService(TourReviewService tourReviewService) {
        this.tourReviewService = tourReviewService;
    }

    @Autowired(required = false)
    public void setVnpayService(VnpayService vnpayService) {
        this.vnpayService = vnpayService;
    }

    @GetMapping("/tours")
    public String toursCatalog(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String destination,
            @RequestParam(required = false) String departureLocation,
            @RequestParam(required = false) String tourType,
            @RequestParam(required = false) String categoryCode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate departureDate,
            @RequestParam(required = false) Integer guests,
            @RequestParam(required = false) Integer adults,
            @RequestParam(required = false) Integer children,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Integer minDays,
            @RequestParam(required = false) Integer maxDays,
            @RequestParam(required = false) Boolean availableOnly,
            @RequestParam(required = false, defaultValue = "FEATURED") String sortBy,
            @RequestParam(required = false, defaultValue = "0") int page,
            Model model) {

        TourType parsedType = null;
        String cleanTourType = tourType != null ? tourType.trim().toUpperCase(Locale.ROOT) : "";
        if (!cleanTourType.isBlank() && !"ALL".equals(cleanTourType)) {
            try {
                parsedType = TourType.valueOf(cleanTourType);
            } catch (IllegalArgumentException ignored) {
                cleanTourType = "";
            }
        }

        Integer effectiveGuests = guests;
        if (effectiveGuests == null && (adults != null || children != null)) {
            effectiveGuests = Math.max(1, (adults != null ? adults : 0) + (children != null ? children : 0));
        }

        TourSearchCriteria criteria = new TourSearchCriteria(
                keyword,
                null,
                destination,
                parsedType,
                departureDate,
                effectiveGuests,
                minPrice,
                maxPrice,
                minDays,
                maxDays,
                null,
                availableOnly,
                null,
                sortBy,
                null,
                categoryCode,
                departureLocation
        );

        List<TourSummaryDto> allMatching = tourService.searchActiveTours(criteria);
        int totalTours = allMatching.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalTours / CATALOG_PAGE_SIZE));
        int currentPage = Math.max(0, Math.min(page, totalPages - 1));
        int fromIdx = currentPage * CATALOG_PAGE_SIZE;
        int toIdx = Math.min(fromIdx + CATALOG_PAGE_SIZE, totalTours);
        List<TourSummaryDto> pageTours = totalTours > 0 ? allMatching.subList(fromIdx, toIdx) : List.of();

        List<TourCategoryDto> categories = tourService.getActiveCategories();
        List<String> departureLocations = tourService.getActiveDepartureLocations();
        List<TourSummaryDto> fallbackTours = pageTours.isEmpty()
                ? tourService.searchActiveTours(new TourSearchCriteria(
                        null, null, null, null, null, null, null, null, null, null, null, true, null, "FEATURED"))
                    .stream().limit(3).toList()
                : List.of();

        model.addAttribute("activeMenu", "tours");
        model.addAttribute("tours", pageTours);
        model.addAttribute("totalTours", totalTours);
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("categories", categories);
        model.addAttribute("departureLocations", departureLocations);
        model.addAttribute("fallbackTours", fallbackTours);

        model.addAttribute("keyword", keyword != null ? keyword.trim() : "");
        model.addAttribute("destination", destination != null ? destination.trim() : "");
        model.addAttribute("departureLocation", departureLocation != null ? departureLocation.trim() : "");
        model.addAttribute("tourType", cleanTourType);
        model.addAttribute("categoryCode", categoryCode != null ? categoryCode.trim() : "");
        model.addAttribute("departureDate", departureDate);
        model.addAttribute("guests", effectiveGuests);
        model.addAttribute("adults", adults != null ? Math.max(1, adults) : 2);
        model.addAttribute("children", children != null ? Math.max(0, children) : 0);
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("minDays", minDays);
        model.addAttribute("maxDays", maxDays);
        model.addAttribute("availableOnly", Boolean.TRUE.equals(availableOnly));
        model.addAttribute("sortBy", sortBy != null ? sortBy : "FEATURED");

        return "user/tours";
    }

    @GetMapping("/tours/{tourId}")
    public String tourDetail(
            @PathVariable Long tourId,
            @RequestParam(required = false) Long departureId,
            @RequestParam(required = false, defaultValue = "2") int adults,
            @RequestParam(required = false, defaultValue = "0") int children,
            @RequestParam(required = false) List<Integer> childrenAges,
            @RequestParam(required = false) Boolean noAvailableDeparture,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletResponse response,
            Model model) {

        boolean isAdmin = currentUser != null && currentUser.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        model.addAttribute("activeMenu", "tours");
        model.addAttribute("isAdmin", isAdmin);

        TourDetailDto tour;
        try {
            tour = tourService.getActiveTourDetail(tourId);
        } catch (EntityNotFoundException ex) {
            response.setStatus(HttpStatus.NOT_FOUND.value());
            model.addAttribute("tourUnavailable", true);
            model.addAttribute("unavailableMessage", CustomerLocalizationService.isEnLocale()
                    ? "This tour is no longer available or has been discontinued."
                    : "Tour du lịch này hiện không còn mở bán hoặc đã ngừng kinh doanh.");
            model.addAttribute("fallbackTours", tourService.searchActiveTours(
                    new TourSearchCriteria(null, null, null, null, null, null, null, null, null, null, null, true, null, "FEATURED"))
                    .stream().limit(3).toList());
            return "user/tour-detail";
        }

        List<TourDepartureDto> departures = tour.departures() != null ? tour.departures() : List.of();
        List<TourDepartureDto> openDepartures = departures.stream()
                .filter(TourDepartureDto::bookable)
                .toList();

        Long selectedDepId = null;
        if (departureId != null && departures.stream().anyMatch(d -> Objects.equals(d.id(), departureId))) {
            selectedDepId = departureId;
        } else if (!openDepartures.isEmpty()) {
            selectedDepId = openDepartures.get(0).id();
        } else if (!departures.isEmpty()) {
            selectedDepId = departures.get(0).id();
        }

        TourStayOptionsResponse stayPreview = null;
        if (selectedDepId != null) {
            try {
                stayPreview = tourLinkService.getStayOptionsForTour(tourId, selectedDepId);
            } catch (RuntimeException ignored) {
            }
        }

        List<TourReviewDto> reviews = tourReviewService != null
                ? tourReviewService.getVisibleReviewsForTour(tourId)
                : List.of();

        Set<String> gallerySet = new LinkedHashSet<>();
        if (tour.thumbnailUrl() != null && !tour.thumbnailUrl().isBlank()) {
            gallerySet.add(tour.thumbnailUrl().trim());
        }
        if (tour.galleryUrls() != null) {
            for (String u : tour.galleryUrls()) {
                if (u != null && !u.isBlank()) {
                    gallerySet.add(u.trim());
                }
            }
        }
        if (gallerySet.isEmpty()) {
            gallerySet.add("/media/accommodations/demo/resort.jpg");
        }

        model.addAttribute("tourUnavailable", false);
        model.addAttribute("tour", tour);
        model.addAttribute("gallery", new ArrayList<>(gallerySet));
        model.addAttribute("departures", departures);
        model.addAttribute("openDepartures", openDepartures);
        model.addAttribute("selectedDepartureId", selectedDepId);
        model.addAttribute("stayPreview", stayPreview);
        model.addAttribute("reviews", reviews);
        model.addAttribute("adults", Math.max(1, adults));
        model.addAttribute("children", Math.max(0, children));
        model.addAttribute("childrenAges", childrenAges != null ? childrenAges : List.of());
        model.addAttribute("noAvailableDeparture", Boolean.TRUE.equals(noAvailableDeparture));

        return "user/tour-detail";
    }

    @GetMapping("/tour-booking")
    public String tourBookingPage(
            @RequestParam Long tourId,
            @RequestParam(required = false) Long departureId,
            @RequestParam(required = false, defaultValue = "2") int adults,
            @RequestParam(required = false, defaultValue = "0") int children,
            @RequestParam(required = false) List<Integer> childrenAges,
            @RequestParam(required = false) Long linkedBookingId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            RedirectAttributes redirectAttributes,
            Model model) {

        if (currentUser == null) {
            return "redirect:/auth/login";
        }
        boolean isAdmin = currentUser.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (isAdmin) {
            redirectAttributes.addFlashAttribute("errorMessage", CustomerLocalizationService.isEnLocale()
                    ? "Admin accounts cannot book tours via the customer portal."
                    : "Tài khoản Admin không thực hiện đặt Tour tại cổng khách hàng.");
            return "redirect:/tours/" + tourId;
        }

        TourDetailDto tour;
        try {
            tour = tourService.getActiveTourDetail(tourId);
        } catch (EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", CustomerLocalizationService.isEnLocale()
                    ? "This tour is no longer available for booking."
                    : "Tour không còn khả dụng để đặt chỗ.");
            return "redirect:/tours";
        }

        List<TourDepartureDto> openDepartures = (tour.departures() != null ? tour.departures() : List.<TourDepartureDto>of())
                .stream()
                .filter(TourDepartureDto::bookable)
                .toList();

        if (openDepartures.isEmpty()) {
            return "redirect:/tours/" + tourId + "?noAvailableDeparture=1";
        }

        TourDepartureDto selectedDeparture = openDepartures.stream()
                .filter(d -> departureId != null && Objects.equals(d.id(), departureId))
                .findFirst()
                .orElse(openDepartures.get(0));

        User customer = userRepository.findByEmail(currentUser.getUsername())
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy thông tin tài khoản khách hàng."));

        Booking linkedBooking = null;
        if (linkedBookingId != null) {
            linkedBooking = bookingRepository.findById(linkedBookingId)
                    .filter(b -> b.getUser() != null && Objects.equals(b.getUser().getId(), customer.getId()))
                    .filter(b -> b.getBookingStatus() == BookingStatus.CONFIRMED || b.getBookingStatus() == BookingStatus.CHECKED_IN)
                    .orElse(null);
        }

        TourStayOptionsResponse initialStayOptions = tourLinkService.getStayOptionsForTour(tourId, selectedDeparture.id());
        boolean hasRequiredStays = tour.requiresAccommodation()
                || (initialStayOptions.segments() != null && initialStayOptions.segments().stream()
                    .anyMatch(s -> s.segment() != null && s.segment().requiredStay()));

        model.addAttribute("activeMenu", "tours");
        model.addAttribute("tour", tour);
        model.addAttribute("openDepartures", openDepartures);
        model.addAttribute("selectedDeparture", selectedDeparture);
        model.addAttribute("initialStayOptions", initialStayOptions);
        model.addAttribute("hasRequiredStays", hasRequiredStays);
        model.addAttribute("adults", Math.max(1, adults));
        model.addAttribute("children", Math.max(0, children));
        model.addAttribute("childrenAges", childrenAges != null ? childrenAges : List.of());
        model.addAttribute("linkedBooking", linkedBooking);
        model.addAttribute("customerName", customer.getName() != null ? customer.getName() : "");
        model.addAttribute("customerPhone", customer.getPhone() != null ? customer.getPhone() : "");
        model.addAttribute("customerEmail", customer.getEmail() != null ? customer.getEmail() : "");

        return "user/tour-booking";
    }

    @GetMapping("/trip-orders/{tripOrderId}")
    public String tripOrderDetail(
            @PathVariable Long tripOrderId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes,
            Model model) {

        if (currentUser == null) {
            return "redirect:/auth/login";
        }

        User customer = userRepository.findByEmail(currentUser.getUsername()).orElse(null);
        if (customer == null) {
            return "redirect:/auth/login";
        }

        try {
            String returnUrlOverride = vnpayService != null ? vnpayService.resolveReturnUrl(request) : null;
            TripOrderDetailDto order = tripBookingService.getTripOrderDetail(
                    tripOrderId,
                    customer,
                    extractClientIp(request),
                    returnUrlOverride);
            model.addAttribute("activeMenu", "bookings");
            model.addAttribute("order", order);
            model.addAttribute("tripOrderStatusLabel", translateOrderStatus(order.orderStatus()));
            model.addAttribute("paymentStatusLabel", translatePaymentStatus(order.paymentStatus(), order.paymentOption()));
            return "user/trip-order-detail";
        } catch (AccessDeniedException | EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/my-bookings?tab=tours";
        }
    }

    private String translateOrderStatus(String status) {
        if (status == null) return CustomerLocalizationService.isEnLocale() ? "Unknown" : "Không xác định";
        if (CustomerLocalizationService.isEnLocale()) {
            return switch (status) {
                case "PENDING_PAYMENT" -> "Pending Payment";
                case "PENDING_CONFIRMATION" -> "Pending Confirmation";
                case "CONFIRMED" -> "Confirmed";
                case "COMPLETED" -> "Completed";
                case "CANCELLED" -> "Cancelled";
                case "EXPIRED" -> "Payment Expired";
                default -> status;
            };
        }
        return switch (status) {
            case "PENDING_PAYMENT" -> "Chờ thanh toán";
            case "PENDING_CONFIRMATION" -> "Chờ xác nhận";
            case "CONFIRMED" -> "Đã xác nhận";
            case "COMPLETED" -> "Hoàn thành";
            case "CANCELLED" -> "Đã hủy";
            case "EXPIRED" -> "Hết hạn thanh toán";
            default -> status;
        };
    }

    private String translatePaymentStatus(String paymentStatus, String paymentOption) {
        if (paymentStatus == null) return CustomerLocalizationService.isEnLocale() ? "Unknown" : "Không xác định";
        boolean isDeposit = "DEPOSIT_30".equals(paymentOption);
        if (CustomerLocalizationService.isEnLocale()) {
            return switch (paymentStatus) {
                case "PENDING_PAYMENT" -> isDeposit ? "Awaiting 30% VNPay Deposit" : "Awaiting VNPay Payment";
                case "PENDING_ADMIN_APPROVAL" -> "Pending Payment Verification";
                case "APPROVED" -> isDeposit ? "30% Deposit Paid (VNPay)" : "Paid 100% (VNPay)";
                case "FAILED" -> "Payment Failed";
                case "CANCELLED" -> "Transaction Cancelled";
                case "EXPIRED" -> "Payment Expired";
                case "DEPOSIT_FORFEITED" -> "Deposit Forfeited";
                case "REFUND_PENDING" -> "Refund Pending";
                case "REFUNDED" -> "Refunded";
                default -> paymentStatus;
            };
        }
        return switch (paymentStatus) {
            case "PENDING_PAYMENT" -> isDeposit ? "Chờ thanh toán cọc 30% VNPAY" : "Chờ thanh toán VNPAY";
            case "PENDING_ADMIN_APPROVAL" -> "Chờ đối soát thanh toán";
            case "APPROVED" -> isDeposit ? "Đã cọc 30% VNPAY" : "Đã thanh toán 100% VNPAY";
            case "FAILED" -> "Thanh toán thất bại";
            case "CANCELLED" -> "Đã hủy giao dịch";
            case "EXPIRED" -> "Quá hạn thanh toán";
            case "DEPOSIT_FORFEITED" -> "Cọc bị giữ";
            case "REFUND_PENDING" -> "Đang chờ hoàn tiền";
            case "REFUNDED" -> "Đã hoàn tiền";
            default -> paymentStatus;
        };
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank()) {
            return ip.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}
