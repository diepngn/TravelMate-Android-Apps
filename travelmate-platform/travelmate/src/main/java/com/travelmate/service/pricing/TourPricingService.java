package com.travelmate.service.pricing;

import com.travelmate.dto.api.TripOrderDtos.PassengerInput;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.service.CustomerLocalizationService;
import com.travelmate.service.pricing.GuestAgeClassifier.TourClassificationResult;
import com.travelmate.service.pricing.PricingDtos.PriceLineItemDto;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * TourPricingService — Dịch vụ tính vé Tour tập trung trên Backend, hỗ trợ vé người lớn,
 * trẻ em (cố định / %) và trẻ nhỏ (miễn phí hoặc có giá riêng), kèm ghi đè theo lịch khởi hành.
 */
@Service
public class TourPricingService {

    private final GuestAgeClassifier guestAgeClassifier;

    public TourPricingService(GuestAgeClassifier guestAgeClassifier) {
        this.guestAgeClassifier = guestAgeClassifier;
    }

    public TourClassificationResult evaluateTourTickets(Tour tour,
                                                        TourDeparture departure,
                                                        int adults,
                                                        int children,
                                                        List<Integer> childrenAges,
                                                        List<PassengerInput> passengers) {
        List<Integer> resolvedAges = guestAgeClassifier.resolveChildAges(
                children,
                childrenAges,
                passengers,
                departure != null ? departure.getDepartureDate() : null
        );
        return guestAgeClassifier.classifyForTour(tour, departure, adults, children, resolvedAges);
    }

    public List<PriceLineItemDto> buildTourLineItems(TourClassificationResult tc) {
        boolean en = CustomerLocalizationService.isEnLocale();
        List<PriceLineItemDto> items = new ArrayList<>();
        if (tc.effectiveAdults() > 0) {
            items.add(new PriceLineItemDto(
                    "TOUR_ADULT",
                    en
                            ? "Adult ticket (" + tc.effectiveAdults() + (tc.effectiveAdults() == 1 ? " guest" : " guests")
                                + (tc.promotedFromChildrenCount() > 0 ? ", incl. " + tc.promotedFromChildrenCount() + " at adult age" : "") + ")"
                            : "Vé người lớn (" + tc.effectiveAdults() + " khách"
                                + (tc.promotedFromChildrenCount() > 0 ? ", gồm " + tc.promotedFromChildrenCount() + " trẻ đủ tuổi NL" : "") + ")",
                    tc.effectiveAdults(),
                    tc.unitAdultPrice(),
                    tc.adultSubtotal(),
                    tc.adultSubtotal().compareTo(BigDecimal.ZERO) == 0,
                    null
            ));
        }
        if (tc.effectiveChildren() > 0) {
            boolean free = tc.childSubtotal().compareTo(BigDecimal.ZERO) == 0;
            items.add(new PriceLineItemDto(
                    "TOUR_CHILD",
                    en
                            ? "Child ticket (" + tc.effectiveChildren() + (tc.effectiveChildren() == 1 ? " child)" : " children)")
                            : "Vé trẻ em (" + tc.effectiveChildren() + " trẻ)",
                    tc.effectiveChildren(),
                    tc.unitChildPrice(),
                    tc.childSubtotal(),
                    free,
                    free ? (en ? "Free" : "Miễn phí") : null
            ));
        }
        if (tc.effectiveInfants() > 0) {
            boolean free = tc.infantSubtotal().compareTo(BigDecimal.ZERO) == 0;
            items.add(new PriceLineItemDto(
                    "TOUR_INFANT",
                    en
                            ? "Infant ticket (" + tc.effectiveInfants() + ")"
                            : "Vé trẻ nhỏ (" + tc.effectiveInfants() + " trẻ)",
                    tc.effectiveInfants(),
                    tc.unitInfantPrice(),
                    tc.infantSubtotal(),
                    free,
                    free ? (en ? "Free" : "Miễn phí") : null
            ));
        }
        return items;
    }

    public static String computeTripQuoteSignature(Long tourId,
                                                   Long departureId,
                                                   int adults,
                                                   int children,
                                                   List<Integer> childrenAges,
                                                   int tourPolicyVersion,
                                                   BigDecimal totalAmount) {
        return computeTripQuoteSignature(
                tourId, departureId, adults, children, childrenAges,
                tourPolicyVersion, null, null, totalAmount
        );
    }

    public static String computeTripQuoteSignature(Long tourId,
                                                   Long departureId,
                                                   int adults,
                                                   int children,
                                                   List<Integer> childrenAges,
                                                   int tourPolicyVersion,
                                                   String paymentOption,
                                                   String staySignatureToken,
                                                   BigDecimal totalAmount) {
        String raw = tourId + "|" + departureId + "|" + adults + "|" + children + "|"
                + (childrenAges != null ? childrenAges : List.of())
                + "|tv" + tourPolicyVersion
                + "|" + (paymentOption != null ? paymentOption : "")
                + "|" + (staySignatureToken != null ? staySignatureToken : "")
                + "|" + (totalAmount != null ? totalAmount.toPlainString() : "0");
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 24);
        } catch (Exception ex) {
            return Integer.toHexString(raw.hashCode());
        }
    }
}
