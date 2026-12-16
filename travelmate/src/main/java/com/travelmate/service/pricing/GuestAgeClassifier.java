package com.travelmate.service.pricing;

import com.travelmate.dto.api.TripOrderDtos.PassengerInput;
import com.travelmate.entity.Room;
import com.travelmate.entity.RoomChildAgeRule;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.enums.ChildPricingType;
import com.travelmate.service.pricing.PricingDtos.ChildAgeBreakdownDto;
import com.travelmate.service.pricing.PricingDtos.RoomAllocationInput;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * GuestAgeClassifier — Phân loại chính xác độ tuổi khách cho Tour và cho từng Phòng lưu trú.
 * Một trẻ có thể thuộc nhóm tuổi khác nhau khi đánh giá theo chính sách Tour vs Khách sạn/Resort/Villa.
 */
@Component
public class GuestAgeClassifier {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public record TourClassificationResult(
            int effectiveAdults,
            int effectiveChildren,
            int effectiveInfants,
            int promotedFromChildrenCount,
            int slotsConsumed,
            BigDecimal unitAdultPrice,
            BigDecimal unitChildPrice,
            BigDecimal unitInfantPrice,
            BigDecimal adultSubtotal,
            BigDecimal childSubtotal,
            BigDecimal infantSubtotal,
            BigDecimal tourSubtotal,
            List<ChildAgeBreakdownDto> childBreakdowns,
            String policySummary,
            int policyVersion
    ) {
    }

    public record RoomClassificationResult(
            boolean valid,
            String errorMessage,
            boolean policyNeedsSetup,
            int effectiveAdults,
            int chargedChildren,
            int freeChildren,
            int promotedFromChildrenCount,
            int extraAdultCount,
            int extraBedCount,
            BigDecimal extraAdultFeePerNight,
            BigDecimal extraAdultFeeSubtotal,
            BigDecimal childSurchargeSubtotal,
            BigDecimal extraBedFeePerNight,
            BigDecimal extraBedFeeSubtotal,
            List<ChildAgeBreakdownDto> childBreakdowns,
            String policySummary,
            int policyVersion
    ) {
    }

    public List<Integer> resolveChildAges(int children,
                                          List<Integer> explicitAges,
                                          List<PassengerInput> passengers,
                                          LocalDate serviceDate) {
        if (children <= 0) {
            return List.of();
        }
        if (explicitAges != null && !explicitAges.isEmpty()) {
            return explicitAges;
        }
        if (passengers != null && !passengers.isEmpty() && serviceDate != null) {
            List<Integer> derived = new ArrayList<>();
            for (PassengerInput p : passengers) {
                if (p == null) continue;
                String pt = p.passengerType() != null ? p.passengerType().trim().toUpperCase() : "ADULT";
                if (("CHILD".equals(pt) || "INFANT".equals(pt)) && p.dateOfBirth() != null) {
                    int yrs = Math.max(0, Period.between(p.dateOfBirth(), serviceDate).getYears());
                    derived.add(Math.min(17, yrs));
                }
            }
            if (derived.size() == children) {
                return derived;
            }
        }
        return List.of();
    }

    public TourClassificationResult classifyForTour(Tour tour,
                                                    TourDeparture departure,
                                                    int adults,
                                                    int children,
                                                    List<Integer> childrenAges) {
        PricingPolicyValidator.validatePassengerCounts(adults, children, childrenAges, false);

        BigDecimal effAdult = departure != null ? departure.resolveEffectiveAdultPrice(tour) : zeroIfNull(tour.getBaseAdultPrice());
        BigDecimal effChild = departure != null ? departure.resolveEffectiveChildPrice(tour) : zeroIfNull(tour.getBaseChildPrice());
        BigDecimal effInfant = departure != null ? departure.resolveEffectiveInfantPrice(tour) : effChild;

        int infantMaxAge = tour.getInfantMaxAge() != null ? tour.getInfantMaxAge() : 2;
        int adultMinAge = tour.getAdultMinAge() != null ? tour.getAdultMinAge() : 12;
        boolean infantSlot = Boolean.TRUE.equals(tour.getInfantConsumesSlot());
        boolean childSlot = Boolean.TRUE.equals(tour.getChildConsumesSlot());
        int version = tour.getPolicyVersion() != null ? tour.getPolicyVersion() : 1;

        int effAdults = adults;
        int effChildren = 0;
        int effInfants = 0;
        int promotedCount = 0;
        List<ChildAgeBreakdownDto> breakdowns = new ArrayList<>();

        if (children > 0) {
            if (childrenAges == null || childrenAges.isEmpty()) {
                // Tương thích các caller cũ chưa gửi tuổi trẻ em: không tự coi là miễn phí
                effChildren = children;
                for (int i = 0; i < children; i++) {
                    boolean free = effChild.compareTo(BigDecimal.ZERO) == 0;
                    breakdowns.add(new ChildAgeBreakdownDto(
                            i + 1, -1, "CHILD",
                            free ? ChildPricingType.FREE.name() : ChildPricingType.FIXED_AMOUNT.name(),
                            effChild, 1, effChild, free, false,
                            free ? "Miễn phí vé trẻ em" : "Vé trẻ em tiêu chuẩn"
                    ));
                }
            } else {
                for (int i = 0; i < childrenAges.size(); i++) {
                    int age = childrenAges.get(i);
                    if (age >= adultMinAge) {
                        effAdults++;
                        promotedCount++;
                        breakdowns.add(new ChildAgeBreakdownDto(
                                i + 1, age, "ADULT", ChildPricingType.ADULT_RATE.name(),
                                effAdult, 1, effAdult, false, true,
                                "Trẻ " + age + " tuổi (>= " + adultMinAge + " tuổi) áp dụng giá vé người lớn"
                        ));
                    } else if (Boolean.TRUE.equals(tour.getChildPolicyConfigured()) && age < infantMaxAge) {
                        effInfants++;
                        boolean free = effInfant.compareTo(BigDecimal.ZERO) == 0;
                        breakdowns.add(new ChildAgeBreakdownDto(
                                i + 1, age, "INFANT",
                                free ? ChildPricingType.FREE.name() : ChildPricingType.FIXED_AMOUNT.name(),
                                effInfant, 1, effInfant, free, false,
                                free
                                        ? "Trẻ " + age + " tuổi (< " + infantMaxAge + " tuổi): Miễn phí" + (infantSlot ? " (có suất)" : " (không chiếm suất)")
                                        : "Trẻ " + age + " tuổi (< " + infantMaxAge + " tuổi): Vé trẻ nhỏ"
                        ));
                    } else {
                        effChildren++;
                        boolean free = effChild.compareTo(BigDecimal.ZERO) == 0;
                        String pType = tour.getChildPricingType() != null ? tour.getChildPricingType().name() : ChildPricingType.FIXED_AMOUNT.name();
                        breakdowns.add(new ChildAgeBreakdownDto(
                                i + 1, age, "CHILD",
                                free ? ChildPricingType.FREE.name() : pType,
                                effChild, 1, effChild, free, false,
                                free
                                        ? "Trẻ " + age + " tuổi: Miễn phí"
                                        : "Trẻ " + age + " tuổi: Vé trẻ em"
                        ));
                    }
                }
            }
        }

        BigDecimal adultSub = effAdult.multiply(BigDecimal.valueOf(effAdults));
        BigDecimal childSub = effChild.multiply(BigDecimal.valueOf(effChildren));
        BigDecimal infantSub = effInfant.multiply(BigDecimal.valueOf(effInfants));
        BigDecimal tourSub = adultSub.add(childSub).add(infantSub);

        int slots = effAdults
                + (childSlot ? effChildren : 0)
                + (infantSlot ? effInfants : 0);

        String summary = PricingDtos.buildTourPolicySummary(tour, effAdult, effChild, effInfant);

        return new TourClassificationResult(
                effAdults, effChildren, effInfants, promotedCount, slots,
                effAdult, effChild, effInfant,
                adultSub, childSub, infantSub, tourSub,
                breakdowns, summary, version
        );
    }

    public RoomClassificationResult classifyForRoom(Room room,
                                                    List<RoomChildAgeRule> rawRules,
                                                    long nights,
                                                    int adults,
                                                    int children,
                                                    List<Integer> childrenAges,
                                                    int roomQuantity,
                                                    int extraBedsRequested,
                                                    List<RoomAllocationInput> allocations,
                                                    BigDecimal effectiveNightlyPrice) {
        PricingPolicyValidator.validatePassengerCounts(adults, children, childrenAges, false);
        long safeNights = Math.max(1L, nights);
        int qty = Math.max(1, roomQuantity);
        int extraBeds = Math.max(0, extraBedsRequested);

        List<RoomChildAgeRule> rules = rawRules != null
                ? rawRules.stream().sorted(Comparator.comparing(RoomChildAgeRule::getMinAgeInclusive)).toList()
                : List.of();
        int policyVersion = room.getChildPolicyVersion() != null ? room.getChildPolicyVersion() : 1;
        String policySummary = PricingDtos.buildRoomPolicySummary(room, rules);

        // Nếu phòng cũ chưa cấu hình chính sách trẻ em -> giữ nguyên tương thích công thức cũ & đánh dấu cần cấu hình
        if (!Boolean.TRUE.equals(room.getChildPolicyConfigured())) {
            int maxTotal = room.resolveMaxOccupancy() * qty;
            if (extraBeds > 0) {
                return failRoom("Phòng này chưa bật hỗ trợ giường phụ.", true, policySummary, policyVersion);
            }
            if ((adults + children) > maxTotal) {
                return failRoom(
                        "Số khách vượt quá sức chứa tối đa (" + maxTotal + " khách cho " + qty + " phòng).",
                        true, policySummary, policyVersion);
            }
            List<ChildAgeBreakdownDto> legacyBreakdowns = new ArrayList<>();
            if (children > 0) {
                for (int i = 0; i < children; i++) {
                    int age = (childrenAges != null && i < childrenAges.size()) ? childrenAges.get(i) : -1;
                    legacyBreakdowns.add(new ChildAgeBreakdownDto(
                            i + 1, age, "CHILD", "UNCONFIGURED",
                            BigDecimal.ZERO, (int) safeNights, BigDecimal.ZERO, false, false,
                            "Phòng chưa thiết lập phụ thu trẻ em riêng (áp dụng giá phòng cơ bản)."
                    ));
                }
            }
            return new RoomClassificationResult(
                    true, null, true,
                    adults, children, 0, 0,
                    0, 0,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    legacyBreakdowns, policySummary, policyVersion
            );
        }

        if (extraBeds > 0) {
            if (!Boolean.TRUE.equals(room.getExtraBedAvailable())) {
                return failRoom("Loại phòng '" + room.getRoomName() + "' không hỗ trợ thêm giường phụ.", false, policySummary, policyVersion);
            }
            if (extraBeds > qty) {
                return failRoom("Mỗi phòng chỉ hỗ trợ tối đa 1 giường phụ (" + qty + " giường cho " + qty + " phòng).", false, policySummary, policyVersion);
            }
        }

        if (room.getChildPolicyMode() == ChildPricingType.NOT_ALLOWED && children > 0) {
            return failRoom("Loại phòng '" + room.getRoomName() + "' không tiếp nhận trẻ em.", false, policySummary, policyVersion);
        }

        // Xây dựng phân bổ khách theo từng phòng (ưu tiên explicit allocations nếu client truyền đúng tổng)
        List<RoomBucket> buckets = buildRoomBuckets(room, qty, adults, children, childrenAges, extraBeds, allocations);
        if (buckets == null) {
            return failRoom("Phân bổ số khách từng phòng không khớp tổng số người lớn, trẻ em hoặc giường phụ đã chọn.", false, policySummary, policyVersion);
        }

        int adultThreshold = room.resolveAdultAgeThreshold();
        int includedAdultsPerRoom = room.resolveIncludedAdults();
        int includedChildrenPerRoom = room.resolveIncludedChildren();
        int maxAdultsPerRoom = room.resolveMaxAdults();
        int maxChildrenPerRoom = room.resolveMaxChildren();
        int maxOccPerRoom = room.resolveMaxOccupancy();
        int maxFreePerRoom = room.resolveMaxFreeChildren();
        BigDecimal extraAdultFeePerNight = zeroIfNull(room.getExtraAdultFee());
        BigDecimal extraBedFeePerNight = Boolean.TRUE.equals(room.getExtraBedAvailable()) ? zeroIfNull(room.getExtraBedFee()) : BigDecimal.ZERO;

        int totalEffAdults = 0;
        int totalExtraAdults = 0;
        int totalChargedChildren = 0;
        int totalFreeChildren = 0;
        int totalPromoted = 0;
        BigDecimal childSurchargeSubtotal = BigDecimal.ZERO;
        List<ChildAgeBreakdownDto> breakdowns = new ArrayList<>();
        int globalChildIdx = 0;

        for (RoomBucket bucket : buckets) {
            int roomAdults = bucket.adults;
            int roomFreeQuotaLeft = maxFreePerRoom + includedChildrenPerRoom;
            int roomChildrenInOccupancy = 0;
            int roomPromotedFromChild = 0;
            int roomFreeSharedBedUsed = 0;

            for (int age : bucket.ages) {
                globalChildIdx++;
                if (age >= adultThreshold) {
                    roomAdults++;
                    roomPromotedFromChild++;
                    totalPromoted++;
                    // Sẽ tính phụ thu người lớn sau khi biết tổng adults của phòng này
                    breakdowns.add(new ChildAgeBreakdownDto(
                            globalChildIdx, age, "ADULT", ChildPricingType.ADULT_RATE.name(),
                            BigDecimal.ZERO, (int) safeNights, BigDecimal.ZERO, false, true,
                            "Trẻ " + age + " tuổi (>= " + adultThreshold + " tuổi) tính theo chính sách người lớn"
                    ));
                    continue;
                }

                ResolvedChildRule rule = resolveRoomRuleForAge(room, rules, age);
                if (rule.pricingType == ChildPricingType.NOT_ALLOWED) {
                    return failRoom(
                            "Loại phòng '" + room.getRoomName() + "' không tiếp nhận trẻ em " + age + " tuổi.",
                            false, policySummary, policyVersion);
                }
                if (rule.pricingType == ChildPricingType.ADULT_RATE) {
                    roomAdults++;
                    roomPromotedFromChild++;
                    totalPromoted++;
                    breakdowns.add(new ChildAgeBreakdownDto(
                            globalChildIdx, age, "ADULT", ChildPricingType.ADULT_RATE.name(),
                            BigDecimal.ZERO, (int) safeNights, BigDecimal.ZERO, false, true,
                            "Trẻ " + age + " tuổi áp dụng chính sách người lớn"
                    ));
                    continue;
                }

                roomChildrenInOccupancy++;
                if (rule.pricingType == ChildPricingType.FREE) {
                    if (roomFreeQuotaLeft > 0) {
                        roomFreeQuotaLeft--;
                        roomFreeSharedBedUsed++;
                        totalFreeChildren++;
                        breakdowns.add(new ChildAgeBreakdownDto(
                                globalChildIdx, age, "FREE_CHILD", ChildPricingType.FREE.name(),
                                BigDecimal.ZERO, (int) safeNights, BigDecimal.ZERO, true, false,
                                "Trẻ " + age + " tuổi: Miễn phí"
                        ));
                    } else {
                        // Vượt hạn mức số trẻ miễn phí của phòng -> fallback phụ thu nếu có cấu hình, ngược lại từ chối hoặc yêu cầu thêm phòng/giường phụ
                        BigDecimal overflowFee = computeOverflowChildNightlyFee(room, effectiveNightlyPrice);
                        if (overflowFee != null && overflowFee.compareTo(BigDecimal.ZERO) > 0) {
                            BigDecimal sub = overflowFee.multiply(BigDecimal.valueOf(safeNights));
                            childSurchargeSubtotal = childSurchargeSubtotal.add(sub);
                            totalChargedChildren++;
                            breakdowns.add(new ChildAgeBreakdownDto(
                                    globalChildIdx, age, "EXTRA_CHILD", ChildPricingType.FIXED_AMOUNT.name(),
                                    overflowFee, (int) safeNights, sub, false, false,
                                    "Trẻ " + age + " tuổi (vượt số trẻ miễn phí): phụ thu " + PricingDtos.fmtVnd(overflowFee) + "/đêm"
                            ));
                        } else if (bucket.extraBeds > 0 && Boolean.TRUE.equals(room.getExtraBedAvailable())) {
                            // Trẻ thứ > maxFree được bố trí trên giường phụ đã chọn (không thu trùng 2 lần)
                            totalChargedChildren++;
                            breakdowns.add(new ChildAgeBreakdownDto(
                                    globalChildIdx, age, "EXTRA_BED_CHILD", "EXTRA_BED",
                                    BigDecimal.ZERO, (int) safeNights, BigDecimal.ZERO, false, false,
                                    "Trẻ " + age + " tuổi sử dụng giường phụ đã chọn"
                            ));
                        } else {
                            return failRoom(
                                    "Phòng '" + room.getRoomName() + "' chỉ miễn phí tối đa " + maxFreePerRoom
                                            + " trẻ em/phòng. Vui lòng thêm phòng hoặc chọn giường phụ.",
                                    false, policySummary, policyVersion);
                        }
                    }
                } else {
                    BigDecimal unit = computeRuleUnitAmount(rule, effectiveNightlyPrice);
                    int units = "PER_STAY".equalsIgnoreCase(rule.chargeUnit) ? 1 : (int) safeNights;
                    BigDecimal sub = unit.multiply(BigDecimal.valueOf(units));
                    childSurchargeSubtotal = childSurchargeSubtotal.add(sub);
                    totalChargedChildren++;
                    String unitSuffix = "PER_STAY".equalsIgnoreCase(rule.chargeUnit) ? "/lượt" : "/đêm";
                    breakdowns.add(new ChildAgeBreakdownDto(
                            globalChildIdx, age, "CHARGED_CHILD", rule.pricingType.name(),
                            unit, units, sub, sub.compareTo(BigDecimal.ZERO) == 0, false,
                            "Trẻ " + age + " tuổi: phụ thu " + PricingDtos.fmtVnd(unit) + unitSuffix
                    ));
                }
            }

            if (roomAdults > maxAdultsPerRoom) {
                return failRoom(
                        "Số người lớn (kể cả trẻ tính giá người lớn) vượt giới hạn tối đa "
                                + maxAdultsPerRoom + " người lớn/phòng cho phòng '" + room.getRoomName() + "'.",
                        false, policySummary, policyVersion);
            }
            if (roomChildrenInOccupancy > maxChildrenPerRoom) {
                return failRoom(
                        "Số trẻ em vượt giới hạn tối đa " + maxChildrenPerRoom + " trẻ em/phòng cho phòng '" + room.getRoomName() + "'.",
                        false, policySummary, policyVersion);
            }
            int roomTotalPeople = roomAdults + roomChildrenInOccupancy;
            int roomCapacityWithBeds = maxOccPerRoom + bucket.extraBeds;
            if (roomTotalPeople > roomCapacityWithBeds) {
                return failRoom(
                        "Tổng số khách (" + roomTotalPeople + " người) vượt sức chứa tối đa "
                                + roomCapacityWithBeds + " khách/phòng"
                                + (bucket.extraBeds > 0 ? " (đã gồm giường phụ)." : "."),
                        false, policySummary, policyVersion);
            }

            int extraAdultsInRoom = Math.max(0, roomAdults - includedAdultsPerRoom);
            totalEffAdults += roomAdults;
            totalExtraAdults += extraAdultsInRoom;

            // Gán minh họa phụ thu cho những trẻ được tính như người lớn gây vượt includedAdults
            if (extraAdultsInRoom > 0 && roomPromotedFromChild > 0) {
                int remainingExtraCredit = Math.min(extraAdultsInRoom, roomPromotedFromChild);
                for (int idx = breakdowns.size() - 1; idx >= 0 && remainingExtraCredit > 0; idx--) {
                    ChildAgeBreakdownDto item = breakdowns.get(idx);
                    if (item.promotedToAdult() && item.unitAmount().compareTo(BigDecimal.ZERO) == 0) {
                        BigDecimal adultExtraSub = extraAdultFeePerNight.multiply(BigDecimal.valueOf(safeNights));
                        breakdowns.set(idx, new ChildAgeBreakdownDto(
                                item.childIndex(), item.age(), item.ageGroup(), item.pricingType(),
                                extraAdultFeePerNight, (int) safeNights, adultExtraSub,
                                adultExtraSub.compareTo(BigDecimal.ZERO) == 0, true,
                                extraAdultFeePerNight.compareTo(BigDecimal.ZERO) > 0
                                        ? "Trẻ " + item.age() + " tuổi tính như người lớn: phụ thu thêm người lớn " + PricingDtos.fmtVnd(extraAdultFeePerNight) + "/đêm"
                                        : "Trẻ " + item.age() + " tuổi tính theo tiêu chuẩn người lớn"
                        ));
                        remainingExtraCredit--;
                    }
                }
            }
        }

        BigDecimal extraAdultSub = extraAdultFeePerNight
                .multiply(BigDecimal.valueOf(totalExtraAdults))
                .multiply(BigDecimal.valueOf(safeNights));
        BigDecimal extraBedSub = extraBedFeePerNight
                .multiply(BigDecimal.valueOf(extraBeds))
                .multiply(BigDecimal.valueOf(safeNights));

        return new RoomClassificationResult(
                true, null, false,
                totalEffAdults, totalChargedChildren, totalFreeChildren, totalPromoted,
                totalExtraAdults, extraBeds,
                extraAdultFeePerNight, extraAdultSub,
                childSurchargeSubtotal,
                extraBedFeePerNight, extraBedSub,
                breakdowns, policySummary, policyVersion
        );
    }

    private ResolvedChildRule resolveRoomRuleForAge(Room room, List<RoomChildAgeRule> rules, int age) {
        if (rules != null && !rules.isEmpty()) {
            for (RoomChildAgeRule r : rules) {
                boolean geMin = r.getMinAgeInclusive() == null || age >= r.getMinAgeInclusive();
                boolean ltMax = r.getMaxAgeExclusive() == null || age < r.getMaxAgeExclusive();
                if (geMin && ltMax) {
                    return new ResolvedChildRule(
                            r.getPricingType(),
                            zeroIfNull(r.getFeeValue()),
                            r.getChargeUnit() != null ? r.getChargeUnit() : "PER_NIGHT"
                    );
                }
            }
        }
        // Fallback từ các trường cấu hình gọn trên Room
        if (room.getFreeChildMaxAge() != null && age < room.getFreeChildMaxAge()) {
            return new ResolvedChildRule(ChildPricingType.FREE, BigDecimal.ZERO, "PER_NIGHT");
        }
        if (room.getChildPolicyMode() != null) {
            return new ResolvedChildRule(room.getChildPolicyMode(), zeroIfNull(room.getChildFeeValue()), "PER_NIGHT");
        }
        return new ResolvedChildRule(ChildPricingType.ADULT_RATE, BigDecimal.ZERO, "PER_NIGHT");
    }

    private BigDecimal computeOverflowChildNightlyFee(Room room, BigDecimal effectiveNightlyPrice) {
        if (room.getChildFeeValue() != null && room.getChildFeeValue().compareTo(BigDecimal.ZERO) > 0) {
            if (room.getChildPolicyMode() == ChildPricingType.PERCENTAGE) {
                return zeroIfNull(effectiveNightlyPrice)
                        .multiply(room.getChildFeeValue())
                        .divide(HUNDRED, 0, RoundingMode.HALF_UP);
            }
            return room.getChildFeeValue().setScale(0, RoundingMode.HALF_UP);
        }
        return null;
    }

    private BigDecimal computeRuleUnitAmount(ResolvedChildRule rule, BigDecimal effectiveNightlyPrice) {
        if (rule.pricingType == ChildPricingType.PERCENTAGE) {
            return zeroIfNull(effectiveNightlyPrice)
                    .multiply(rule.feeValue)
                    .divide(HUNDRED, 0, RoundingMode.HALF_UP);
        }
        return rule.feeValue.setScale(0, RoundingMode.HALF_UP);
    }

    private List<RoomBucket> buildRoomBuckets(Room room,
                                              int roomQty,
                                              int adults,
                                              int children,
                                              List<Integer> childrenAges,
                                              int extraBeds,
                                              List<RoomAllocationInput> allocations) {
        if (allocations != null && !allocations.isEmpty()) {
            if (allocations.size() != roomQty) {
                return null;
            }
            int sumAdults = 0;
            int sumChildren = 0;
            int sumBeds = 0;
            List<Integer> collectedAges = new ArrayList<>();
            List<RoomBucket> result = new ArrayList<>();
            for (RoomAllocationInput alloc : allocations) {
                if (alloc.adults() < 0 || alloc.children() < 0 || alloc.extraBeds() < 0) {
                    return null;
                }
                List<Integer> ages = alloc.childrenAges() != null ? alloc.childrenAges() : List.of();
                if (alloc.children() > 0 && ages.size() != alloc.children()) {
                    return null;
                }
                sumAdults += alloc.adults();
                sumChildren += alloc.children();
                sumBeds += alloc.extraBeds();
                collectedAges.addAll(ages);
                result.add(new RoomBucket(alloc.adults(), new ArrayList<>(ages), alloc.extraBeds()));
            }
            if (sumAdults != adults || sumChildren != children || sumBeds != extraBeds) {
                return null;
            }
            return result;
        }

        // Phân bổ tự động cân đối qua `roomQty` phòng
        List<RoomBucket> buckets = new ArrayList<>();
        for (int i = 0; i < roomQty; i++) {
            buckets.add(new RoomBucket(0, new ArrayList<>(), 0));
        }
        for (int a = 0; a < adults; a++) {
            buckets.get(a % roomQty).adults++;
        }
        for (int b = 0; b < extraBeds; b++) {
            buckets.get(b % roomQty).extraBeds++;
        }
        // Sắp xếp tuổi nhỏ trước để ưu tiên phân vào các phòng còn suất miễn phí đồng đều
        List<Integer> effectiveAges = new ArrayList<>();
        if (children > 0) {
            if (childrenAges != null && childrenAges.size() == children) {
                effectiveAges.addAll(childrenAges);
            } else {
                // Nếu caller cũ không truyền tuổi chi tiết cho phòng đã cấu hình -> đặt ở tuổi tính phí trung bình (không tự miễn phí!)
                int safePaidAge = room.getFreeChildMaxAge() != null
                        ? Math.min(room.resolveAdultAgeThreshold() - 1, room.getFreeChildMaxAge())
                        : Math.max(6, room.resolveAdultAgeThreshold() - 1);
                for (int c = 0; c < children; c++) {
                    effectiveAges.add(Math.max(0, safePaidAge));
                }
            }
        }
        int idx = 0;
        int maxOcc = room.resolveMaxOccupancy();
        for (int age : effectiveAges) {
            // Tìm phòng còn chỗ trống nhiều nhất trước
            RoomBucket target = buckets.stream()
                    .min(Comparator.comparingInt((RoomBucket b) -> b.adults + b.ages.size() - b.extraBeds))
                    .orElse(buckets.get(idx % roomQty));
            if (target.adults + target.ages.size() > maxOcc + target.extraBeds) {
                target = buckets.get(idx % roomQty);
            }
            target.ages.add(age);
            idx++;
        }
        return buckets;
    }

    private RoomClassificationResult failRoom(String msg, boolean needsSetup, String summary, int version) {
        return new RoomClassificationResult(
                false, msg, needsSetup,
                0, 0, 0, 0, 0, 0,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                List.of(), summary, version
        );
    }

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private record ResolvedChildRule(ChildPricingType pricingType, BigDecimal feeValue, String chargeUnit) {
    }

    private static final class RoomBucket {
        int adults;
        final List<Integer> ages;
        int extraBeds;

        RoomBucket(int adults, List<Integer> ages, int extraBeds) {
            this.adults = adults;
            this.ages = ages;
            this.extraBeds = extraBeds;
        }
    }
}
