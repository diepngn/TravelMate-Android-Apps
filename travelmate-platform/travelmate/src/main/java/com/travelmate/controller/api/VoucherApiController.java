package com.travelmate.controller.api;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Room;
import com.travelmate.entity.Voucher;
import com.travelmate.entity.enums.DiscountType;
import com.travelmate.entity.enums.PaymentOption;
import com.travelmate.entity.enums.VoucherCostBearer;
import com.travelmate.entity.enums.VoucherScope;
import com.travelmate.service.AccommodationService;
import com.travelmate.service.BookingService;
import com.travelmate.service.CustomerLocalizationService;
import com.travelmate.service.VoucherService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * VoucherApiController — Real-time voucher check and warehouse options for booking page.
 *
 * GET /api/voucher/check?code=SUMMER10&roomId=1&totalAmount=1300000
 * GET /api/voucher/options?roomId=1&totalAmount=1300000
 * GET /api/voucher/check-stack?roomId=1&totalAmount=1300000&partnerCode=...&systemCode=...
 */
@RestController
@RequestMapping("/api/voucher")
public class VoucherApiController {

    private final VoucherService voucherService;
    private final AccommodationService accommodationService;
    private final BookingService bookingService;

    public VoucherApiController(VoucherService voucherService,
                                AccommodationService accommodationService,
                                BookingService bookingService) {
        this.voucherService = voucherService;
        this.accommodationService = accommodationService;
        this.bookingService = bookingService;
    }

    @GetMapping("/check")
    public Map<String, Object> checkVoucher(
            @RequestParam String code,
            @RequestParam Long roomId,
            @RequestParam BigDecimal totalAmount) {

        Map<String, Object> result = new HashMap<>();

        try {
            boolean en = CustomerLocalizationService.isEnLocale();
            if (code == null || code.isBlank()) {
                throw new IllegalArgumentException(en ? "Please enter a promo code." : "Vui lòng nhập mã voucher.");
            }
            Room room = accommodationService.getRoomById(roomId)
                    .orElseThrow(() -> new IllegalArgumentException(en ? "Room not found." : "Phòng không tồn tại!"));

            Voucher voucher = voucherService.validateVoucher(code, totalAmount, room);
            if (voucher == null) {
                throw new IllegalArgumentException(en ? "Invalid promo code." : "Mã voucher không hợp lệ.");
            }
            BigDecimal discount = voucherService.calculateDiscount(voucher, totalAmount);
            bookingService.validatePartnerPayout(
                    PaymentOption.FULL_PAYMENT, room, voucher.getCostBearer(), discount, totalAmount);
            BigDecimal newTotal = totalAmount.subtract(discount).max(BigDecimal.ZERO);

            BigDecimal newFull    = bookingService.calculatePaidAmount(newTotal, PaymentOption.FULL_PAYMENT);
            BigDecimal newDeposit = bookingService.calculatePaidAmount(totalAmount, PaymentOption.DEPOSIT_30)
                    .min(newTotal);
            BigDecimal newRemainingDeposit = newTotal.subtract(newDeposit).max(BigDecimal.ZERO);
            boolean depositLimitAllowed = voucher.getCostBearer() != VoucherCostBearer.PARTNER
                    || bookingService.isPartnerVoucherAllowedForDeposit(discount, totalAmount);
            boolean depositPayoutAllowed = bookingService.isDepositPartnerPayoutNonNegative(
                    room, voucher.getCostBearer(), discount, totalAmount);
            boolean depositAllowed = depositLimitAllowed && depositPayoutAllowed;
            String depositBlockMessage = null;
            if (!depositLimitAllowed) {
                depositBlockMessage = en
                        ? "This voucher exceeds the 10% limit for 30% deposit bookings. Please pick a voucher up to 10% or select Full Payment (100%)."
                        : "Voucher này vượt quá giới hạn áp dụng cho hình thức đặt cọc 30%. Vui lòng chọn voucher có giá trị tối đa 10% tổng đơn hoặc chọn thanh toán 100%.";
            } else if (!depositPayoutAllowed) {
                depositBlockMessage = en
                        ? "The 30% deposit is insufficient to cover commission and this voucher. Please select Full Payment (100%) or a smaller voucher."
                        : "Khoản cọc 30% không đủ để đối soát hoa hồng và voucher này. Vui lòng chọn thanh toán 100% hoặc chọn voucher nhỏ hơn.";
            }

            result.put("valid",          true);
            result.put("discountAmount", discount.longValue());
            result.put("newTotal",       newTotal.longValue());
            result.put("newFull",        newFull.longValue());
            result.put("newDeposit",     newDeposit.longValue());
            result.put("newRemainingDeposit", newRemainingDeposit.longValue());
            result.put("depositAllowed", depositAllowed);
            result.put("depositBlockMessage", depositBlockMessage);
            result.put("voucherCostBearer", voucher.getCostBearer() != null ? voucher.getCostBearer().name() : null);
            result.put("discountDesc",   buildDiscountDesc(voucher, discount));
            result.put("errorMsg",       null);

        } catch (Exception e) {
            result.put("valid",    false);
            result.put("errorMsg", CustomerLocalizationService.translate(e.getMessage()));
        }

        return result;
    }

    @GetMapping("/options")
    public Map<String, Object> voucherOptions(
            @RequestParam Long roomId,
            @RequestParam(defaultValue = "0") BigDecimal totalAmount) {
        boolean en = CustomerLocalizationService.isEnLocale();
        Room room = accommodationService.getRoomById(roomId)
                .orElseThrow(() -> new IllegalArgumentException(en ? "Room not found." : "Phòng không tồn tại!"));
        Accommodation accommodation = room.getAccommodation();
        BigDecimal safeTotal = totalAmount != null ? totalAmount.max(BigDecimal.ZERO) : BigDecimal.ZERO;

        List<Voucher> assignedToRoom = voucherService.getAssignedRoomVouchers(room);
        Set<Long> assignedIds = new LinkedHashSet<>();
        for (Voucher v : assignedToRoom) {
            if (v.getId() != null) {
                assignedIds.add(v.getId());
            }
        }

        List<Map<String, Object>> accommodationOptions = new ArrayList<>();
        for (Voucher v : assignedToRoom) {
            accommodationOptions.add(buildOptionMap(v, room, safeTotal, true, accommodation));
        }
        for (Voucher v : voucherService.getAccommodationPartnerVouchers(accommodation)) {
            if (v.getId() != null && !assignedIds.contains(v.getId())) {
                accommodationOptions.add(buildOptionMap(v, room, safeTotal, false, accommodation));
            }
        }
        accommodationOptions.sort(optionComparator());

        List<Map<String, Object>> systemOptions = new ArrayList<>();
        for (Voucher v : voucherService.getPublicVouchers()) {
            systemOptions.add(buildOptionMap(v, room, safeTotal, true, accommodation));
        }
        systemOptions.sort(optionComparator());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("accommodationId", accommodation != null ? accommodation.getId() : null);
        response.put("accommodationName", accommodation != null ? CustomerLocalizationService.translate(accommodation.getName()) : "");
        response.put("propertyType", accommodation != null && accommodation.getPropertyType() != null
                ? accommodation.getPropertyType().name() : "HOTEL");
        response.put("accommodationVouchers", accommodationOptions);
        response.put("systemVouchers", systemOptions);
        return response;
    }

    @GetMapping("/check-stack")
    public Map<String, Object> checkStackedVouchers(
            @RequestParam Long roomId,
            @RequestParam BigDecimal totalAmount,
            @RequestParam(required = false, defaultValue = "") String partnerCode,
            @RequestParam(required = false, defaultValue = "") String systemCode) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            boolean en = CustomerLocalizationService.isEnLocale();
            Room room = accommodationService.getRoomById(roomId)
                    .orElseThrow(() -> new IllegalArgumentException(en ? "Room not found." : "Phòng không tồn tại!"));
            BigDecimal safeTotal = totalAmount != null ? totalAmount.max(BigDecimal.ZERO) : BigDecimal.ZERO;
            String cleanPartner = partnerCode != null ? partnerCode.trim().toUpperCase() : "";
            String cleanSystem = systemCode != null ? systemCode.trim().toUpperCase() : "";

            if (!cleanPartner.isEmpty() && cleanPartner.equals(cleanSystem)) {
                throw new IllegalArgumentException(en
                        ? "You cannot apply the same promo code twice."
                        : "Không thể áp dụng cùng một mã voucher hai lần.");
            }

            BigDecimal minVnpay = new BigDecimal("5000");
            BigDecimal remainingCap = safeTotal.subtract(minVnpay).max(BigDecimal.ZERO);

            BigDecimal partnerDiscount = BigDecimal.ZERO;
            BigDecimal partnerBearerDiscount = BigDecimal.ZERO;
            String partnerDesc = null;
            if (!cleanPartner.isEmpty()) {
                Voucher pv = voucherService.validateVoucher(cleanPartner, safeTotal, room);
                if (pv.getVoucherScope() == VoucherScope.USER_GLOBAL) {
                    throw new IllegalArgumentException(en
                            ? "Code '" + cleanPartner + "' is a TravelMate system-wide voucher."
                            : "Mã '" + cleanPartner + "' là TravelMate Voucher toàn hệ thống.");
                }
                partnerDiscount = voucherService.calculateDiscount(pv, safeTotal).min(remainingCap);
                remainingCap = remainingCap.subtract(partnerDiscount).max(BigDecimal.ZERO);
                if (pv.getCostBearer() == VoucherCostBearer.PARTNER) {
                    partnerBearerDiscount = partnerDiscount;
                }
                partnerDesc = buildDiscountDesc(pv, partnerDiscount);
            }

            BigDecimal systemDiscount = BigDecimal.ZERO;
            String systemDesc = null;
            if (!cleanSystem.isEmpty()) {
                Voucher sv = voucherService.validateVoucher(cleanSystem, safeTotal, room);
                if (sv.getVoucherScope() != VoucherScope.USER_GLOBAL && !cleanPartner.isEmpty()) {
                    throw new IllegalArgumentException(en
                            ? "You can apply at most one property-specific voucher."
                            : "Chỉ được chọn tối đa 1 voucher của nơi lưu trú.");
                }
                systemDiscount = voucherService.calculateDiscount(sv, safeTotal).min(remainingCap);
                if (sv.getCostBearer() == VoucherCostBearer.PARTNER) {
                    partnerBearerDiscount = partnerBearerDiscount.add(systemDiscount);
                }
                systemDesc = buildDiscountDesc(sv, systemDiscount);
            }

            BigDecimal totalDiscount = partnerDiscount.add(systemDiscount);
            VoucherCostBearer bearer = partnerBearerDiscount.compareTo(BigDecimal.ZERO) > 0
                    ? VoucherCostBearer.PARTNER : VoucherCostBearer.ADMIN;
            bookingService.validateStackedPartnerPayout(
                    PaymentOption.FULL_PAYMENT, room, partnerBearerDiscount, totalDiscount, safeTotal);

            BigDecimal newTotal = safeTotal.subtract(totalDiscount).max(BigDecimal.ZERO);
            BigDecimal newFull = bookingService.calculatePaidAmount(newTotal, PaymentOption.FULL_PAYMENT);
            BigDecimal newDeposit = bookingService.calculatePaidAmount(safeTotal, PaymentOption.DEPOSIT_30)
                    .min(newTotal);
            BigDecimal newRemainingDeposit = newTotal.subtract(newDeposit).max(BigDecimal.ZERO);

            boolean depositLimitAllowed = bearer != VoucherCostBearer.PARTNER
                    || bookingService.isPartnerVoucherAllowedForDeposit(partnerBearerDiscount, safeTotal);
            boolean depositPayoutAllowed = bookingService.isStackedPayoutNonNegative(
                    PaymentOption.DEPOSIT_30, room, partnerBearerDiscount, totalDiscount, safeTotal);
            boolean depositAllowed = depositLimitAllowed && depositPayoutAllowed;
            String depositBlockMessage = null;
            if (!depositLimitAllowed) {
                depositBlockMessage = en
                        ? "This property voucher exceeds the 10% limit for 30% deposit orders. Choose Full Payment (100%) or a smaller voucher."
                        : "Voucher của nơi lưu trú vượt giới hạn 10% cho hình thức đặt cọc 30%. Vui lòng chọn Thanh toán 100% hoặc chọn voucher nhỏ hơn.";
            } else if (!depositPayoutAllowed) {
                depositBlockMessage = en
                        ? "The 30% deposit cannot cover commission and the selected vouchers. Choose Full Payment (100%) or remove a voucher."
                        : "Khoản cọc 30% không đủ để đối soát hoa hồng và voucher đã chọn. Vui lòng chọn Thanh toán 100% hoặc giảm bớt voucher.";
            }

            result.put("valid", true);
            result.put("partnerDiscount", partnerDiscount.longValue());
            result.put("systemDiscount", systemDiscount.longValue());
            result.put("partnerDesc", partnerDesc);
            result.put("systemDesc", systemDesc);
            result.put("discountAmount", totalDiscount.longValue());
            result.put("newTotal", newTotal.longValue());
            result.put("newFull", newFull.longValue());
            result.put("newDeposit", newDeposit.longValue());
            result.put("newRemainingDeposit", newRemainingDeposit.longValue());
            result.put("depositAllowed", depositAllowed);
            result.put("depositBlockMessage", depositBlockMessage);
            result.put("errorMsg", null);
        } catch (Exception e) {
            result.put("valid", false);
            result.put("errorMsg", CustomerLocalizationService.translate(e.getMessage()));
        }
        return result;
    }

    private Comparator<Map<String, Object>> optionComparator() {
        return Comparator
                .comparing((Map<String, Object> m) -> Boolean.TRUE.equals(m.get("eligible")) ? 0 : 1)
                .thenComparing(m -> -((Number) m.getOrDefault("estimatedDiscount", 0L)).longValue())
                .thenComparing(m -> String.valueOf(m.getOrDefault("code", "")));
    }

    private Map<String, Object> buildOptionMap(Voucher v, Room room, BigDecimal totalAmount,
                                               boolean assignedToRoom, Accommodation acc) {
        boolean en = CustomerLocalizationService.isEnLocale();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", v.getId());
        item.put("code", v.getCode());
        item.put("name", CustomerLocalizationService.translate(v.getName()));
        item.put("description", CustomerLocalizationService.translate(v.getDescription()));
        item.put("discountType", v.getDiscountType() != null ? v.getDiscountType().name() : null);
        item.put("discountValue", v.getDiscountValue());
        item.put("maxDiscountAmount", v.getMaxDiscountAmount());
        item.put("minOrderAmount", v.getMinOrderAmount());
        item.put("startDate", v.getStartDate() != null ? v.getStartDate().toString() : null);
        item.put("endDate", v.getEndDate() != null ? v.getEndDate().toString() : null);
        item.put("voucherScope", v.getVoucherScope() != null ? v.getVoucherScope().name() : null);
        item.put("costBearer", v.getCostBearer() != null ? v.getCostBearer().name() : null);
        item.put("imageUrl", v.resolveBannerUrl());

        BigDecimal minOrder = v.getMinOrderAmount() != null ? v.getMinOrderAmount() : BigDecimal.ZERO;
        BigDecimal estimatedDiscount = totalAmount.compareTo(BigDecimal.ZERO) > 0
                ? voucherService.calculateDiscount(v, totalAmount)
                : BigDecimal.ZERO;

        boolean eligible = assignedToRoom && totalAmount.compareTo(minOrder) >= 0;
        String ineligibleReason = null;
        if (!assignedToRoom) {
            String accName = acc != null && acc.getName() != null
                    ? CustomerLocalizationService.translate(acc.getName())
                    : (en ? "this property" : "cơ sở này");
            ineligibleReason = en
                    ? "Only applies to another room category at " + accName
                    : "Chỉ áp dụng cho hạng phòng khác tại " + accName;
        } else if (totalAmount.compareTo(minOrder) < 0) {
            BigDecimal missing = minOrder.subtract(totalAmount).max(BigDecimal.ZERO);
            ineligibleReason = en
                    ? "Min spend " + CustomerLocalizationService.formatVndStatic(minOrder) + " (" + CustomerLocalizationService.formatVndStatic(missing) + " more needed)"
                    : String.format("Đơn tối thiểu %,.0fđ (còn thiếu %,.0fđ)", minOrder, missing);
        } else {
            BigDecimal partnerDisc = v.getCostBearer() == VoucherCostBearer.PARTNER ? estimatedDiscount : BigDecimal.ZERO;
            if (!bookingService.isStackedPayoutNonNegative(
                    PaymentOption.FULL_PAYMENT, room, partnerDisc, estimatedDiscount, totalAmount)) {
                eligible = false;
                ineligibleReason = en
                        ? "Voucher value exceeds settlement threshold for this room"
                        : "Giá trị voucher vượt quá ngưỡng quyết toán cho phòng này";
            }
        }

        boolean depositAllowed = true;
        String depositBlockMessage = null;
        if (eligible && v.getCostBearer() == VoucherCostBearer.PARTNER) {
            boolean limitOk = bookingService.isPartnerVoucherAllowedForDeposit(estimatedDiscount, totalAmount);
            boolean payoutOk = bookingService.isDepositPartnerPayoutNonNegative(
                    room, v.getCostBearer(), estimatedDiscount, totalAmount);
            depositAllowed = limitOk && payoutOk;
            if (!limitOk) {
                depositBlockMessage = en
                        ? "Available on 100% Full Payment (exceeds 10% cap for 30% deposit)"
                        : "Áp dụng khi chọn Thanh toán 100% (vượt mức 10% cho cọc 30%)";
            } else if (!payoutOk) {
                depositBlockMessage = en
                        ? "Available on 100% Full Payment"
                        : "Áp dụng khi chọn Thanh toán 100%";
            }
        }

        item.put("estimatedDiscount", eligible ? estimatedDiscount.longValue() : 0L);
        item.put("eligible", eligible);
        item.put("ineligibleReason", ineligibleReason);
        item.put("depositAllowed", depositAllowed);
        item.put("depositBlockMessage", depositBlockMessage);
        return item;
    }

    private String buildDiscountDesc(Voucher voucher, BigDecimal discount) {
        boolean en = CustomerLocalizationService.isEnLocale();
        String val = voucher.getDiscountType() == DiscountType.PERCENT
                ? String.format("%.0f%%", voucher.getDiscountValue())
                : CustomerLocalizationService.formatVndStatic(voucher.getDiscountValue());
        return en
                ? "Save " + val + " -> -" + CustomerLocalizationService.formatVndStatic(discount)
                : "Giảm " + val + " → tiết kiệm " + String.format("%,.0f₫", discount);
    }
}
