package com.travelmate.service.pricing;

import com.travelmate.entity.Room;
import com.travelmate.entity.RoomChildAgeRule;
import com.travelmate.entity.enums.PaymentOption;
import com.travelmate.repository.RoomChildAgeRuleRepository;
import com.travelmate.service.CustomerLocalizationService;
import com.travelmate.service.TourLinkService;
import com.travelmate.service.pricing.GuestAgeClassifier.RoomClassificationResult;
import com.travelmate.service.pricing.PricingDtos.ChildAgeBreakdownDto;
import com.travelmate.service.pricing.PricingDtos.PriceLineItemDto;
import com.travelmate.service.pricing.PricingDtos.RoomAllocationInput;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * AccommodationPricingService — Dịch vụ định giá chính thức duy nhất cho lưu trú
 * (đặt phòng lẻ, đặt phòng trực tiếp tại cơ sở và chặng lưu trú trong Tour/Combo).
 */
@Service
public class AccommodationPricingService {

    private static final BigDecimal DEPOSIT_RATE = new BigDecimal("0.30");

    private final GuestAgeClassifier guestAgeClassifier;
    private RoomChildAgeRuleRepository ruleRepository;

    public AccommodationPricingService(GuestAgeClassifier guestAgeClassifier) {
        this.guestAgeClassifier = guestAgeClassifier;
    }

    @Autowired(required = false)
    public void setRuleRepository(RoomChildAgeRuleRepository ruleRepository) {
        this.ruleRepository = ruleRepository;
    }

    public record AccommodationPriceResult(
            boolean bookable,
            String rejectionReason,
            boolean policyNeedsSetup,
            int nights,
            int roomQuantity,
            BigDecimal basePricePerNight,
            BigDecimal comboDiscountPercent,
            BigDecimal effectiveNightlyPrice,
            BigDecimal roomBaseSubtotal,
            int effectiveAdults,
            int freeChildrenCount,
            int chargedChildrenCount,
            int promotedFromChildrenCount,
            int extraAdultCount,
            BigDecimal extraAdultFeeSubtotal,
            BigDecimal childSurchargeSubtotal,
            int extraBedCount,
            BigDecimal extraBedFeeSubtotal,
            BigDecimal contractTotalBeforeDiscount,
            BigDecimal customerSubtotalBeforeDiscount,
            List<ChildAgeBreakdownDto> childBreakdowns,
            List<PriceLineItemDto> lineItems,
            String policySummary,
            int policyVersion,
            String quoteSignature
    ) {
    }

    public List<RoomChildAgeRule> loadRules(Room room) {
        if (room == null) {
            return List.of();
        }
        if (ruleRepository != null && room.getId() != null) {
            List<RoomChildAgeRule> fromDb = ruleRepository.findByRoom_IdOrderByMinAgeInclusiveAscIdAsc(room.getId());
            if (!fromDb.isEmpty()) {
                return fromDb;
            }
        }
        try {
            return room.getChildAgeRules() != null ? room.getChildAgeRules() : List.of();
        } catch (Exception ignored) {
            return List.of();
        }
    }

    public AccommodationPriceResult evaluateStay(Room room,
                                                 LocalDate checkIn,
                                                 LocalDate checkOut,
                                                 int adults,
                                                 int children,
                                                 List<Integer> childrenAges,
                                                 int roomQuantity,
                                                 int extraBedsRequested,
                                                 List<RoomAllocationInput> allocations,
                                                 BigDecimal comboDiscountPercent,
                                                 boolean stayIncludedInTourPrice) {
        if (room == null) {
            throw new IllegalArgumentException("Phòng không tồn tại.");
        }
        long rawNights = (checkIn != null && checkOut != null) ? ChronoUnit.DAYS.between(checkIn, checkOut) : 1L;
        int nights = (int) Math.max(1L, rawNights);
        int qty = Math.max(1, roomQuantity);

        BigDecimal baseNightly = room.getPricePerNight() != null ? room.getPricePerNight() : BigDecimal.ZERO;
        BigDecimal comboPct = comboDiscountPercent != null ? comboDiscountPercent : BigDecimal.ZERO;
        BigDecimal effectiveNightly = comboPct.compareTo(BigDecimal.ZERO) > 0
                ? TourLinkService.applyComboDiscount(baseNightly, comboPct)
                : baseNightly.setScale(0, RoundingMode.HALF_UP);

        List<RoomChildAgeRule> rules = loadRules(room);
        RoomClassificationResult classified = guestAgeClassifier.classifyForRoom(
                room, rules, nights, adults, children, childrenAges,
                qty, extraBedsRequested, allocations, effectiveNightly);

        if (!classified.valid()) {
            return new AccommodationPriceResult(
                    false, classified.errorMessage(), classified.policyNeedsSetup(),
                    nights, qty, baseNightly, comboPct, effectiveNightly, BigDecimal.ZERO,
                    classified.effectiveAdults(), 0, 0, 0, 0,
                    BigDecimal.ZERO, BigDecimal.ZERO, 0, BigDecimal.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO,
                    classified.childBreakdowns(), List.of(),
                    classified.policySummary(), classified.policyVersion(), ""
            );
        }

        BigDecimal roomBase = effectiveNightly
                .multiply(BigDecimal.valueOf(nights))
                .multiply(BigDecimal.valueOf(qty));

        BigDecimal contractTotal = roomBase
                .add(classified.extraAdultFeeSubtotal())
                .add(classified.childSurchargeSubtotal())
                .add(classified.extraBedFeeSubtotal());

        // Nếu lưu trú đã gộp trong giá Tour: không thu lại tiền phòng gốc hay phụ thu trẻ em đã gộp;
        // chỉ tính thêm phụ thu giường phụ phát sinh ngoài gói nếu khách chủ động yêu cầu.
        BigDecimal customerRoomBase = stayIncludedInTourPrice ? BigDecimal.ZERO : roomBase;
        BigDecimal customerExtraAdult = stayIncludedInTourPrice ? BigDecimal.ZERO : classified.extraAdultFeeSubtotal();
        BigDecimal customerChildSurcharge = stayIncludedInTourPrice ? BigDecimal.ZERO : classified.childSurchargeSubtotal();
        BigDecimal customerExtraBed = classified.extraBedFeeSubtotal();
        BigDecimal customerSubtotal = customerRoomBase
                .add(customerExtraAdult)
                .add(customerChildSurcharge)
                .add(customerExtraBed);

        boolean en = CustomerLocalizationService.isEnLocale();
        List<PriceLineItemDto> items = new ArrayList<>();
        items.add(new PriceLineItemDto(
                "ROOM_BASE",
                en
                        ? "Room rate (" + qty + (qty == 1 ? " room" : " rooms") + " × " + nights + (nights == 1 ? " night)" : " nights)")
                        : "Tiền phòng (" + qty + " phòng × " + nights + " đêm)",
                qty * nights,
                effectiveNightly,
                customerRoomBase,
                stayIncludedInTourPrice,
                stayIncludedInTourPrice ? (en ? "Included in Tour price" : "Đã bao gồm trong giá Tour") : null
        ));
        if (classified.extraAdultCount() > 0 && customerExtraAdult.compareTo(BigDecimal.ZERO) > 0) {
            items.add(new PriceLineItemDto(
                    "EXTRA_ADULT",
                    en
                            ? "Extra adult fee (" + classified.extraAdultCount() + " × " + nights + (nights == 1 ? " night)" : " nights)")
                            : "Phụ thu thêm người lớn (" + classified.extraAdultCount() + " người × " + nights + " đêm)",
                    classified.extraAdultCount() * nights,
                    classified.extraAdultFeePerNight(),
                    customerExtraAdult,
                    false,
                    null
            ));
        }
        if (classified.freeChildren() > 0) {
            items.add(new PriceLineItemDto(
                    "CHILD_FREE",
                    en
                            ? "Free children (" + classified.freeChildren() + ")"
                            : "Trẻ em miễn phí (" + classified.freeChildren() + " trẻ)",
                    classified.freeChildren(),
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    true,
                    en ? "Free under room policy" : "Miễn phí theo chính sách phòng"
            ));
        }
        if (classified.chargedChildren() > 0 && customerChildSurcharge.compareTo(BigDecimal.ZERO) > 0) {
            items.add(new PriceLineItemDto(
                    "CHILD_SURCHARGE",
                    en
                            ? "Child surcharge (" + classified.chargedChildren() + " × " + nights + (nights == 1 ? " night)" : " nights)")
                            : "Phụ thu trẻ em (" + classified.chargedChildren() + " trẻ × " + nights + " đêm)",
                    classified.chargedChildren(),
                    customerChildSurcharge.divide(BigDecimal.valueOf(classified.chargedChildren()), 0, RoundingMode.HALF_UP),
                    customerChildSurcharge,
                    false,
                    null
            ));
        }
        if (classified.extraBedCount() > 0) {
            items.add(new PriceLineItemDto(
                    "EXTRA_BED",
                    en
                            ? "Extra bed (" + classified.extraBedCount() + " × " + nights + (nights == 1 ? " night)" : " nights)")
                            : "Giường phụ (" + classified.extraBedCount() + " giường × " + nights + " đêm)",
                    classified.extraBedCount() * nights,
                    classified.extraBedFeePerNight(),
                    customerExtraBed,
                    customerExtraBed.compareTo(BigDecimal.ZERO) == 0,
                    null
            ));
        }

        String sig = computeBookingQuoteSignature(
                room.getId(), checkIn, checkOut, adults, children, childrenAges,
                qty, extraBedsRequested, classified.policyVersion(), customerSubtotal
        );

        return new AccommodationPriceResult(
                true, null, classified.policyNeedsSetup(),
                nights, qty, baseNightly, comboPct, effectiveNightly,
                roomBase,
                classified.effectiveAdults(),
                classified.freeChildren(),
                classified.chargedChildren(),
                classified.promotedFromChildrenCount(),
                classified.extraAdultCount(),
                customerExtraAdult,
                customerChildSurcharge,
                classified.extraBedCount(),
                customerExtraBed,
                contractTotal,
                customerSubtotal,
                classified.childBreakdowns(),
                items,
                classified.policySummary(),
                classified.policyVersion(),
                sig
        );
    }

    public BigDecimal computeDepositAmount(BigDecimal totalBeforeDiscount, BigDecimal finalTotalAmount, PaymentOption option) {
        if (option != PaymentOption.DEPOSIT_30) {
            return finalTotalAmount != null ? finalTotalAmount : BigDecimal.ZERO;
        }
        BigDecimal base = totalBeforeDiscount != null ? totalBeforeDiscount : BigDecimal.ZERO;
        BigDecimal cap = finalTotalAmount != null ? finalTotalAmount : BigDecimal.ZERO;
        return base.multiply(DEPOSIT_RATE).setScale(0, RoundingMode.FLOOR).min(cap);
    }

    public static String computeBookingQuoteSignature(Long roomId,
                                                      LocalDate checkIn,
                                                      LocalDate checkOut,
                                                      int adults,
                                                      int children,
                                                      List<Integer> childrenAges,
                                                      int roomQuantity,
                                                      int extraBeds,
                                                      int policyVersion,
                                                      BigDecimal subtotal) {
        String raw = roomId + "|" + checkIn + "|" + checkOut + "|" + adults + "|" + children + "|"
                + (childrenAges != null ? childrenAges : List.of()) + "|" + roomQuantity + "|"
                + extraBeds + "|v" + policyVersion + "|" + (subtotal != null ? subtotal.toPlainString() : "0");
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 24);
        } catch (Exception ex) {
            return Integer.toHexString(raw.hashCode());
        }
    }
}
