package com.travelmate.service.pricing;

import com.travelmate.entity.Room;
import com.travelmate.entity.RoomChildAgeRule;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.enums.ChildPricingType;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * PricingPolicyValidator — Kiểm tra tính hợp lệ của chính sách giá trẻ em / sức chứa
 * cho cả loại phòng lưu trú (Partner) và Tour / Lịch khởi hành (Admin).
 */
public final class PricingPolicyValidator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private PricingPolicyValidator() {
    }

    public static void validatePassengerCounts(int adults, int children, List<Integer> childrenAges, boolean requireExplicitAges) {
        if (adults < 1) {
            throw new IllegalArgumentException("Số người lớn phải ít nhất là 1.");
        }
        if (children < 0) {
            throw new IllegalArgumentException("Số trẻ em không được âm.");
        }
        if (children == 0) {
            if (childrenAges != null && !childrenAges.isEmpty()) {
                throw new IllegalArgumentException("Danh sách tuổi trẻ em phải rỗng khi số trẻ em bằng 0.");
            }
            return;
        }
        if (childrenAges != null && !childrenAges.isEmpty()) {
            if (childrenAges.size() != children) {
                throw new IllegalArgumentException("Vui lòng cung cấp đủ độ tuổi cho " + children + " trẻ em.");
            }
            for (int i = 0; i < childrenAges.size(); i++) {
                Integer age = childrenAges.get(i);
                if (age == null || age < 0 || age > 17) {
                    throw new IllegalArgumentException(
                            "Tuổi của trẻ thứ " + (i + 1) + " phải nằm trong khoảng 0 đến 17 (tính tại ngày sử dụng dịch vụ).");
                }
            }
        } else if (requireExplicitAges) {
            throw new IllegalArgumentException("Vui lòng chọn độ tuổi cho từng trẻ em trước khi tính giá.");
        }
    }

    public static void validateRoomPolicy(Room room, List<RoomChildAgeRule> rules) {
        if (room == null) {
            throw new IllegalArgumentException("Thiếu thông tin phòng.");
        }
        if (room.getPricePerNight() == null || room.getPricePerNight().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Giá phòng mỗi đêm không được âm.");
        }
        int capacity = room.getCapacity() != null ? room.getCapacity() : 0;
        if (capacity < 1) {
            throw new IllegalArgumentException("Sức chứa phòng phải tối thiểu là 1 người.");
        }
        int maxOccupancy = room.getMaxOccupancy() != null ? room.getMaxOccupancy() : capacity;
        int maxAdults = room.getMaxAdults() != null ? room.getMaxAdults() : maxOccupancy;
        int includedAdults = room.getIncludedAdults() != null ? room.getIncludedAdults() : maxAdults;
        int includedChildren = room.getIncludedChildren() != null ? room.getIncludedChildren() : 0;
        int maxChildren = room.getMaxChildren() != null ? room.getMaxChildren() : maxOccupancy;
        int maxFreeChildren = room.getMaxFreeChildren() != null ? room.getMaxFreeChildren() : 0;
        int adultThreshold = room.getAdultAgeThreshold() != null ? room.getAdultAgeThreshold() : 12;

        if (maxOccupancy < 1 || maxOccupancy < capacity) {
            throw new IllegalArgumentException("Sức chứa tối đa (" + maxOccupancy + ") phải >= sức chứa chuẩn (" + capacity + ").");
        }
        if (includedAdults < 1 || includedAdults > maxAdults) {
            throw new IllegalArgumentException("Số người lớn bao gồm phải từ 1 đến giới hạn người lớn tối đa (" + maxAdults + ").");
        }
        if (maxAdults > maxOccupancy) {
            throw new IllegalArgumentException("Giới hạn người lớn tối đa (" + maxAdults + ") không thể vượt quá sức chứa tối đa (" + maxOccupancy + ").");
        }
        if (includedChildren < 0 || maxChildren < 0) {
            throw new IllegalArgumentException("Số trẻ em không được âm.");
        }
        if (maxFreeChildren < 0 || maxFreeChildren > maxChildren) {
            throw new IllegalArgumentException("Số trẻ em miễn phí tối đa (" + maxFreeChildren + ") không thể vượt giới hạn trẻ em (" + maxChildren + ").");
        }
        if (adultThreshold < 1 || adultThreshold > 18) {
            throw new IllegalArgumentException("Ngưỡng tuổi tính như người lớn phải từ 1 đến 18 tuổi.");
        }
        if (room.getFreeChildMaxAge() != null && (room.getFreeChildMaxAge() < 0 || room.getFreeChildMaxAge() > adultThreshold)) {
            throw new IllegalArgumentException("Ngưỡng tuổi trẻ em miễn phí phải từ 0 đến " + adultThreshold + " tuổi.");
        }
        validateNonNegative(room.getExtraAdultFee(), "Phụ thu thêm người lớn");
        validateNonNegative(room.getExtraBedFee(), "Phí giường phụ");
        validateNonNegative(room.getChildFeeValue(), "Mức phụ thu trẻ em");

        if (room.getChildPolicyMode() == ChildPricingType.PERCENTAGE && room.getChildFeeValue() != null
                && room.getChildFeeValue().compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException("Tỷ lệ phụ thu trẻ em theo % không được vượt quá 100%.");
        }

        if (rules != null && !rules.isEmpty()) {
            List<RoomChildAgeRule> sorted = rules.stream()
                    .sorted(Comparator.comparing(RoomChildAgeRule::getMinAgeInclusive))
                    .toList();
            Integer prevMax = null;
            for (RoomChildAgeRule r : sorted) {
                if (r.getMinAgeInclusive() == null || r.getMinAgeInclusive() < 0) {
                    throw new IllegalArgumentException("Tuổi bắt đầu nhóm trẻ em không được âm.");
                }
                if (r.getMaxAgeExclusive() != null && r.getMaxAgeExclusive() <= r.getMinAgeInclusive()) {
                    throw new IllegalArgumentException("Khoảng tuổi nhóm trẻ em không hợp lệ: tuổi kết thúc phải lớn hơn tuổi bắt đầu.");
                }
                if (prevMax != null && r.getMinAgeInclusive() < prevMax) {
                    throw new IllegalArgumentException("Các nhóm tuổi phụ thu trẻ em không được chồng lấn.");
                }
                if (prevMax == null && !sorted.isEmpty()) {
                    // Track open upper bound: only the last rule can omit maxAgeExclusive
                }
                if (r.getPricingType() == null) {
                    throw new IllegalArgumentException("Thiếu chế độ tính phụ thu cho nhóm tuổi trẻ em.");
                }
                validateNonNegative(r.getFeeValue(), "Giá trị phụ thu nhóm tuổi");
                if (r.getPricingType() == ChildPricingType.PERCENTAGE
                        && r.getFeeValue() != null
                        && r.getFeeValue().compareTo(HUNDRED) > 0) {
                    throw new IllegalArgumentException("Tỷ lệ phụ thu nhóm tuổi không được vượt quá 100%.");
                }
                if (prevMax == null && r != sorted.get(0)) {
                    throw new IllegalArgumentException("Chỉ nhóm tuổi cuối cùng mới được để trống tuổi trần.");
                }
                prevMax = r.getMaxAgeExclusive();
            }
        }
    }

    public static void validateTourPolicy(Tour tour) {
        if (tour == null) {
            throw new IllegalArgumentException("Thiếu thông tin Tour.");
        }
        validateNonNegative(tour.getBaseAdultPrice(), "Giá vé người lớn");
        validateNonNegative(tour.getBaseChildPrice(), "Giá vé trẻ em");
        validateNonNegative(tour.getBaseInfantPrice(), "Giá vé trẻ nhỏ");

        int infantMax = tour.getInfantMaxAge() != null ? tour.getInfantMaxAge() : 2;
        int childMin = tour.getChildMinAge() != null ? tour.getChildMinAge() : infantMax;
        int adultMin = tour.getAdultMinAge() != null ? tour.getAdultMinAge() : 12;

        if (infantMax < 0 || infantMax > 17) {
            throw new IllegalArgumentException("Ngưỡng tuổi trẻ nhỏ phải từ 0 đến 17.");
        }
        if (childMin < infantMax) {
            throw new IllegalArgumentException("Tuổi bắt đầu nhóm trẻ em (" + childMin + ") phải >= ngưỡng tuổi trẻ nhỏ (" + infantMax + ").");
        }
        if (adultMin <= childMin || adultMin > 18) {
            throw new IllegalArgumentException("Ngưỡng tuổi người lớn (" + adultMin + ") phải lớn hơn tuổi bắt đầu trẻ em (" + childMin + ") và <= 18.");
        }
        if (tour.getChildPricePercentage() != null) {
            validateNonNegative(tour.getChildPricePercentage(), "Tỷ lệ giá vé trẻ em (%)");
            if (tour.getChildPricePercentage().compareTo(HUNDRED) > 0) {
                throw new IllegalArgumentException("Tỷ lệ giá vé trẻ em không được vượt quá 100%.");
            }
        }
        if (tour.getInfantPricePercentage() != null) {
            validateNonNegative(tour.getInfantPricePercentage(), "Tỷ lệ giá vé trẻ nhỏ (%)");
            if (tour.getInfantPricePercentage().compareTo(HUNDRED) > 0) {
                throw new IllegalArgumentException("Tỷ lệ giá vé trẻ nhỏ không được vượt quá 100%.");
            }
        }
    }

    public static void validateDepartureOverrides(TourDeparture dep) {
        if (dep == null) {
            return;
        }
        validateNonNegative(dep.getAdultPriceOverride(), "Giá người lớn lịch khởi hành");
        validateNonNegative(dep.getChildPriceOverride(), "Giá trẻ em lịch khởi hành");
        validateNonNegative(dep.getInfantPriceOverride(), "Giá trẻ nhỏ lịch khởi hành");
        if (dep.getChildPricePercentageOverride() != null) {
            validateNonNegative(dep.getChildPricePercentageOverride(), "Tỷ lệ giá trẻ em lịch khởi hành (%)");
            if (dep.getChildPricePercentageOverride().compareTo(HUNDRED) > 0) {
                throw new IllegalArgumentException("Tỷ lệ giá trẻ em lịch khởi hành không vượt quá 100%.");
            }
        }
    }

    private static void validateNonNegative(BigDecimal value, String label) {
        if (value != null && value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(label + " không được âm.");
        }
    }
}
