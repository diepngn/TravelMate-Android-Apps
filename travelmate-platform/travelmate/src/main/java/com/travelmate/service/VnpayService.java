package com.travelmate.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelmate.config.VnpayConfigProperties;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * VnpayService — Xử lý tạo URL thanh toán, xác minh chữ ký và truy vấn QueryDR VNPAY (2.1.0).
 *
 * Tài liệu tham khảo: https://sandbox.vnpayment.vn/apis/docs/thanh-toan-pay/pay.html
 *                     https://sandbox.vnpayment.vn/merchant_webapi/api/transaction
 */
@Service
@Slf4j
public class VnpayService {

    private static final DateTimeFormatter VNPAY_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final SecureRandom RANDOM = new SecureRandom();

    @FunctionalInterface
    public interface QueryDrTransport {
        String postJson(String url, String jsonBody) throws Exception;
    }

    public record QueryDrResult(
            boolean reachable,
            boolean signatureValid,
            boolean gatewayTransactionApproved,
            boolean gatewayTransactionFailed,
            String responseCode,
            String transactionStatus,
            String message,
            Long amountVnd,
            String transactionNo,
            String bankCode,
            String payDate,
            String tmnCode,
            String txnRef,
            String rawJson
    ) {
        public static QueryDrResult unreachable(String reason) {
            return new QueryDrResult(false, false, false, false, "UNREACHABLE", null, reason,
                    null, null, null, null, null, null, null);
        }
    }

    private final VnpayConfigProperties config;
    private final ObjectMapper objectMapper;
    private final QueryDrTransport queryDrTransport;

    @Autowired
    public VnpayService(VnpayConfigProperties config) {
        this(config, new ObjectMapper(), defaultHttpTransport());
    }

    public VnpayService(VnpayConfigProperties config, ObjectMapper objectMapper, QueryDrTransport queryDrTransport) {
        this.config = config;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.queryDrTransport = queryDrTransport != null ? queryDrTransport : defaultHttpTransport();
    }

    private static QueryDrTransport defaultHttpTransport() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .build();
        return (url, jsonBody) -> {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(12))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("VNPAY QueryDR HTTP " + response.statusCode());
            }
            return response.body();
        };
    }

    public boolean isGatewayConfigured() {
        return !isBlank(config.getTmnCode())
                && !isBlank(config.getHashSecret())
                && !isBlank(config.getReturnUrl())
                && !isBlank(config.getPayUrl());
    }

    public String getMaskedTmnCode() {
        String t = config.getTmnCode() == null ? "" : config.getTmnCode().trim();
        if (t.isEmpty()) return "";
        if (t.length() <= 4) return "****";
        return t.substring(0, 2) + "*".repeat(t.length() - 4) + t.substring(t.length() - 2);
    }

    public String getConfiguredAndroidReturnUri() {
        String raw = config.getAndroidReturnUri();
        return (raw == null || raw.isBlank()) ? "travelmate://payment-result" : raw.trim();
    }

    /**
     * Suy luận Return URL có thể truy cập từ thiết bị khách:
     * - Nếu vnpay.return-url trỏ localhost và request đi qua IP Tailscale/LAN (vd 100.64.214.6:8080),
     *   tự động map Return URL về chính host đang phục vụ request để Chrome trên điện thoại redirect về đúng Backend.
     * - Nếu đã cấu hình domain public (ngrok/Cloudflare Tunnel/production), giữ nguyên cấu hình.
     */
    public String resolveReturnUrl(HttpServletRequest request) {
        String configured = config.getReturnUrl() != null ? config.getReturnUrl().trim() : "";
        if (request == null || isBlank(configured)) {
            return configured;
        }
        try {
            URI configuredUri = URI.create(configured);
            String cfgHost = configuredUri.getHost();
            boolean isLocalDefault = "localhost".equalsIgnoreCase(cfgHost) || "127.0.0.1".equals(cfgHost);
            if (!isLocalDefault) {
                return configured;
            }
            String reqHostHeader = firstNonBlank(request.getHeader("X-Forwarded-Host"), request.getHeader("Host"));
            if (isBlank(reqHostHeader)) {
                int port = request.getServerPort();
                String serverName = request.getServerName();
                if (!isBlank(serverName) && serverName.matches("^[a-zA-Z0-9.\\-]+$")) {
                    reqHostHeader = (port == 80 || port == 443) ? serverName : serverName + ":" + port;
                }
            }
            if (!isBlank(reqHostHeader)) {
                String cleanHost = reqHostHeader.split(",")[0].trim();
                if (cleanHost.matches("^[a-zA-Z0-9.\\-]+(:[0-9]{1,5})?$")) {
                    String scheme = "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto")) ? "https" : "http";
                    String path = (configuredUri.getRawPath() == null || configuredUri.getRawPath().isBlank())
                            ? "/payment/vnpay-return"
                            : configuredUri.getRawPath();
                    return scheme + "://" + cleanHost + path;
                }
            }
        } catch (Exception ignored) {
        }
        return configured;
    }

    public String createPaymentUrl(String vnpTxnRef, long amountVnd,
                                   String orderInfo, String ipAddr,
                                   LocalDateTime expireAt) {
        return createPaymentUrl(vnpTxnRef, amountVnd, orderInfo, ipAddr, expireAt, null);
    }

    public String createPaymentUrl(String vnpTxnRef, long amountVnd,
                                   String orderInfo, String ipAddr,
                                   LocalDateTime expireAt,
                                   String returnUrlOverride) {
        validateGatewayConfig();

        String effectiveReturnUrl = !isBlank(returnUrlOverride) ? returnUrlOverride.trim() : config.getReturnUrl().trim();
        LocalDateTime now = LocalDateTime.now(VIETNAM_ZONE);
        LocalDateTime effectiveExpireAt = expireAt != null
                ? expireAt
                : now.plusMinutes(Math.max(5, config.getExpireMinutes()));
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version",    config.getVersion().trim());
        params.put("vnp_Command",    config.getCommand().trim());
        params.put("vnp_TmnCode",    config.getTmnCode().trim());
        params.put("vnp_Amount",     String.valueOf(amountVnd * 100L));
        params.put("vnp_CurrCode",   "VND");
        params.put("vnp_TxnRef",     vnpTxnRef.trim());
        params.put("vnp_OrderInfo",  sanitizeOrderInfo(orderInfo));
        params.put("vnp_OrderType",  config.getOrderType().trim());
        params.put("vnp_Locale",     "vn");
        params.put("vnp_ReturnUrl",  effectiveReturnUrl);
        params.put("vnp_IpAddr",     normalizeIpAddr(ipAddr));
        params.put("vnp_CreateDate", now.format(VNPAY_DATE_FMT));
        params.put("vnp_ExpireDate", effectiveExpireAt.format(VNPAY_DATE_FMT));

        StringBuilder hashData = new StringBuilder();
        StringBuilder queryString = new StringBuilder();

        boolean first = true;
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (!first) {
                hashData.append('&');
                queryString.append('&');
            }
            String encodedValue = URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII);
            hashData.append(entry.getKey()).append('=').append(encodedValue);
            queryString.append(URLEncoder.encode(entry.getKey(), StandardCharsets.US_ASCII))
                       .append('=')
                       .append(encodedValue);
            first = false;
        }

        String secureHash = hmacSHA512(config.getHashSecret().trim(), hashData.toString());
        queryString.append("&vnp_SecureHash=").append(secureHash);

        String paymentUrl = config.getPayUrl().trim() + "?" + queryString;
        log.info("VNPAY Payment URL created: txnRef={}, tmnCode={}, amountVnd={}, returnUrl={}",
                vnpTxnRef, getMaskedTmnCode(), amountVnd, effectiveReturnUrl);
        return paymentUrl;
    }

    /**
     * Xác minh chữ ký HMAC SHA512 và mã TmnCode (nếu VNPAY gửi về) từ Return URL hoặc IPN.
     */
    public boolean verifySignature(Map<String, String> params) {
        validateGatewayConfig();
        if (params == null) {
            return false;
        }

        String receivedHash = params.get("vnp_SecureHash");
        if (receivedHash == null || receivedHash.isBlank()) {
            log.warn("VNPAY: vnp_SecureHash không có trong request");
            return false;
        }

        String receivedTmn = params.get("vnp_TmnCode");
        if (!isBlank(receivedTmn) && !receivedTmn.trim().equalsIgnoreCase(config.getTmnCode().trim())) {
            log.warn("VNPAY: Sai vnp_TmnCode. Received={}, Expected={}", receivedTmn, getMaskedTmnCode());
            return false;
        }

        Map<String, String> filteredParams = new TreeMap<>();
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (e.getKey() == null || e.getValue() == null || e.getValue().isEmpty()) {
                continue;
            }
            if ("vnp_SecureHash".equals(e.getKey()) || "vnp_SecureHashType".equals(e.getKey())) {
                continue;
            }
            filteredParams.put(e.getKey(), e.getValue());
        }

        StringBuilder hashData = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> entry : filteredParams.entrySet()) {
            if (!first) hashData.append('&');
            hashData.append(entry.getKey()).append('=')
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII));
            first = false;
        }

        String computedHash = hmacSHA512(config.getHashSecret().trim(), hashData.toString());
        boolean valid = computedHash.equalsIgnoreCase(receivedHash.trim());

        if (!valid) {
            log.warn("VNPAY: Chữ ký không hợp lệ cho txnRef={}", params.get("vnp_TxnRef"));
        }
        return valid;
    }

    /**
     * Truy vấn kết quả giao dịch chủ động (QueryDR v2.1.0) về cổng VNPAY.
     * Bắt buộc khi IPN chưa gọi tới (vd môi trường Tailscale/NAT không có tunnel public).
     */
    public QueryDrResult queryTransaction(String vnpTxnRef, LocalDateTime transactionTime, String orderInfo, String clientIp) {
        if (!isGatewayConfigured() || isBlank(config.getQueryDrUrl()) || isBlank(vnpTxnRef)) {
            return QueryDrResult.unreachable("Chưa cấu hình đủ VNPAY QueryDR hoặc thiếu vnpTxnRef.");
        }
        try {
            String requestId = generateRequestId();
            String version = isBlank(config.getVersion()) ? "2.1.0" : config.getVersion().trim();
            String command = "querydr";
            String tmnCode = config.getTmnCode().trim();
            String txnRef = vnpTxnRef.trim();
            LocalDateTime txTime = transactionTime != null ? transactionTime : LocalDateTime.now(VIETNAM_ZONE);
            String transactionDate = txTime.format(VNPAY_DATE_FMT);
            String createDate = LocalDateTime.now(VIETNAM_ZONE).format(VNPAY_DATE_FMT);
            String ipAddr = normalizeIpAddr(clientIp);
            String cleanOrderInfo = sanitizeOrderInfo(orderInfo != null ? orderInfo : "QueryDR " + txnRef);

            String signData = String.join("|",
                    requestId, version, command, tmnCode, txnRef, transactionDate, createDate, ipAddr, cleanOrderInfo);
            String secureHash = hmacSHA512(config.getHashSecret().trim(), signData);

            Map<String, String> body = new LinkedHashMap<>();
            body.put("vnp_RequestId", requestId);
            body.put("vnp_Version", version);
            body.put("vnp_Command", command);
            body.put("vnp_TmnCode", tmnCode);
            body.put("vnp_TxnRef", txnRef);
            body.put("vnp_OrderInfo", cleanOrderInfo);
            body.put("vnp_TransactionDate", transactionDate);
            body.put("vnp_CreateDate", createDate);
            body.put("vnp_IpAddr", ipAddr);
            body.put("vnp_SecureHash", secureHash);

            String jsonBody = objectMapper.writeValueAsString(body);
            String rawResponse = queryDrTransport.postJson(config.getQueryDrUrl().trim(), jsonBody);
            if (isBlank(rawResponse)) {
                return QueryDrResult.unreachable("Phản hồi QueryDR trống.");
            }
            Map<String, Object> parsed = objectMapper.readValue(rawResponse, new TypeReference<>() {});
            String rspCode = strVal(parsed.get("vnp_ResponseCode"));
            String txStatus = strVal(parsed.get("vnp_TransactionStatus"));
            String msg = strVal(parsed.get("vnp_Message"));
            String rspTmn = strVal(parsed.get("vnp_TmnCode"));
            String rspTxnRef = strVal(parsed.get("vnp_TxnRef"));
            String txNo = strVal(parsed.get("vnp_TransactionNo"));
            String bankCode = strVal(parsed.get("vnp_BankCode"));
            String payDate = strVal(parsed.get("vnp_PayDate"));
            Long amountVnd = parseAmountVnd(strVal(parsed.get("vnp_Amount")));

            boolean signatureValid = verifyQueryDrResponseChecksum(parsed);
            boolean tmnMatches = isBlank(rspTmn) || rspTmn.equalsIgnoreCase(tmnCode);
            boolean txnRefMatches = isBlank(rspTxnRef) || rspTxnRef.equals(txnRef);

            boolean approved = signatureValid && tmnMatches && txnRefMatches
                    && "00".equals(rspCode) && "00".equals(txStatus);
            boolean explicitFailed = signatureValid && tmnMatches && txnRefMatches
                    && "00".equals(rspCode)
                    && txStatus != null && !"00".equals(txStatus) && !"01".equals(txStatus);

            return new QueryDrResult(true, signatureValid && tmnMatches && txnRefMatches,
                    approved, explicitFailed, rspCode, txStatus, msg,
                    amountVnd, txNo, bankCode, payDate, rspTmn, rspTxnRef, rawResponse);
        } catch (Exception ex) {
            log.warn("VNPAY QueryDR failed for txnRef={}: {}", vnpTxnRef, ex.getMessage());
            return QueryDrResult.unreachable("Không kết nối được VNPAY QueryDR: " + ex.getMessage());
        }
    }

    public boolean verifyQueryDrResponseChecksum(Map<String, Object> parsed) {
        String receivedHash = strVal(parsed.get("vnp_SecureHash"));
        if (isBlank(receivedHash)) {
            // Với các mã lỗi hệ thống (91/94/97/03...), VNPAY có thể không trả vnp_SecureHash; không bao giờ cho phép duyệt paid=true khi không có chữ ký.
            return false;
        }
        String secret = config.getHashSecret().trim();
        String promotionCode = strVal(parsed.get("vnp_PromotionCode"));
        String promotionAmount = strVal(parsed.get("vnp_PromotionAmount"));

        String core13 = String.join("|",
                safePipe(parsed.get("vnp_ResponseId")),
                safePipe(parsed.get("vnp_Command")),
                safePipe(parsed.get("vnp_ResponseCode")),
                safePipe(parsed.get("vnp_Message")),
                safePipe(parsed.get("vnp_TmnCode")),
                safePipe(parsed.get("vnp_TxnRef")),
                safePipe(parsed.get("vnp_Amount")),
                safePipe(parsed.get("vnp_BankCode")),
                safePipe(parsed.get("vnp_PayDate")),
                safePipe(parsed.get("vnp_TransactionNo")),
                safePipe(parsed.get("vnp_TransactionType")),
                safePipe(parsed.get("vnp_TransactionStatus")),
                safePipe(parsed.get("vnp_OrderInfo"))
        );
        if (hmacSHA512(secret, core13).equalsIgnoreCase(receivedHash.trim())) {
            return true;
        }
        String withPromo15 = core13 + "|" + safePipe(promotionCode) + "|" + safePipe(promotionAmount);
        return hmacSHA512(secret, withPromo15).equalsIgnoreCase(receivedHash.trim());
    }

    public String computeQueryDrResponseChecksumForTest(Map<String, String> fields) {
        String data = String.join("|",
                safePipe(fields.get("vnp_ResponseId")),
                safePipe(fields.get("vnp_Command")),
                safePipe(fields.get("vnp_ResponseCode")),
                safePipe(fields.get("vnp_Message")),
                safePipe(fields.get("vnp_TmnCode")),
                safePipe(fields.get("vnp_TxnRef")),
                safePipe(fields.get("vnp_Amount")),
                safePipe(fields.get("vnp_BankCode")),
                safePipe(fields.get("vnp_PayDate")),
                safePipe(fields.get("vnp_TransactionNo")),
                safePipe(fields.get("vnp_TransactionType")),
                safePipe(fields.get("vnp_TransactionStatus")),
                safePipe(fields.get("vnp_OrderInfo"))
        );
        return hmacSHA512(config.getHashSecret().trim(), data);
    }

    /** Kiểm tra số tiền VNPAY trả về có khớp với số tiền giao dịch không. */
    public boolean validateAmount(String vnpAmountStr, long expectedVnd) {
        try {
            long received = Long.parseLong(vnpAmountStr);
            return received == expectedVnd * 100L;
        } catch (NumberFormatException e) {
            log.warn("VNPAY: vnp_Amount không hợp lệ: {}", vnpAmountStr);
            return false;
        }
    }

    public String hmacSHA512(String key, String data) {
        try {
            Mac hmac = Mac.getInstance("HmacSHA512");
            SecretKeySpec secretKey = new SecretKeySpec(
                    key.getBytes(StandardCharsets.UTF_8), "HmacSHA512");
            hmac.init(secretKey);
            byte[] hash = hmac.doFinal(data.getBytes(StandardCharsets.UTF_8));

            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Lỗi HMAC SHA512: " + e.getMessage(), e);
        }
    }

    private void validateGatewayConfig() {
        if (!isGatewayConfigured()) {
            throw new IllegalStateException(
                    "Chưa cấu hình đủ VNPAY. Vui lòng set VNPAY_TMN_CODE và VNPAY_HASH_SECRET trước khi thanh toán.");
        }
    }

    private String generateRequestId() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }

    private Long parseAmountVnd(String raw) {
        if (isBlank(raw)) return null;
        try {
            return Long.parseLong(raw.trim()) / 100L;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String strVal(Object o) {
        return o == null ? null : String.valueOf(o).trim();
    }

    private String safePipe(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private String firstNonBlank(String a, String b) {
        return !isBlank(a) ? a : b;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String sanitizeOrderInfo(String orderInfo) {
        if (orderInfo == null) return "TravelMate Booking";
        return orderInfo.replaceAll("[^a-zA-Z0-9 \\-_]", "").trim();
    }

    private String normalizeIpAddr(String ipAddr) {
        if (ipAddr == null || ipAddr.isBlank()) {
            return "127.0.0.1";
        }
        String first = ipAddr.split(",")[0].trim();
        if (first.isBlank() || "0:0:0:0:0:0:0:1".equals(first) || "::1".equals(first)) {
            return "127.0.0.1";
        }
        return first;
    }
}
