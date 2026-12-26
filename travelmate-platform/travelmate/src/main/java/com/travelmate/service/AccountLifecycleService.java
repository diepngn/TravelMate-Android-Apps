package com.travelmate.service;

import com.travelmate.dto.api.AccountDtos.*;
import com.travelmate.dto.api.AuthDtos.AuthResponse;
import com.travelmate.dto.api.AuthDtos.UserSummaryDto;
import com.travelmate.dto.api.BookingDtos.UpdateProfileRequest;
import com.travelmate.entity.Amenity;
import com.travelmate.entity.Booking;
import com.travelmate.entity.Payment;
import com.travelmate.entity.TourBooking;
import com.travelmate.entity.TripOrder;
import com.travelmate.entity.User;
import com.travelmate.entity.UserTravelPreference;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.PaymentStatus;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.entity.enums.TripOrderStatus;
import com.travelmate.repository.AmenityRepository;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.NotificationRepository;
import com.travelmate.repository.PasswordResetTokenRepository;
import com.travelmate.repository.PaymentRepository;
import com.travelmate.repository.TourBookingRepository;
import com.travelmate.repository.TripOrderRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.repository.UserTravelPreferenceRepository;
import com.travelmate.security.JwtTokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@SuppressWarnings("null")
@Service
public class AccountLifecycleService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^(?:\\+?84|0)[0-9]{8,10}$|^\\+?[0-9]{9,15}$");
    private static final Pattern HAS_LETTER = Pattern.compile(".*[A-Za-zÀ-ỹ].*");
    private static final Pattern HAS_DIGIT = Pattern.compile(".*\\d.*");

    public static final List<Integer> AVAILABLE_STAR_RATINGS = List.of(1, 2, 3, 4, 5);

    public static final List<PreferenceOptionDto> AVAILABLE_TRAVEL_STYLES = List.of(
            new PreferenceOptionDto("NATURE", "Thiên nhiên"),
            new PreferenceOptionDto("BEACH", "Biển đảo"),
            new PreferenceOptionDto("RELAX", "Nghỉ dưỡng"),
            new PreferenceOptionDto("EXPLORE", "Khám phá"),
            new PreferenceOptionDto("FOOD", "Ẩm thực"),
            new PreferenceOptionDto("CULTURE", "Văn hóa"),
            new PreferenceOptionDto("LUXURY", "Sang trọng"),
            new PreferenceOptionDto("BUDGET", "Tiết kiệm")
    );

    public static final List<PreferenceOptionDto> AVAILABLE_PROPERTY_TYPES = List.of(
            new PreferenceOptionDto(PropertyType.HOTEL.name(), "Khách sạn"),
            new PreferenceOptionDto(PropertyType.VILLA.name(), "Villa"),
            new PreferenceOptionDto(PropertyType.HOMESTAY.name(), "Homestay"),
            new PreferenceOptionDto(PropertyType.RESORT.name(), "Resort")
    );

    public static final List<PreferenceOptionDto> AVAILABLE_COMPANIONS = List.of(
            new PreferenceOptionDto("SOLO", "Một mình"),
            new PreferenceOptionDto("COUPLE", "Cặp đôi"),
            new PreferenceOptionDto("FAMILY", "Gia đình"),
            new PreferenceOptionDto("FRIENDS", "Bạn bè")
    );

    private static final Set<String> VALID_GENDERS = Set.of("MALE", "FEMALE", "OTHER", "PREFER_NOT_TO_SAY");

    private final UserRepository userRepository;
    private final UserTravelPreferenceRepository preferenceRepository;
    private final AmenityRepository amenityRepository;
    private final BookingRepository bookingRepository;
    private final TourBookingRepository tourBookingRepository;
    private final TripOrderRepository tripOrderRepository;
    private final PaymentRepository paymentRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final FileStorageService fileStorageService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AccountLifecycleService(
            UserRepository userRepository,
            UserTravelPreferenceRepository preferenceRepository,
            AmenityRepository amenityRepository,
            BookingRepository bookingRepository,
            TourBookingRepository tourBookingRepository,
            TripOrderRepository tripOrderRepository,
            PaymentRepository paymentRepository,
            NotificationRepository notificationRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            FileStorageService fileStorageService,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider
    ) {
        this.userRepository = userRepository;
        this.preferenceRepository = preferenceRepository;
        this.amenityRepository = amenityRepository;
        this.bookingRepository = bookingRepository;
        this.tourBookingRepository = tourBookingRepository;
        this.tripOrderRepository = tripOrderRepository;
        this.paymentRepository = paymentRepository;
        this.notificationRepository = notificationRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.fileStorageService = fileStorageService;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    public User requireActiveUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new SecurityException("Tài khoản đã bị khóa hoặc không còn hoạt động.");
        }
        return user;
    }

    @Transactional
    public UserSummaryDto updateProfile(String email, UpdateProfileRequest request) {
        User user = requireActiveUser(email);

        if (request.fullName() != null) {
            String trimmedName = request.fullName().trim().replaceAll("\\s{2,}", " ");
            if (trimmedName.length() < 2 || trimmedName.length() > 100) {
                throw new IllegalArgumentException("Họ và tên cần có từ 2 đến 100 ký tự.");
            }
            user.setName(trimmedName);
            user.setShortName(trimmedName);
        }

        if (request.phone() != null) {
            String rawPhone = request.phone().trim();
            if (rawPhone.isEmpty()) {
                user.setPhone(null);
            } else {
                String normalizedPhone = rawPhone.replaceAll("[\\s.\\-()]", "");
                if (!PHONE_PATTERN.matcher(normalizedPhone).matches()) {
                    throw new IllegalArgumentException("Số điện thoại không hợp lệ (cần 9–15 chữ số).");
                }
                user.setPhone(normalizedPhone);
            }
        }

        if (Boolean.TRUE.equals(request.clearDateOfBirth())) {
            user.setDateOfBirth(null);
        } else if (request.dateOfBirth() != null) {
            LocalDate dob = request.dateOfBirth();
            if (dob.isAfter(LocalDate.now())) {
                throw new IllegalArgumentException("Ngày sinh không được lớn hơn ngày hiện tại.");
            }
            if (dob.isBefore(LocalDate.of(1900, 1, 1))) {
                throw new IllegalArgumentException("Ngày sinh không hợp lệ.");
            }
            user.setDateOfBirth(dob);
        }

        if (request.gender() != null) {
            String trimmedGender = request.gender().trim().toUpperCase(Locale.ROOT);
            if (trimmedGender.isEmpty()) {
                user.setGender(null);
            } else if (!VALID_GENDERS.contains(trimmedGender)) {
                throw new IllegalArgumentException("Giới tính không hợp lệ.");
            } else {
                user.setGender(trimmedGender);
            }
        }

        User saved = userRepository.save(user);
        return UserSummaryDto.from(saved);
    }

    @Transactional
    public UserSummaryDto removeAvatar(String email) {
        User user = requireActiveUser(email);
        String oldUrl = user.getAvatarUrl();
        user.setAvatarUrl(null);
        User saved = userRepository.save(user);
        fileStorageService.deleteFileIfManagedUpload(oldUrl);
        return UserSummaryDto.from(saved);
    }

    @Transactional(readOnly = true)
    public TravelPreferencesResponse getPreferences(String email) {
        User user = requireActiveUser(email);
        Optional<UserTravelPreference> savedOpt = preferenceRepository.findByUser(user);

        List<AmenityPreferenceOptionDto> availableAmenities = amenityRepository.findAllByOrderByCategoryAscNameAsc()
                .stream()
                .map(a -> new AmenityPreferenceOptionDto(a.getId(), a.getName(), a.getIcon(), a.getCategory()))
                .toList();
        Set<Long> existingAmenityIds = availableAmenities.stream()
                .map(AmenityPreferenceOptionDto::id)
                .collect(Collectors.toSet());

        List<Integer> selectedStars = savedOpt
                .map(p -> parseIntCsv(p.getPreferredStarRatings(), AVAILABLE_STAR_RATINGS))
                .orElse(List.of());
        List<String> selectedStyles = savedOpt
                .map(p -> parseCodeCsv(p.getPreferredTravelStyles(), AVAILABLE_TRAVEL_STYLES))
                .orElse(List.of());
        List<String> selectedTypes = savedOpt
                .map(p -> parseCodeCsv(p.getPreferredPropertyTypes(), AVAILABLE_PROPERTY_TYPES))
                .orElse(List.of());
        List<String> selectedCompanions = savedOpt
                .map(p -> parseCodeCsv(p.getPreferredCompanions(), AVAILABLE_COMPANIONS))
                .orElse(List.of());
        List<Long> selectedAmenities = savedOpt
                .map(p -> parseLongCsv(p.getPreferredAmenityIds(), existingAmenityIds))
                .orElse(List.of());

        return new TravelPreferencesResponse(
                selectedStars,
                selectedStyles,
                selectedTypes,
                selectedCompanions,
                selectedAmenities,
                AVAILABLE_STAR_RATINGS,
                AVAILABLE_TRAVEL_STYLES,
                AVAILABLE_PROPERTY_TYPES,
                AVAILABLE_COMPANIONS,
                availableAmenities
        );
    }

    @Transactional
    public TravelPreferencesResponse savePreferences(String email, UpdateTravelPreferencesRequest request) {
        User user = requireActiveUser(email);
        Set<String> validStyles = AVAILABLE_TRAVEL_STYLES.stream().map(PreferenceOptionDto::code).collect(Collectors.toSet());
        Set<String> validTypes = AVAILABLE_PROPERTY_TYPES.stream().map(PreferenceOptionDto::code).collect(Collectors.toSet());
        Set<String> validCompanions = AVAILABLE_COMPANIONS.stream().map(PreferenceOptionDto::code).collect(Collectors.toSet());
        Set<Long> validAmenities = amenityRepository.findAll().stream().map(Amenity::getId).collect(Collectors.toSet());

        List<Integer> cleanStars = request.starRatings() == null ? List.of() : request.starRatings().stream()
                .filter(Objects::nonNull)
                .filter(s -> s >= 1 && s <= 5)
                .distinct()
                .sorted()
                .toList();

        List<String> cleanStyles = normalizeCodes(request.travelStyles(), validStyles);
        List<String> cleanTypes = normalizeCodes(request.propertyTypes(), validTypes);
        List<String> cleanCompanions = normalizeCodes(request.companions(), validCompanions);
        List<Long> cleanAmenityIds = request.amenityIds() == null ? List.of() : request.amenityIds().stream()
                .filter(Objects::nonNull)
                .filter(validAmenities::contains)
                .distinct()
                .toList();

        UserTravelPreference pref = preferenceRepository.findByUser(user)
                .orElseGet(() -> {
                    UserTravelPreference p = new UserTravelPreference();
                    p.setUser(user);
                    return p;
                });

        pref.setPreferredStarRatings(cleanStars.stream().map(String::valueOf).collect(Collectors.joining(",")));
        pref.setPreferredTravelStyles(String.join(",", cleanStyles));
        pref.setPreferredPropertyTypes(String.join(",", cleanTypes));
        pref.setPreferredCompanions(String.join(",", cleanCompanions));
        pref.setPreferredAmenityIds(cleanAmenityIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
        preferenceRepository.save(pref);

        return getPreferences(email);
    }

    @Transactional
    public TravelPreferencesResponse clearPreferences(String email) {
        User user = requireActiveUser(email);
        preferenceRepository.deleteByUser(user);
        return getPreferences(email);
    }

    @Transactional
    public AuthResponse changePassword(String email, ChangePasswordRequest request) {
        User user = requireActiveUser(email);

        String currentPwd = request.currentPassword() != null ? request.currentPassword() : "";
        String newPwd = request.newPassword() != null ? request.newPassword() : "";
        String confirmPwd = request.confirmPassword() != null ? request.confirmPassword() : "";

        if (currentPwd.isEmpty() || !passwordEncoder.matches(currentPwd, user.getPassword())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không chính xác.");
        }
        if (newPwd.length() < 8 || newPwd.length() > 72) {
            throw new IllegalArgumentException("Mật khẩu mới cần có từ 8 đến 72 ký tự.");
        }
        if (!HAS_LETTER.matcher(newPwd).matches() || !HAS_DIGIT.matcher(newPwd).matches()) {
            throw new IllegalArgumentException("Mật khẩu mới phải gồm cả chữ cái và chữ số.");
        }
        if (passwordEncoder.matches(newPwd, user.getPassword())) {
            throw new IllegalArgumentException("Mật khẩu mới không được trùng mật khẩu hiện tại.");
        }
        if (!newPwd.equals(confirmPwd)) {
            throw new IllegalArgumentException("Xác nhận mật khẩu mới chưa trùng khớp.");
        }

        user.setPassword(passwordEncoder.encode(newPwd));
        user.incrementTokenVersion();
        User saved = userRepository.save(user);

        String freshToken = jwtTokenProvider.generateToken(
                saved.getEmail(),
                saved.getRole().name(),
                saved.getId(),
                saved.getSafeTokenVersion()
        );
        return new AuthResponse(freshToken, "Bearer", UserSummaryDto.from(saved));
    }

    @Transactional(readOnly = true)
    public DeleteAccountEligibilityDto evaluateDeleteEligibility(String email) {
        User user = requireActiveUser(email);
        if (user.getRole() != User.Role.USER) {
            return new DeleteAccountEligibilityDto(
                    false, 0, 0, 0, 0, 0,
                    List.of("Tài khoản Quản trị hoặc Đối tác không thể tự xóa trực tiếp."),
                    "Lịch sử đối soát và giao dịch doanh thu vẫn được hệ thống lưu trữ theo quy định kiểm toán."
            );
        }

        List<Booking> userBookings = bookingRepository.findByUserOrderByCreatedAtDesc(user);
        int activeBookings = 0;
        int pendingPayments = 0;
        int refundingPayments = 0;
        Set<Long> seenPaymentIds = new HashSet<>();

        for (Booking b : userBookings) {
            BookingStatus st = b.getBookingStatus();
            if (st == BookingStatus.PENDING_PAYMENT
                    || st == BookingStatus.PENDING_ADMIN_APPROVAL
                    || st == BookingStatus.CONFIRMED
                    || st == BookingStatus.CHECKED_IN) {
                activeBookings++;
            }
            Optional<Payment> payOpt = paymentRepository.findByBooking(b);
            if (payOpt.isPresent()) {
                Payment p = payOpt.get();
                if (p.getId() != null && seenPaymentIds.add(p.getId())) {
                    if (isPendingPayment(p.getPaymentStatus())) pendingPayments++;
                    if (p.getPaymentStatus() == PaymentStatus.REFUND_PENDING) refundingPayments++;
                }
            } else if (b.getPaymentStatus() != null && isPendingPayment(b.getPaymentStatus())) {
                pendingPayments++;
            } else if (b.getPaymentStatus() == PaymentStatus.REFUND_PENDING) {
                refundingPayments++;
            }
        }

        List<TourBooking> userTourBookings = tourBookingRepository.findByUserOrderByCreatedAtDesc(user);
        int activeTours = 0;
        for (TourBooking tb : userTourBookings) {
            if (tb.getStatus() == TripOrderStatus.PENDING_PAYMENT || tb.getStatus() == TripOrderStatus.CONFIRMED) {
                activeTours++;
            }
        }

        List<TripOrder> userOrders = tripOrderRepository.findByUserOrderByCreatedAtDesc(user);
        int pendingTripOrders = 0;
        for (TripOrder o : userOrders) {
            if (o.getOrderStatus() == TripOrderStatus.PENDING_PAYMENT || o.getOrderStatus() == TripOrderStatus.CONFIRMED) {
                pendingTripOrders++;
            }
            Optional<Payment> payOpt = paymentRepository.findByTripOrder(o);
            if (payOpt.isPresent()) {
                Payment p = payOpt.get();
                if (p.getId() != null && seenPaymentIds.add(p.getId())) {
                    if (isPendingPayment(p.getPaymentStatus())) pendingPayments++;
                    if (p.getPaymentStatus() == PaymentStatus.REFUND_PENDING) refundingPayments++;
                }
            }
        }

        List<String> blockers = new ArrayList<>();
        if (activeBookings > 0) {
            blockers.add("Bạn đang có " + activeBookings + " đơn đặt phòng chưa hoàn tất hoặc đang hoạt động.");
        }
        if (activeTours > 0) {
            blockers.add("Bạn đang có " + activeTours + " lượt đặt Tour chưa hoàn thành.");
        }
        if (pendingTripOrders > 0) {
            blockers.add("Bạn đang có " + pendingTripOrders + " đơn chuyến đi (TripOrder) đang chờ hoặc đang hiệu lực.");
        }
        if (pendingPayments > 0) {
            blockers.add("Có " + pendingPayments + " giao dịch thanh toán chưa hoàn tất.");
        }
        if (refundingPayments > 0) {
            blockers.add("Có " + refundingPayments + " giao dịch đang chờ xử lý hoàn tiền.");
        }

        return new DeleteAccountEligibilityDto(
                blockers.isEmpty(),
                activeBookings,
                activeTours,
                pendingTripOrders,
                pendingPayments,
                refundingPayments,
                blockers,
                "Thông tin cá nhân (họ tên, email, SĐT, ảnh đại diện, sở thích) sẽ được xóa/ẩn danh và thu hồi toàn bộ phiên đăng nhập. Lịch sử giao dịch, chứng từ thanh toán và đối soát Partner đã phát sinh vẫn được bảo toàn theo nghĩa vụ tài chính."
        );
    }

    @Transactional
    public DeleteAccountResultDto deleteAccount(String email, DeleteAccountRequest request) {
        User user = requireActiveUser(email);
        if (!Boolean.TRUE.equals(request.agreedAllConditions())) {
            throw new IllegalArgumentException("Vui lòng xác nhận đầy đủ các điều kiện trước khi xóa tài khoản.");
        }
        String confirmPwd = request.currentPassword() != null ? request.currentPassword() : "";
        if (confirmPwd.isEmpty() || !passwordEncoder.matches(confirmPwd, user.getPassword())) {
            throw new IllegalArgumentException("Mật khẩu xác thực không chính xác.");
        }

        DeleteAccountEligibilityDto eligibility = evaluateDeleteEligibility(email);
        if (!eligibility.canDelete()) {
            String reason = eligibility.blockingReasons().isEmpty()
                    ? "Tài khoản còn nghĩa vụ đơn đặt hoặc giao dịch chưa hoàn tất."
                    : eligibility.blockingReasons().get(0);
            throw new IllegalStateException(reason);
        }

        String oldAvatarUrl = user.getAvatarUrl();
        preferenceRepository.deleteByUser(user);
        passwordResetTokenRepository.deleteByUser(user);
        notificationRepository.deleteByUser(user);

        // Ẩn danh dữ liệu nhận dạng cá nhân trên User, giữ nguyên Booking/Payment/Settlement của Partner
        user.setEmail("deleted-" + user.getId() + "-" + System.currentTimeMillis() + "@anonymized.travelmate.invalid");
        user.setName("Tài khoản đã xóa");
        user.setShortName("Đã xóa");
        user.setPhone(null);
        user.setAvatarUrl(null);
        user.setDateOfBirth(null);
        user.setGender(null);
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setStatus("DELETED");
        user.setDeletedAt(LocalDateTime.now());
        user.incrementTokenVersion();
        userRepository.save(user);

        fileStorageService.deleteFileIfManagedUpload(oldAvatarUrl);

        return new DeleteAccountResultDto(
                true,
                "Tài khoản đã được ẩn danh, vô hiệu hóa đăng nhập và thu hồi toàn bộ phiên truy cập."
        );
    }

    private boolean isPendingPayment(PaymentStatus st) {
        return st == PaymentStatus.PENDING_PAYMENT
                || st == PaymentStatus.PENDING_ADMIN_APPROVAL
                || st == PaymentStatus.SUBMITTED;
    }

    private List<String> normalizeCodes(List<String> input, Set<String> allowed) {
        if (input == null) return List.of();
        return input.stream()
                .filter(Objects::nonNull)
                .map(s -> s.trim().toUpperCase(Locale.ROOT))
                .filter(allowed::contains)
                .distinct()
                .toList();
    }

    private List<Integer> parseIntCsv(String csv, List<Integer> allowed) {
        if (csv == null || csv.isBlank()) return List.of();
        Set<Integer> allowedSet = new HashSet<>(allowed);
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try { return Integer.valueOf(s); } catch (NumberFormatException e) { return null; }
                })
                .filter(Objects::nonNull)
                .filter(allowedSet::contains)
                .distinct()
                .sorted()
                .toList();
    }

    private List<String> parseCodeCsv(String csv, List<PreferenceOptionDto> options) {
        if (csv == null || csv.isBlank()) return List.of();
        Set<String> allowed = options.stream().map(PreferenceOptionDto::code).collect(Collectors.toSet());
        return Arrays.stream(csv.split(","))
                .map(s -> s.trim().toUpperCase(Locale.ROOT))
                .filter(allowed::contains)
                .distinct()
                .toList();
    }

    private List<Long> parseLongCsv(String csv, Set<Long> allowedIds) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try { return Long.valueOf(s); } catch (NumberFormatException e) { return null; }
                })
                .filter(Objects::nonNull)
                .filter(allowedIds::contains)
                .distinct()
                .toList();
    }
}
