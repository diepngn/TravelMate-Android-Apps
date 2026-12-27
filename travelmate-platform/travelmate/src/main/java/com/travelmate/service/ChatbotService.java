package com.travelmate.service;

import com.travelmate.dto.RoomAvailabilityDto;
import com.travelmate.dto.api.TourDtos.TourSearchCriteria;
import com.travelmate.dto.api.TourDtos.TourSummaryDto;
import com.travelmate.dto.api.TourLinkDtos.LinkedAccommodationOptionDto;
import com.travelmate.dto.api.TourLinkDtos.SegmentStayOptionsDto;
import com.travelmate.dto.api.TourLinkDtos.SuggestedDayTourItemDto;
import com.travelmate.dto.api.TourLinkDtos.SuggestedDayToursForBookingResponse;
import com.travelmate.dto.api.TourLinkDtos.TourStayOptionsResponse;
import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Booking;
import com.travelmate.entity.Room;
import com.travelmate.entity.RoomImage;
import com.travelmate.entity.TourBooking;
import com.travelmate.entity.TravelPost;
import com.travelmate.entity.User;
import com.travelmate.entity.Voucher;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.DiscountType;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.entity.enums.TourType;
import com.travelmate.entity.enums.VoucherScope;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.TourBookingRepository;
import com.travelmate.repository.TourDepartureRepository;
import com.travelmate.repository.TravelPostRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.repository.UserTravelPreferenceRepository;
import com.travelmate.repository.VoucherRepository;
import com.travelmate.util.DestinationAliasUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.text.NumberFormat;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class ChatbotService {

    private static final Logger log = LoggerFactory.getLogger(ChatbotService.class);

    private final AccommodationRepository accommodationRepository;
    private final TravelPostRepository travelPostRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final VoucherRepository voucherRepository;
    private final AvailabilityService availabilityService;
    private final RoomImageService roomImageService;
    private final TourService tourService;
    private final TourLinkService tourLinkService;
    private final TourBookingRepository tourBookingRepository;
    private final TourDepartureRepository tourDepartureRepository;

    @Autowired(required = false)
    private UserTravelPreferenceRepository userTravelPreferenceRepository;

    @Value("${travelmate.chatbot.groq.enabled:true}")
    private boolean groqEnabled = true;

    @Value("${travelmate.chatbot.groq.api-key:}")
    private String groqApiKey = "";

    @Value("${travelmate.chatbot.groq.base-url:https://api.groq.com/openai/v1}")
    private String groqBaseUrl = "https://api.groq.com/openai/v1";

    @Value("${travelmate.chatbot.groq.model:llama-3.3-70b-versatile}")
    private String groqModel = "llama-3.3-70b-versatile";

    public ChatbotService(AccommodationRepository accommodationRepository,
                          TravelPostRepository travelPostRepository,
                          UserRepository userRepository,
                          BookingRepository bookingRepository,
                          VoucherRepository voucherRepository,
                          AvailabilityService availabilityService,
                          RoomImageService roomImageService) {
        this(accommodationRepository, travelPostRepository, userRepository,
                bookingRepository, voucherRepository, availabilityService, roomImageService,
                null, null, null, null);
    }

    @Autowired
    public ChatbotService(AccommodationRepository accommodationRepository,
                          TravelPostRepository travelPostRepository,
                          UserRepository userRepository,
                          BookingRepository bookingRepository,
                          VoucherRepository voucherRepository,
                          AvailabilityService availabilityService,
                          RoomImageService roomImageService,
                          TourService tourService,
                          TourLinkService tourLinkService,
                          TourBookingRepository tourBookingRepository,
                          TourDepartureRepository tourDepartureRepository) {
        this.accommodationRepository = accommodationRepository;
        this.travelPostRepository = travelPostRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.voucherRepository = voucherRepository;
        this.availabilityService = availabilityService;
        this.roomImageService = roomImageService;
        this.tourService = tourService;
        this.tourLinkService = tourLinkService;
        this.tourBookingRepository = tourBookingRepository;
        this.tourDepartureRepository = tourDepartureRepository;
    }

    public record ChatbotResponse(String intent, String reply, List<String> quickReplies) {}

    private record TravelPreference(String key, String label, String icon,
                                    List<String> destinations, String note) {}
    private record GroqMessage(String role, String content) {}
    private record GroqChoice(GroqMessage message) {}
    private record GroqChatCompletion(List<GroqChoice> choices) {}
    private record StayDates(LocalDate checkIn, LocalDate checkOut, boolean suppliedByUser) {}
    private record AvailableRoomSuggestion(Accommodation accommodation, RoomAvailabilityDto room) {}

    // ── intent name constants ─────────────────────────────────
    private static final String I_GREETING         = "GREETING";
    private static final String I_MY_BOOKING       = "MY_BOOKING";
    private static final String I_MY_TOUR_BOOKING  = "MY_TOUR_BOOKING";
    private static final String I_BOOKING_GUIDE    = "BOOKING_GUIDE";
    private static final String I_BOOKING_POLICY   = "BOOKING_POLICY";
    private static final String I_PAYMENT          = "PAYMENT_POLICY";
    private static final String I_VOUCHER          = "VOUCHER_INFO";
    private static final String I_CONTACT          = "CONTACT_SUPPORT";
    private static final String I_FIND             = "FIND_ACCOMMODATION";
    private static final String I_FIND_TOUR        = "FIND_TOUR";
    private static final String I_TRAVEL           = "TRAVEL_SUGGESTION";
    private static final String I_OUT_OF_SCOPE     = "OUT_OF_SCOPE";
    private static final String I_FALLBACK         = "FALLBACK";
    private static final String I_BUDGET_PLAN       = "BUDGET_TRAVEL_PLAN";
    private static final String I_AI_BUSINESS       = "AI_BUSINESS";

    private static final NumberFormat VND_FORMAT =
            NumberFormat.getIntegerInstance(Locale.of("vi", "VN"));
    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final TravelPreference BEACH_PREF = new TravelPreference(
            "BEACH", "du lịch biển", "🏖️",
            List.of(),
            "hợp với lịch trình nghỉ dưỡng, tắm biển và ăn hải sản");
    private static final TravelPreference MOUNTAIN_PREF = new TravelPreference(
            "MOUNTAIN", "du lịch núi", "⛰️",
            List.of(),
            "hợp với săn mây, trekking nhẹ và không khí mát mẻ");
    private static final TravelPreference RELAX_PREF = new TravelPreference(
            "RELAX", "nghỉ dưỡng", "🌿",
            List.of(),
            "hợp với resort, khách sạn tiện nghi và lịch trình thư giãn");
    private static final TravelPreference FAMILY_PREF = new TravelPreference(
            "FAMILY", "du lịch gia đình", "👨‍👩‍👧‍👦",
            List.of(),
            "ưu tiên nơi dễ di chuyển, nhiều lựa chọn phòng gia đình");
    private static final TravelPreference SAVING_PREF = new TravelPreference(
            "SAVING", "du lịch tiết kiệm", "💡",
            List.of(),
            "dễ tìm homestay/khách sạn tầm trung và lịch trình gọn");

    // ── public entry point ────────────────────────────────────

    @Transactional(readOnly = true)
    public ChatbotResponse processMessage(String message, String username) {
        return processMessage(message, username, null);
    }

    @Transactional(readOnly = true)
    public ChatbotResponse processMessage(String message, String username, String lastDestination) {
        if (message == null || message.isBlank()) {
            return greeting(username);
        }

        String norm = DestinationAliasUtil.normalizeText(message);

        // Chỉ chặn các chủ đề rủi ro/không phù hợp rõ ràng. Các câu đời thường
        // sẽ được AI bẻ lái mềm sang nhu cầu du lịch, đặt phòng, đổi không khí.
        if (isHardOutOfScope(norm)) {
            return outOfScope();
        }

        // ── GREETING ──────────────────────────────────────────
        if (isGreeting(norm)) {
            return greeting(username);
        }

        // ── MY TOUR BOOKINGS ──────────────────────────────────
        if (matches(norm, "tour cua toi", "don du lich", "combo cua toi",
                "tour da dat", "chuyen di cua toi", "don tour", "my tour", "my trips")) {
            return myTourBookings(username);
        }

        // ── MY BOOKING ────────────────────────────────────────
        if (matches(norm, "booking cua toi", "dat phong cua toi", "don cua toi",
                "lich su dat", "xem don", "phong da dat", "don hang cua toi",
                "don gan nhat", "don moi nhat", "kiem tra don",
                "trang thai don", "don dang", "my booking", "my orders", "my order")) {
            return myBooking(username);
        }

        // ── BOOKING GUIDE ─────────────────────────────────────
        if (matches(norm, "huong dan dat", "cach dat phong", "dat phong nhu the nao",
                "huong dan dung", "cach su dung", "how to book", "booking guide")) {
            return bookingGuide();
        }

        // ── BOOKING POLICY ────────────────────────────────────
        if (matches(norm, "chinh sach dat phong", "dat coc", "coc 30", "no show",
                "no-show", "huy dat phong", "huy don", "huy phong",
                "phi huy", "chinh sach huy", "quy dinh dat phong",
                "hoan tien", "mat coc", "co duoc hoan", "30% deposit", "deposit policy", "cancel policy")) {
            return bookingPolicy();
        }

        // ── PAYMENT ───────────────────────────────────────────
        if (matches(norm, "thanh toan", "vnpay", "tra tien", "phuong thuc thanh toan",
                "cach thanh toan", "thanh toan 100", "payment")) {
            return paymentInfo();
        }

        // ── VOUCHER ───────────────────────────────────────────
        if (matches(norm, "voucher", "vouchers", "ma giam gia", "khuyen mai", "coupon",
                "giam gia", "nhap ma", "nhap voucher", "su dung voucher",
                "uu dai", "ma uu dai", "promo", "discount")) {
            return voucherInfo();
        }

        // ── CONTACT & REPORT ──────────────────────────────────
        if (matches(norm, "lien he", "ho tro", "support", "cham soc khach hang",
                "bao cao", "khieu nai", "to cao", "phan anh",
                "gui yeu cau", "gui phan hoi", "contact")) {
            return contactInfo();
        }

        // ── ALL ACCOMMODATIONS ────────────────────────────────
        if (matches(norm, "xem tat ca", "danh sach khach san", "tat ca khach san",
                "tat ca noi luu tru", "all hotels", "all stays", "see all")) {
            return allHotels();
        }

        String previousDestination = normalizePreviousDestination(lastDestination);
        if (previousDestination != null && extractDestination(norm) == null && isBookingFollowUp(norm)) {
            return searchAccommodations(previousDestination, PropertyType.HOTEL, message);
        }

        // ── BUDGET TRAVEL PLAN ────────────────────────────────
        // Ưu tiên ngân sách trước các intent tìm nơi lưu trú/gợi ý du lịch.
        Long budgetVnd = extractBudgetVnd(message);
        if (budgetVnd != null && budgetVnd >= 100_000L) {
            return budgetTravelPlan(message, norm, budgetVnd, username);
        }

        // ── PREFERENCE-BASED TRAVEL SUGGESTION ───────────────
        TravelPreference preference = extractTravelPreference(norm);
        if (preference != null
                && !matches(norm, "khach san", "tim phong", "book phong", "dat phong", "homestay", "villa")
                && matches(norm, "muon di", "di dau", "nen di", "goi y", "du lich", "bien", "nui",
                        "nghi duong", "gia dinh", "tiet kiem", "thu gian")) {
            return travelPreferenceSuggestion(preference);
        }

        // ── TRAVEL SUGGESTION ─────────────────────────────────
        if (matches(norm, "goi y", "kham pha", "diem den", "nen di", "nen tham",
                "diem du lich", "co gi choi", "choi gi", "tham quan",
                "an gi", "an o dau", "lich trinh", "kinh nghiem du lich",
                "travel ideas", "travel idea", "destinations", "itinerary")
                && !matches(norm, "khach san", "resort", "villa", "homestay", "tour", "combo", "hotel")) {
            String dest = extractDestination(norm);
            if (dest != null && matches(norm, "lich trinh", "itinerary")) {
                return shortItinerary(dest, extractNights(norm));
            }
            return dest != null ? travelSuggestionForDest(dest) : travelDestinations();
        }

        // ── TOUR & COMBO DISCOVERY ────────────────────────────
        if (matches(norm, "tour", "tours", "combo", "tron goi", "ghep tour")) {
            return findToursOrCombos(message, norm, username);
        }

        // ── SEARCH BY PROPERTY TYPE ───────────────────────────
        if (matches(norm, "villa", "biet thu")) {
            String dest = extractDestination(norm);
            return dest != null ? searchAccommodations(dest, PropertyType.VILLA, message)
                    : askDestinationForType("Villa");
        }
        if (matches(norm, "homestay")) {
            String dest = extractDestination(norm);
            return dest != null ? searchAccommodations(dest, PropertyType.HOMESTAY, message)
                    : askDestinationForType("Homestay");
        }
        if (matches(norm, "resort")) {
            String dest = extractDestination(norm);
            return dest != null ? searchAccommodations(dest, PropertyType.RESORT, message)
                    : askDestinationForType("Resort");
        }
        if (matches(norm, "khach san", "nha nghi", "dat phong", "tim phong", "book phong", "find hotel", "find a hotel", "hotel")) {
            String dest = extractDestination(norm);
            return dest != null ? searchAccommodations(dest, PropertyType.HOTEL, message) : askDestination();
        }

        // ── DESTINATION-ONLY MENTION ──────────────────────────
        String extractedDest = extractDestination(norm);
        if (extractedDest != null) {
            return searchAccommodations(extractedDest, null, message);
        }

        Optional<ChatbotResponse> aiResponse = groqBusinessFallback(message, norm, username);
        if (aiResponse.isPresent()) {
            return aiResponse.get();
        }
        if (shouldRedirectToTravelMate(norm)) {
            return redirectToTravelMate(message, norm);
        }

        return fallback();
    }

    // ── intent handlers ──────────────────────────────────────

    private ChatbotResponse greeting(String username) {
        String displayName = resolveFirstNameFromEmail(username);
        if (CustomerLocalizationService.isEnLocale()) {
            String greetLine = (displayName != null)
                    ? "Welcome back, <strong>" + esc(displayName) + "</strong>! I am <strong>TravelBot</strong>."
                    : "Hello! I am <strong>TravelBot</strong> — TravelMate's travel assistant.";
            String accountLine = (username != null)
                    ? "<li>Check your <strong>bookings and order statuses</strong></li>"
                    : "<li><a href='/auth/login' class='bot-link'>Log in</a> to view your booking history</li>";
            String reply = "<div>"
                    + "<p>" + greetLine + "</p>"
                    + "<p>I can help you:</p>"
                    + "<ul>"
                    + "<li>Search hotels, villas, homestays &amp; resorts by destination</li>"
                    + "<li>Suggest stays &amp; tours matching your budget</li>"
                    + "<li>Explore top travel ideas across Vietnam</li>"
                    + "<li>Review 30% deposit &amp; cancellation policies</li>"
                    + "<li>Find active TravelMate promo vouchers</li>"
                    + accountLine
                    + "</ul>"
                    + "<p>How can I assist your trip today?</p>"
                    + "</div>";
            List<String> qr = (username != null)
                    ? List.of("My orders", "Find hotel", "30% deposit policy", "Vouchers")
                    : List.of("Find hotel", "Travel ideas", "30% deposit policy", "My orders");
            return new ChatbotResponse(I_GREETING, reply, qr);
        }
        String greetLine = (displayName != null)
                ? "👋 Chào mừng trở lại, <strong>" + esc(displayName) + "</strong>! Tôi là <strong>TravelBot</strong>."
                : "👋 Xin chào! Tôi là <strong>TravelBot</strong> — trợ lý du lịch của TravelMate.";
        String accountLine = (username != null)
                ? "<li>📦 Xem <strong>đặt phòng của bạn</strong> và trạng thái booking</li>"
                : "<li>🔑 <a href='/auth/login' class='bot-link'>Đăng nhập</a> để xem lịch sử đặt phòng</li>";
        String reply = "<div>"
                + "<p>" + greetLine + "</p>"
                + "<p>Tôi có thể giúp bạn:</p>"
                + "<ul>"
                + "<li>🏨 Tìm khách sạn, villa, homestay, resort theo điểm đến</li>"
                + "<li>💰 Tư vấn chuyến đi theo ngân sách và điểm đến đang mở bán</li>"
                + "<li>🗺️ Gợi ý điểm du lịch hấp dẫn</li>"
                + "<li>📋 Hướng dẫn đặt phòng &amp; chính sách cọc</li>"
                + "<li>🎫 Voucher &amp; ưu đãi hiện có</li>"
                + accountLine
                + "</ul>"
                + "<p>Bạn muốn tôi giúp gì hôm nay?</p>"
                + "</div>";
        List<String> qr = (username != null)
                ? List.of("Đặt phòng của tôi", "Tìm khách sạn", "Chính sách cọc 30%", "Voucher")
                : List.of("Tìm khách sạn", "Gợi ý điểm đến", "Chính sách cọc 30%", "Đặt phòng của tôi");
        return new ChatbotResponse(I_GREETING, reply, qr);
    }

    private ChatbotResponse myBooking(String username) {
        boolean en = CustomerLocalizationService.isEnLocale();
        if (username == null) {
            String reply = en
                    ? "<div><p>You need to <strong>log in</strong> to view your booking history.</p>"
                    + "<p><a href='/auth/login' class='bot-link'>Log in now →</a></p>"
                    + "<p>New to TravelMate? <a href='/auth/register' class='bot-link'>Create an account</a></p></div>"
                    : "<div><p>🔐 Bạn cần <strong>đăng nhập</strong> để xem lịch sử đặt phòng.</p>"
                    + "<p><a href='/auth/login' class='bot-link'>→ Đăng nhập ngay</a></p>"
                    + "<p>Chưa có tài khoản? <a href='/auth/register' class='bot-link'>Đăng ký miễn phí</a></p></div>";
            return new ChatbotResponse(I_MY_BOOKING, reply,
                    en ? List.of("Find hotel", "Booking guide") : List.of("Tìm khách sạn", "Hướng dẫn đặt phòng"));
        }

        Optional<User> userOpt = userRepository.findByEmail(username);
        if (userOpt.isEmpty()) return fallback();

        List<Booking> bookings = bookingRepository.findByUserOrderByCreatedAtDesc(userOpt.get());

        if (bookings.isEmpty()) {
            String reply = en
                    ? "<div><p>You have no stay bookings on TravelMate yet.</p>"
                    + "<p><a href='/accommodations' class='bot-link'>Browse stays</a> to start your journey!</p></div>"
                    : "<div><p>📭 Bạn chưa có đặt phòng nào trên TravelMate.</p>"
                    + "<p>Hãy <a href='/accommodations' class='bot-link'>tìm khách sạn</a> và bắt đầu hành trình!</p></div>";
            return new ChatbotResponse(I_MY_BOOKING, reply,
                    en ? List.of("Find hotel", "Travel ideas") : List.of("Tìm khách sạn", "Gợi ý điểm đến"));
        }

        List<Booking> recent = bookings.stream().limit(3).collect(Collectors.toList());
        StringBuilder sb = new StringBuilder("<div>");
        sb.append(en ? "<p><strong>Your recent stay bookings:</strong></p>" : "<p>📦 <strong>Đặt phòng gần đây của bạn:</strong></p>");

        for (Booking b : recent) {
            sb.append("<div class='bot-booking-card'>");
            sb.append("<div class='bot-bk-row'>")
              .append("<span class='bot-bk-code'>").append(esc(b.getBookingCode())).append("</span>")
              .append(statusBadge(b.getBookingStatus()))
              .append("</div>");
            if (b.getAccommodation() != null) {
                String hName = en ? CustomerLocalizationService.translate(b.getAccommodation().getName()) : b.getAccommodation().getName();
                sb.append("<p class='bot-bk-hotel'>").append(en ? "" : "🏨 ")
                  .append(esc(hName)).append("</p>");
            }
            sb.append("<p class='bot-bk-dates'>").append(en ? "" : "📅 ")
              .append(b.getCheckIn().format(DATE_FMT))
              .append(" → ").append(b.getCheckOut().format(DATE_FMT)).append("</p>");
            sb.append("<p class='bot-bk-amount'>").append(en ? "" : "💰 ").append("<strong>")
              .append(fmtPrice(b.getTotalAmount().doubleValue())).append("</strong></p>");
            sb.append("<a href='/my-bookings' class='bot-link' style='font-size:.75rem;margin-top:2px'>")
              .append(en ? "View details →" : "Xem chi tiết →").append("</a>");
            sb.append("</div>");
        }

        if (bookings.size() > 3) {
            sb.append("<a href='/my-bookings' class='bot-see-all'>")
              .append(en ? "View all " + bookings.size() + " bookings →" : "Xem tất cả " + bookings.size() + " đặt phòng →")
              .append("</a>");
        }
        sb.append("</div>");

        return new ChatbotResponse(I_MY_BOOKING, sb.toString(),
                en ? List.of("Find hotel", "30% deposit policy", "Contact support")
                   : List.of("Tìm khách sạn", "Chính sách cọc 30%", "Liên hệ hỗ trợ"));
    }

    private ChatbotResponse myTourBookings(String username) {
        boolean en = CustomerLocalizationService.isEnLocale();
        if (username == null) {
            String reply = en
                    ? "<div><p>Please <strong>log in</strong> to view your booked tours &amp; combos.</p>"
                    + "<p><a href='/auth/login' class='bot-link'>Log in now →</a></p></div>"
                    : "<div><p>🔐 Bạn cần <strong>đăng nhập</strong> để xem danh sách tour và combo đã đặt.</p>"
                    + "<p><a href='/auth/login' class='bot-link'>→ Đăng nhập ngay</a></p></div>";
            return new ChatbotResponse(I_MY_TOUR_BOOKING, reply,
                    en ? List.of("Find Dalat tours", "Find Phu Quoc combos") : List.of("Tìm tour Đà Lạt", "Tìm combo Phú Quốc"));
        }

        Optional<User> userOpt = userRepository.findByEmail(username);
        if (userOpt.isEmpty()) {
            return fallback();
        }
        User user = userOpt.get();

        if (tourBookingRepository == null) {
            return fallback();
        }

        List<TourBooking> tourBookings = tourBookingRepository.findByUserOrderByCreatedAtDesc(user);
        StringBuilder sb = new StringBuilder("<div>");

        if (tourBookings.isEmpty()) {
            sb.append(en ? "<p>You have no tour or combo orders yet.</p>"
                         : "<p>📭 Bạn chưa có đơn đặt tour hoặc combo nào trên TravelMate.</p>");
            // Nếu khách đã có đơn phòng, gợi ý luôn tour trong ngày tương ứng
            List<Booking> activeHotelBookings = bookingRepository.findByUserOrderByCreatedAtDesc(user).stream()
                    .filter(b -> b.getTripOrder() == null)
                    .filter(b -> b.getBookingStatus() == BookingStatus.CONFIRMED
                            || b.getBookingStatus() == BookingStatus.PENDING_PAYMENT)
                    .toList();
            if (!activeHotelBookings.isEmpty() && tourLinkService != null) {
                Booking latest = activeHotelBookings.get(0);
                SuggestedDayToursForBookingResponse suggested =
                        tourLinkService.getSuggestedDayToursForBooking(latest.getId(), user);
                if (!suggested.suggestedTours().isEmpty()) {
                    sb.append(en ? "<p>You have stay booking <strong>" : "<p>💡 Bạn đang có đơn phòng <strong>")
                      .append(esc(latest.getBookingCode()))
                      .append(en ? "</strong> at <strong>" : "</strong> tại <strong>")
                      .append(esc(en ? CustomerLocalizationService.translate(suggested.accommodationName()) : suggested.accommodationName()))
                      .append(en ? "</strong> — add a day tour:</p><ul>" : "</strong> — có thể ghép thêm Tour trong ngày:</p><ul>");
                    suggested.suggestedTours().stream().limit(2).forEach(st ->
                            sb.append("<li><strong>").append(esc(en ? CustomerLocalizationService.translate(st.name()) : st.name())).append("</strong> (")
                              .append(esc(st.tourCode())).append(") — <a href='/tours/")
                              .append(st.tourId()).append("' class='bot-link'>").append(en ? "View tour" : "Xem tour").append("</a></li>"));
                    sb.append("</ul>");
                }
            }
            sb.append(en ? "<p>Explore <a href='/tours' class='bot-link'>TravelMate Tours &amp; Combos →</a></p></div>"
                         : "<p>Khám phá <a href='/tours' class='bot-link'>Tour &amp; Combo TravelMate →</a></p></div>");
            return new ChatbotResponse(I_MY_TOUR_BOOKING, sb.toString(),
                    en ? List.of("Find Dalat tours", "Find Phu Quoc combos", "My orders")
                       : List.of("Tìm tour Đà Lạt", "Tìm combo Phú Quốc", "Đặt phòng của tôi"));
        }

        sb.append(en ? "<p><strong>Your recent Tour &amp; Combo orders:</strong></p>"
                     : "<p>🎒 <strong>Đơn Tour &amp; Combo gần đây của bạn:</strong></p>");
        for (TourBooking tb : tourBookings.stream().limit(3).toList()) {
            sb.append("<div class='bot-booking-card'>");
            sb.append("<div class='bot-bk-row'><span class='bot-bk-code'>")
              .append(esc(tb.getTripOrder() != null ? tb.getTripOrder().getTripCode() : tb.getTourBookingCode()))
              .append("</span> <span class='bot-badge'>").append(esc(tb.getStatus().name())).append("</span></div>");
            if (tb.getTour() != null) {
                String tName = en ? CustomerLocalizationService.translate(tb.getTour().getName()) : tb.getTour().getName();
                sb.append("<p class='bot-bk-hotel'>").append(esc(tName)).append("</p>");
            }
            sb.append("<p class='bot-bk-dates'>").append(en ? "Departure: " : "📅 Khởi hành: ")
              .append(tb.getDepartureDate().format(DATE_FMT))
              .append(" → ").append(tb.getReturnDate().format(DATE_FMT)).append("</p>");
            sb.append("<p class='bot-bk-amount'><strong>")
              .append(fmtPrice(tb.getTripOrder() != null
                      ? tb.getTripOrder().getTotalAmount().doubleValue()
                      : tb.getTourAmount().doubleValue()))
              .append("</strong></p>");
            sb.append("<a href='/my-bookings?tab=TRIPS' class='bot-link' style='font-size:.75rem'>")
              .append(en ? "View details →" : "Xem chi tiết →").append("</a></div>");
        }
        sb.append("</div>");
        return new ChatbotResponse(I_MY_TOUR_BOOKING, sb.toString(),
                en ? List.of("Find Dalat tours", "My orders", "30% deposit policy")
                   : List.of("Tìm tour Đà Lạt", "Đặt phòng của tôi", "Chính sách cọc 30%"));
    }

    private ChatbotResponse findToursOrCombos(String message, String norm, String username) {
        if (tourService == null) {
            return fallback();
        }
        boolean en = CustomerLocalizationService.isEnLocale();

        // Trường hợp khách hỏi ghép tour trong ngày cho phòng đã đặt
        boolean askForExistingRoom = matches(norm, "da dat phong", "co phong", "ket hop", "ghep tour");
        if (askForExistingRoom && username != null && tourLinkService != null) {
            Optional<User> userOpt = userRepository.findByEmail(username);
            if (userOpt.isPresent()) {
                User user = userOpt.get();
                List<Booking> activeStays = bookingRepository.findByUserOrderByCreatedAtDesc(user).stream()
                        .filter(b -> b.getTripOrder() == null)
                        .filter(b -> b.getBookingStatus() == BookingStatus.CONFIRMED
                                || b.getBookingStatus() == BookingStatus.PENDING_PAYMENT)
                        .toList();
                if (!activeStays.isEmpty()) {
                    Booking booking = activeStays.get(0);
                    SuggestedDayToursForBookingResponse suggested =
                            tourLinkService.getSuggestedDayToursForBooking(booking.getId(), user);
                    StringBuilder sb = new StringBuilder("<div>");
                    sb.append(en ? "<p>You have stay booking <strong>" : "<p>🏨 Bạn đang có đơn phòng <strong>")
                      .append(esc(booking.getBookingCode()))
                      .append(en ? "</strong> at <strong>" : "</strong> tại <strong>")
                      .append(esc(en ? CustomerLocalizationService.translate(suggested.accommodationName()) : suggested.accommodationName())).append("</strong> (")
                      .append(suggested.checkIn().format(DATE_FMT)).append(" → ")
                      .append(suggested.checkOut().format(DATE_FMT)).append(").</p>");
                    if (suggested.suggestedTours().isEmpty()) {
                        sb.append(en
                                ? "<p>No matching available day tours found for your stay dates in " + esc(CustomerLocalizationService.translate(suggested.city())) + ".</p>"
                                : "<p>Hiện chưa có tour trong ngày còn chỗ trùng với khoảng ngày lưu trú của bạn tại " + esc(suggested.city()) + ".</p>");
                    } else {
                        sb.append(en ? "<p><strong>Suggested day tours for your stay:</strong></p><ul>"
                                     : "<p>🎒 <strong>Tour trong ngày gợi ý ghép cùng kỳ nghỉ:</strong></p><ul>");
                        for (SuggestedDayTourItemDto item : suggested.suggestedTours().stream().limit(3).toList()) {
                            sb.append("<li><strong>").append(esc(item.name())).append("</strong> (")
                              .append(esc(item.tourCode())).append(", ").append(esc(item.durationLabel())).append(")");
                            if (!item.matchingDepartures().isEmpty()) {
                                var dep = item.matchingDepartures().get(0);
                                sb.append(en ? " · Departure " : " · Khởi hành ").append(dep.departureDate().format(DATE_FMT))
                                  .append(" · <strong>").append(fmtPrice(dep.adultPrice().doubleValue())).append("</strong>")
                                  .append(en ? "/adult (" + dep.remainingSlots() + " spots left)"
                                             : "/người lớn (còn " + dep.remainingSlots() + " suất)");
                            }
                            sb.append(" · <a href='/tours/").append(item.tourId()).append("' class='bot-link'>")
                              .append(en ? "View details" : "Xem chi tiết").append("</a></li>");
                        }
                        sb.append("</ul>");
                    }
                    sb.append("<p style='font-size:.78rem;color:#475569'>")
                      .append(en ? "Slots are reserved only after you confirm and pay." : "Hệ thống chỉ giữ suất sau khi bạn xác nhận thông tin và thanh toán.")
                      .append("</p></div>");
                    return new ChatbotResponse(I_FIND_TOUR, sb.toString(),
                            en ? List.of("My tours", "Vouchers", "Find hotel") : List.of("Tour của tôi", "Xem voucher", "Tìm khách sạn"));
                }
            }
        }

        String dest = extractDestination(norm);
        String destDisplay = dest != null ? resolveDisplayName(dest) : null;
        TourType typeFilter = null;
        if (matches(norm, "combo")) {
            typeFilter = TourType.COMBO_TOUR_STAY;
        } else if (matches(norm, "trong ngay", "1 ngay", "nua ngay", "day tour")) {
            typeFilter = TourType.DAY_TOUR;
        } else if (matches(norm, "nhieu ngay", "co luu tru", "kem khach san", "multi-day", "multiday")) {
            typeFilter = TourType.MULTI_DAY_STAY;
        }

        List<TourSummaryDto> results = tourService.searchActiveTours(new TourSearchCriteria(
                null, null, destDisplay, typeFilter, null, null, null, null, null, null, null, true, null, "FEATURED"));
        if (results.isEmpty() && typeFilter == TourType.COMBO_TOUR_STAY) {
            results = tourService.searchActiveTours(new TourSearchCriteria(
                    null, null, destDisplay, null, null, null, null, null, null, null, true, true, null, "FEATURED"));
        }

        String shownDest = (en && destDisplay != null) ? CustomerLocalizationService.translate(destDisplay) : destDisplay;
        StringBuilder sb = new StringBuilder("<div>");
        if (results.isEmpty()) {
            sb.append(en ? "<p>No open tours or combos match right now" : "<p>😔 Hiện TravelMate chưa tìm thấy tour hoặc combo đang mở bán");
            if (shownDest != null) {
                sb.append(en ? " for <strong>" : " cho điểm đến <strong>").append(esc(shownDest)).append("</strong>");
            }
            sb.append(en
                    ? ".</p><p>Browse <a href='/tours' class='bot-link'>all Tours &amp; Combos</a> or try Da Lat, Nha Trang, Phu Quoc.</p></div>"
                    : ".</p><p>Bạn có thể xem <a href='/tours' class='bot-link'>tất cả Tour &amp; Combo</a> hoặc hỏi điểm đến khác (Đà Lạt, Nha Trang, Phú Quốc).</p></div>");
            return new ChatbotResponse(I_FIND_TOUR, sb.toString(),
                    en ? List.of("Dalat tours", "Phu Quoc combos", "Find hotel")
                       : List.of("Tìm tour Đà Lạt", "Tìm combo Phú Quốc", "Tìm khách sạn"));
        }

        sb.append(en ? "<p><strong>Recommended Tours &amp; Combos" : "<p>🎒 <strong>Tour &amp; Combo phù hợp");
        if (shownDest != null) {
            sb.append(en ? " in " : " tại ").append(esc(shownDest));
        }
        sb.append(":</strong></p>");

        for (TourSummaryDto t : results.stream().limit(3).toList()) {
            sb.append("<div class='bot-hotel-card'>")
              .append("<p><strong>").append(esc(t.name())).append("</strong> (")
              .append(esc(t.tourCode())).append(" · ").append(esc(t.tourTypeLabel())).append(")</p>")
              .append("<p>").append(esc(t.durationLabel()))
              .append(en ? " · From <strong>" : " · 💵 Từ <strong>").append(fmtPrice(t.startingAdultPrice().doubleValue()))
              .append(en ? "</strong>/adult" : "</strong>/người lớn");
            if (t.nextDepartureDate() != null) {
                sb.append(" · ").append(t.nextDepartureDate().format(DATE_FMT));
            }
            sb.append(en ? " · " + t.totalRemainingSlots() + " spots left</p>"
                         : " · Còn " + t.totalRemainingSlots() + " suất</p>");

            if (t.requiresAccommodation() && tourLinkService != null) {
                TourStayOptionsResponse stayOpts = tourLinkService.getStayOptionsForTour(t.id(), null);
                List<String> hotelNames = stayOpts.segments().stream()
                        .flatMap(seg -> seg.accommodations().stream())
                        .map(LinkedAccommodationOptionDto::accommodationName)
                        .distinct()
                        .limit(2)
                        .toList();
                if (!hotelNames.isEmpty()) {
                    sb.append("<p style='font-size:.8rem'>").append(en ? "Linked stays: <strong>" : "🏨 Lưu trú liên kết: <strong>")
                      .append(esc(String.join(", ", hotelNames))).append("</strong></p>");
                }
            }
            sb.append("<a href='/tours/").append(t.id()).append("' class='bot-link'>")
              .append(en ? "View itinerary &amp; pick rooms →" : "Xem lịch trình &amp; chọn phòng →")
              .append("</a></div>");
        }
        sb.append("<p style='font-size:.78rem;color:#475569'>")
          .append(en ? "TravelMate reserves spots once you confirm booking details." : "TravelMate chỉ giữ suất và tạo đơn khi bạn xác nhận thông tin đặt tour.")
          .append("</p></div>");

        return new ChatbotResponse(I_FIND_TOUR, sb.toString(),
                en ? List.of("My tours", "Vouchers", "30% deposit policy")
                   : List.of("Tour của tôi", "Voucher TOUR10 & COMBO15", "Chính sách cọc 30%"));
    }

    private ChatbotResponse bookingGuide() {
        boolean en = CustomerLocalizationService.isEnLocale();
        String reply = en
                ? "<div><p><strong>TravelMate Booking Guide:</strong></p><ol>"
                + "<li>Enter your destination and check-in/out dates on the home search bar</li>"
                + "<li>Select a matching hotel, villa, homestay, or resort</li>"
                + "<li>Choose room type, quantity, and enter guest details</li>"
                + "<li>Log in or register if needed</li>"
                + "<li>Choose <strong>30% deposit</strong> or <strong>100% full payment</strong> via VNPAY</li>"
                + "<li>Track your booking code &amp; status in <strong>My Orders</strong></li>"
                + "</ol></div>"
                : "<div><p>📋 <strong>Hướng dẫn đặt phòng TravelMate:</strong></p><ol>"
                + "<li>🔍 Nhập điểm đến, ngày check-in/out vào thanh tìm kiếm trang chủ</li>"
                + "<li>🏨 Chọn khách sạn phù hợp từ danh sách kết quả</li>"
                + "<li>🛏 Chọn loại phòng và số lượng phòng cần đặt</li>"
                + "<li>👤 Đăng nhập hoặc tạo tài khoản (nếu chưa có)</li>"
                + "<li>💳 Chọn <strong>đặt cọc 30%</strong> hoặc <strong>thanh toán 100%</strong> qua VNPAY</li>"
                + "<li>✅ Nhận mã đặt phòng và theo dõi trạng thái trong mục <strong>Đặt phòng của tôi</strong></li>"
                + "</ol><p>💡 <em>Xem lại đặt phòng tại mục \"Đặt phòng của tôi\" sau khi đăng nhập.</em></p></div>";
        return new ChatbotResponse(I_BOOKING_GUIDE, reply,
                en ? List.of("30% deposit policy", "Payment info", "Contact support")
                   : List.of("Chính sách cọc 30%", "Thông tin thanh toán", "Liên hệ hỗ trợ"));
    }

    private ChatbotResponse bookingPolicy() {
        boolean en = CustomerLocalizationService.isEnLocale();
        String reply = en
                ? "<div><p><strong>TravelMate Booking &amp; Deposit Policy:</strong></p>"
                + "<ul>"
                + "<li><strong>30% deposit</strong> via VNPAY: reserves your rooms immediately; pay the remaining <strong>70%</strong> at check-in.</li>"
                + "<li><strong>100% full payment</strong> online: fast confirmation and eligible for partial refund before check-in.</li>"
                + "<li><strong>Cancellation</strong>: 30% deposits are non-refundable; 100% pre-paid orders cancelled before check-in receive a 70% refund request (30% cancellation fee).</li>"
                + "</ul><p>Need help? <a href='/contact' class='bot-link'>Contact support</a></p></div>"
                : "<div><p>📋 <strong>Chính sách đặt phòng TravelMate:</strong></p>"
                + "<p><strong>💳 Hình thức thanh toán:</strong></p><ul>"
                + "<li><strong>Đặt cọc 30%</strong> qua VNPAY → đơn được ghi nhận và TravelMate giữ phòng/căn trên hệ thống</li>"
                + "<li>Thanh toán <strong>70% còn lại</strong> trực tiếp tại cơ sở khi nhận phòng</li>"
                + "<li>Hoặc <strong>thanh toán 100%</strong> trực tuyến để được ưu tiên xác nhận nhanh</li>"
                + "</ul><p><strong>🚫 Chính sách hủy &amp; no-show:</strong></p><ul>"
                + "<li><strong>Cọc 30%</strong>: nếu hủy hoặc không đến nhận phòng, tiền cọc không được hoàn lại</li>"
                + "<li><strong>Thanh toán 100%</strong>: hủy trước ngày check-in sẽ gửi yêu cầu hoàn dự kiến 70%; phí hủy 30%</li>"
                + "<li>Phòng/căn được mở lại sau khi ghi nhận hủy để khách khác có thể đặt</li>"
                + "</ul><p>📞 Cần hỗ trợ hủy đơn? <a href='/contact' class='bot-link'>Liên hệ ngay</a></p></div>";
        return new ChatbotResponse(I_BOOKING_POLICY, reply,
                en ? List.of("Payment info", "Booking guide", "Contact support")
                   : List.of("Thông tin thanh toán", "Hướng dẫn đặt phòng", "Liên hệ hỗ trợ"));
    }

    private ChatbotResponse paymentInfo() {
        boolean en = CustomerLocalizationService.isEnLocale();
        String reply = en
                ? "<div><p><strong>TravelMate Payments:</strong></p><ul>"
                + "<li>Online checkout powered by <strong>VNPAY</strong></li>"
                + "<li>Supports VNPAY Sandbox test cards in demo mode</li>"
                + "<li>Automatic order confirmation upon VNPAY payment callback</li>"
                + "</ul><p>Need assistance? <a href='/contact' class='bot-link'>Contact us</a>.</p></div>"
                : "<div><p>💳 <strong>Thanh toán TravelMate:</strong></p><ul>"
                + "<li>✅ Thanh toán trực tuyến qua <strong>VNPAY Sandbox</strong> trong bản demo</li>"
                + "<li>🏦 Hỗ trợ mô phỏng thanh toán bằng thẻ test do VNPAY cung cấp</li>"
                + "<li>🔒 Mã hóa SSL — bảo mật tuyệt đối</li>"
                + "<li>⏱ Sau khi thanh toán/cọc thành công, TravelMate tự xác nhận kết quả VNPAY và giữ phòng/căn trên hệ thống</li>"
                + "</ul><p>⚠️ Gặp sự cố? <a href='/contact' class='bot-link'>Liên hệ hỗ trợ ngay</a>.</p></div>";
        return new ChatbotResponse(I_PAYMENT, reply,
                en ? List.of("30% deposit policy", "Booking guide", "Contact support")
                   : List.of("Chính sách cọc 30%", "Hướng dẫn đặt phòng", "Liên hệ hỗ trợ"));
    }

    private ChatbotResponse voucherInfo() {
        boolean en = CustomerLocalizationService.isEnLocale();
        List<Voucher> active = voucherRepository
                .findByVoucherScopeOrderByCreatedAtDesc(VoucherScope.USER_GLOBAL)
                .stream()
                .filter(Voucher::isCurrentlyValid)
                .limit(5)
                .collect(Collectors.toList());

        StringBuilder sb = new StringBuilder("<div>");
        sb.append(en ? "<p><strong>Active TravelMate Vouchers:</strong></p>"
                     : "<p>🎫 <strong>Voucher ưu đãi đang hoạt động:</strong></p>");

        if (active.isEmpty()) {
            sb.append(en ? "<p>No global vouchers are currently active.</p>"
                         : "<p>Hiện chưa có voucher toàn sàn nào đang hoạt động.</p><p>Kiểm tra lại sau hoặc hỏi đối tác về voucher riêng của cơ sở.</p>");
        } else {
            sb.append("<div class='bot-voucher-list'>");
            for (Voucher v : active) {
                String discountStr = (v.getDiscountType() == DiscountType.PERCENT)
                        ? (en ? "Save " : "Giảm ") + v.getDiscountValue().stripTrailingZeros().toPlainString() + "%"
                        + (v.getMaxDiscountAmount() != null
                                ? (en ? " (up to " : " (tối đa ") + fmtPrice(v.getMaxDiscountAmount().doubleValue()) + ")"
                                : "")
                        : (en ? "Save " : "Giảm ") + fmtPrice(v.getDiscountValue().doubleValue());
                String expireStr = (v.getEndDate() != null)
                        ? (en ? "Expires: " : "HSD: ") + v.getEndDate().format(DATE_FMT)
                        : (en ? "No expiry" : "Không giới hạn");
                String minStr = (v.getMinOrderAmount() != null
                        && v.getMinOrderAmount().compareTo(java.math.BigDecimal.ZERO) > 0)
                        ? (en ? "Min order: " : "Đơn tối thiểu: ") + fmtPrice(v.getMinOrderAmount().doubleValue())
                        : null;
                sb.append("<div class='bot-voucher-item'>")
                  .append("<span class='bot-v-code'>").append(esc(v.getCode())).append("</span>");
                if (v.getName() != null && !v.getName().isBlank()) {
                    sb.append("<span class='bot-v-name'>").append(esc(en ? CustomerLocalizationService.translate(v.getName()) : v.getName())).append("</span>");
                }
                sb.append("<span class='bot-v-discount'>").append(esc(discountStr)).append("</span>");
                if (minStr != null) {
                    sb.append("<span class='bot-v-expire'>").append(esc(minStr)).append("</span>");
                }
                sb.append("<span class='bot-v-expire'>").append(esc(expireStr)).append("</span>")
                  .append("</div>");
            }
            sb.append("</div>");
            sb.append("<p style='font-size:.78rem;color:#475569;margin-top:6px'>")
              .append(en ? "Enter the promo code at checkout to apply savings."
                         : "💡 Nhập mã tại bước xác nhận đặt phòng để được giảm giá.")
              .append("</p>");
        }
        sb.append("<a href='/vouchers' class='bot-link' style='font-size:.78rem'>")
          .append(en ? "View all vouchers →" : "Xem tất cả voucher →").append("</a></div>");

        return new ChatbotResponse(I_VOUCHER, sb.toString(),
                en ? List.of("Find hotel", "Booking guide", "Contact support")
                   : List.of("Tìm khách sạn", "Hướng dẫn đặt phòng", "Liên hệ hỗ trợ"));
    }

    private ChatbotResponse contactInfo() {
        boolean en = CustomerLocalizationService.isEnLocale();
        String reply = en
                ? "<div><p><strong>TravelMate Contact &amp; Support:</strong></p><ul>"
                + "<li>Email: <strong>support@travelmate.vn</strong></li>"
                + "<li>Hotline: <strong>1800 6868</strong> (08:00–22:00 daily)</li>"
                + "<li>Submit support inquiry: <a href='/contact' class='bot-link'>Contact page</a></li>"
                + "</ul><p>Responses within <strong>2 hours</strong> during support hours.</p></div>"
                : "<div><p>📞 <strong>Liên hệ &amp; Hỗ trợ TravelMate:</strong></p><ul>"
                + "<li>📧 Email: <strong>support@travelmate.vn</strong></li>"
                + "<li>☎️ Hotline: <strong>1800 6868</strong> (8:00–22:00 hằng ngày)</li>"
                + "<li>📝 Gửi yêu cầu / báo cáo cơ sở: <a href='/contact' class='bot-link'>Trang Liên hệ</a></li>"
                + "</ul><p>🕐 Phản hồi trong vòng <strong>2 giờ</strong> trong giờ làm việc.</p></div>";
        return new ChatbotResponse(I_CONTACT, reply,
                en ? List.of("Find hotel", "Booking guide", "30% deposit policy")
                   : List.of("Tìm khách sạn", "Hướng dẫn đặt phòng", "Chính sách cọc 30%"));
    }

    private ChatbotResponse allHotels() {
        boolean en = CustomerLocalizationService.isEnLocale();
        String reply = en
                ? "<p>Browse all stays available on TravelMate:</p>"
                + "<p><a href='/accommodations' class='bot-link'>All hotels, villas &amp; resorts →</a></p>"
                + "<p>Or type a destination name (e.g., Da Lat, Nha Trang, Phu Quoc) for instant recommendations!</p>"
                : "<p>🏨 Xem toàn bộ danh sách nơi lưu trú trên TravelMate:</p>"
                + "<p><a href='/accommodations' class='bot-link'>→ Danh sách khách sạn &amp; villa</a></p>"
                + "<p>Hoặc nhập tên điểm đến để tôi tìm nhanh cho bạn!</p>";
        return new ChatbotResponse(I_FIND, reply, currentDestinationQuickReplies());
    }

    private ChatbotResponse travelDestinations() {
        boolean en = CustomerLocalizationService.isEnLocale();
        List<String> destinations = currentDestinationNames(10);
        String chips = destinations.isEmpty()
                ? "<span class='bot-dest-chip'>" + (en ? "No active destinations" : "Chưa có điểm đến đang mở bán") + "</span>"
                : destinations.stream()
                        .map(destination -> "<span class='bot-dest-chip'>"
                                + esc(en ? CustomerLocalizationService.translate(destination) : destination) + "</span>")
                        .collect(Collectors.joining());
        String reply = en
                ? "<div><p><strong>Available destinations on TravelMate:</strong></p><div class='bot-dest-grid'>" + chips
                + "</div><p>Type a destination to find stays and tours!</p></div>"
                : "<div><p>🗺️ <strong>Điểm đến đang mở bán trên TravelMate:</strong></p><div class='bot-dest-grid'>" + chips
                + "</div><p>Gõ tên điểm đến để tôi tìm khách sạn phù hợp!</p></div>";
        return new ChatbotResponse(I_TRAVEL, reply, currentDestinationQuickReplies());
    }

    private ChatbotResponse travelSuggestionForDest(String destination) {
        String displayName = resolveDisplayName(destination);
        Set<String> slugs = DestinationAliasUtil.searchSlugs(destination);
        String slug = DestinationAliasUtil.normalizeSlug(destination);

        List<TravelPost> posts = slugs.isEmpty()
                ? travelPostRepository.findTop3ByDestinationSlugAndStatusOrderByCreatedAtDesc(
                        slug, TravelPost.Status.VISIBLE)
                : travelPostRepository.findTop3ByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                        slugs, TravelPost.Status.VISIBLE);

        if (posts.isEmpty()) {
            return searchAccommodations(destination, null, destination);
        }

        StringBuilder sb = new StringBuilder("<div>");
        sb.append("<p>🗺️ <strong>Gợi ý du lịch ").append(esc(displayName)).append(":</strong></p>");
        for (TravelPost p : posts) {
            sb.append("<div class='bot-post-card'>");
            if (p.getThumbnailUrl() != null && !p.getThumbnailUrl().isBlank()) {
                sb.append("<img src='").append(p.getThumbnailUrl())
                  .append("' alt='' class='bot-post-img' loading='lazy'/>");
            }
            sb.append("<div class='bot-post-body'>")
              .append("<p class='bot-post-title'>").append(esc(p.getTitle())).append("</p>");
            if (p.getSummary() != null && !p.getSummary().isBlank()) {
                String s = p.getSummary();
                if (s.length() > 90) s = s.substring(0, 87) + "...";
                sb.append("<p class='bot-post-summary'>").append(esc(s)).append("</p>");
            }
            sb.append("<a href='").append(esc(p.getSourceUrl()))
              .append("' class='bot-link' target='_blank' rel='noopener'>Đọc thêm →</a>")
              .append("</div></div>");
        }
        sb.append("</div>");

        return new ChatbotResponse(I_TRAVEL, sb.toString(),
                List.of("Tìm khách sạn " + displayName, "Xem thêm bài viết", "Điểm đến khác"));
    }

    private ChatbotResponse travelPreferenceSuggestion(TravelPreference preference) {
        String firstDest = preference.destinations().get(0);
        StringBuilder sb = new StringBuilder("<div>");
        sb.append("<p>").append(preference.icon()).append(" Nếu bạn muốn ")
          .append("<strong>").append(esc(preference.label())).append("</strong>, TravelMate gợi ý:</p>")
          .append(destinationChips(preference.destinations()))
          .append("<p style='font-size:.8rem;color:#475569;margin-top:6px'>")
          .append(esc(preference.note())).append(".</p>")
          .append(botActionRow(firstDest));
        sb.append("</div>");

        return new ChatbotResponse(I_TRAVEL, sb.toString(),
                List.of("Tôi có 3 triệu", "Xem nơi lưu trú " + firstDest,
                        "Xem gợi ý du lịch", "Xem voucher"));
    }

    private ChatbotResponse shortItinerary(String destination, int nights) {
        String displayName = resolveDisplayName(destination);
        int safeNights = Math.max(1, nights);
        int days = safeNights + 1;
        TravelPreference preference = preferenceForDestination(displayName);

        StringBuilder sb = new StringBuilder("<div>");
        sb.append("<p>🗓️ <strong>Lịch trình tham khảo ")
          .append(esc(displayName)).append(" ")
          .append(days).append(" ngày ").append(safeNights).append(" đêm:</strong></p>")
          .append("<ol>")
          .append("<li>Ngày 1: di chuyển, nhận phòng, đi dạo khu trung tâm và ăn tối nhẹ.</li>");
        if (days >= 3) {
            sb.append("<li>Ngày 2: tham quan điểm nổi bật, chụp ảnh, thử món địa phương.</li>")
              .append("<li>Ngày ").append(days)
              .append(": nghỉ ngơi, mua quà, trả phòng và về lại.</li>");
        } else {
            sb.append("<li>Ngày 2: tham quan điểm nổi bật, mua quà, trả phòng và về lại.</li>");
        }
        sb.append("</ol>")
          .append("<p style='font-size:.8rem;color:#475569'>TravelMate gợi ý lịch trình ngắn để bạn dễ demo. Chi phí vé xe/máy bay chưa nằm trong hệ thống nên mình không cam kết phần đó.</p>");
        if (preference != null) {
            sb.append("<p style='font-size:.8rem;color:#475569'>Phong cách phù hợp: ")
              .append(preference.icon()).append(" ").append(esc(preference.label()))
              .append(" - ").append(esc(preference.note())).append(".</p>");
        }
        sb.append(botActionRow(displayName)).append("</div>");

        return new ChatbotResponse(I_TRAVEL, sb.toString(),
                List.of("Tìm khách sạn " + displayName, "Tôi có 3 triệu",
                        "Xem voucher", "Điểm đến khác"));
    }

    private ChatbotResponse searchAccommodations(String destination, PropertyType propertyType, String queryText) {
        boolean en = CustomerLocalizationService.isEnLocale();
        String displayName = resolveDisplayName(destination);
        String shownDest = en ? CustomerLocalizationService.translate(displayName) : displayName;
        String typeLabel = typeLabel(propertyType);
        String typeParam = (propertyType != null) ? "&type=" + propertyType.name() : "";
        String norm = DestinationAliasUtil.normalizeText(queryText);
        int guests = extractGuests(norm);
        int rooms = extractRooms(norm);
        StayDates dates = extractStayDates(queryText, extractNights(norm));

        List<Accommodation> pool = (propertyType != null)
                ? accommodationRepository.findByPropertyTypeAndApprovalStatus(
                        propertyType, ApprovalStatus.APPROVED)
                : accommodationRepository.findByApprovalStatusOrderByCreatedAtDesc(
                        ApprovalStatus.APPROVED);

        List<Accommodation> matching = pool.stream()
                .filter(a -> DestinationAliasUtil.matchesTextOrDestination(a.getCity(), destination)
                          || DestinationAliasUtil.matchesTextOrDestination(a.getName(), destination))
                .collect(Collectors.toList());

        if (matching.isEmpty()) {
            String reply = en
                    ? "<p>No <strong>" + esc(typeLabel) + "</strong> properties found in <strong>" + esc(shownDest) + "</strong>.</p>"
                    + "<p><a href='/accommodations?keyword=" + encUrl(displayName) + typeParam
                    + "' class='bot-link'>Search all stays</a> or choose another destination.</p>"
                    : "<p>😔 Chưa có <strong>" + esc(typeLabel) + "</strong> nào ở <strong>"
                    + esc(displayName) + "</strong> trong hệ thống.</p>"
                    + "<p><a href='/accommodations?keyword=" + encUrl(displayName) + typeParam
                    + "' class='bot-link'>Tìm kiếm trên trang danh sách</a> hoặc chọn điểm đến khác.</p>";
            return new ChatbotResponse(I_FIND, reply, destinationFallbackQuickReplies());
        }

        List<AvailableRoomSuggestion> available = findAvailableRooms(
                matching, dates, rooms, guests, 0L).stream().limit(5).toList();
        if (available.isEmpty()) {
            String reply = en
                    ? "<p>No matching <strong>" + esc(typeLabel) + "</strong> rooms available in <strong>" + esc(shownDest)
                    + "</strong> for " + dates.checkIn() + " to " + dates.checkOut() + ".</p>"
                    + "<p><a href='/accommodations?keyword=" + encUrl(displayName) + typeParam
                    + "' class='bot-link'>View more stays</a> or change check-in/out dates.</p>"
                    : "<p>Hiện chưa còn <strong>" + esc(typeLabel) + "</strong> phù hợp tại <strong>"
                    + esc(displayName) + "</strong> cho kỳ " + dates.checkIn() + " đến " + dates.checkOut() + ".</p>"
                    + "<p><a href='/accommodations?keyword=" + encUrl(displayName) + typeParam
                    + "' class='bot-link'>Xem thêm lựa chọn</a> hoặc đổi ngày lưu trú.</p>";
            return new ChatbotResponse(I_FIND, reply, destinationFallbackQuickReplies());
        }

        StringBuilder sb = new StringBuilder("<div class='bot-hotel-results'>");
        sb.append(en
                ? "<p>Available stays in <strong>" + esc(shownDest) + "</strong>:</p>"
                : "<p>🏨 Phòng/căn đang còn trống tại <strong>" + esc(displayName) + "</strong>:</p>")
          .append("<p class='bot-budget-note'>").append(en ? "Checked for <strong>" : "Kiểm tra cho <strong>")
          .append(dates.checkIn()).append(" - ").append(dates.checkOut())
          .append("</strong>, ").append(guests).append(en ? " guest(s), " : " khách, ")
          .append(rooms).append(en ? " room(s)" : " phòng")
          .append(dates.suppliedByUser() ? ".</p>"
                  : (en ? " (default nearest dates; you can specify custom dates).</p>" : " (ngày mặc định gần nhất; bạn có thể nhập ngày cụ thể).</p>"));

        for (AvailableRoomSuggestion suggestion : available) {
            sb.append(roomCard(suggestion, dates, guests, rooms));
        }

        sb.append("<a href='/accommodations?keyword=").append(encUrl(displayName)).append(typeParam)
          .append("' class='bot-see-all'>")
          .append(en ? "View all " + esc(typeLabel) + " →" : "Xem tất cả " + esc(typeLabel) + " →")
          .append("</a></div>");

        return new ChatbotResponse(I_FIND, sb.toString(),
                en ? List.of("Book hotel " + shownDest, "Travel ideas " + shownDest, "Booking guide")
                   : List.of("Đặt phòng " + displayName, "Gợi ý du lịch " + displayName, "Hướng dẫn đặt phòng"));
    }

    private ChatbotResponse askDestination() {
        boolean en = CustomerLocalizationService.isEnLocale();
        String reply = en
                ? "<p>Where would you like to find a <strong>hotel</strong>?</p><p>Type a city or destination name!</p>"
                : "<p>🏨 Bạn muốn tìm <strong>khách sạn</strong> ở đâu?</p>"
                + "<p>Nhập tên thành phố hoặc điểm đến bạn muốn đặt phòng nhé!</p>";
        return new ChatbotResponse(I_FIND, reply, currentDestinationQuickReplies());
    }

    private ChatbotResponse askDestinationForType(String typeDisplay) {
        boolean en = CustomerLocalizationService.isEnLocale();
        String reply = en
                ? "<p>Where would you like to find a <strong>" + esc(typeDisplay) + "</strong>?</p><p>Type a city or destination name!</p>"
                : "<p>🏡 Bạn muốn tìm <strong>" + esc(typeDisplay) + "</strong> ở đâu?</p>"
                + "<p>Nhập tên thành phố hoặc điểm đến nhé!</p>";
        return new ChatbotResponse(I_FIND, reply, currentDestinationQuickReplies());
    }

    private ChatbotResponse outOfScope() {
        boolean en = CustomerLocalizationService.isEnLocale();
        String suggest = currentPrimaryDestination();
        String shownSuggest = en ? CustomerLocalizationService.translate(suggest) : suggest;
        String destinationText = currentDestinationText(4);
        String shownDestinations = en ? CustomerLocalizationService.translate(destinationText) : destinationText;
        String reply = en
                ? "<div><p>I focus on <strong>Vietnam travel, tours, and accommodation bookings on TravelMate</strong>.</p>"
                + "<p>Explore trending destinations available right now: <strong>" + esc(shownDestinations) + "</strong>.</p>"
                + botActionRow(suggest) + "</div>"
                : "<div><p>🤖 Câu này nằm ngoài phạm vi đồ án, nên mình sẽ kéo về <strong>du lịch và đặt phòng trên TravelMate</strong>.</p>"
                + "<p>Nếu bạn muốn đổi không khí, mình có thể gợi ý theo các điểm đến đang mở bán: "
                + "<strong>" + esc(destinationText) + "</strong>.</p>"
                + botActionRow(suggest) + "</div>";
        return new ChatbotResponse(I_OUT_OF_SCOPE, reply,
                en ? List.of("Find hotel", "Travel ideas " + shownSuggest, "Vouchers", "Contact support")
                   : List.of("Tôi có 3 triệu", "Gợi ý " + suggest, "Tìm homestay yên tĩnh", "Liên hệ hỗ trợ"));
    }

    private ChatbotResponse fallback() {
        boolean en = CustomerLocalizationService.isEnLocale();
        List<String> examples = currentDestinationQuickReplies();
        String exampleText = examples.stream()
                .filter(q -> !q.equalsIgnoreCase("Xem tất cả") && !q.equalsIgnoreCase("See all"))
                .limit(2)
                .map(q -> en ? CustomerLocalizationService.translate(q) : q)
                .collect(Collectors.joining("\", \""));
        if (!exampleText.isBlank()) {
            exampleText = (en ? " (e.g., \"" : " (VD: \"") + exampleText + "\")";
        }
        String reply = en
                ? "<p>I didn't quite catch that. You can:</p><ul>"
                + "<li>Type a <strong>destination name</strong>" + esc(exampleText) + "</li>"
                + "<li>Ask about <strong>bookings</strong>, <strong>policies</strong>, or <strong>vouchers</strong></li>"
                + "<li>Tap one of the quick-suggestion buttons below</li></ul>"
                : "<p>🤔 Tôi chưa hiểu câu hỏi của bạn. Bạn có thể:</p><ul>"
                + "<li>Nhập tên <strong>điểm đến</strong>" + esc(exampleText) + "</li>"
                + "<li>Hỏi về <strong>đặt phòng</strong>, <strong>chính sách</strong>, <strong>voucher</strong></li>"
                + "<li>Nhấn các nút gợi ý bên dưới</li>"
                + "</ul>";
        return new ChatbotResponse(I_FALLBACK, reply, destinationFallbackQuickReplies());
    }

    private ChatbotResponse redirectToTravelMate(String message, String norm) {
        String lead;
        String primaryDestination = currentPrimaryDestination();
        List<String> destinations = currentDestinationNames(5);

        if (isCurrentNewsQuestion(norm)) {
            lead = "Mình không cập nhật thời sự theo thời gian thực trong TravelMate. Nếu bạn muốn đổi chủ đề thành một chuyến đi, TravelMate có thể gợi ý các điểm đến dễ demo và dễ đặt phòng.";
        } else if (isFoodContext(norm)) {
            lead = "Nếu bạn đang đói hoặc muốn đi ăn ngon, mình sẽ kéo về du lịch ẩm thực: ưu tiên nơi lưu trú gần phố đi bộ, chợ đêm hoặc khu trung tâm để tiện khám phá.";
        } else if (isTravelMoodCandidate(norm)) {
            lead = "Nếu bạn muốn đổi không khí, TravelMate có thể gợi ý điểm đến nhẹ nhàng, nhiều quán cafe, photowalk và hoạt động nhóm. Mình không tư vấn chuyện tình cảm sâu, chỉ kéo về lựa chọn du lịch phù hợp.";
        } else if (isRestContext(norm)) {
            lead = "Nếu bạn đang mệt, stress hoặc cần nghỉ ngơi, mình sẽ chuyển thành nhu cầu nghỉ dưỡng: ưu tiên resort, homestay yên tĩnh hoặc phòng có view đẹp trên TravelMate.";
        } else if (isWeatherContext(norm)) {
            lead = "TravelMate chưa có dự báo thời tiết trực tiếp, nhưng mình có thể bẻ câu này thành gợi ý điểm đến đang mở bán trong hệ thống.";
        } else {
            lead = "Mình sẽ kéo câu này về TravelMate: nếu bạn muốn đổi không khí, mình có thể gợi ý điểm đến, loại nơi lưu trú và cách đặt phòng theo ngân sách của bạn.";
        }
        if (destinations.isEmpty()) {
            destinations = List.of("Xem tất cả");
        }

        String reply = "<div class='bot-ai-response'>"
                + "<p>" + esc(lead) + "</p>"
                + destinationChips(destinations)
                + "<p>Trên TravelMate, bạn có thể lọc khách sạn, homestay, villa hoặc resort theo điểm đến, ngày nhận - trả phòng và dùng voucher nếu có.</p>"
                + botActionRow(primaryDestination)
                + "</div>";
        return new ChatbotResponse(I_AI_BUSINESS, reply,
                List.of("Gợi ý " + primaryDestination, "Tìm khách sạn " + primaryDestination,
                        "Xem voucher", "Hướng dẫn đặt phòng"));
    }

    private Optional<ChatbotResponse> groqBusinessFallback(String message, String norm, String username) {
        if (!groqEnabled || isBlank(groqApiKey) || !isBusinessFallbackCandidate(message, norm)) {
            return Optional.empty();
        }

        String context = buildGroqBusinessContext(message, norm, username);
        try {
            GroqChatCompletion completion = RestClient.builder()
                    .baseUrl(trimTrailingSlash(groqBaseUrl))
                    .defaultHeader("Authorization", "Bearer " + groqApiKey.trim())
                    .defaultHeader("Content-Type", "application/json")
                    .build()
                    .post()
                    .uri("/chat/completions")
                    .body(Map.of(
                            "model", groqModel,
                            "temperature", 0.1,
                            "top_p", 0.7,
                            "max_completion_tokens", 260,
                            "messages", List.of(
                                    Map.of("role", "system", "content", groqSystemPrompt()),
                                    Map.of("role", "user", "content",
                                            "Câu hỏi của khách:\n" + message
                                                    + "\n\nDữ liệu TravelMate được phép dùng:\n" + context)
                            )
                    ))
                    .retrieve()
                    .body(GroqChatCompletion.class);

            String content = normalizeKnownVietnameseFallbacks(extractGroqContent(completion));
            if (isBlank(content)) {
                return Optional.empty();
            }
            if (shouldRedirectToTravelMate(norm) && isMissingTravelMateDataReply(content)) {
                return Optional.of(redirectToTravelMate(message, norm));
            }

            return Optional.of(new ChatbotResponse(
                    I_AI_BUSINESS,
                    formatAiReply(content),
                    List.of("Tìm khách sạn", "Hướng dẫn đặt phòng", "Voucher", "Liên hệ hỗ trợ")
            ));
        } catch (RestClientException | IllegalArgumentException ex) {
            log.warn("Groq chatbot fallback failed: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private String groqSystemPrompt() {
        if (CustomerLocalizationService.isEnLocale()) {
            return """
                    You are TravelBot for TravelMate.
                    Mandatory rules:
                    - Always reply in clear, natural English, maximum 80 words.
                    - Only use facts from the provided "TravelMate Business Data" context.
                    - Never invent prices, policies, locations, vouchers, hotlines, links, or booking statuses.
                    - If in-scope TravelMate data is missing, concisely state: "I don't have enough TravelMate data to answer that yet."
                    - No markdown formatting and no HTML tags.
                    """;
        }
        return """
                Bạn là TravelBot của TravelMate.
                Quy tắc bắt buộc:
                - Luôn trả lời bằng tiếng Việt có dấu chuẩn Unicode, tối đa 80 từ. Không dùng tiếng Việt không dấu.
                - Chỉ dùng thông tin trong phần "Dữ liệu TravelMate được phép dùng".
                - Không bịa giá, chính sách, địa điểm, voucher, hotline, link hay trạng thái đặt phòng.
                - Nếu thiếu dữ liệu TravelMate cho câu hỏi đúng phạm vi, nói ngắn gọn: "Mình chưa có dữ liệu TravelMate để trả lời phần này."
                - Nếu tin nhắn đời thường hoặc lạc đề, không trả lời trực tiếp chủ đề đó; hãy suy ra tình cảnh của khách rồi bẻ lái sang gợi ý điểm đến, hoạt động du lịch, loại nơi lưu trú, voucher hoặc cách đặt phòng trên TravelMate.
                - Ví dụ: đói bụng thì gợi ý điểm đến hợp ẩm thực/phố đi bộ/chợ đêm; mệt, stress thì gợi ý nghỉ dưỡng; buồn, cô đơn, thất tình thì gợi ý đổi không khí, cafe, photowalk, hoạt động nhóm.
                - Không hứa hẹn sẽ tìm được người yêu, không tư vấn tình cảm sâu, không đưa lời khuyên y tế/pháp lý/tài chính/lập trình.
                - Không trả lời lan man, không markdown, không HTML.
                """;
    }

    private String buildGroqBusinessContext(String message, String norm, String username) {
        String destination = extractDestination(norm);
        TravelPreference preference = extractTravelPreference(norm);
        PropertyType propertyType = extractPropertyTypePreference(norm);

        StringBuilder sb = new StringBuilder();
        sb.append("Phạm vi chatbot: tìm nơi lưu trú, gợi ý điểm đến trong TravelMate, tư vấn ngân sách dựa trên giá phòng trong hệ thống, hướng dẫn đặt phòng, thanh toán, voucher, lịch sử đặt phòng khi đã đăng nhập, liên hệ hỗ trợ.\n");
        sb.append("Tin nhắn lạc đề vẫn được xử lý bằng cách suy ra tình cảnh và nói về du lịch/lưu trú/hoạt động trong TravelMate, không trả lời trực tiếp ngoài phạm vi.\n");
        sb.append("Không hỗ trợ: vé máy bay/xe, giá ngoài hệ thống, nhà hàng ngoài dữ liệu, y tế, pháp lý, tài chính, lập trình, chính trị.\n");
        sb.append("Loại hình lưu trú: khách sạn, villa, homestay, resort.\n");
        List<String> currentDestinations = currentDestinationNames(8);
        if (!currentDestinations.isEmpty()) {
            sb.append("Địa điểm đang có cơ sở APPROVED trong TravelMate: ")
                    .append(String.join(", ", currentDestinations))
                    .append(".\n");
        }
        if (isContextualTravelBridgeCandidate(norm)) {
            sb.append("Bảng gợi ý theo tình cảnh:\n");
            sb.append("- Chỉ gợi ý điểm đến đang có trong dữ liệu APPROVED ở trên; nếu không có điểm đến phù hợp, nói chưa có dữ liệu TravelMate.\n");
            sb.append("- Đói bụng/thèm ăn: ưu tiên lưu trú gần trung tâm, phố đi bộ, chợ đêm, khu ẩm thực nếu dữ liệu có.\n");
            sb.append("- Mệt/stress/cần nghỉ: ưu tiên resort, homestay yên tĩnh hoặc phòng có view nếu dữ liệu có.\n");
            sb.append("- Buồn/cô đơn/thất tình/muốn gặp người mới: gợi ý cafe, photowalk, biển, tour/hoạt động nhóm; không cam kết tìm được người yêu.\n");
            sb.append("- Thời tiết/nóng/lạnh: không bịa dự báo; chỉ đổi thành gợi ý loại nơi lưu trú phù hợp trong dữ liệu TravelMate.\n");
        }
        sb.append("Quy trình đặt phòng: tìm điểm đến và ngày ở, chọn nơi lưu trú/phòng, đăng nhập hoặc đăng ký, chọn đặt cọc 30% hoặc thanh toán 100% qua VNPAY, theo dõi trong Đặt phòng của tôi.\n");
        sb.append("Thanh toán: demo dùng VNPAY Sandbox. Đặt cọc 30% qua VNPAY, 70% còn lại thanh toán trực tiếp tại cơ sở khi nhận phòng. Thanh toán 100% trực tuyến được ưu tiên xác nhận nhanh.\n");
        sb.append("Hủy/no-show: đặt cọc 30% đã thanh toán nếu hủy hoặc no-show thì mất toàn bộ tiền cọc. Thanh toán 100% nếu hủy trước check-in thì dự kiến hoàn 70% và giữ 30% phí hủy. Hệ thống mở lại quota sau khi ghi nhận hủy.\n");
        sb.append("Hỗ trợ: email support@travelmate.vn, hotline 1800 6868 từ 8:00 đến 22:00, trang /contact.\n");
        sb.append(username == null
                ? "Người dùng chưa đăng nhập, không được nói có thể xem lịch sử đặt phòng trực tiếp nếu chưa đăng nhập.\n"
                : "Người dùng đã đăng nhập, có thể hướng dẫn xem Đặt phòng của tôi.\n");

        appendGroqAccommodationContext(sb, destination, preference, propertyType);
        appendAnonymousPreferenceHint(sb, username);
        appendGroqTourContext(sb, destination);
        appendGroqTravelPostContext(sb, destination);
        appendGroqVoucherContext(sb);
        return sb.toString();
    }

    private void appendAnonymousPreferenceHint(StringBuilder sb, String username) {
        if (username == null || userTravelPreferenceRepository == null) {
            return;
        }
        userRepository.findByEmail(username)
                .flatMap(userTravelPreferenceRepository::findByUser)
                .ifPresent(pref -> {
                    List<String> tags = new java.util.ArrayList<>();
                    if (pref.getPreferredStarRatings() != null && !pref.getPreferredStarRatings().isBlank()) {
                        tags.add("hạng sao " + pref.getPreferredStarRatings());
                    }
                    if (pref.getPreferredPropertyTypes() != null && !pref.getPreferredPropertyTypes().isBlank()) {
                        tags.add("loại hình " + pref.getPreferredPropertyTypes());
                    }
                    if (pref.getPreferredTravelStyles() != null && !pref.getPreferredTravelStyles().isBlank()) {
                        tags.add("phong cách " + pref.getPreferredTravelStyles());
                    }
                    if (!tags.isEmpty()) {
                        sb.append("Sở thích tham khảo (không bắt buộc, không chứa thông tin cá nhân): ")
                                .append(String.join("; ", tags))
                                .append(".\n");
                    }
                });
    }

    private void appendGroqTourContext(StringBuilder sb, String destination) {
        if (tourService == null) {
            return;
        }
        String destDisplay = destination != null ? resolveDisplayName(destination) : null;
        List<TourSummaryDto> tours = tourService.searchActiveTours(new TourSearchCriteria(
                null, null, destDisplay, null, null, null, null, null, null, null, null, true, null, "FEATURED"))
                .stream().limit(5).toList();
        if (tours.isEmpty()) {
            sb.append("Tour & Combo đang mở bán trong DB: chưa có kết quả phù hợp.\n");
            return;
        }
        sb.append("Tour & Combo đang mở bán trong DB:\n");
        for (TourSummaryDto t : tours) {
            sb.append("- ").append(t.name())
              .append(" (").append(t.tourCode()).append(", ").append(t.tourTypeLabel())
              .append(", ").append(t.durationLabel())
              .append("), từ ").append(fmtPrice(t.startingAdultPrice().doubleValue())).append("/người lớn")
              .append(", còn ").append(t.totalRemainingSlots()).append(" suất")
              .append(", link /tours/").append(t.id()).append("\n");
        }
    }

    private void appendGroqAccommodationContext(StringBuilder sb, String destination,
                                                TravelPreference preference, PropertyType propertyType) {
        List<Accommodation> pool = (propertyType != null)
                ? accommodationRepository.findByPropertyTypeAndApprovalStatus(propertyType, ApprovalStatus.APPROVED)
                : accommodationRepository.findByApprovalStatusOrderByCreatedAtDesc(ApprovalStatus.APPROVED);

        List<Accommodation> matches = pool.stream()
                .filter(a -> matchesDestinationOrPreference(a, destination, preference))
                .filter(a -> a.getName() != null && !a.getName().isBlank())
                .limit(5)
                .collect(Collectors.toList());

        if (matches.isEmpty()) {
            sb.append("Nơi lưu trú phù hợp trong DB: chưa có kết quả rõ ràng.\n");
            return;
        }

        sb.append("Nơi lưu trú phù hợp trong DB:\n");
        for (Accommodation a : matches) {
            sb.append("- ").append(a.getName());
            if (a.getCity() != null) sb.append(", ").append(a.getCity());
            if (a.getPropertyType() != null) sb.append(", loại ").append(typeLabel(a.getPropertyType()));
            if (a.getMinPrice() != null) sb.append(", từ ").append(fmtPrice(a.getMinPrice())).append("/đêm");
            if (a.getRating() != null) sb.append(", đánh giá ").append(String.format("%.1f/5.0 sao", a.getRating()));
            sb.append(", link /accommodations/").append(a.getId()).append("\n");
        }
    }

    private void appendGroqTravelPostContext(StringBuilder sb, String destination) {
        if (destination == null || destination.isBlank()) {
            return;
        }

        Set<String> slugs = DestinationAliasUtil.searchSlugs(destination);
        String slug = DestinationAliasUtil.normalizeSlug(destination);
        List<TravelPost> posts = slugs.isEmpty()
                ? travelPostRepository.findTop3ByDestinationSlugAndStatusOrderByCreatedAtDesc(
                        slug, TravelPost.Status.VISIBLE)
                : travelPostRepository.findTop3ByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                        slugs, TravelPost.Status.VISIBLE);

        if (posts.isEmpty()) {
            return;
        }

        sb.append("Bài gợi ý du lịch trong DB:\n");
        for (TravelPost post : posts) {
            sb.append("- ").append(post.getTitle());
            if (post.getSummary() != null && !post.getSummary().isBlank()) {
                sb.append(": ").append(trimTo(post.getSummary(), 140));
            }
            if (post.getSourceUrl() != null && !post.getSourceUrl().isBlank()) {
                sb.append(" (").append(post.getSourceUrl()).append(")");
            }
            sb.append("\n");
        }
    }

    private void appendGroqVoucherContext(StringBuilder sb) {
        List<Voucher> active = voucherRepository
                .findByVoucherScopeOrderByCreatedAtDesc(VoucherScope.USER_GLOBAL)
                .stream()
                .filter(Voucher::isCurrentlyValid)
                .limit(5)
                .collect(Collectors.toList());

        if (active.isEmpty()) {
            sb.append("Voucher toàn sàn đang hoạt động: chưa có voucher hợp lệ.\n");
            return;
        }

        sb.append("Voucher toàn sàn đang hoạt động:\n");
        for (Voucher v : active) {
            sb.append("- Mã ").append(v.getCode());
            if (v.getName() != null && !v.getName().isBlank()) sb.append(", ").append(v.getName());
            if (v.getDiscountType() == DiscountType.PERCENT) {
                sb.append(", giảm ").append(v.getDiscountValue().stripTrailingZeros().toPlainString()).append("%");
                if (v.getMaxDiscountAmount() != null) {
                    sb.append(" tối đa ").append(fmtPrice(v.getMaxDiscountAmount().doubleValue()));
                }
            } else {
                sb.append(", giảm ").append(fmtPrice(v.getDiscountValue().doubleValue()));
            }
            if (v.getEndDate() != null) sb.append(", HSD ").append(v.getEndDate().format(DATE_FMT));
            sb.append("\n");
        }
    }

    private boolean isBusinessFallbackCandidate(String message, String norm) {
        return !isBlank(message)
                && !isHardOutOfScope(norm)
                && (extractDestination(norm) != null
                || extractTravelPreference(norm) != null
                || isContextualTravelBridgeCandidate(norm)
                || matches(norm,
                        "travelmate", "du lich", "di choi", "di dau", "lich trinh", "diem den",
                        "khach san", "homestay", "villa", "resort", "noi luu tru", "phong",
                        "dat phong", "booking", "check in", "check-in", "check out", "check-out",
                        "nhan phong", "tra phong", "doi lich", "doi ngay", "huy phong", "huy don",
                        "huy booking", "no show",
                        "thanh toan", "dat coc", "vnpay", "hoan tien", "voucher", "ma giam gia",
                        "uu dai", "tai khoan", "dang nhap", "dang ky", "ho tro", "lien he",
                        "gia phong", "gia tien", "bang gia", "gia re", "chi phi", "ngan sach")
                || norm.length() >= 3);
    }

    private String extractGroqContent(GroqChatCompletion completion) {
        if (completion == null || completion.choices() == null || completion.choices().isEmpty()) {
            return null;
        }
        GroqChoice choice = completion.choices().get(0);
        return choice == null || choice.message() == null ? null : choice.message().content();
    }

    private String formatAiReply(String content) {
        String normalized = normalizeKnownVietnameseFallbacks(content);
        if (isBlank(normalized)) {
            return fallback().reply();
        }
        String text = trimTo(normalized.replace("\r", "").trim(), 700);
        if (isBlank(text)) {
            return fallback().reply();
        }
        String escaped = esc(text);
        String html = escaped.replaceAll("\\n{2,}", "</p><p>")
                .replace("\n", "<br>");
        return "<div class='bot-ai-response'><p>" + html + "</p></div>";
    }

    private String normalizeKnownVietnameseFallbacks(String content) {
        if (content == null) {
            return null;
        }
        String normalized = content
                .replace("Minh chua co du lieu TravelMate de tra loi phan nay.",
                        "Mình chưa có dữ liệu TravelMate để trả lời phần này.")
                .replace("Minh chua co du lieu TravelMate de tra loi phan nay",
                        "Mình chưa có dữ liệu TravelMate để trả lời phần này")
                .replace("Minh chua co du lieu de tra loi phan nay.",
                        "Mình chưa có dữ liệu để trả lời phần này.")
                .replace("Minh chua co du lieu de tra loi phan nay",
                        "Mình chưa có dữ liệu để trả lời phần này");
        normalized = replaceKnownTerm(normalized, "Da Lat", "Đà Lạt");
        normalized = replaceKnownTerm(normalized, "Dalat", "Đà Lạt");
        normalized = replaceKnownTerm(normalized, "Da Nang", "Đà Nẵng");
        normalized = replaceKnownTerm(normalized, "Danang", "Đà Nẵng");
        normalized = replaceKnownTerm(normalized, "Hoi An", "Hội An");
        normalized = replaceKnownTerm(normalized, "Hoian", "Hội An");
        normalized = replaceKnownTerm(normalized, "Phu Quoc", "Phú Quốc");
        normalized = replaceKnownTerm(normalized, "Phuquoc", "Phú Quốc");
        normalized = replaceKnownTerm(normalized, "Vung Tau", "Vũng Tàu");
        normalized = replaceKnownTerm(normalized, "Vungtau", "Vũng Tàu");
        normalized = replaceKnownTerm(normalized, "Mui Ne", "Mũi Né");
        normalized = replaceKnownTerm(normalized, "Muine", "Mũi Né");
        normalized = replaceKnownTerm(normalized, "Can Tho", "Cần Thơ");
        normalized = replaceKnownTerm(normalized, "Cantho", "Cần Thơ");
        normalized = replaceKnownTerm(normalized, "Ha Noi", "Hà Nội");
        normalized = replaceKnownTerm(normalized, "Hanoi", "Hà Nội");
        normalized = replaceKnownTerm(normalized, "Ha Long", "Hạ Long");
        normalized = replaceKnownTerm(normalized, "Halong", "Hạ Long");
        normalized = replaceKnownTerm(normalized, "Ha Giang", "Hà Giang");
        normalized = replaceKnownTerm(normalized, "Hagiang", "Hà Giang");
        normalized = replaceKnownTerm(normalized, "Ninh Binh", "Ninh Bình");
        normalized = replaceKnownTerm(normalized, "Ninhbinh", "Ninh Bình");
        normalized = replaceKnownTerm(normalized, "Quang Ninh", "Quảng Ninh");
        normalized = replaceKnownTerm(normalized, "Quangninh", "Quảng Ninh");
        normalized = replaceKnownTerm(normalized, "Yen Bai", "Yên Bái");
        normalized = replaceKnownTerm(normalized, "Yenbai", "Yên Bái");
        normalized = replaceKnownTerm(normalized, "Lao Cai", "Lào Cai");
        normalized = replaceKnownTerm(normalized, "Laocai", "Lào Cai");
        normalized = replaceKnownTerm(normalized, "Sapa", "Sa Pa");
        normalized = replaceKnownTerm(normalized, "khach san", "khách sạn");
        normalized = replaceKnownTerm(normalized, "luu tru", "lưu trú");
        normalized = replaceKnownTerm(normalized, "nghi duong", "nghỉ dưỡng");
        normalized = replaceKnownTerm(normalized, "yen tinh", "yên tĩnh");
        normalized = replaceKnownTerm(normalized, "diem den", "điểm đến");
        normalized = replaceKnownTerm(normalized, "du lich", "du lịch");
        normalized = replaceKnownTerm(normalized, "dat phong", "đặt phòng");
        normalized = replaceKnownTerm(normalized, "goi y", "gợi ý");
        normalized = replaceKnownTerm(normalized, "am thuc", "ẩm thực");
        normalized = replaceKnownTerm(normalized, "pho di bo", "phố đi bộ");
        normalized = replaceKnownTerm(normalized, "cho dem", "chợ đêm");
        normalized = replaceKnownTerm(normalized, "doi khong khi", "đổi không khí");
        return normalized;
    }

    private String replaceKnownTerm(String content, String source, String replacement) {
        return Pattern.compile("(?iu)(?<!\\p{L})" + Pattern.quote(source) + "(?!\\p{L})")
                .matcher(content)
                .replaceAll(Matcher.quoteReplacement(replacement));
    }

    private boolean isMissingTravelMateDataReply(String content) {
        if (isBlank(content)) {
            return false;
        }
        String norm = DestinationAliasUtil.normalizeText(content);
        return norm.contains("minh chua co du lieu travelmate")
                || norm.contains("chua co du lieu travelmate")
                || norm.contains("khong co du lieu travelmate")
                || norm.contains("chua co thong tin travelmate")
                || norm.contains("khong co thong tin travelmate")
                || norm.contains("khong du du lieu")
                || norm.contains("du lieu khong du");
    }

    private String trimTo(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, Math.max(0, maxLength - 3)).trim() + "...";
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String trimTrailingSlash(String value) {
        if (isBlank(value)) {
            return "https://api.groq.com/openai/v1";
        }
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    // ── helpers ──────────────────────────────────────────────


    private boolean matches(String norm, String... keywords) {
        for (String kw : keywords) {
            if (norm.contains(kw)) return true;
        }
        return false;
    }

    private boolean isGreeting(String norm) {
        String padded = " " + norm + " ";
        return matches(padded,
                " xin chao ", " chao ban ", " hello ", " helo ", " hi ", " hey ",
                " chao ", " alo ", " halo ", " hallo ");
    }

    private boolean isTravelMoodCandidate(String norm) {
        return matches(norm,
                "that tinh", "buon tinh", "chia tay", "co don", "doc than",
                "tim nguoi yeu", "tim tinh yeu", "muon co nguoi yeu",
                "muon yeu", "gap nguoi moi", "hen ho", "crush");
    }

    private boolean isContextualTravelBridgeCandidate(String norm) {
        return isTravelMoodCandidate(norm)
                || matches(norm,
                        "toi doi", "dang doi", "doi bung", "them an", "muon an", "an gi", "do an", "am thuc",
                        "met", "stress", "ap luc", "cang thang", "can nghi", "muon nghi",
                        "chan", "buon", "doi gio", "doi khong khi", "khong biet lam gi",
                        "hom nay toi", "toi dang", "toi muon", "cuoi tuan",
                        "nong", "lanh", "mua", "nang", "ngu khong ngon",
                        "sinh nhat", "ky niem", "an mung", "di voi ban", "di cung ban",
                        "gia dinh", "tre em", "cap doi", "mot minh");
    }

    private boolean shouldRedirectToTravelMate(String norm) {
        return norm != null
                && norm.length() >= 3
                && !isHardOutOfScope(norm)
                && (isContextualTravelBridgeCandidate(norm)
                    || isSoftOutOfScope(norm)
                    || !hasTravelMateDomainSignal(norm));
    }

    private boolean hasTravelMateDomainSignal(String norm) {
        return extractDestination(norm) != null
                || extractBudgetVnd(norm) != null
                || extractTravelPreference(norm) != null
                || extractPropertyTypePreference(norm) != null
                || matches(norm,
                        "travelmate", "du lich", "di choi", "di dau", "lich trinh", "diem den",
                        "kham pha", "tham quan", "an gi", "am thuc",
                        "khach san", "homestay", "villa", "resort", "noi luu tru", "phong",
                        "dat phong", "booking", "check in", "check-in", "check out", "check-out",
                        "nhan phong", "tra phong", "doi lich", "doi ngay", "huy phong", "huy don",
                        "huy booking", "no show",
                        "thanh toan", "dat coc", "vnpay", "hoan tien", "voucher", "ma giam gia",
                        "uu dai", "tai khoan", "dang nhap", "dang ky", "ho tro", "lien he",
                        "gia phong", "gia tien", "bang gia", "gia re", "chi phi", "ngan sach");
    }

    private boolean isSoftOutOfScope(String norm) {
        return isCurrentNewsQuestion(norm)
                || matches(norm,
                        "thoi tiet", "du bao", "tin nong", "tin moi", "showbiz", "giai tri",
                        "phim", "game", "the thao", "bong da", "facebook", "tiktok", "youtube",
                        "mang xa hoi", "hoc bai", "bai tap", "nau an", "cong thuc",
                        "mua hang", "dien thoai", "iphone", "may tinh", "laptop", "cong nghe");
    }

    private boolean isCurrentNewsQuestion(String norm) {
        return matches(norm, "thoi su", "tin tuc hom nay", "tin moi hom nay", "tin nong hom nay")
                || (matches(norm, "tin tuc", "tin moi", "tin nong")
                    && !matches(norm, "du lich", "travelmate", "diem den", "khach san"));
    }

    private boolean isFoodContext(String norm) {
        return matches(norm, "toi doi", "dang doi", "doi bung", "them an", "muon an",
                "an gi", "do an", "am thuc", "cho dem", "pho di bo");
    }

    private boolean isRestContext(String norm) {
        return matches(norm, "met", "stress", "ap luc", "cang thang", "can nghi",
                "muon nghi", "ngu khong ngon", "thu gian", "nghi duong");
    }

    private boolean isWeatherContext(String norm) {
        return matches(norm, "thoi tiet", "du bao", "nong", "lanh", "mua", "nang");
    }

    private boolean isHardOutOfScope(String norm) {
        return matches(norm,
                // programming
                "viet code", "lap trinh", "debug code", "code java", "code python",
                // medical
                "dau bung", "uong thuoc", "thuoc gi", "kham benh", "bi benh",
                // politics
                "chinh tri", "bau cu", "quoc hoi",
                // sports / entertainment (non-travel)
                "ket qua bong da", "giai vo dich bong da",
                "bai hat moi", "ca si noi tieng",
                // finance / crypto / gambling
                "chung khoan", "co phieu", "tien ao", "bitcoin", "crypto",
                "gia vang", "ty gia", "forex", "lai suat",
                "xo so", "ca cuoc"
        );
    }

    private boolean isBookingFollowUp(String norm) {
        return matches(norm,
                "muon dat", "toi muon dat", "minh muon dat", "can dat",
                "dat luon", "dat ngay", "chon phong", "book luon",
                "book ngay", "tiep tuc dat", "muon book");
    }

    private String normalizePreviousDestination(String destination) {
        if (destination == null || destination.isBlank()) {
            return null;
        }
        String normalized = DestinationAliasUtil.normalizeText(destination);
        return normalized.isBlank() ? null : normalized;
    }

    private String extractDestination(String norm) {
        String dynamicDestination = extractDynamicApprovedDestination(norm);
        if (dynamicDestination != null) {
            return dynamicDestination;
        }
        return null;
    }

    private String resolveDisplayName(String destination) {
        String dynamicName = resolveDynamicDisplayName(destination);
        if (dynamicName != null) {
            return dynamicName;
        }
        String name = DestinationAliasUtil.displayName(destination);
        if (name == null || name.isBlank() || name.equals(destination.trim())) {
            String slug = DestinationAliasUtil.normalizeSlug(destination);
            name = DestinationAliasUtil.displayName(slug);
        }
        return (name == null || name.isBlank()) ? destination.trim() : name;
    }

    private String extractDynamicApprovedDestination(String normalizedMessage) {
        if (normalizedMessage == null || normalizedMessage.isBlank()) {
            return null;
        }
        String compactMessage = DestinationAliasUtil.compact(normalizedMessage);
        return approvedDestinationCandidates().stream()
                .filter(candidate -> dynamicDestinationMatches(normalizedMessage, compactMessage, candidate))
                .max(Comparator.comparingInt(candidate -> DestinationAliasUtil.normalizeText(candidate).length()))
                .orElse(null);
    }

    private String resolveDynamicDisplayName(String destination) {
        String normalized = DestinationAliasUtil.normalizeText(destination);
        if (normalized.isBlank()) {
            return null;
        }
        String compact = DestinationAliasUtil.compact(normalized);
        return approvedDestinationCandidates().stream()
                .filter(candidate -> {
                    String candidateNorm = DestinationAliasUtil.normalizeText(candidate);
                    String candidateCompact = DestinationAliasUtil.compact(candidateNorm);
                    return candidateNorm.equals(normalized) || candidateCompact.equals(compact);
                })
                .findFirst()
                .orElse(null);
    }

    private boolean dynamicDestinationMatches(String normalizedMessage, String compactMessage, String candidate) {
        String candidateNorm = DestinationAliasUtil.normalizeText(candidate);
        if (candidateNorm.length() < 3) {
            return false;
        }
        String candidateCompact = DestinationAliasUtil.compact(candidateNorm);
        if (candidateCompact.length() < 3) {
            return false;
        }
        return (" " + normalizedMessage + " ").contains(" " + candidateNorm + " ")
                || compactMessage.contains(candidateCompact);
    }

    private List<String> approvedDestinationCandidates() {
        return accommodationRepository.findByApprovalStatusOrderByCreatedAtDesc(ApprovalStatus.APPROVED)
                .stream()
                .flatMap(a -> Stream.of(a.getCity(), a.getName()))
                .filter(value -> value != null && !value.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
    }

    private List<String> currentDestinationNames(int limit) {
        return accommodationRepository
                .findByApprovalStatusOrderByCreatedAtDesc(ApprovalStatus.APPROVED)
                .stream()
                .map(Accommodation::getCity)
                .filter(city -> city != null && !city.isBlank())
                .map(String::trim)
                .distinct()
                .limit(limit)
                .toList();
    }

    private String currentPrimaryDestination() {
        return currentDestinationNames(1).stream()
                .findFirst()
                .orElse("Xem tất cả");
    }

    private String currentDestinationText(int limit) {
        List<String> destinations = currentDestinationNames(limit);
        if (destinations.isEmpty()) {
            return "các nơi lưu trú đang mở bán";
        }
        return String.join(", ", destinations);
    }

    private List<String> currentPreferenceDestinations(TravelPreference preference, int limit) {
        List<String> destinations = currentDestinationNames(20);
        if (destinations.isEmpty()) {
            return List.of("Xem tất cả");
        }
        if (preference == null) {
            return destinations.stream().limit(limit).toList();
        }
        List<String> preferred = destinations.stream()
                .filter(city -> preference.destinations().stream()
                        .anyMatch(destination -> DestinationAliasUtil.matchesTextOrDestination(city, destination)))
                .limit(limit)
                .toList();
        return preferred.isEmpty()
                ? destinations.stream().limit(limit).toList()
                : preferred;
    }

    private List<String> currentDestinationQuickReplies() {
        boolean en = CustomerLocalizationService.isEnLocale();
        List<String> currentCities = currentDestinationNames(4);
        if (!currentCities.isEmpty()) {
            return en ? currentCities.stream().map(CustomerLocalizationService::translate).toList() : currentCities;
        }
        return en ? List.of("All hotels", "Booking guide", "Vouchers", "Contact support")
                  : List.of("Xem tất cả", "Hướng dẫn đặt phòng", "Voucher", "Liên hệ hỗ trợ");
    }

    private List<String> destinationFallbackQuickReplies() {
        boolean en = CustomerLocalizationService.isEnLocale();
        return Stream.concat(currentDestinationQuickReplies().stream(), Stream.of(en ? "All hotels" : "Xem tất cả"))
                .distinct()
                .limit(4)
                .toList();
    }

    private List<String> budgetQuickReplies(String destination) {
        boolean en = CustomerLocalizationService.isEnLocale();
        if (destination != null && !destination.isBlank()
                && !"Xem tất cả".equalsIgnoreCase(destination) && !"All hotels".equalsIgnoreCase(destination)) {
            String d = en ? CustomerLocalizationService.translate(destination) : destination;
            return en ? List.of("Find hotel " + d, "Itinerary " + d, "Vouchers", "30% deposit policy")
                      : List.of("Tìm khách sạn " + destination, "Gợi ý lịch trình " + destination,
                              "Xem voucher", "Chính sách cọc 30%");
        }
        return destinationFallbackQuickReplies();
    }

    private String resolveFirstNameFromEmail(String email) {
        if (email == null) return null;
        return userRepository.findByEmail(email)
                .map(u -> {
                    String name = u.getName();
                    if (name == null || name.isBlank()) return null;
                    String[] parts = name.trim().split("\\s+");
                    return parts[parts.length - 1];
                })
                .orElse(null);
    }

    private String typeLabel(PropertyType type) {
        boolean en = CustomerLocalizationService.isEnLocale();
        if (type == null) return en ? "stays" : "nơi lưu trú";
        return switch (type) {
            case HOTEL    -> en ? "hotel" : "khách sạn";
            case VILLA    -> en ? "villa" : "villa";
            case HOMESTAY -> en ? "homestay" : "homestay";
            case RESORT   -> en ? "resort" : "resort";
        };
    }

    private String statusBadge(BookingStatus status) {
        boolean en = CustomerLocalizationService.isEnLocale();
        return switch (status) {
            case PENDING_PAYMENT ->
                "<span style='background:#fef3c7;color:#92400e;padding:2px 8px;border-radius:999px;font-size:.7rem;font-weight:700'>"
                        + (en ? "Pending payment" : "⏳ Chờ thanh toán") + "</span>";
            case PENDING_ADMIN_APPROVAL ->
                "<span style='background:#fef3c7;color:#92400e;padding:2px 8px;border-radius:999px;font-size:.7rem;font-weight:700'>"
                        + (en ? "Pending reconciliation" : "⚠ Cần đối soát") + "</span>";
            case CONFIRMED ->
                "<span style='background:#dcfce7;color:#166534;padding:2px 8px;border-radius:999px;font-size:.7rem;font-weight:700'>"
                        + (en ? "Confirmed" : "✅ VNPAY đã ghi nhận") + "</span>";
            case CHECKED_IN ->
                "<span style='background:#ccfbf1;color:#065f46;padding:2px 8px;border-radius:999px;font-size:.7rem;font-weight:700'>"
                        + (en ? "Checked in" : "🏨 Đang ở") + "</span>";
            case COMPLETED ->
                "<span style='background:#f1f5f9;color:#475569;padding:2px 8px;border-radius:999px;font-size:.7rem;font-weight:700'>"
                        + (en ? "Completed" : "✔ Hoàn thành") + "</span>";
            case CANCELLED ->
                "<span style='background:#fee2e2;color:#991b1b;padding:2px 8px;border-radius:999px;font-size:.7rem;font-weight:700'>"
                        + (en ? "Cancelled" : "✗ Đã hủy") + "</span>";
            case NO_SHOW ->
                "<span style='background:#ffedd5;color:#9a3412;padding:2px 8px;border-radius:999px;font-size:.7rem;font-weight:700'>"
                        + (en ? "No-show" : "🚫 No-show") + "</span>";
        };
    }

    private String fmtPrice(Double price) {
        java.math.BigDecimal bd = price != null ? java.math.BigDecimal.valueOf(price) : java.math.BigDecimal.ZERO;
        if (CustomerLocalizationService.isEnLocale()) {
            return CustomerLocalizationService.formatVndStatic(bd);
        }
        return String.format(java.util.Locale.forLanguageTag("vi-VN"), "%,.0fđ", bd);
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    private String encUrl(String s) {
        try { return java.net.URLEncoder.encode(s, "UTF-8"); }
        catch (Exception e) { return s; }
    }

    private List<AvailableRoomSuggestion> findAvailableRooms(
            List<Accommodation> accommodations, StayDates dates, int requestedRooms,
            int guests, long maxPricePerNight) {
        return accommodations.stream()
                .flatMap(accommodation -> {
                    List<RoomAvailabilityDto> availability = availabilityService.checkAvailabilityForAccommodation(
                            accommodation, dates.checkIn(), dates.checkOut());
                    return availability == null ? java.util.stream.Stream.empty()
                            : availability.stream().map(room -> new AvailableRoomSuggestion(accommodation, room));
                })
                .filter(s -> s.room().getAvailableQuantity() >= requestedRooms)
                .filter(s -> s.room().getPricePerNight() != null)
                .filter(s -> maxPricePerNight <= 0
                        || s.room().getPricePerNight().longValue() <= maxPricePerNight)
                .filter(s -> roomCanHostGuests(s.accommodation(), s.room().getRoomId(), guests, requestedRooms))
                .sorted(Comparator.comparing(s -> s.room().getPricePerNight()))
                .toList();
    }

    private boolean roomCanHostGuests(
            Accommodation accommodation, Long roomId, int guests, int requestedRooms) {
        if (accommodation.getRooms() == null || accommodation.getRooms().isEmpty()) {
            return true;
        }
        return accommodation.getRooms().stream()
                .filter(room -> roomId.equals(room.getId()))
                .findFirst()
                .map(Room::getCapacity)
                .map(capacity -> capacity * requestedRooms >= guests)
                .orElse(true);
    }

    private String roomCard(AvailableRoomSuggestion suggestion, StayDates dates, int guests, int rooms) {
        boolean en = CustomerLocalizationService.isEnLocale();
        Accommodation accommodation = suggestion.accommodation();
        RoomAvailabilityDto room = suggestion.room();
        Room matchedRoom = findRoom(accommodation, room.getRoomId()).orElse(null);
        String imageUrl = roomDisplayImage(accommodation, matchedRoom);
        StringBuilder sb = new StringBuilder("<div class='bot-hotel-card'>");
        if (imageUrl != null && !imageUrl.isBlank()) {
            sb.append("<img src='").append(imageUrl)
              .append("' alt='' class='bot-hotel-img' loading='lazy'/>");
        } else {
            sb.append("<div class='bot-hotel-img-ph'><i class='fas fa-hotel'></i></div>");
        }
        String hotelName = en ? CustomerLocalizationService.translate(accommodation.getName()) : accommodation.getName();
        String roomName = en ? CustomerLocalizationService.translate(room.getRoomName()) : room.getRoomName();
        String city = en ? CustomerLocalizationService.translate(accommodation.getCity()) : accommodation.getCity();
        sb.append("<div class='bot-hotel-info'>")
          .append("<p class='bot-hotel-name'>").append(esc(hotelName)).append("</p>")
          .append("<p>").append(esc(roomName)).append("</p>")
          .append("<p class='bot-hotel-city'>").append(en ? "" : "📍 ").append(esc(city)).append("</p>")
          .append("<p class='bot-hotel-price'><strong>")
          .append(fmtPrice(room.getPricePerNight().doubleValue())).append("</strong>")
          .append(en ? "/night · " + room.getAvailableQuantity() + " left</p>"
                     : "/đêm · còn " + room.getAvailableQuantity() + " phòng</p>")
          .append("<a href='/accommodations/").append(accommodation.getId())
          .append("?checkIn=").append(dates.checkIn())
          .append("&amp;checkOut=").append(dates.checkOut())
          .append("&amp;adults=").append(guests)
          .append("&amp;children=0&amp;rooms=").append(rooms)
          .append("#room-").append(room.getRoomId())
          .append("' class='bot-hotel-btn' target='_blank'>")
          .append(en ? "View room" : "Xem phòng này").append("</a>")
          .append("</div></div>");
        return sb.toString();
    }

    private Optional<Room> findRoom(Accommodation accommodation, Long roomId) {
        if (accommodation == null || roomId == null || accommodation.getRooms() == null) {
            return Optional.empty();
        }
        return accommodation.getRooms().stream()
                .filter(room -> roomId.equals(room.getId()))
                .findFirst();
    }

    private String roomDisplayImage(Accommodation accommodation, Room room) {
        if (room != null) {
            List<RoomImage> images = roomImageService.getImages(room);
            if (images != null && !images.isEmpty()) {
                String uploadedImage = images.get(0).getImageUrl();
                if (uploadedImage != null && !uploadedImage.isBlank()) {
                    return uploadedImage;
                }
            }
            if (room.getImageUrl() != null && !room.getImageUrl().isBlank()) {
                return room.getImageUrl();
            }
        }
        return accommodation == null ? null : accommodation.getThumbnailUrl();
    }

    private String hotelCard(Accommodation h) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class='bot-hotel-card'>");
        if (h.getThumbnailUrl() != null && !h.getThumbnailUrl().isBlank()) {
            sb.append("<img src='").append(h.getThumbnailUrl())
              .append("' alt='' class='bot-hotel-img' loading='lazy'/>");
        } else {
            sb.append("<div class='bot-hotel-img-ph'><i class='fas fa-hotel'></i></div>");
        }
        sb.append("<div class='bot-hotel-info'>")
          .append("<p class='bot-hotel-name'>").append(esc(h.getName())).append("</p>")
          .append("<p class='bot-hotel-city'>📍 ").append(esc(h.getCity())).append("</p>");
        if (h.getMinPrice() != null) {
            sb.append("<p class='bot-hotel-price'>Từ <strong>")
              .append(fmtPrice(h.getMinPrice())).append("</strong>/đêm</p>");
        }
        if (h.getRating() != null) {
            sb.append("<p class='bot-hotel-rating'>⭐ ")
              .append(String.format("%.1f", h.getRating())).append("</p>");
        }
        sb.append("<a href='/accommodations/").append(h.getId())
          .append("' class='bot-hotel-btn' target='_blank'>Xem chi tiết</a>")
          .append("</div></div>");
        return sb.toString();
    }

    private String botActionRow(String destination) {
        boolean en = CustomerLocalizationService.isEnLocale();
        String keyword = (destination == null || destination.isBlank()
                || "Xem tất cả".equalsIgnoreCase(destination) || "All hotels".equalsIgnoreCase(destination))
                ? ""
                : "?keyword=" + encUrl(destination);
        return "<div class='bot-action-row'>"
                + "<a href='/accommodations" + keyword + "' class='bot-action-btn'>" + (en ? "Browse stays" : "Xem nơi lưu trú") + "</a>"
                + "<a href='/travel' class='bot-action-btn secondary'>" + (en ? "Travel ideas" : "Xem gợi ý du lịch") + "</a>"
                + "<a href='/vouchers' class='bot-action-btn ghost'>" + (en ? "Vouchers" : "Xem voucher") + "</a>"
                + "</div>";
    }

    private String destinationChips(List<String> destinations) {
        StringBuilder sb = new StringBuilder("<div class='bot-dest-grid'>");
        if (destinations == null || destinations.isEmpty()) {
            sb.append("<span class='bot-dest-chip'>Chưa có điểm đến đang mở bán</span>");
            sb.append("</div>");
            return sb.toString();
        }
        for (String destination : destinations) {
            if ("Xem tất cả".equalsIgnoreCase(destination)) {
                sb.append("<a class='bot-dest-chip' href='/accommodations'>Xem tất cả</a>");
                continue;
            }
            sb.append("<a class='bot-dest-chip' href='/accommodations?keyword=")
              .append(encUrl(destination)).append("'>")
              .append(esc(destination)).append("</a>");
        }
        sb.append("</div>");
        return sb.toString();
    }

    private void appendTravelPostHint(StringBuilder sb, String destination, String displayName) {
        if (destination == null || destination.isBlank()) return;
        String slug = DestinationAliasUtil.normalizeSlug(destination);
        Set<String> slugs = DestinationAliasUtil.searchSlugs(destination);
        List<TravelPost> posts = slugs.isEmpty()
                ? travelPostRepository.findTop3ByDestinationSlugAndStatusOrderByCreatedAtDesc(
                        slug, TravelPost.Status.VISIBLE)
                : travelPostRepository.findTop3ByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                        slugs, TravelPost.Status.VISIBLE);
        if (!posts.isEmpty()) {
            TravelPost p = posts.get(0);
            sb.append("<div class='bot-budget-note'>📖 <a href='").append(esc(p.getSourceUrl()))
              .append("' class='bot-link' target='_blank' rel='noopener'>Kinh nghiệm đi ")
              .append(esc(displayName)).append(" →</a></div>");
        }
    }

    private boolean matchesDestinationOrPreference(Accommodation accommodation, String destination,
                                                   TravelPreference preference) {
        if (destination != null) {
            return DestinationAliasUtil.matchesTextOrDestination(accommodation.getCity(), destination)
                    || DestinationAliasUtil.matchesTextOrDestination(accommodation.getName(), destination);
        }
        if (preference == null) {
            return true;
        }
        if (preference.destinations().isEmpty()) {
            return true;
        }
        return preference.destinations().stream().anyMatch(d ->
                DestinationAliasUtil.matchesTextOrDestination(accommodation.getCity(), d)
                        || DestinationAliasUtil.matchesTextOrDestination(accommodation.getName(), d));
    }

    private TravelPreference extractTravelPreference(String norm) {
        if (matches(norm, "bien", "bai bien", "tam bien", "hai san", "dao")) return BEACH_PREF;
        if (matches(norm, "nui", "san may", "trekking", "leo nui", "doi thong")) return MOUNTAIN_PREF;
        if (matches(norm, "nghi duong", "thu gian", "resort", "spa")) return RELAX_PREF;
        if (matches(norm, "gia dinh", "tre em", "con nho", "nhom ban")) return FAMILY_PREF;
        if (matches(norm, "tiet kiem", "gia re", "binh dan", "re nhat", "budget")) return SAVING_PREF;
        return null;
    }

    private TravelPreference preferenceForDestination(String destination) {
        if (matchesAnyDestination(destination, BEACH_PREF.destinations())) return BEACH_PREF;
        if (matchesAnyDestination(destination, MOUNTAIN_PREF.destinations())) return MOUNTAIN_PREF;
        if (matchesAnyDestination(destination, RELAX_PREF.destinations())) return RELAX_PREF;
        return null;
    }

    private boolean matchesAnyDestination(String destination, List<String> destinations) {
        return destinations.stream().anyMatch(d -> DestinationAliasUtil.matchesTextOrDestination(destination, d));
    }

    private Comparator<Accommodation> budgetAccommodationComparator(String destination, TravelPreference preference) {
        Comparator<Accommodation> priceComparator = Comparator.comparing(Accommodation::getMinPrice);
        if (destination != null || preference == null) {
            return priceComparator;
        }
        return Comparator.comparingInt((Accommodation a) -> preferenceDestinationIndex(a, preference))
                .thenComparing(priceComparator);
    }

    private int preferenceDestinationIndex(Accommodation accommodation, TravelPreference preference) {
        for (int i = 0; i < preference.destinations().size(); i++) {
            String destination = preference.destinations().get(i);
            if (DestinationAliasUtil.matchesTextOrDestination(accommodation.getCity(), destination)
                    || DestinationAliasUtil.matchesTextOrDestination(accommodation.getName(), destination)) {
                return i;
            }
        }
        return preference.destinations().size();
    }

    // ── Budget Travel Plan ───────────────────────────────

    private ChatbotResponse budgetTravelPlan(String message, String norm, long budgetVnd, String username) {
        int requestedNights = extractNights(norm);
        int rooms = extractRooms(norm);
        int guests = extractGuests(norm);
        StayDates dates = extractStayDates(message, requestedNights);
        int nights = (int) (dates.checkOut().toEpochDay() - dates.checkIn().toEpochDay());
        PropertyType preferredType = extractPropertyTypePreference(norm);
        TravelPreference preference = extractTravelPreference(norm);
        String dest = extractDestination(norm);

        boolean nightlyRoomBudget = isNightlyRoomBudget(norm);
        long lodgingBudget = nightlyRoomBudget ? budgetVnd * nights * rooms : Math.round(budgetVnd * 0.6);
        long maxPerNight = nightlyRoomBudget ? budgetVnd : Math.max(1L, lodgingBudget / nights / rooms);

        List<Accommodation> pool = (preferredType != null)
                ? accommodationRepository.findByPropertyTypeAndApprovalStatus(preferredType, ApprovalStatus.APPROVED)
                : accommodationRepository.findByApprovalStatusOrderByCreatedAtDesc(ApprovalStatus.APPROVED);

        List<Accommodation> matching = pool.stream()
                .filter(a -> matchesDestinationOrPreference(a, dest, preference))
                .sorted(budgetAccommodationComparator(dest, preference))
                .collect(Collectors.toList());
        List<AvailableRoomSuggestion> filtered = findAvailableRooms(
                matching, dates, rooms, guests, maxPerNight).stream().limit(3).toList();

        String destDisplay = dest != null ? resolveDisplayName(dest) : null;
        String contextLabel = destDisplay != null
                ? destDisplay
                : preference != null ? preference.label() : "chuyến đi";
        String typeLabel = typeLabel(preferredType);
        String actionDestination = destDisplay != null
                ? destDisplay
                : currentPrimaryDestination();

        StringBuilder sb = new StringBuilder("<div>");

        sb.append("<p>💰 Với ngân sách khoảng <strong>")
          .append(fmtPrice((double) budgetVnd))
          .append("</strong>");
        if (destDisplay != null) {
            sb.append(" cho <strong>").append(esc(destDisplay)).append("</strong>");
        } else if (preference != null) {
            sb.append(" và nhu cầu <strong>").append(esc(preference.label())).append("</strong>");
        }
        sb.append(", TravelMate gợi ý bạn nên chọn ")
          .append(preferredType != null ? "<strong>" + esc(typeLabel) + "</strong>" : "homestay hoặc khách sạn tầm trung")
          .append(".</p>");

        sb.append("<div class='bot-budget-box'>")
          .append("<p><strong>TravelMate tạm tính:</strong></p>")
          .append("<p>👥 ").append(guests).append(" người · ")
          .append(rooms).append(" phòng · ").append(nights).append(" đêm</p>")
          .append("<p>📅 Kiểm tra phòng trống: <strong>").append(dates.checkIn())
          .append(" - ").append(dates.checkOut()).append("</strong>")
          .append(dates.suppliedByUser() ? "</p>" : " (ngày mặc định gần nhất)</p>")
          .append(nightlyRoomBudget
                  ? "<p>🏨 Mức giá phòng/đêm bạn yêu cầu: <strong>"
                  : "<p>🏨 60% ngân sách dành cho lưu trú: <strong>")
          .append(fmtPrice(nightlyRoomBudget ? (double) maxPerNight : (double) lodgingBudget)).append("</strong></p>")
          .append("<p>💵 Giá phù hợp khoảng <strong>")
          .append(fmtPrice((double) maxPerNight)).append("</strong>/phòng/đêm</p>")
          .append("</div>")
          .append("<p style='font-size:.8rem;color:#475569'>Mình chưa tính vé xe/máy bay vì TravelMate chưa quản lý phần đó trong bản demo.</p>");

        if (preference != null && dest == null) {
            List<String> preferenceDestinations = currentPreferenceDestinations(preference, 5);
            sb.append("<p>").append(preference.icon()).append(" Điểm đến hợp nhu cầu: </p>")
              .append(destinationChips(preferenceDestinations));
        }

        if (filtered.isEmpty()) {
            sb.append("<p>😔 Chưa tìm thấy <strong>").append(esc(typeLabel))
              .append("</strong> phù hợp cho <strong>").append(esc(contextLabel))
              .append("</strong> trong mức <strong>").append(fmtPrice((double) maxPerNight))
              .append("</strong>/phòng/đêm.</p>")
              .append("<p>Gợi ý: thử chọn homestay, giảm số đêm hoặc xem các điểm đến đang mở bán khác trong hệ thống.</p>")
              .append(botActionRow(actionDestination));
        } else {
            sb.append("<p>🎯 Gợi ý <strong>").append(esc(typeLabel))
              .append("</strong> phù hợp ngân sách:</p>");

            for (AvailableRoomSuggestion suggestion : filtered) {
                sb.append(roomCard(suggestion, dates, guests, rooms));
            }

            appendTravelPostHint(sb, destDisplay != null ? dest : actionDestination, destDisplay != null ? destDisplay : actionDestination);
            sb.append(botActionRow(actionDestination));
        }
        appendBudgetTourSuggestions(sb, destDisplay, budgetVnd);
        sb.append("</div>");

        List<String> qr = dest != null
                ? List.of("Tìm khách sạn " + resolveDisplayName(dest), "Gợi ý lịch trình " + resolveDisplayName(dest),
                          "Xem voucher", "Chính sách cọc 30%")
                : budgetQuickReplies(actionDestination);
        return new ChatbotResponse(I_BUDGET_PLAN, sb.toString(), qr);
    }

    private void appendBudgetTourSuggestions(StringBuilder sb, String destDisplay, long budgetVnd) {
        if (tourService == null) {
            return;
        }
        java.math.BigDecimal maxBudget = java.math.BigDecimal.valueOf(budgetVnd);
        List<TourSummaryDto> matchingTours = tourService.searchActiveTours(new TourSearchCriteria(
                        null, null, destDisplay, null, null, null, null, maxBudget, null, null, null, true, null, "PRICE_ASC"))
                .stream()
                .limit(2)
                .toList();
        if (matchingTours.isEmpty()) {
            return;
        }
        sb.append("<p style='margin-top:8px'>🎒 <strong>Tour / Combo cùng ngân sách từ TravelMate:</strong></p><ul>");
        for (TourSummaryDto t : matchingTours) {
            sb.append("<li><strong>").append(esc(t.name())).append("</strong> (")
              .append(esc(t.tourCode())).append(" · ").append(esc(t.durationLabel())).append(") — <strong>")
              .append(fmtPrice(t.startingAdultPrice().doubleValue())).append("</strong>/người lớn · ")
              .append("<a href='/tours/").append(t.id()).append("' class='bot-link'>Xem tour</a></li>");
        }
        sb.append("</ul>");
    }

    private boolean isNightlyRoomBudget(String norm) {
        return matches(norm, "phong duoi", "gia phong duoi", "moi dem", "/dem", "mot dem")
                || (matches(norm, "homestay", "khach san", "hotel", "resort", "villa")
                    && matches(norm, "duoi"));
    }

    private Long extractBudgetVnd(String norm) {
        String moneyText = normalizeMoneyText(norm);
        Matcher m;

        m = Pattern.compile("\\b(\\d+(?:[.,]\\d+)?)\\s*(trieu|tr|m)\\b").matcher(moneyText);
        if (m.find()) return parseVndDecimal(m.group(1), 1_000_000L);

        m = Pattern.compile("\\b(\\d+(?:[.,]\\d+)?)\\s*(nghin|ngan|k)\\b").matcher(moneyText);
        if (m.find()) return parseVndDecimal(m.group(1), 1_000L);

        m = Pattern.compile("\\b\\d{1,3}(?:[.,]\\d{3}){1,3}\\b").matcher(moneyText);
        if (m.find()) return parsePlainVnd(m.group());

        m = Pattern.compile("\\b(\\d{6,9})\\b").matcher(moneyText);
        if (m.find()) return parsePlainVnd(m.group(1));

        return null;
    }

    private String normalizeMoneyText(String input) {
        if (input == null) return "";
        return Normalizer.normalize(
                        input.toLowerCase(Locale.ROOT)
                                .replace("đ", "d"),
                        Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }

    private long parseVndDecimal(String numStr, long multiplier) {
        try { return Math.round(Double.parseDouble(numStr.replace(",", ".")) * multiplier); }
        catch (Exception e) { return 0L; }
    }

    private long parsePlainVnd(String numStr) {
        try { return Long.parseLong(numStr.replaceAll("[.,\\s]", "")); }
        catch (Exception e) { return 0L; }
    }

    private StayDates extractStayDates(String text, int nights) {
        String normalizedDateText = normalizeMoneyText(text);
        Matcher matcher = Pattern.compile(
                "(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?\\s*(?:den|toi|-)\\s*"
                        + "(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?")
                .matcher(normalizedDateText);
        if (matcher.find()) {
            LocalDate checkIn = parseStayDate(matcher.group(1), matcher.group(2), matcher.group(3));
            LocalDate checkOut = parseStayDate(matcher.group(4), matcher.group(5), matcher.group(6));
            if (checkIn != null && checkOut != null && checkOut.isAfter(checkIn)) {
                return new StayDates(checkIn, checkOut, true);
            }
        }
        LocalDate checkIn = LocalDate.now().plusDays(1);
        return new StayDates(checkIn, checkIn.plusDays(Math.max(1, nights)), false);
    }

    private LocalDate parseStayDate(String day, String month, String year) {
        try {
            int parsedYear = year == null ? LocalDate.now().getYear() : Integer.parseInt(year);
            if (parsedYear < 100) {
                parsedYear += 2000;
            }
            return LocalDate.of(parsedYear, Integer.parseInt(month), Integer.parseInt(day));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private int extractNights(String norm) {
        Matcher m = Pattern.compile("(\\d+)\\s*dem").matcher(norm);
        if (m.find()) { int n = Integer.parseInt(m.group(1)); return clamp(n, 1, 30); }
        m = Pattern.compile("(\\d+)\\s*ngay").matcher(norm);
        if (m.find()) { int days = Integer.parseInt(m.group(1)); return days > 1 ? days - 1 : 1; }
        return 1;
    }

    private int extractRooms(String norm) {
        Matcher m = Pattern.compile("(\\d+)\\s*(phong|can|room)").matcher(norm);
        if (m.find()) return clamp(Integer.parseInt(m.group(1)), 1, 10);
        return 1;
    }

    private int extractGuests(String norm) {
        Matcher m = Pattern.compile("(\\d+)\\s*(nguoi|khach|ng)").matcher(norm);
        if (m.find()) return clamp(Integer.parseInt(m.group(1)), 1, 30);
        return 2;
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private PropertyType extractPropertyTypePreference(String norm) {
        if (matches(norm, "villa", "biet thu")) return PropertyType.VILLA;
        if (matches(norm, "homestay"))          return PropertyType.HOMESTAY;
        if (matches(norm, "resort"))            return PropertyType.RESORT;
        if (matches(norm, "khach san", "nha nghi")) return PropertyType.HOTEL;
        return null;
    }
}
