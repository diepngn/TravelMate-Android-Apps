package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.TourDtos.TourSearchCriteria;
import com.travelmate.dto.api.TourDtos.TourSummaryDto;
import com.travelmate.dto.api.TravelDtos.AccommodationSummaryDto;
import com.travelmate.dto.api.TravelDtos.NewsPageResponse;
import com.travelmate.dto.api.TravelDtos.TravelEcosystemResponse;
import com.travelmate.dto.api.TravelDtos.TravelPageResponse;
import com.travelmate.dto.api.TravelDtos.TravelPostDto;
import com.travelmate.entity.TravelPost;
import com.travelmate.entity.User;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.AccommodationService;
import com.travelmate.service.PasswordResetService;
import com.travelmate.service.PasswordResetService.PasswordResetRequestResult;
import com.travelmate.service.SupportTicketService;
import com.travelmate.service.TourService;
import com.travelmate.service.TravelPostService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class ContentApiController {

    private final TravelPostService travelPostService;
    private final SupportTicketService supportTicketService;
    private final UserRepository userRepository;
    private final PasswordResetService passwordResetService;
    private final TourService tourService;
    private final AccommodationService accommodationService;

    public ContentApiController(TravelPostService travelPostService,
                                SupportTicketService supportTicketService,
                                UserRepository userRepository,
                                PasswordResetService passwordResetService) {
        this(travelPostService, supportTicketService, userRepository, passwordResetService, null, null);
    }

    @Autowired
    public ContentApiController(TravelPostService travelPostService,
                                SupportTicketService supportTicketService,
                                UserRepository userRepository,
                                PasswordResetService passwordResetService,
                                TourService tourService,
                                AccommodationService accommodationService) {
        this.travelPostService = travelPostService;
        this.supportTicketService = supportTicketService;
        this.userRepository = userRepository;
        this.passwordResetService = passwordResetService;
        this.tourService = tourService;
        this.accommodationService = accommodationService;
    }

    public record ContactRequest(
            @NotBlank(message = "Vui lòng nhập họ tên") String name,
            @NotBlank(message = "Vui lòng nhập email") @Email(message = "Email không hợp lệ") String email,
            String phone,
            @NotBlank(message = "Vui lòng chọn danh mục") String category,
            @NotBlank(message = "Vui lòng nhập tiêu đề") String subject,
            String priority,
            @NotBlank(message = "Vui lòng nhập nội dung") String message
    ) {
    }

    public record ReportHotelRequest(
            @NotBlank(message = "Vui lòng nhập tên cơ sở") String hotelName,
            @NotBlank(message = "Vui lòng nhập địa điểm") String location,
            @NotBlank(message = "Vui lòng chọn loại vấn đề") String issueType,
            @NotBlank(message = "Vui lòng nhập chi tiết") String detail
    ) {
    }

    public record ForgotPasswordRequest(
            @NotBlank(message = "Vui lòng nhập email") @Email(message = "Email không hợp lệ") String email
    ) {
    }

    @GetMapping("/travel")
    public ResponseEntity<ApiResponse<TravelPageResponse>> travel(
            @RequestParam(required = false, defaultValue = "") String destination,
            @RequestParam(required = false, defaultValue = "") String keyword) {
        String requested = !destination.isBlank() ? destination : keyword;
        boolean destinationMode = !requested.isBlank();
        List<TravelPostDto> destinationPosts = destinationMode
                ? travelPostService.getVisibleByDestination(requested).stream().map(TravelPostDto::from).toList()
                : List.of();
        String label = destinationMode ? travelPostService.getDestinationDisplayName(requested) : "";
        String searchKey = destinationMode && !label.isBlank() ? label : requested;

        return ResponseEntity.ok(ApiResponse.ok(new TravelPageResponse(
                destinationMode,
                requested,
                label,
                destinationPosts,
                travelPostService.getVisibleByCategory(TravelPost.Category.GUIDE).stream().map(TravelPostDto::from).toList(),
                travelPostService.getVisibleByCategory(TravelPost.Category.ATTRACTION).stream().map(TravelPostDto::from).toList(),
                travelPostService.getVisibleByCategory(TravelPost.Category.ESSENTIAL).stream().map(TravelPostDto::from).toList(),
                findRecommendedTours(searchKey, destinationMode, 6),
                findRecommendedAccommodations(searchKey, 6)
        )));
    }

    @GetMapping("/travel/ecosystem")
    public ResponseEntity<ApiResponse<TravelEcosystemResponse>> travelEcosystem(
            @RequestParam(required = false, defaultValue = "") String destination,
            @RequestParam(required = false, defaultValue = "") String keyword) {
        String requested = !destination.isBlank() ? destination : keyword;
        boolean destinationMode = !requested.isBlank();
        String slug = destinationMode ? travelPostService.normalizeDestination(requested) : "";
        String label = destinationMode ? travelPostService.getDestinationDisplayName(requested) : "Tất cả điểm đến";
        String searchKey = destinationMode && !label.isBlank() ? label : requested;

        List<TravelPostDto> posts = (destinationMode
                ? travelPostService.getVisibleByDestination(requested)
                : travelPostService.getVisiblePosts())
                .stream()
                .limit(12)
                .map(TravelPostDto::from)
                .toList();

        List<TourSummaryDto> tours = findRecommendedTours(searchKey, destinationMode, 12);
        List<TourSummaryDto> combos = tours.stream()
                .filter(t -> t.requiresAccommodation() || "COMBO_TOUR_STAY".equals(t.tourType()))
                .toList();
        List<AccommodationSummaryDto> accommodations = findRecommendedAccommodations(searchKey, 12);

        return ResponseEntity.ok(ApiResponse.ok(new TravelEcosystemResponse(
                slug,
                label,
                posts,
                tours,
                combos,
                accommodations
        )));
    }

    private List<TourSummaryDto> findRecommendedTours(String searchKey, boolean destinationMode, int limit) {
        if (tourService == null) {
            return List.of();
        }
        String destFilter = destinationMode && searchKey != null && !searchKey.isBlank() ? searchKey : null;
        return tourService.searchActiveTours(new TourSearchCriteria(
                        null, null, destFilter, null, null, null, null, null, null, null, null, true, null, "FEATURED"))
                .stream()
                .limit(limit)
                .toList();
    }

    private List<AccommodationSummaryDto> findRecommendedAccommodations(String searchKey, int limit) {
        if (accommodationService == null) {
            return List.of();
        }
        String key = searchKey != null ? searchKey : "";
        return accommodationService.searchAllTypes(key).stream()
                .limit(limit)
                .map(AccommodationSummaryDto::from)
                .toList();
    }

    @GetMapping("/news")
    public ResponseEntity<ApiResponse<NewsPageResponse>> news(
            @RequestParam(required = false, defaultValue = "") String keyword,
            @RequestParam(required = false, defaultValue = "") String destination) {
        String filter = !destination.isBlank() ? destination : keyword;
        boolean filtered = !filter.isBlank();
        List<TravelPost> allVisible = travelPostService.getVisiblePosts();
        List<TravelPost> matching = filtered
                ? travelPostService.getVisibleByDestination(filter)
                : allVisible;
        String filterLabel = filtered ? travelPostService.getDestinationDisplayName(filter) : "";

        List<TravelPostDto> allDtos = matching.stream().map(TravelPostDto::from).toList();
        TravelPostDto featured = (!filtered && !allDtos.isEmpty()) ? allDtos.get(0) : null;
        List<TravelPostDto> sidebar = filtered ? List.of() : allDtos.stream().skip(1).limit(5).toList();
        List<TravelPostDto> grid = filtered ? allDtos : allDtos.stream().skip(6).toList();
        List<String> locations = allVisible.stream()
                .map(TravelPost::getDestination)
                .filter(loc -> loc != null && !loc.isBlank())
                .distinct()
                .limit(10)
                .toList();

        return ResponseEntity.ok(ApiResponse.ok(new NewsPageResponse(
                filtered, filterLabel, featured, sidebar, grid, locations
        )));
    }

    @PostMapping("/contact")
    public ResponseEntity<ApiResponse<String>> submitContact(
            @Valid @RequestBody ContactRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        String priority = (request.priority() == null || request.priority().isBlank()) ? "Trung bình" : request.priority();
        String phone = request.phone() != null ? request.phone() : "";

        if (principal != null) {
            User user = userRepository.findByEmail(principal.getEmail()).orElse(null);
            if (user != null) {
                supportTicketService.createUserContact(user, phone, request.category(), request.subject(), priority, request.message());
                return ResponseEntity.ok(ApiResponse.ok("Gửi yêu cầu hỗ trợ thành công!", "OK"));
            }
        }
        supportTicketService.createGuestContact(request.name(), request.email(), phone, request.category(), request.subject(), priority, request.message());
        return ResponseEntity.ok(ApiResponse.ok("Gửi yêu cầu hỗ trợ thành công!", "OK"));
    }

    @PostMapping("/contact/report")
    public ResponseEntity<ApiResponse<String>> submitReport(
            @Valid @RequestBody ReportHotelRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        String subject = "Báo cáo cơ sở lưu trú: " + request.hotelName().trim();
        String description = "Địa điểm: " + request.location().trim()
                + "\nLoại vấn đề: " + request.issueType().trim()
                + "\nChi tiết: " + request.detail().trim();

        if (principal != null) {
            User user = userRepository.findByEmail(principal.getEmail()).orElse(null);
            if (user != null) {
                supportTicketService.createUserContact(user, user.getPhone() != null ? user.getPhone() : "",
                        "Báo cáo cơ sở lưu trú", subject, "Cao", description);
                return ResponseEntity.ok(ApiResponse.ok("Đã ghi nhận báo cáo cơ sở lưu trú.", "OK"));
            }
        }
        supportTicketService.createGuestContact("Khách vãng lai", "", "",
                "Báo cáo cơ sở lưu trú", subject, "Cao", description);
        return ResponseEntity.ok(ApiResponse.ok("Đã ghi nhận báo cáo cơ sở lưu trú.", "OK"));
    }

    @PostMapping("/auth/forgot-password")
    public ResponseEntity<ApiResponse<Map<String, String>>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        PasswordResetRequestResult result = passwordResetService.requestReset(request.email());
        return ResponseEntity.ok(ApiResponse.ok(
                "Nếu email tồn tại trong hệ thống, hướng dẫn đặt lại mật khẩu đã được gửi.",
                Map.of("deliveryStatus", result.status().name())
        ));
    }
}
