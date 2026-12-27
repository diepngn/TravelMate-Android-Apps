package com.travelmate.service;

import com.travelmate.entity.Voucher;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.entity.enums.RoomCategory;
import com.travelmate.entity.enums.TourAccommodationRole;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.entity.enums.TourType;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * CustomerLocalizationService (@tmI18n) — Bilingual (VI / EN) translation service
 * for Customer Web UI templates, JS labels, REST DTOs, and dynamic room/tour/voucher notes.
 */
@Component("tmI18n")
public class CustomerLocalizationService {

    private static final Locale VI_LOCALE = Locale.forLanguageTag("vi-VN");
    private static final Locale EN_LOCALE = Locale.US;
    private static final DateTimeFormatter DMY_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final Pattern DURATION_N_D_PATTERN = Pattern.compile("(\\d+)\\s*ngày\\s*(\\d+)\\s*đêm", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern DURATION_D_ONLY_PATTERN = Pattern.compile("(\\d+)\\s*ngày", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern SEGMENT_PREFIX_PATTERN = Pattern.compile("^Chặng\\s*(\\d+)\\s*:\\s*(.+)$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern DISCOUNT_PERCENT_MAX_PATTERN = Pattern.compile("Giảm\\s+(\\d+(?:[.,]\\d+)?)%\\s*(?:\\(?tối đa\\s+([\\d.,]+)đ\\)?)?", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern DISCOUNT_FIXED_PATTERN = Pattern.compile("Giảm\\s+(?:trực tiếp\\s+)?([\\d.,]+)đ", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern BED_COUNT_PATTERN = Pattern.compile("(\\d+)\\s*giường\\s*([^+,]+)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern DAY_PREFIX_PATTERN = Pattern.compile("^Ngày\\s*(\\d+)\\s*:\\s*(.+)$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern NIGHTS_STAY_PATTERN = Pattern.compile("(\\d+)\\s*đêm\\s*(?:nghỉ|lưu trú|nghỉ dưỡng)?\\s*(?:tại|ở)?\\s*(.+)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern PHOTO_DASH_PATTERN = Pattern.compile("^(.*?)\\s+-\\s+(?:ảnh|hình ảnh)\\s+(\\d+)$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern PHOTO_COMMA_PATTERN = Pattern.compile("^(.*?),\\s*(?:ảnh|hình ảnh)\\s+(\\d+)$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public static boolean isEnLocale() {
        Locale loc = LocaleContextHolder.getLocale();
        return loc != null && "en".equalsIgnoreCase(loc.getLanguage());
    }

    public boolean isEn() {
        return isEnLocale();
    }

    public String lang() {
        return isEnLocale() ? "en" : "vi";
    }

    public String text(String raw) {
        return translate(raw);
    }

    public String t(String raw) {
        return translate(raw);
    }

    public static String translate(String raw) {
        if (raw == null || raw.isBlank() || !isEnLocale()) {
            return raw;
        }
        String trimmed = raw.trim();

        String exact = CustomerLocalizationCatalog.EXACT_VI_TO_EN.get(trimmed);
        if (exact != null) {
            return exact;
        }

        String cityExact = CustomerLocalizationCatalog.CITY_VI_TO_EN.get(trimmed);
        if (cityExact != null) {
            return cityExact;
        }

        return applyPatternTranslation(trimmed);
    }

    public String city(String rawCity) {
        if (rawCity == null || rawCity.isBlank() || !isEnLocale()) {
            return rawCity;
        }
        String trimmed = rawCity.trim();
        String mapped = CustomerLocalizationCatalog.CITY_VI_TO_EN.get(trimmed);
        return mapped != null ? mapped : replaceKnownCityNames(trimmed);
    }

    public String region(String rawRegion) {
        if (rawRegion == null || rawRegion.isBlank() || !isEnLocale()) {
            return rawRegion;
        }
        return switch (rawRegion.trim()) {
            case "Miền Bắc" -> "Northern Vietnam";
            case "Miền Trung" -> "Central Vietnam";
            case "Miền Nam" -> "Southern Vietnam";
            default -> translate(rawRegion);
        };
    }

    public String address(String rawAddress) {
        if (rawAddress == null || rawAddress.isBlank() || !isEnLocale()) {
            return rawAddress;
        }
        String s = rawAddress.trim();
        s = s.replace("Việt Nam", "Vietnam")
             .replaceAll("(?i)\\bPhường\\s+", "Ward ")
             .replaceAll("(?i)\\bQuận\\s+", "District ")
             .replaceAll("(?i)\\bHuyện\\s+", "District ")
             .replaceAll("(?i)\\bThị xã\\s+", "Town ")
             .replaceAll("(?i)\\bThị trấn\\s+", "Town ")
             .replaceAll("(?i)\\bXã\\s+", "Commune ")
             .replaceAll("(?i)\\bThôn\\s+", "Village ")
             .replaceAll("(?i)\\bĐường\\s+", "")
             .replaceAll("(?i)\\bĐ\\.\\s*", "");
        return replaceKnownCityNames(s);
    }

    public String bed(String bedType) {
        return translate(bedType);
    }

    public String amenity(String name) {
        return translate(name);
    }

    public String amenityCategory(String cat) {
        return translate(cat);
    }

    public String meals(String meals) {
        return translate(meals);
    }

    public String duration(String rawDuration, Integer days, Integer nights) {
        if (!isEnLocale()) {
            if (rawDuration != null && !rawDuration.isBlank()) {
                return rawDuration;
            }
            int d = days != null ? days : 1;
            int n = nights != null ? nights : 0;
            return n > 0 ? d + " ngày " + n + " đêm" : d + " ngày";
        }
        if (days != null && days > 0) {
            int n = nights != null ? nights : Math.max(0, days - 1);
            if (n > 0) {
                return days + (days == 1 ? " day " : " days ") + n + (n == 1 ? " night" : " nights");
            }
            return days + (days == 1 ? " day" : " days");
        }
        return translate(rawDuration);
    }

    public String propertyType(Object type) {
        if (type == null) return "";
        String code = type instanceof PropertyType pt ? pt.name() : String.valueOf(type).trim().toUpperCase(Locale.ROOT);
        return switch (code) {
            case "HOTEL" -> isEnLocale() ? "Hotel" : "Khách sạn";
            case "VILLA" -> "Villa";
            case "HOMESTAY" -> "Homestay";
            case "RESORT" -> "Resort";
            default -> String.valueOf(type);
        };
    }

    public String propertyUnit(Object type) {
        if (type == null) return isEnLocale() ? "room" : "phòng";
        String code = type instanceof PropertyType pt ? pt.name() : String.valueOf(type).trim().toUpperCase(Locale.ROOT);
        if (isEnLocale()) {
            return "VILLA".equals(code) ? "villa" : "room";
        }
        return "VILLA".equals(code) ? "căn" : "phòng";
    }

    public String roomCategory(Object cat) {
        if (cat == null) return isEnLocale() ? "Standard Room" : "Phòng tiêu chuẩn";
        String code = cat instanceof RoomCategory rc ? rc.name() : String.valueOf(cat).trim().toUpperCase(Locale.ROOT);
        if (!isEnLocale()) {
            return switch (code) {
                case "STANDARD" -> "Phòng tiêu chuẩn";
                case "DELUXE" -> "Phòng Deluxe";
                case "FAMILY" -> "Phòng gia đình";
                case "VIP" -> "Phòng VIP";
                case "SUITE" -> "Phòng Suite";
                case "OTHER" -> "Khác";
                default -> String.valueOf(cat);
            };
        }
        return switch (code) {
            case "STANDARD" -> "Standard Room";
            case "DELUXE" -> "Deluxe Room";
            case "FAMILY" -> "Family Room";
            case "VIP" -> "VIP Room";
            case "SUITE" -> "Suite";
            case "OTHER" -> "Other";
            default -> String.valueOf(cat);
        };
    }

    public String tourType(String code, String rawLabel) {
        if (!isEnLocale()) {
            return rawLabel != null && !rawLabel.isBlank() ? rawLabel : switch (code != null ? code : "") {
                case "DAY_TOUR" -> TourType.DAY_TOUR.getDisplayName();
                case "MULTI_DAY_STAY" -> TourType.MULTI_DAY_STAY.getDisplayName();
                case "COMBO_TOUR_STAY" -> TourType.COMBO_TOUR_STAY.getDisplayName();
                default -> rawLabel != null ? rawLabel : "";
            };
        }
        return switch (code != null ? code : "") {
            case "DAY_TOUR" -> "Day Tour";
            case "MULTI_DAY_STAY" -> "Multi-Day Stay Tour";
            case "COMBO_TOUR_STAY" -> "Tour & Stay Combo";
            default -> translate(rawLabel);
        };
    }

    public String packageRole(String code, String rawLabel) {
        if (!isEnLocale()) {
            return rawLabel;
        }
        if (code != null) {
            switch (code) {
                case "STANDARD": return "Standard";
                case "DELUXE": return "Deluxe";
                case "LUXURY": return "Luxury / Resort & Villa";
                case "DAY_USE_SUGGESTION": return "Day Tour Stay Suggestion";
                default: break;
            }
        }
        return switch (rawLabel != null ? rawLabel : "") {
            case "Tiêu chuẩn" -> "Standard";
            case "Nâng cao / Deluxe" -> "Deluxe";
            case "Cao cấp / Resort & Villa" -> "Luxury / Resort & Villa";
            case "Gợi ý lưu trú kết hợp tour trong ngày" -> "Day Tour Stay Suggestion";
            default -> translate(rawLabel);
        };
    }

    public String departureStatus(String code, String rawLabel) {
        if (!isEnLocale()) {
            return rawLabel != null ? rawLabel : (code != null ? code : "");
        }
        return switch (code != null ? code : "") {
            case "OPEN" -> "Open";
            case "FULL" -> "Sold out";
            case "CLOSED" -> "Closed";
            case "CANCELLED" -> "Cancelled";
            default -> rawLabel != null ? translate(rawLabel) : "";
        };
    }

    public static String partnerStatusLabel(String code) {
        if (!isEnLocale()) {
            if (code == null) return "Chờ xử lý";
            return switch (code) {
                case "PARTNER_CONFIRMED" -> "Đối tác đã giữ phòng";
                case "PARTNER_COMPLETED" -> "Đã check-out";
                case "PARTNER_CANCELLED" -> "Đối tác báo hủy";
                default -> "Chờ đối tác xác nhận";
            };
        }
        if (code == null) return "Pending partner review";
        return switch (code) {
            case "PARTNER_CONFIRMED" -> "Confirmed by partner";
            case "PARTNER_COMPLETED" -> "Checked out";
            case "PARTNER_CANCELLED" -> "Cancelled by partner";
            default -> "Awaiting partner confirmation";
        };
    }

    public String orderStatus(String status) {
        if (status == null) return isEnLocale() ? "Unknown" : "Không xác định";
        if (!isEnLocale()) {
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

    public String bookingStatus(String status) {
        if (status == null) return isEnLocale() ? "Unknown" : "Không xác định";
        if (!isEnLocale()) {
            return switch (status) {
                case "PENDING_PAYMENT" -> "Chờ thanh toán VNPAY";
                case "PENDING_ADMIN_APPROVAL" -> "Chờ xác nhận";
                case "CONFIRMED" -> "Đã xác nhận";
                case "CHECKED_IN" -> "Đang lưu trú";
                case "COMPLETED" -> "Hoàn thành";
                case "CANCELLED" -> "Đã hủy";
                case "NO_SHOW" -> "Khách không đến";
                default -> status;
            };
        }
        return switch (status) {
            case "PENDING_PAYMENT" -> "Awaiting VNPay Payment";
            case "PENDING_ADMIN_APPROVAL" -> "Pending Confirmation";
            case "CONFIRMED" -> "Confirmed";
            case "CHECKED_IN" -> "Checked In";
            case "COMPLETED" -> "Completed";
            case "CANCELLED" -> "Cancelled";
            case "NO_SHOW" -> "No-show";
            default -> status;
        };
    }

    public String paymentStatus(String paymentStatus, String paymentOption) {
        if (paymentStatus == null) return isEnLocale() ? "Unknown" : "Không xác định";
        boolean isDeposit = "DEPOSIT_30".equals(paymentOption);
        if (!isEnLocale()) {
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

    public String voucherName(Voucher v) {
        if (v == null) return "";
        return translate(v.getName());
    }

    public String voucherDesc(Voucher v) {
        if (v == null) return "";
        return translate(v.getDescription());
    }

    public String currencyUnit() {
        return isEnLocale() ? " VND" : " đ";
    }

    public String dayTitle(Integer dayNumber, String rawTitle) {
        int num = dayNumber != null ? dayNumber : 1;
        String safe = rawTitle != null ? rawTitle.trim() : "";
        String localized = translate(safe);
        if (localized == null || localized.isBlank()) {
            return isEnLocale() ? "Day " + num : "Ngày " + num;
        }
        if (isEnLocale()) {
            if (localized.matches("(?i)^Day\\s*" + num + "\\b.*")) {
                return localized;
            }
            return "Day " + num + ": " + localized;
        }
        if (localized.matches("(?i)^Ngày\\s*" + num + "\\b.*")) {
            return localized;
        }
        return "Ngày " + num + ": " + localized;
    }

    public String formatRating(Number rating) {
        if (rating == null) return "0.0";
        BigDecimal bd = new BigDecimal(rating.toString()).setScale(1, RoundingMode.HALF_UP);
        NumberFormat nf = NumberFormat.getNumberInstance(isEnLocale() ? EN_LOCALE : VI_LOCALE);
        nf.setMinimumFractionDigits(1);
        nf.setMaximumFractionDigits(1);
        return nf.format(bd);
    }

    public String reviewCountLabel(Number count) {
        long n = count != null ? count.longValue() : 0L;
        if (isEnLocale()) {
            return n == 1L ? "1 review" : n + " reviews";
        }
        return n + " đánh giá";
    }

    public String propertyCountLabel(Object type, Number count) {
        long n = count != null ? count.longValue() : 0L;
        String singular = propertyType(type);
        if (!isEnLocale()) {
            return n + " " + singular;
        }
        if (n == 1L) {
            return "1 " + singular;
        }
        if (singular.endsWith("y") && !singular.endsWith("ay")) {
            return n + " " + singular.substring(0, singular.length() - 1) + "ies";
        }
        return n + " " + singular + "s";
    }

    public String formatMoney(Number amount) {
        return formatVndStatic(amount != null ? new BigDecimal(amount.toString()) : BigDecimal.ZERO);
    }

    public static String formatVndStatic(BigDecimal amount) {
        BigDecimal safe = amount != null ? amount : BigDecimal.ZERO;
        BigDecimal rounded = safe.setScale(0, RoundingMode.HALF_UP);
        if (isEnLocale()) {
            return NumberFormat.getInstance(EN_LOCALE).format(rounded) + " VND";
        }
        return NumberFormat.getInstance(VI_LOCALE).format(rounded) + " đ";
    }

    public static String formatDate(LocalDate date) {
        return date != null ? date.format(DMY_FMT) : "";
    }

    private static String applyPatternTranslation(String s) {
        // Duration like "3 ngày 2 đêm" or "1 ngày"
        Matcher durN = DURATION_N_D_PATTERN.matcher(s);
        if (durN.matches()) {
            int d = Integer.parseInt(durN.group(1));
            int n = Integer.parseInt(durN.group(2));
            return d + (d == 1 ? " day " : " days ") + n + (n == 1 ? " night" : " nights");
        }
        Matcher durD = DURATION_D_ONLY_PATTERN.matcher(s);
        if (durD.matches()) {
            int d = Integer.parseInt(durD.group(1));
            return d + (d == 1 ? " day" : " days");
        }

        // Stay segment prefix "Chặng 1: ..."
        Matcher segM = SEGMENT_PREFIX_PATTERN.matcher(s);
        if (segM.matches()) {
            String rest = segM.group(2).trim();
            String exactRest = CustomerLocalizationCatalog.EXACT_VI_TO_EN.get(rest);
            if (exactRest != null) {
                return "Segment " + segM.group(1) + ": " + exactRest;
            }
            Matcher nightM = NIGHTS_STAY_PATTERN.matcher(rest);
            if (nightM.matches()) {
                int nights = Integer.parseInt(nightM.group(1));
                String loc = replaceKnownCityNames(nightM.group(2).trim());
                return "Segment " + segM.group(1) + ": " + nights + (nights == 1 ? " night stay in " : " nights stay in ") + loc;
            }
            return "Segment " + segM.group(1) + ": " + applyPatternTranslation(rest);
        }

        // Itinerary title "Ngày 1: ..."
        Matcher dayM = DAY_PREFIX_PATTERN.matcher(s);
        if (dayM.matches()) {
            return "Day " + dayM.group(1) + ": " + replaceKnownCityNames(dayM.group(2).trim());
        }

        // Photo captions "... - ảnh 1" / "..., ảnh 1" / "... - hình ảnh 1"
        Matcher photoDashM = PHOTO_DASH_PATTERN.matcher(s);
        if (photoDashM.matches()) {
            String prefix = translatePhotoCaptionPrefix(photoDashM.group(1).trim());
            return prefix + " - photo " + photoDashM.group(2);
        }
        Matcher photoCommaM = PHOTO_COMMA_PATTERN.matcher(s);
        if (photoCommaM.matches()) {
            String prefix = translatePhotoCaptionPrefix(photoCommaM.group(1).trim());
            return prefix + ", photo " + photoCommaM.group(2);
        }

        // Voucher descriptions fallback
        Matcher pctM = DISCOUNT_PERCENT_MAX_PATTERN.matcher(s);
        if (pctM.find()) {
            String pct = pctM.group(1);
            String cap = pctM.group(2);
            if (s.toLowerCase(Locale.ROOT).contains("giảm")) {
                String base = "Save " + pct + "%";
                if (cap != null) base += " (up to " + cap.replace(".", ",") + " VND)";
                if (s.contains("Tour")) return base + " on TravelMate Tours.";
                if (s.contains("Combo")) return base + " on TravelMate Combos.";
                return base + " on eligible bookings.";
            }
        }
        Matcher fixM = DISCOUNT_FIXED_PATTERN.matcher(s);
        if (fixM.find() && s.toLowerCase(Locale.ROOT).contains("giảm")) {
            String amt = fixM.group(1).replace(".", ",");
            return "Save " + amt + " VND on eligible bookings.";
        }

        // Bed descriptions fallback
        if (s.toLowerCase(Locale.ROOT).contains("giường")) {
            String out = s;
            Matcher bm = BED_COUNT_PATTERN.matcher(out);
            StringBuffer sb = new StringBuffer();
            while (bm.find()) {
                int count = Integer.parseInt(bm.group(1));
                String rawType = bm.group(2).trim().toLowerCase(Locale.ROOT);
                String enBed = "bed";
                if (rawType.contains("king")) enBed = count > 1 ? "King beds" : "King bed";
                else if (rawType.contains("queen")) enBed = count > 1 ? "Queen beds" : "Queen bed";
                else if (rawType.contains("đôi")) enBed = count > 1 ? "Double beds" : "Double bed";
                else if (rawType.contains("đơn")) enBed = count > 1 ? "Single beds" : "Single bed";
                bm.appendReplacement(sb, Matcher.quoteReplacement(count + " " + enBed));
            }
            bm.appendTail(sb);
            String converted = sb.toString()
                    .replace("hoặc", "or")
                    .replace("giường phụ", "extra bed")
                    .trim();
            if (!converted.equals(s)) {
                return converted;
            }
        }

        // Child / Tour cancellation & check-in notes common phrases
        String out = s;
        out = out.replace("Miễn phí hủy trước giờ khởi hành", "Free cancellation up to")
                 .replace("Miễn phí hủy trước ngày khởi hành", "Free cancellation up to")
                 .replace("Miễn phí hủy trước", "Free cancellation up to")
                 .replace("giờ.", "hours before departure.")
                 .replace("giờ;", "hours before departure;")
                 .replace("Đón tại khách sạn", "Hotel pickup")
                 .replace("trung tâm", "central")
                 .replace("Nhận phòng ngày", "Check-in Day")
                 .replace("trả phòng sáng ngày", "check-out morning Day")
                 .replace("trả phòng trưa ngày", "check-out noon Day")
                 .replace("trả phòng ngày", "check-out Day")
                 .replace("Phòng tiêu chuẩn", "Standard Room")
                 .replace("Phòng Tiêu Chuẩn", "Standard Room")
                 .replace("Phòng Gia Đình", "Family Room")
                 .replace("Phòng gia đình", "Family Room")
                 .replace("Phòng Deluxe", "Deluxe Room")
                 .replace("Phòng Superior", "Superior Room")
                 .replace("Đơn lưu trú thuộc", "Linked stay under")
                 .replace("Thanh toán hợp nhất đơn", "Unified payment for")
                 .replace("Đủ suất và phòng trống", "Tour slots & rooms available")
                 .replace("Kết hợp với đơn phòng", "Combined with stay booking")
                 .replace("Đã bao gồm trong giá Tour", "Included in Tour price");

        return replaceKnownCityNames(out);
    }

    private static String translatePhotoCaptionPrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return "";
        }
        String exact = CustomerLocalizationCatalog.EXACT_VI_TO_EN.get(prefix);
        if (exact != null) {
            return exact;
        }
        String cleaned = prefix
                .replace("Giường King", "King Bed")
                .replace("giường King", "King bed")
                .replace("Giường Queen", "Queen Bed")
                .replace("giường Queen", "Queen bed")
                .replace("Giường Đôi", "Double Bed")
                .replace("giường đôi", "Double bed")
                .replace("Giường Đơn", "Single Bed")
                .replace("giường đơn", "Single bed")
                .replace("Phòng Tiêu Chuẩn", "Standard Room")
                .replace("Phòng tiêu chuẩn", "Standard Room")
                .replace("Phòng Gia Đình", "Family Room")
                .replace("Phòng gia đình", "Family Room")
                .replace("Phòng Hai Giường Đơn Tiêu Chuẩn", "Standard Twin Room")
                .replace("Phòng ngủ", "Bedroom")
                .replace("phòng ngủ", "bedroom");
        return replaceKnownCityNames(cleaned);
    }

    public Map<String, String> jsI18nMap() {
        boolean en = isEnLocale();
        Map<String, String> m = new LinkedHashMap<>();
        // Shared UI & Notifications
        m.put("currencyUnit", en ? " VND" : " đ");
        m.put("free", en ? "Free" : "Miễn phí");
        m.put("copied", en ? "Copied!" : "Đã copy!");
        m.put("copy", en ? "Copy" : "Sao chép");
        m.put("useCode", en ? "Use code" : "Dùng mã");
        m.put("loading", en ? "Loading..." : "Đang tải...");
        m.put("notifEmpty", en ? "No notifications" : "Không có thông báo");
        m.put("notifError", en ? "Could not load notifications" : "Không thể tải thông báo");
        m.put("imgPreviewAlt", en ? "Enlarged photo" : "Ảnh phóng to");
        m.put("closeFilter", en ? "Close filters" : "Đóng bộ lọc");
        m.put("filtersApplied", en ? "Filters applied" : "Bộ lọc đã được áp dụng");
        m.put("enterDestination", en ? "Please enter a destination" : "Vui lòng nhập điểm đến");
        m.put("fieldRequired", en ? "This field is required" : "Trường này là bắt buộc");
        m.put("invalidPhone", en ? "Invalid phone number" : "Số điện thoại không hợp lệ");
        m.put("processing", en ? "Processing..." : "Đang xử lý...");
        m.put("confirmBookingBtn", en ? "Confirm booking" : "Xác nhận đặt phòng");
        m.put("bookingSuccess", en ? "Booking submitted! We will confirm via email." : "Đặt phòng thành công! Chúng tôi sẽ xác nhận qua email.");

        // Home Search & Guest Counter
        m.put("guestLabel", en ? "Guest" : "Khách");
        m.put("guestsLabel", en ? "Guests" : "Khách");
        m.put("roomLabel", en ? "Room" : "Phòng");
        m.put("roomsLabel", en ? "Rooms" : "Phòng");
        m.put("guestsSummaryFmt", en ? "{guests} Guests, {rooms} Room" : "{guests} Khách, {rooms} Phòng");
        m.put("tourDateErr", en ? "Please select a valid departure date." : "Vui lòng chọn ngày khởi hành hợp lệ.");
        m.put("stayDateErrPast", en ? "Check-in date cannot be earlier than today." : "Ngày nhận phòng không thể trước hôm nay.");
        m.put("stayDateErrOrder", en ? "Check-out date must be after check-in date." : "Ngày trả phòng phải sau ngày nhận phòng.");
        m.put("selectCheckOutPrompt", en ? "Please pick your check-out date." : "Vui lòng chọn ngày trả phòng.");

        // TravelBot UI
        m.put("botGreeting", en
                ? "Hello! I'm TravelBot. Ask me about hotels, tours, promos, or your bookings!"
                : "Xin chào! Tôi là TravelBot. Hãy hỏi tôi về khách sạn, tour du lịch, voucher hoặc đơn đặt của bạn!");
        m.put("botError", en
                ? "TravelMate Assistant is temporarily unavailable. Please try again shortly."
                : "Hiện trợ lý TravelMate chưa phản hồi được. Vui lòng thử lại sau.");
        m.put("botRetry", en ? "Try again" : "Thử lại");
        m.put("botSupport", en ? "Contact support" : "Liên hệ hỗ trợ");
        m.put("botBookPrefix", en ? "Book hotel " : "Đặt phòng ");

        // Tour Booking Flow (tour-booking.js)
        m.put("tbSelectDep", en ? "Please select a departure date." : "Vui lòng chọn ngày khởi hành.");
        m.put("tbDepSlotsLeft", en ? "Departure {code} only has {slots} spot(s) left." : "Lịch khởi hành {code} chỉ còn {slots} suất.");
        m.put("tbPickSegStay", en ? "Please choose a hotel and room for: {seg}" : "Vui lòng chọn khách sạn và phòng cho chặng: {seg}");
        m.put("tbStayUnavailable", en ? "The selected property is no longer available." : "Cơ sở lưu trú đã chọn không còn khả dụng.");
        m.put("tbRoomPaused", en ? "The selected room at {hotel} is currently unavailable." : "Loại phòng đã chọn tại {hotel} hiện ngừng bán.");
        m.put("tbRoomLimited", en ? "Room \"{room}\" only has {avail} room(s) left for these dates." : "Phòng \"{room}\" chỉ còn {avail} phòng trống trong ngày này.");
        m.put("tbNeedMoreRooms", en ? "Please add another room of \"{room}\" (max {cap} guests/room) to fit {total} travelers." : "Cần thêm phòng \"{room}\" (tối đa {cap} khách/phòng) để đủ sức chứa {total} khách.");
        m.put("tbCheckingInventory", en ? "Checking live room availability for your departure dates..." : "Đang kiểm tra tồn kho phòng theo ngày khởi hành...");
        m.put("tbLoadError", en ? "Unable to load linked rooms. Please try again." : "Không thể tải danh sách phòng liên kết. Vui lòng thử lại.");
        m.put("tbDayTourNoStay", en ? "Day Tours do not require separate overnight stay segments." : "Tour trong ngày không yêu cầu đặt thêm chặng lưu trú riêng.");
        m.put("tbSegmentPrefix", en ? "Segment" : "Chặng");
        m.put("tbCheckIn", en ? "Check-in" : "Nhận phòng");
        m.put("tbCheckOut", en ? "Check-out" : "Trả phòng");
        m.put("tbNight", en ? "night" : "đêm");
        m.put("tbNights", en ? "nights" : "đêm");
        m.put("tbIncludedInTour", en ? "Included in Tour price (0 VND extra)" : "Đã gồm trong giá Tour (0 đ phụ thu)");
        m.put("tbNightlyCombo", en ? "Nightly rate with Combo offer" : "Tính theo đêm & ưu đãi Combo");
        m.put("tbNoLinkedHotels", en ? "No partner hotels available for this segment." : "Chặng này chưa có khách sạn đối tác liên kết khả dụng.");
        m.put("tbIncludedShort", en ? "(Included in Tour)" : "(Gồm trong Tour)");
        m.put("tbMaxGuestsPerRoom", en ? "Max {cap} guests/room" : "Tối đa {cap} khách/phòng");
        m.put("tbRoomsLeft", en ? "{avail} available" : "Còn {avail} phòng trống");
        m.put("tbSoldOut", en ? "Sold out" : "Hết phòng");
        m.put("tbExtraBed", en ? "Extra bed ({fee}/night):" : "Giường phụ ({fee}/đêm):");
        m.put("tbTotalGroupSuffix", en ? " (Group size: {total} guests)" : " (Tổng đoàn: {total} khách)");
        m.put("tbAdultNamePh", en ? "Adult {n} full name" : "Họ tên Người lớn {n}");
        m.put("tbPaxPhonePh", en ? "Phone / ID (optional)" : "SĐT / CCCD (tùy chọn)");
        m.put("tbChildNamePh", en ? "Child {n} full name (under 16)" : "Họ tên Trẻ em {n} (dưới 16 tuổi)");
        m.put("tbChildNotePh", en ? "Child notes (optional)" : "Ghi chú trẻ em (nếu có)");
        m.put("tbNoVoucherOpt", en ? "-- No promo code applied --" : "-- Không áp dụng mã giảm giá --");
        m.put("tbVoucherSave", en ? "Save" : "Giảm");
        m.put("tbVoucherNotEligible", en ? "Not eligible" : "Chưa đủ điều kiện");
        m.put("tbQuoteEmpty", en ? "Unable to quote with the current selections." : "Chưa thể báo giá đơn hàng với lựa chọn hiện tại.");
        m.put("tbQuoteNetError", en ? "Server connection error while calculating quote." : "Lỗi kết nối máy chủ khi tính báo giá.");
        m.put("tbCompletePrevSteps", en ? "Please complete your selections above." : "Vui lòng hoàn tất lựa chọn ở các bước trước.");
        m.put("tbNotEligibleOrder", en ? "Order is not ready for checkout yet." : "Chưa đủ điều kiện đặt chỗ.");
        m.put("tbContactRequired", en ? "Please fill in full name, phone number, and contact email." : "Vui lòng điền đầy đủ họ tên, số điện thoại và email liên hệ.");
        m.put("tbSubmittingOrder", en ? "Holding slots & creating order..." : "Đang giữ chỗ & tạo đơn...");
        m.put("tbSubmitFailed", en ? "Could not complete booking. Please verify room or tour availability." : "Không thể hoàn tất đặt chỗ. Vui lòng kiểm tra lại tồn kho hoặc suất Tour.");
        m.put("tbSubmitNetError", en ? "Network error while creating your Tour booking. Please try again." : "Lỗi kết nối khi tạo đơn đặt Tour. Vui lòng thử lại.");
        m.put("tbConfirmVnpayBtn", en ? "Confirm & Pay with VNPAY" : "Xác nhận & Thanh toán VNPAY");

        // TripOrder Detail & My Bookings / Booking JS
        m.put("todCancelConfirm", en
                ? "Are you sure you want to cancel this Tour order? Cancelling at least {hours} hours before departure qualifies for a 100% refund; afterwards a 30% cancellation fee applies."
                : "Bạn có chắc muốn hủy đơn du lịch này? Hủy trước {hours} giờ khởi hành được áp dụng chính sách hoàn 100%; sau mốc này phí hủy là 30%.");
        m.put("todCancelErr", en ? "Could not cancel the order." : "Không thể hủy đơn.");
        m.put("todCancelNetErr", en ? "Network error while cancelling order." : "Lỗi kết nối khi hủy đơn.");
        m.put("todReviewErr", en ? "Could not submit review." : "Không thể gửi đánh giá.");
        m.put("todReviewNetErr", en ? "Network error while submitting review." : "Lỗi kết nối khi gửi đánh giá.");

        // Room & Property JS labels
        m.put("stayFreeChild", en ? "Free" : "Miễn phí");
        m.put("staySoldOut", en ? "Sold out" : "Hết phòng");
        m.put("stayAvailableFmt", en ? "{n} left" : "Còn {n} phòng");
        m.put("stayAdultsWord", en ? "adults" : "người lớn");
        m.put("stayChildrenWord", en ? "children" : "trẻ em");
        m.put("stayRoomsWord", en ? "room(s)" : "phòng");
        m.put("stayNightsWord", en ? "night(s)" : "đêm");
        m.put("stayViewAllPhotos", en ? "View all photos" : "Xem tất cả hình ảnh");
        m.put("stayApplyFailed", en ? "Could not apply promo code." : "Không thể áp dụng mã giảm giá.");
        m.put("stayReviewSuccess", en ? "Thank you for your review!" : "Cảm ơn bạn đã gửi đánh giá!");
        m.put("stayCancelConfirm", en ? "Are you sure you want to cancel this booking?" : "Bạn có chắc chắn muốn hủy đặt phòng này không?");
        m.put("stayCancelSuccess", en ? "Booking cancelled." : "Đã hủy đơn đặt phòng.");

        // Hotels Listing & Hotel Detail Calendar/JS
        m.put("hotelsSearchHotel", en ? "Find hotels" : "Tìm khách sạn");
        m.put("hotelsSearchVilla", en ? "Find villas" : "Tìm villa");
        m.put("hotelsSearchHomestay", en ? "Find homestays" : "Tìm homestay");
        m.put("hotelsSearchResort", en ? "Find resorts" : "Tìm resort");
        m.put("hotelsGuestsFmt", en ? "{guests} guests, {rooms} room(s)" : "{guests} khách, {rooms} phòng");
        m.put("hotelsFoundWord", en ? "found" : "được tìm thấy");
        m.put("hdGuestsFmt", en ? "{guests} guests, {rooms} {unit}" : "{guests} khách, {rooms} {unit}");
        m.put("hdCalPast", en ? "Past" : "Quá khứ");
        m.put("hdCalPastDate", en ? "Past date" : "Ngày qua");
        m.put("hdCalSoldOutPrefix", en ? "Sold out " : "Hết ");
        m.put("hdCalLimited", en ? "Almost full" : "Sắp hết");
        m.put("hdCalAvailable", en ? "Available" : "Còn trống");
        m.put("hdCalTotalPrefix", en ? "Total" : "Tổng");
        m.put("hdCalBookedPrefix", en ? "Booked:" : "Đã đặt:");
        m.put("hdCalAvailPrefix", en ? "Remaining:" : "Còn trống:");
        m.put("hdCheckInPastErr", en ? "Check-in date cannot be in the past!" : "Ngày nhận không được là ngày trong quá khứ!");
        m.put("hdCheckOutOrderErr", en ? "Check-out date must be after check-in date!" : "Ngày trả phải sau ngày nhận!");
        m.put("hdMonths", en
                ? "January,February,March,April,May,June,July,August,September,October,November,December"
                : "Tháng 1,Tháng 2,Tháng 3,Tháng 4,Tháng 5,Tháng 6,Tháng 7,Tháng 8,Tháng 9,Tháng 10,Tháng 11,Tháng 12");
        m.put("hdWeekdays", en ? "Mon,Tue,Wed,Thu,Fri,Sat,Sun" : "T2,T3,T4,T5,T6,T7,CN");
        m.put("homePhHotel", en ? "e.g. Dalat Palace Heritage Hotel" : "Ví dụ: Khách sạn Mường Thanh");
        m.put("homePhVilla", en ? "e.g. Nha Trang Beachfront Villa" : "Ví dụ: Villa ven biển Nha Trang");
        m.put("homePhHomestay", en ? "e.g. Hoi An Ancient Town Homestay" : "Ví dụ: Homestay cổ Hội An");
        m.put("homePhResort", en ? "e.g. Phu Quoc Luxury Resort" : "Ví dụ: Resort cao cấp Phú Quốc");
        m.put("homePhTour", en ? "e.g. Da Lat, Nha Trang, Phu Quoc..." : "VD: Đà Lạt, Nha Trang, Phú Quốc...");
        m.put("homePhTravel", en ? "e.g. Da Lat, Nha Trang, Hoi An..." : "Ví dụ: Đà Lạt, Nha Trang, Hội An...");
        m.put("homeBtnHotel", en ? "FIND HOTELS" : "TÌM KHÁCH SẠN");
        m.put("homeBtnVilla", en ? "FIND VILLAS" : "TÌM VILLA");
        m.put("homeBtnHomestay", en ? "FIND HOMESTAYS" : "TÌM HOMESTAY");
        m.put("homeBtnResort", en ? "FIND RESORTS" : "TÌM RESORT");
        m.put("homeBtnTour", en ? "FIND TOURS" : "TÌM TOUR");
        m.put("homeBtnTravel", en ? "EXPLORE" : "XEM GỢI Ý");
        m.put("homeSearchDefaultBtn", en ? "SEARCH" : "TÌM KIẾM");
        m.put("homeErrDepPast", en ? "Departure date cannot be in the past." : "Ngày khởi hành không được ở trong quá khứ.");
        m.put("homeErrDatesReq", en ? "Please select check-in and check-out dates." : "Vui lòng chọn ngày nhận phòng và ngày trả phòng.");
        m.put("homeErrCiPast", en ? "Check-in date cannot be in the past. Please choose another date." : "Ngày nhận phòng không được là ngày trong quá khứ. Vui lòng chọn lại.");
        m.put("homeErrCoAfterCi", en ? "Check-out date must be after check-in date. Please adjust." : "Ngày trả phòng phải sau ngày nhận phòng. Vui lòng chọn lại.");

        // Voucher / Travel / News JS
        m.put("voucherCopied", en ? "✅ Copied!" : "✅ Đã sao chép!");
        m.put("travelCatGuide", en ? "Travel Guide" : "Cẩm nang du lịch");
        m.put("travelCatAttraction", en ? "Attractions & Landmarks" : "Địa điểm tham quan");
        m.put("travelCatEssential", en ? "Travel Essentials" : "Cần thiết cho du lịch");
        m.put("travelTagGuide", en ? "Guide" : "Cẩm nang");
        m.put("travelTagAttraction", en ? "Attraction" : "Địa điểm");
        m.put("travelTagEssential", en ? "Essentials" : "Cần thiết");
        m.put("travelSourceDefault", en ? "Reference source" : "Nguồn tham khảo");
        m.put("travelViewHotelsAt", en ? "View stays in " : "Xem nơi lưu trú tại ");
        m.put("travelFormRequired", en ? "Please enter title, destination, and source URL." : "Vui lòng điền tiêu đề, điểm đến và URL nguồn.");
        m.put("travelSaving", en ? "Saving..." : "Đang lưu...");
        m.put("travelSaveBtn", en ? "Save article" : "Lưu bài viết");
        m.put("travelGenericErr", en ? "Something went wrong. Please try again." : "Có lỗi xảy ra. Vui lòng thử lại.");
        m.put("travelHideTitle", en ? "Hide article" : "Ẩn bài viết");
        m.put("travelDeleteTitle", en ? "Delete article" : "Xóa bài viết");
        m.put("travelConfirmDelete", en ? "Delete this article?" : "Xóa bài viết này?");

        // Booking Page JS
        m.put("bkPayFullTitle", en ? "Full Payment (100%)" : "Thanh toán toàn bộ");
        m.put("bkPayFullHelper", en ? "You pay the full amount online via VNPAY today." : "Bạn thanh toán toàn bộ qua VNPAY hôm nay.");
        m.put("bkPayDepositTitle", en ? "30% Deposit" : "Cọc thanh toán");
        m.put("bkPayDepositHelperUnit", en ? "You pay 30% upfront via VNPAY to hold your {unit}." : "Bạn trả trước 30% qua VNPAY để giữ {unit}.");
        m.put("bkUnitVilla", en ? "villa" : "căn");
        m.put("bkUnitRoom", en ? "room" : "phòng");
        m.put("bkTotalPayLabel", en ? "Total payable" : "Tổng thanh toán");
        m.put("bkNameEmpty", en ? "⚠ Full name cannot be empty. Please update your profile." : "⚠ Họ tên không được để trống. Vui lòng cập nhật hồ sơ.");
        m.put("bkPhoneEmpty", en ? "⚠ Please enter a phone number before payment." : "⚠ Vui lòng nhập số điện thoại trước khi thanh toán.");
        m.put("bkPhoneInvalid", en ? "⚠ Invalid phone format. Example: 0901234567 or +84901234567" : "⚠ Số điện thoại không đúng định dạng. VD: 0901234567 hoặc +84901234567");
        m.put("bkProcessing", en ? "Processing..." : "Đang xử lý...");
        m.put("bkVoucherNotBookable", en ? "⚠ Current guest/room selection is not eligible yet — voucher cannot be applied." : "⚠ Số khách/phòng hiện tại chưa đủ điều kiện đặt phòng — chưa thể áp dụng voucher.");
        m.put("bkVoucherEmpty", en ? "⚠ Please enter a promo code." : "⚠ Vui lòng nhập mã voucher.");
        m.put("bkVoucherChecking", en ? "⏳ Checking code <strong>{code}</strong>..." : "⏳ Đang kiểm tra mã <strong>{code}</strong>...");
        m.put("bkVoucherValidPrefix", en ? "✅ Voucher applied! " : "✅ Voucher hợp lệ! ");
        m.put("bkVoucherInvalidDefault", en ? "Invalid or ineligible voucher code." : "Mã voucher không hợp lệ.");
        m.put("bkVoucherNetError", en ? "❌ Connection error. Please try again." : "❌ Lỗi kết nối. Vui lòng thử lại.");
        m.put("bkApplyBtn", en ? "Apply" : "Áp dụng");

        // My Bookings Page JS
        m.put("mbDayTourSearching", en ? "Searching day tours matching your stay dates..." : "Đang tìm Tour trong ngày khớp ngày lưu trú...");
        m.put("mbDayTourEmpty", en ? "No day tours match your check-in/check-out dates." : "Chưa có Tour trong ngày phù hợp khoảng ngày nhận/trả phòng này.");
        m.put("mbDayTourErr", en ? "Could not load suggested day tours." : "Không thể tải danh sách Tour gợi ý.");
        m.put("mbDayTourDayDefault", en ? "1 day" : "1 ngày");
        m.put("mbDayTourDatePrefix", en ? " — Date: " : " — Ngày ");
        m.put("mbPerGuest", en ? " / guest" : " / khách");
        m.put("mbBookPaired", en ? "Pair Tour" : "Đặt ghép lịch");
        m.put("mbUnreviewedBannerTitle", en ? "You have {count} completed stay(s) waiting for your review!" : "Bạn có {count} kỳ nghỉ chưa được đánh giá!");
        m.put("mbUnreviewedBannerDesc", en ? "Click <strong style=\"color:#d97706;\">⭐ Review</strong> next to a booking to share your experience." : "Nhấn nút <strong style=\"color:#d97706;\">⭐ Viết đánh giá</strong> bên phải mỗi booking để chia sẻ trải nghiệm.");
        m.put("mbPayFullShort", en ? "100% Full Payment" : "Thanh toán 100%");
        m.put("mbPayDepositShort", en ? "30% Deposit" : "Cọc 30%");
        m.put("mbPayFullIcon", en ? "✅ 100% Full Payment" : "✅ Thanh toán 100%");
        m.put("mbPayDepositIcon", en ? "💰 30% Deposit" : "💰 Cọc trước 30%");
        m.put("mbPartnerChecking", en ? "⚠️ Verifying {unit} hold status" : "⚠️ Đang kiểm tra trạng thái giữ {unit}");
        m.put("mbPartnerHeld", en ? "✅ {unit} reserved" : "✅ Đã giữ {unit}");
        m.put("mbPartnerCancelled", en ? "❌ Unable to host booking" : "❌ Không thể tiếp nhận khách");
        m.put("mbPartnerCompleted", en ? "🏁 Stay completed by partner" : "🏁 Đối tác đã hoàn tất lưu trú");
        m.put("mbStPaid", en ? "✅ Paid" : "✅ Đã thanh toán");
        m.put("mbStPendingAdmin", en ? "⚠ Pending TravelMate payment verification" : "⚠ Cần TravelMate đối soát thanh toán");
        m.put("mbStCheckedIn", en ? "🔑 Checked in" : "🔑 Khách đang lưu trú");
        m.put("mbStNoShow", en ? "❌ Forfeited / No-show" : "❌ Mất cọc / No-show");
        m.put("mbStCancelled", en ? "🚫 Cancelled" : "🚫 Đã hủy");
        m.put("mbStCompleted", en ? "🏁 Completed" : "🏁 Hoàn thành");
        m.put("mbCancelUnpaidTitle", en ? "Cancel Unpaid Booking" : "Hủy đơn chưa thanh toán");
        m.put("mbCancelUnpaidDesc", en ? "Your VNPAY transaction was not completed, so cancelling releases the room/villa immediately." : "Giao dịch VNPAY chưa hoàn tất nên hệ thống sẽ hủy đơn và mở lại phòng/căn để bạn có thể đặt lại khi cần.");
        m.put("mbCancelUnpaidNote", en ? "No refund request is needed because no completed payment was recorded." : "Không phát sinh yêu cầu hoàn tiền vì TravelMate chưa ghi nhận khoản thanh toán thành công.");
        m.put("mbCancelDepositTitle", en ? "Cancel 30% Deposit Booking" : "Hủy đơn đã cọc 30%");
        m.put("mbCancelDepositDesc", en ? "You paid a <strong style=\"color:#d97706;\">{amt}</strong> deposit via VNPAY. Deposits are <strong>non-refundable</strong> on cancellation, and your room/villa will be released." : "Bạn đã cọc <strong style=\"color:#d97706;\">{amt}</strong> qua VNPAY. Nếu xác nhận hủy, tiền cọc <strong>không được hoàn lại</strong> và phòng/căn sẽ được mở lại.");
        m.put("mbCancelDepositNote", en ? "Forfeited deposit: <strong>{amt}</strong>. The remaining 70% balance at check-in will not apply." : "Khoản cọc bị giữ: <strong>{amt}</strong>. Không phát sinh khoản thanh toán 70% tại cơ sở.");
        m.put("mbCancelFullTitle", en ? "Cancel Full-Payment Booking" : "Hủy đơn đã thanh toán 100%");
        m.put("mbCancelFullDesc", en ? "You paid <strong style=\"color:#16a34a;\">{amt}</strong> via VNPAY. After cancellation, status updates to <strong>Refund Pending</strong>." : "Bạn đã thanh toán <strong style=\"color:#16a34a;\">{amt}</strong> qua VNPAY. Sau khi hủy, đơn sẽ chuyển sang <strong>Chờ hoàn tiền</strong>.");
        m.put("mbCancelFullNote", en ? "Estimated refund: <strong>70% = {refund}</strong><br>Cancellation fee: <strong>30% = {fee}</strong>. Expected processing: 3–5 business days." : "Số tiền dự kiến hoàn: <strong>70% = {refund}</strong><br>Phí hủy: <strong>30% = {fee}</strong>. Thời gian xử lý dự kiến 3–5 ngày làm việc.");
        m.put("mbDetailCheckoutBefore", en ? "(check-out before 12:00)" : "(trả {unit} trước 12:00)");
        m.put("mbDetailGuestsFmt", en ? "{adults} adult(s){childPart}{bedPart} — {qty} {unit}" : "{adults} người lớn{childPart}{bedPart} — {qty} {unit}");
        m.put("mbChildCountFmt", en ? ", {n} child(ren)" : ", {n} trẻ em");
        m.put("mbExtraBedCountFmt", en ? ", {n} extra bed(s)" : ", {n} giường phụ");
        m.put("mbPstPendingPay", en ? "⏳ Awaiting VNPay payment" : "⏳ Đang chờ thanh toán VNPAY");
        m.put("mbPstPendingAdmin", en ? "⚠ Pending TravelMate verification" : "⚠ Cần TravelMate đối soát thanh toán");
        m.put("mbPstApproved", en ? "✅ Payment confirmed by VNPay" : "✅ VNPAY đã ghi nhận thanh toán");
        m.put("mbPstRejected", en ? "❌ Payment rejected" : "❌ Thanh toán bị từ chối");
        m.put("mbPstDepositForfeited", en ? "💸 Deposit forfeited (Cancelled/No-show)" : "💸 Cọc bị giữ lại (Hủy/no-show)");
        m.put("mbPstCancelled", en ? "🚫 Payment cancelled" : "🚫 Đã hủy thanh toán");
        m.put("mbPstExpired", en ? "⌛ Payment expired" : "⌛ Quá hạn thanh toán");
        m.put("mbPstFailed", en ? "❌ VNPay payment failed" : "❌ Thanh toán VNPAY thất bại");
        m.put("mbPstRefundPending", en ? "🔄 Refund pending review" : "🔄 Chờ TravelMate xử lý hoàn tiền");
        m.put("mbPstRefunded", en ? "↩ Refund recorded" : "↩ Đã ghi nhận hoàn tiền");
        m.put("mbDetailPolicyFull", en ? "<strong>100% Full-Payment Cancellation Policy:</strong> expected 70% refund, 30% cancellation fee; inventory is released immediately." : "<strong>Chính sách hủy thanh toán 100%:</strong> hoàn dự kiến 70% tổng đơn, giữ 30% phí hủy; phòng/căn được mở lại.");
        m.put("mbDetailPolicyDeposit", en ? "<strong>30% Deposit Cancellation Policy:</strong> cancellation or no-show forfeits the entire deposit; no 70% check-in balance applies." : "<strong>Chính sách hủy cọc 30%:</strong> hủy hoặc không đến sẽ mất toàn bộ cọc; không thu phần 70% tại cơ sở.");

        return m;
    }

    static String replaceKnownCityNames(String text) {
        if (text == null || text.isBlank()) return text;
        String res = text;
        for (Map.Entry<String, String> e : CustomerLocalizationCatalog.CITY_VI_TO_EN.entrySet()) {
            if (!e.getKey().equals(e.getValue()) && res.contains(e.getKey())) {
                res = res.replace(e.getKey(), e.getValue());
            }
        }
        return res;
    }
}
