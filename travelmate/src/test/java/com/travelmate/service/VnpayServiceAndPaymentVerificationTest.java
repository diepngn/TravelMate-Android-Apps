package com.travelmate.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelmate.config.VnpayConfigProperties;
import com.travelmate.controller.api.v1.BookingApiController;
import com.travelmate.controller.api.v1.GlobalApiExceptionHandler;
import com.travelmate.controller.api.v1.PaymentApiController;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.PaymentRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("VNPay Pay/Return/IPN/QueryDR + Order API Security & Retry Verification Tests")
class VnpayServiceAndPaymentVerificationTest {

    private static final String TEST_TMN = "TESTTMN1";
    private static final String TEST_SECRET = "ABCDEF1234567890ABCDEF1234567890";

    private VnpayConfigProperties config;
    private ObjectMapper objectMapper;

    @Mock private PaymentRepository paymentRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private RoomRepository roomRepository;
    @Mock private NotificationService notificationService;
    @Mock private EmailService emailService;
    @Mock private BookingService bookingService;
    @Mock private AccommodationService accommodationService;
    @Mock private ReviewService reviewService;
    @Mock private UserRepository userRepository;
    @Mock private TourLinkService tourLinkService;

    @BeforeEach
    void setUp() {
        config = new VnpayConfigProperties();
        config.setTmnCode(TEST_TMN);
        config.setHashSecret(TEST_SECRET);
        config.setPayUrl("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html");
        config.setQueryDrUrl("https://sandbox.vnpayment.vn/merchant_webapi/api/transaction");
        config.setReturnUrl("http://localhost:8080/payment/vnpay-return");
        config.setAndroidReturnUri("travelmate://payment-result");
        config.setExpireMinutes(15);
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("VNPay URL signing: valid HMAC-SHA512 roundtrip & rejects tampered amount/TmnCode")
    void createPaymentUrl_signsValidChecksumAndRejectsTampering() {
        VnpayService service = new VnpayService(config);
        String url = service.createPaymentUrl(
                "TM479001",
                430_000L,
                "TravelMate Booking BK-TLP-STD-000479",
                "100.102.145.39",
                LocalDateTime.now().plusMinutes(15),
                "http://100.64.214.6:8080/payment/vnpay-return"
        );

        Map<String, String> params = parseQueryParams(url);
        assertThat(params.get("vnp_TmnCode")).isEqualTo(TEST_TMN);
        assertThat(params.get("vnp_Amount")).isEqualTo("43000000");
        assertThat(params.get("vnp_ReturnUrl")).isEqualTo("http://100.64.214.6:8080/payment/vnpay-return");
        assertThat(params.get("vnp_SecureHash")).matches("^[0-9a-f]{128}$");
        assertThat(service.verifySignature(params)).isTrue();
        assertThat(service.validateAmount(params.get("vnp_Amount"), 430_000L)).isTrue();

        Map<String, String> tamperedAmount = new LinkedHashMap<>(params);
        tamperedAmount.put("vnp_Amount", "100000");
        assertThat(service.verifySignature(tamperedAmount)).isFalse();

        Map<String, String> wrongTmn = new LinkedHashMap<>(params);
        wrongTmn.put("vnp_TmnCode", "OTHER999");
        assertThat(service.verifySignature(wrongTmn)).isFalse();
    }

    @Test
    @DisplayName("resolveReturnUrl: maps localhost default to Tailscale host while preserving explicit ngrok domain")
    void resolveReturnUrl_tailscaleAndNgrok() {
        VnpayService service = new VnpayService(config);

        MockHttpServletRequest tailscaleReq = new MockHttpServletRequest("GET", "/api/v1/payments/vnpay-url/479");
        tailscaleReq.addHeader("Host", "100.64.214.6:8080");
        assertThat(service.resolveReturnUrl(tailscaleReq))
                .isEqualTo("http://100.64.214.6:8080/payment/vnpay-return");

        MockHttpServletRequest usbReq = new MockHttpServletRequest("GET", "/api/v1/payments/vnpay-url/479");
        usbReq.addHeader("Host", "127.0.0.1:8080");
        assertThat(service.resolveReturnUrl(usbReq))
                .isEqualTo("http://127.0.0.1:8080/payment/vnpay-return");

        config.setReturnUrl("https://travelmate-demo.ngrok-free.app/payment/vnpay-return");
        assertThat(service.resolveReturnUrl(tailscaleReq))
                .isEqualTo("https://travelmate-demo.ngrok-free.app/payment/vnpay-return");
    }

    @Test
    @DisplayName("QueryDR v2.1.0: verifies signed 00/00 success, rejects missing/forged hash, distinguishes pending vs failed")
    void queryTransaction_validatesSignedResponseAndHandlesAllGatewayStates() {
        AtomicInteger scenario = new AtomicInteger(0);
        VnpayService[] holder = new VnpayService[1];

        VnpayService.QueryDrTransport transport = (url, jsonBody) -> {
            Map<String, String> req = objectMapper.readValue(jsonBody, Map.class);
            assertThat(req.get("vnp_Command")).isEqualTo("querydr");
            assertThat(req.get("vnp_Version")).isEqualTo("2.1.0");
            assertThat(req.get("vnp_TmnCode")).isEqualTo(TEST_TMN);
            assertThat(req.get("vnp_SecureHash")).isNotBlank();

            Map<String, String> resp = new LinkedHashMap<>();
            resp.put("vnp_ResponseId", "RSP123456");
            resp.put("vnp_Command", "querydr");
            resp.put("vnp_TmnCode", TEST_TMN);
            resp.put("vnp_TxnRef", req.get("vnp_TxnRef"));
            resp.put("vnp_Amount", "43000000");
            resp.put("vnp_BankCode", "NCB");
            resp.put("vnp_PayDate", "20261212231000");
            resp.put("vnp_TransactionNo", "14455667");
            resp.put("vnp_TransactionType", "01");
            resp.put("vnp_OrderInfo", req.get("vnp_OrderInfo"));

            switch (scenario.get()) {
                case 0 -> { // Signed 00/00 success
                    resp.put("vnp_ResponseCode", "00");
                    resp.put("vnp_Message", "QueryDR Success");
                    resp.put("vnp_TransactionStatus", "00");
                    resp.put("vnp_SecureHash", holder[0].computeQueryDrResponseChecksumForTest(resp));
                }
                case 1 -> { // Missing hash -> must fail validation
                    resp.put("vnp_ResponseCode", "00");
                    resp.put("vnp_Message", "Success without hash");
                    resp.put("vnp_TransactionStatus", "00");
                }
                case 2 -> { // Pending 00/01
                    resp.put("vnp_ResponseCode", "00");
                    resp.put("vnp_Message", "Transaction pending");
                    resp.put("vnp_TransactionStatus", "01");
                    resp.put("vnp_SecureHash", holder[0].computeQueryDrResponseChecksumForTest(resp));
                }
                case 3 -> { // Failed 00/02
                    resp.put("vnp_ResponseCode", "00");
                    resp.put("vnp_Message", "Transaction failed");
                    resp.put("vnp_TransactionStatus", "02");
                    resp.put("vnp_SecureHash", holder[0].computeQueryDrResponseChecksumForTest(resp));
                }
                default -> throw new RuntimeException("Simulated network timeout");
            }
            return objectMapper.writeValueAsString(resp);
        };

        VnpayService service = new VnpayService(config, objectMapper, transport);
        holder[0] = service;

        scenario.set(0);
        VnpayService.QueryDrResult ok = service.queryTransaction("TM479", LocalDateTime.now(), "Order 479", "100.64.214.6");
        assertThat(ok.reachable()).isTrue();
        assertThat(ok.signatureValid()).isTrue();
        assertThat(ok.gatewayTransactionApproved()).isTrue();
        assertThat(ok.gatewayTransactionFailed()).isFalse();

        scenario.set(1);
        VnpayService.QueryDrResult forged = service.queryTransaction("TM479", LocalDateTime.now(), "Order 479", "100.64.214.6");
        assertThat(forged.signatureValid()).isFalse();
        assertThat(forged.gatewayTransactionApproved()).isFalse();

        scenario.set(2);
        VnpayService.QueryDrResult pending = service.queryTransaction("TM479", LocalDateTime.now(), "Order 479", "100.64.214.6");
        assertThat(pending.signatureValid()).isTrue();
        assertThat(pending.gatewayTransactionApproved()).isFalse();
        assertThat(pending.gatewayTransactionFailed()).isFalse();

        scenario.set(3);
        VnpayService.QueryDrResult failed = service.queryTransaction("TM479", LocalDateTime.now(), "Order 479", "100.64.214.6");
        assertThat(failed.signatureValid()).isTrue();
        assertThat(failed.gatewayTransactionApproved()).isFalse();
        assertThat(failed.gatewayTransactionFailed()).isTrue();

        scenario.set(4);
        VnpayService.QueryDrResult err = service.queryTransaction("TM479", LocalDateTime.now(), "Order 479", "100.64.214.6");
        assertThat(err.reachable()).isFalse();
        assertThat(err.gatewayTransactionApproved()).isFalse();
    }

    @Test
    @DisplayName("PaymentService late success after EXPIRED marks REFUND_PENDING without holding room")
    void lateGatewaySuccessAfterExpired_marksRefundPendingOnBothPaymentAndBooking() {
        PaymentService paymentService = new PaymentService(
                paymentRepository, bookingRepository, roomRepository, notificationService, emailService);

        Room room = new Room();
        room.setId(5L);
        room.setAvailableQuantity(3);

        Booking booking = new Booking();
        booking.setId(479L);
        booking.setBookingCode("BK-TLP-STD-000479");
        booking.setRoom(room);
        booking.setRoomQuantity(1);
        booking.setBookingStatus(BookingStatus.CANCELLED);
        booking.setPaymentStatus(PaymentStatus.EXPIRED);

        Payment payment = new Payment();
        payment.setId(99L);
        payment.setBooking(booking);
        payment.setVnpTxnRef("TM479LATE");
        payment.setAmount(new BigDecimal("430000"));
        payment.setPaymentStatus(PaymentStatus.EXPIRED);

        when(paymentRepository.findByVnpTxnRef("TM479LATE")).thenReturn(Optional.of(payment));

        boolean confirmed = paymentService.markGatewaySuccess("TM479LATE", Map.of(
                "vnp_TxnRef", "TM479LATE",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_TransactionNo", "99887766"
        ));

        assertThat(confirmed).isFalse();
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
        assertThat(booking.getBookingStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getPaymentStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
        assertThat(booking.getRefundAmount()).isEqualByComparingTo("430000");
        assertThat(room.getAvailableQuantity()).isEqualTo(3);
    }

    @Test
    @DisplayName("Retry guard: preparePaymentForLaunch blocks double pay via QueryDR & rotates TxnRef when still pending")
    void preparePaymentForLaunch_preventsDoublePayAndRotatesRef() {
        AtomicInteger callCount = new AtomicInteger(0);
        AtomicInteger mode = new AtomicInteger(0); // 0 = pending, 1 = already paid
        VnpayService[] holder = new VnpayService[1];

        VnpayService vnpayService = new VnpayService(config, objectMapper, (url, body) -> {
            callCount.incrementAndGet();
            Map<String, String> req = objectMapper.readValue(body, Map.class);
            Map<String, String> resp = new LinkedHashMap<>();
            resp.put("vnp_ResponseId", "RSP1");
            resp.put("vnp_Command", "querydr");
            resp.put("vnp_ResponseCode", "00");
            resp.put("vnp_Message", "OK");
            resp.put("vnp_TmnCode", TEST_TMN);
            resp.put("vnp_TxnRef", req.get("vnp_TxnRef"));
            resp.put("vnp_Amount", "43000000");
            resp.put("vnp_BankCode", "NCB");
            resp.put("vnp_PayDate", "20261212231200");
            resp.put("vnp_TransactionNo", mode.get() == 1 ? "77788899" : "");
            resp.put("vnp_TransactionType", "01");
            resp.put("vnp_TransactionStatus", mode.get() == 1 ? "00" : "01");
            resp.put("vnp_OrderInfo", req.get("vnp_OrderInfo"));
            resp.put("vnp_SecureHash", holder[0].computeQueryDrResponseChecksumForTest(resp));
            return objectMapper.writeValueAsString(resp);
        });
        holder[0] = vnpayService;

        PaymentService paymentService = new PaymentService(
                paymentRepository, bookingRepository, roomRepository, notificationService, emailService);
        paymentService.setVnpayService(vnpayService);

        User user = new User();
        user.setId(1L);
        Accommodation acc = new Accommodation();
        acc.setName("Tulip Hotel 2 Dalat");
        Booking booking = new Booking();
        booking.setId(479L);
        booking.setBookingCode("BK-TLP-STD-000479");
        booking.setUser(user);
        booking.setAccommodation(acc);
        booking.setBookingStatus(BookingStatus.PENDING_PAYMENT);
        booking.setPaymentStatus(PaymentStatus.PENDING_PAYMENT);
        booking.setExpireAt(LocalDateTime.now().plusMinutes(10));

        Payment payment = new Payment();
        payment.setId(50L);
        payment.setBooking(booking);
        payment.setPaymentOption(PaymentOption.FULL_PAYMENT);
        payment.setAmount(new BigDecimal("430000"));
        payment.setVnpTxnRef("TM479ORIG");
        payment.setVnpTxnRef("TM479ORIG");
        payment.setPaymentStatus(PaymentStatus.PENDING_PAYMENT);
        payment.setVnpayLaunchedAt(LocalDateTime.now().minusSeconds(10));

        when(paymentRepository.findById(50L)).thenReturn(Optional.of(payment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        // Scenario 0: still pending -> rotates vnpTxnRef
        mode.set(0);
        Payment rotated = paymentService.preparePaymentForLaunch(payment, "100.102.145.39");
        assertThat(rotated.getVnpTxnRef()).isNotEqualTo("TM479ORIG").startsWith("TM479R");
        assertThat(callCount.get()).isEqualTo(1);

        // Scenario 1: prior attempt already paid -> confirms & blocks duplicate payment
        rotated.setVnpayLaunchedAt(LocalDateTime.now().minusSeconds(10));
        when(paymentRepository.findByVnpTxnRef(rotated.getVnpTxnRef())).thenReturn(Optional.of(rotated));
        mode.set(1);
        assertThatThrownBy(() -> paymentService.preparePaymentForLaunch(rotated, "100.102.145.39"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("đã được VNPAY xác nhận");
        assertThat(rotated.getPaymentStatus()).isEqualTo(PaymentStatus.APPROVED);
        assertThat(booking.getBookingStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(booking.getPartnerStatus()).isEqualTo(PartnerBookingStatus.PARTNER_CONFIRMED);
    }

    @Test
    @DisplayName("API Isolation & AuthZ: standalone filter excludes TripOrder items, 403 on other user, verify-return rejects tampered hash")
    void apiControllers_enforceSeparationRbacAndSignedReturn() throws Exception {
        User owner = new User();
        owner.setId(10L);
        owner.setEmail("user@travelmate.vn");
        owner.setRole(User.Role.USER);

        User other = new User();
        other.setId(99L);
        other.setEmail("other@travelmate.vn");
        other.setRole(User.Role.USER);

        Accommodation acc = new Accommodation();
        acc.setId(1L);
        acc.setName("Tulip Hotel 2 Dalat");
        acc.setCity("Đà Lạt");
        acc.setAddress("26 Nguyễn Chí Thanh, Đà Lạt");
        Room room = new Room();
        room.setId(2L);
        room.setRoomName("Phòng Standard Twin");

        Booking standalone = new Booking();
        standalone.setId(479L);
        standalone.setBookingCode("BK-TLP-STD-000479");
        standalone.setUser(owner);
        standalone.setAccommodation(acc);
        standalone.setRoom(room);
        standalone.setCheckIn(LocalDate.of(2026, 12, 12));
        standalone.setCheckOut(LocalDate.of(2026, 12, 13));
        standalone.setTotalAmount(new BigDecimal("430000"));
        standalone.setPaidAmount(new BigDecimal("430000"));
        standalone.setRemainingAmount(BigDecimal.ZERO);
        standalone.setPaymentOption(PaymentOption.FULL_PAYMENT);
        standalone.setBookingStatus(BookingStatus.PENDING_PAYMENT);
        standalone.setPaymentStatus(PaymentStatus.PENDING_PAYMENT);
        standalone.setExpireAt(LocalDateTime.now().plusMinutes(10));

        TripOrder trip = new TripOrder();
        trip.setId(176L);
        trip.setTripCode("TRP-DL3N2D-642CB8");

        Booking tripStay = new Booking();
        tripStay.setId(429L);
        tripStay.setBookingCode("BK-TMNDFAM-5BC0A5");
        tripStay.setUser(owner);
        tripStay.setAccommodation(acc);
        tripStay.setRoom(room);
        tripStay.setTripOrder(trip);
        tripStay.setCheckIn(LocalDate.of(2026, 12, 18));
        tripStay.setCheckOut(LocalDate.of(2026, 12, 20));
        tripStay.setTotalAmount(new BigDecimal("1672000"));
        tripStay.setPaidAmount(new BigDecimal("1672000"));
        tripStay.setRemainingAmount(BigDecimal.ZERO);
        tripStay.setPaymentOption(PaymentOption.FULL_PAYMENT);
        tripStay.setBookingStatus(BookingStatus.CONFIRMED);
        tripStay.setPaymentStatus(PaymentStatus.APPROVED);

        Payment p479 = new Payment();
        p479.setId(700L);
        p479.setBooking(standalone);
        p479.setPaymentOption(PaymentOption.FULL_PAYMENT);
        p479.setPaymentStatus(PaymentStatus.PENDING_PAYMENT);
        p479.setAmount(new BigDecimal("430000"));
        p479.setVnpTxnRef("TM479API");

        VnpayService vnpayService = new VnpayService(config);
        PaymentService paymentService = new PaymentService(
                paymentRepository, bookingRepository, roomRepository, notificationService, emailService);
        paymentService.setVnpayService(vnpayService);

        BookingApiController bookingCtrl = new BookingApiController(
                bookingService, accommodationService, reviewService,
                userRepository, paymentRepository, vnpayService, tourLinkService);
        bookingCtrl.setPaymentService(paymentService);

        PaymentApiController paymentCtrl = new PaymentApiController(
                paymentService, userRepository, vnpayService);

        MockMvc mvc = MockMvcBuilders.standaloneSetup(bookingCtrl, paymentCtrl)
                .setCustomArgumentResolvers(new org.springframework.web.method.support.HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(org.springframework.core.MethodParameter parameter) {
                        return parameter.getParameterType().equals(CustomUserDetails.class);
                    }

                    @Override
                    public Object resolveArgument(
                            org.springframework.core.MethodParameter parameter,
                            org.springframework.web.method.support.ModelAndViewContainer mavContainer,
                            org.springframework.web.context.request.NativeWebRequest webRequest,
                            org.springframework.web.bind.support.WebDataBinderFactory binderFactory) {
                        java.security.Principal p = webRequest.getUserPrincipal();
                        if (p instanceof UsernamePasswordAuthenticationToken auth
                                && auth.getPrincipal() instanceof CustomUserDetails cud) {
                            return cud;
                        }
                        return null;
                    }
                })
                .setControllerAdvice(new GlobalApiExceptionHandler())
                .build();

        when(userRepository.findByEmail("user@travelmate.vn")).thenReturn(Optional.of(owner));
        when(userRepository.findByEmail("other@travelmate.vn")).thenReturn(Optional.of(other));
        when(bookingService.getBookingsByUser(owner)).thenReturn(List.of(standalone, tripStay));
        when(bookingService.findById(479L)).thenReturn(standalone);
        when(reviewService.getReviewedBookingIds(anyList())).thenReturn(Set.of());
        when(paymentRepository.findByBooking_IdIn(List.of(479L))).thenReturn(List.of(p479));
        when(paymentRepository.findByBooking(standalone)).thenReturn(Optional.of(p479));
        when(paymentRepository.findByVnpTxnRef("TM479API")).thenReturn(Optional.of(p479));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        CustomUserDetails ownerPrincipal = new CustomUserDetails(owner);
        UsernamePasswordAuthenticationToken ownerAuth = new UsernamePasswordAuthenticationToken(
                ownerPrincipal, null, ownerPrincipal.getAuthorities());
        CustomUserDetails otherPrincipal = new CustomUserDetails(other);
        UsernamePasswordAuthenticationToken otherAuth = new UsernamePasswordAuthenticationToken(
                otherPrincipal, null, otherPrincipal.getAuthorities());

        // 1. Default GET /api/v1/bookings excludes TripOrder child stays
        mvc.perform(get("/api/v1/bookings").principal(ownerAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].bookingCode", is("BK-TLP-STD-000479")))
                .andExpect(jsonPath("$.data[0].accommodationAddress", is("26 Nguyễn Chí Thanh, Đà Lạt")))
                .andExpect(jsonPath("$.data[0].canPay", is(true)))
                .andExpect(jsonPath("$.data[0].vnpTxnRef", is("TM479API")));

        // 2. Cross-user GET /api/v1/bookings/{id} -> 403 Forbidden
        mvc.perform(get("/api/v1/bookings/479").principal(otherAuth))
                .andExpect(status().isForbidden());

        // 3. Cross-user status check -> 403 Forbidden
        mvc.perform(get("/api/v1/payments/status/TM479API?queryGateway=false").principal(otherAuth))
                .andExpect(status().isForbidden());

        // 4. Tailscale getVnpayUrl maps returnUrl dynamically
        mvc.perform(get("/api/v1/payments/vnpay-url/479")
                        .header("Host", "100.64.214.6:8080")
                        .principal(ownerAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.vnpTxnRef", is("TM479API")))
                .andExpect(jsonPath("$.data.paymentUrl").value(org.hamcrest.Matchers.containsString("100.64.214.6%3A8080")));

        // 5. Tampered verify-return does NOT mark APPROVED
        Map<String, String> tamperedReturn = Map.of(
                "vnp_TxnRef", "TM479API",
                "vnp_TmnCode", TEST_TMN,
                "vnp_Amount", "43000000",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_SecureHash", "0000badhash"
        );
        mvc.perform(post("/api/v1/payments/verify-return")
                        .principal(ownerAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tamperedReturn)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verifiedByGateway", is(false)))
                .andExpect(jsonPath("$.data.paymentStatus", is("PENDING_PAYMENT")));
    }

    private Map<String, String> parseQueryParams(String fullUrl) {
        Map<String, String> out = new LinkedHashMap<>();
        String query = URI.create(fullUrl).getRawQuery();
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.US_ASCII);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.US_ASCII);
                out.put(k, v);
            }
        }
        return out;
    }
}
