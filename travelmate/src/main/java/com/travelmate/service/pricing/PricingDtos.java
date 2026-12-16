package com.travelmate.service.pricing;

import com.travelmate.entity.Room;
import com.travelmate.entity.RoomChildAgeRule;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.enums.ChildPricingType;
import jakarta.validation.constraints.Min;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

/**
 * PricingDtos — Các bản ghi dữ liệu thống nhất phục vụ báo giá, snapshot và hiển thị chính sách trẻ em
 * trên cả Backend, Customer App, Customer Web, Partner App và Admin Web.
 */
public final class PricingDtos {

    private static final Locale VI = Locale.forLanguageTag("vi-VN");

    private PricingDtos() {
    }

    public record RoomChildAgeRuleDto(
            Long id,
            Integer minAgeInclusive,
            Integer maxAgeExclusive,
            String pricingType,
            BigDecimal feeValue,
            String chargeUnit,
            String beddingCondition,
            boolean countsTowardFreeQuota
    ) {
        public static RoomChildAgeRuleDto from(RoomChildAgeRule r) {
            return new RoomChildAgeRuleDto(
                    r.getId(),
                    r.getMinAgeInclusive(),
                    r.getMaxAgeExclusive(),
                    r.getPricingType() != null ? r.getPricingType().name() : ChildPricingType.FREE.name(),
                    r.getFeeValue() != null ? r.getFeeValue() : BigDecimal.ZERO,
                    r.getChargeUnit() != null ? r.getChargeUnit() : "PER_NIGHT",
                    r.getBeddingCondition() != null ? r.getBeddingCondition() : "ANY",
                    Boolean.TRUE.equals(r.getCountsTowardFreeQuota())
            );
        }
    }

    public record RoomAllocationInput(
            Integer roomIndex,
            @Min(1) int adults,
            @Min(0) int children,
            List<Integer> childrenAges,
            @Min(0) int extraBeds
    ) {
    }

    public record PriceLineItemDto(
            String code,
            String label,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal amount,
            boolean free,
            String note
    ) {
    }

    public record ChildAgeBreakdownDto(
            int childIndex,
            int age,
            String ageGroup,
            String pricingType,
            BigDecimal unitAmount,
            int units,
            BigDecimal subtotal,
            boolean free,
            boolean promotedToAdult,
            String explanation
    ) {
    }

    public record RoomChildPolicyDto(
            Integer includedAdults,
            Integer includedChildren,
            Integer maxAdults,
            Integer maxChildren,
            Integer maxOccupancy,
            BigDecimal extraAdultFee,
            Integer maxFreeChildren,
            Integer freeChildMaxAge,
            Integer adultAgeThreshold,
            String childPolicyMode,
            BigDecimal childFeeValue,
            boolean extraBedAvailable,
            BigDecimal extraBedFee,
            boolean childPolicyConfigured,
            boolean policyNeedsSetup,
            Integer childPolicyVersion,
            String policySummary,
            List<RoomChildAgeRuleDto> ageRules
    ) {
        public static RoomChildPolicyDto from(Room room, List<RoomChildAgeRule> rules) {
            if (room == null) {
                return null;
            }
            boolean configured = Boolean.TRUE.equals(room.getChildPolicyConfigured());
            List<RoomChildAgeRuleDto> ruleDtos = rules != null
                    ? rules.stream().map(RoomChildAgeRuleDto::from).toList()
                    : List.of();
            String summary = buildRoomPolicySummary(room, rules);
            return new RoomChildPolicyDto(
                    room.resolveIncludedAdults(),
                    room.resolveIncludedChildren(),
                    room.resolveMaxAdults(),
                    room.resolveMaxChildren(),
                    room.resolveMaxOccupancy(),
                    room.getExtraAdultFee() != null ? room.getExtraAdultFee() : BigDecimal.ZERO,
                    room.resolveMaxFreeChildren(),
                    room.getFreeChildMaxAge(),
                    room.resolveAdultAgeThreshold(),
                    room.getChildPolicyMode() != null ? room.getChildPolicyMode().name() : null,
                    room.getChildFeeValue() != null ? room.getChildFeeValue() : BigDecimal.ZERO,
                    Boolean.TRUE.equals(room.getExtraBedAvailable()),
                    room.getExtraBedFee() != null ? room.getExtraBedFee() : BigDecimal.ZERO,
                    configured,
                    !configured,
                    room.getChildPolicyVersion() != null ? room.getChildPolicyVersion() : 1,
                    summary,
                    ruleDtos
            );
        }
    }

    public record TourChildPolicyDto(
            BigDecimal baseAdultPrice,
            BigDecimal baseChildPrice,
            BigDecimal baseInfantPrice,
            String childPricingType,
            BigDecimal childPricePercentage,
            BigDecimal infantPricePercentage,
            Integer infantMaxAge,
            Integer childMinAge,
            Integer adultMinAge,
            boolean infantConsumesSlot,
            boolean childConsumesSlot,
            boolean childPolicyConfigured,
            boolean policyNeedsSetup,
            Integer policyVersion,
            String policySummary
    ) {
        public static TourChildPolicyDto from(Tour tour, TourDeparture dep) {
            if (tour == null) {
                return null;
            }
            BigDecimal effAdult = dep != null ? dep.resolveEffectiveAdultPrice(tour) : tour.getBaseAdultPrice();
            BigDecimal effChild = dep != null ? dep.resolveEffectiveChildPrice(tour) : tour.getBaseChildPrice();
            BigDecimal effInfant = dep != null ? dep.resolveEffectiveInfantPrice(tour) : tour.getBaseInfantPrice();
            boolean configured = Boolean.TRUE.equals(tour.getChildPolicyConfigured());
            int infantMax = tour.getInfantMaxAge() != null ? tour.getInfantMaxAge() : 2;
            int childMin = tour.getChildMinAge() != null ? tour.getChildMinAge() : infantMax;
            int adultMin = tour.getAdultMinAge() != null ? tour.getAdultMinAge() : 12;
            String summary = buildTourPolicySummary(tour, effAdult, effChild, effInfant);
            return new TourChildPolicyDto(
                    effAdult,
                    effChild,
                    effInfant,
                    tour.getChildPricingType() != null ? tour.getChildPricingType().name() : ChildPricingType.FIXED_AMOUNT.name(),
                    tour.getChildPricePercentage(),
                    tour.getInfantPricePercentage(),
                    infantMax,
                    childMin,
                    adultMin,
                    Boolean.TRUE.equals(tour.getInfantConsumesSlot()),
                    Boolean.TRUE.equals(tour.getChildConsumesSlot()),
                    configured,
                    !configured,
                    tour.getPolicyVersion() != null ? tour.getPolicyVersion() : 1,
                    summary
            );
        }
    }

    public static String buildRoomPolicySummary(Room room, List<RoomChildAgeRule> rules) {
        if (room == null) {
            return "";
        }
        if (!Boolean.TRUE.equals(room.getChildPolicyConfigured())) {
            return "Phòng chưa cấu hình chính sách trẻ em riêng (tối đa " + room.resolveMaxOccupancy() + " khách/phòng).";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Giá phòng gồm ")
          .append(room.resolveIncludedAdults()).append(" người lớn");
        if (room.resolveIncludedChildren() > 0) {
            sb.append(" + ").append(room.resolveIncludedChildren()).append(" trẻ em");
        }
        sb.append(" (tối đa ").append(room.resolveMaxOccupancy()).append(" khách/phòng). ");

        if (room.getChildPolicyMode() == ChildPricingType.NOT_ALLOWED) {
            sb.append("Phòng không tiếp nhận trẻ em dưới ")
              .append(room.resolveAdultAgeThreshold()).append(" tuổi.");
            return sb.toString();
        }
        if (rules != null && !rules.isEmpty()) {
            List<String> parts = rules.stream().map(r -> formatRuleLabel(r, room)).toList();
            sb.append(String.join("; ", parts)).append(". ");
        } else if (room.getFreeChildMaxAge() != null && room.resolveMaxFreeChildren() > 0) {
            sb.append("Dưới ").append(room.getFreeChildMaxAge())
              .append(" tuổi miễn phí (tối đa ").append(room.resolveMaxFreeChildren()).append(" trẻ/phòng). ");
        }
        sb.append("Từ ").append(room.resolveAdultAgeThreshold()).append(" tuổi tính như người lớn.");
        if (room.getExtraAdultFee() != null && room.getExtraAdultFee().compareTo(BigDecimal.ZERO) > 0) {
            sb.append(" Phụ thu thêm người lớn: ").append(fmtVnd(room.getExtraAdultFee())).append("/đêm.");
        }
        if (Boolean.TRUE.equals(room.getExtraBedAvailable())) {
            sb.append(" Giường phụ: ").append(fmtVnd(room.getExtraBedFee())).append("/đêm.");
        }
        return sb.toString().trim();
    }

    private static String formatRuleLabel(RoomChildAgeRule r, Room room) {
        String range = r.getMaxAgeExclusive() != null
                ? "Từ " + r.getMinAgeInclusive() + "–" + (r.getMaxAgeExclusive() - 1) + " tuổi: "
                : "Từ " + r.getMinAgeInclusive() + " tuổi: ";
        return switch (r.getPricingType()) {
            case FREE -> range + "Miễn phí" + (room.resolveMaxFreeChildren() > 0 ? " (tối đa " + room.resolveMaxFreeChildren() + " trẻ)" : "");
            case FIXED_AMOUNT -> range + "+" + fmtVnd(r.getFeeValue()) + ("PER_STAY".equalsIgnoreCase(r.getChargeUnit()) ? "/lượt" : "/đêm");
            case PERCENTAGE -> range + "+" + stripZero(r.getFeeValue()) + "% giá phòng/đêm";
            case ADULT_RATE -> range + "tính như người lớn";
            case NOT_ALLOWED -> range + "không tiếp nhận";
        };
    }

    public static String buildTourPolicySummary(Tour tour, BigDecimal adultPrice, BigDecimal childPrice, BigDecimal infantPrice) {
        int infantMax = tour.getInfantMaxAge() != null ? tour.getInfantMaxAge() : 2;
        int childMin = tour.getChildMinAge() != null ? tour.getChildMinAge() : infantMax;
        int adultMin = tour.getAdultMinAge() != null ? tour.getAdultMinAge() : 12;

        if (!Boolean.TRUE.equals(tour.getChildPolicyConfigured())) {
            return "Người lớn: " + fmtVnd(adultPrice) + "; Trẻ em: " + fmtVnd(childPrice) + ".";
        }
        StringBuilder sb = new StringBuilder();
        if (infantMax > 0) {
            sb.append("Dưới ").append(infantMax).append(" tuổi: ")
              .append(infantPrice == null || infantPrice.compareTo(BigDecimal.ZERO) == 0 ? "Miễn phí" : fmtVnd(infantPrice))
              .append(Boolean.TRUE.equals(tour.getInfantConsumesSlot()) ? " (giữ 1 chỗ)" : " (ngồi chung người lớn)")
              .append("; ");
        }
        sb.append("Từ ").append(childMin).append("–").append(adultMin - 1).append(" tuổi: ");
        if (tour.getChildPricingType() == ChildPricingType.PERCENTAGE && tour.getChildPricePercentage() != null) {
            sb.append(stripZero(tour.getChildPricePercentage())).append("% vé người lớn (").append(fmtVnd(childPrice)).append(")");
        } else if (childPrice != null && childPrice.compareTo(BigDecimal.ZERO) == 0) {
            sb.append("Miễn phí");
        } else {
            sb.append(fmtVnd(childPrice));
        }
        sb.append("; Từ ").append(adultMin).append(" tuổi: ").append(fmtVnd(adultPrice)).append(" (giá người lớn).");
        return sb.toString();
    }

    public static String fmtVnd(BigDecimal amount) {
        BigDecimal safe = amount != null ? amount : BigDecimal.ZERO;
        return NumberFormat.getInstance(VI).format(safe.setScale(0, java.math.RoundingMode.HALF_UP)) + " đ";
    }

    private static String stripZero(BigDecimal val) {
        if (val == null) return "0";
        return val.stripTrailingZeros().toPlainString();
    }

    public static List<Integer> parseAgesJson(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        String trimmed = json.trim().replace("[", "").replace("]", "").trim();
        if (trimmed.isEmpty()) {
            return List.of();
        }
        java.util.ArrayList<Integer> out = new java.util.ArrayList<>();
        for (String part : trimmed.split(",")) {
            String s = part.trim();
            if (!s.isEmpty()) {
                try {
                    out.add(Integer.parseInt(s));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return out;
    }

    public static String toAgesJson(List<Integer> ages) {
        if (ages == null || ages.isEmpty()) {
            return null;
        }
        return "[" + ages.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")) + "]";
    }
}
