package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.TourDtos.TourSearchCriteria;
import com.travelmate.dto.api.TourDtos.TourSummaryDto;
import com.travelmate.dto.api.TravelDtos.AccommodationSummaryDto;
import com.travelmate.dto.api.TravelDtos.DestinationDto;
import com.travelmate.dto.api.TravelDtos.HomeResponse;
import com.travelmate.dto.api.TravelDtos.VoucherDto;
import com.travelmate.entity.TravelDestination;
import com.travelmate.entity.Voucher;
import com.travelmate.rmi.RmiBookingClient;
import com.travelmate.rmi.RmiServerLifecycleManager;
import com.travelmate.rmi.RoomContentionStats;
import com.travelmate.service.AccommodationService;
import com.travelmate.service.TourService;
import com.travelmate.service.TravelDestinationService;
import com.travelmate.service.VoucherService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class HomeApiController {

    private final VoucherService voucherService;
    private final TravelDestinationService travelDestinationService;
    private final AccommodationService accommodationService;
    private final RmiBookingClient rmiBookingClient;
    private final RmiServerLifecycleManager rmiLifecycleManager;
    private final TourService tourService;

    public HomeApiController(VoucherService voucherService,
                             TravelDestinationService travelDestinationService,
                             AccommodationService accommodationService) {
        this(voucherService, travelDestinationService, accommodationService, null, null, null);
    }

    public HomeApiController(VoucherService voucherService,
                             TravelDestinationService travelDestinationService,
                             AccommodationService accommodationService,
                             RmiBookingClient rmiBookingClient,
                             RmiServerLifecycleManager rmiLifecycleManager) {
        this(voucherService, travelDestinationService, accommodationService, rmiBookingClient, rmiLifecycleManager, null);
    }

    @Autowired
    public HomeApiController(VoucherService voucherService,
                             TravelDestinationService travelDestinationService,
                             AccommodationService accommodationService,
                             RmiBookingClient rmiBookingClient,
                             RmiServerLifecycleManager rmiLifecycleManager,
                             TourService tourService) {
        this.voucherService = voucherService;
        this.travelDestinationService = travelDestinationService;
        this.accommodationService = accommodationService;
        this.rmiBookingClient = rmiBookingClient;
        this.rmiLifecycleManager = rmiLifecycleManager;
        this.tourService = tourService;
    }

    @GetMapping("/home")
    public ResponseEntity<ApiResponse<HomeResponse>> home() {
        List<Voucher> rawVouchers = voucherService.getPublicVouchers();
        VoucherDto heroVoucher = rawVouchers.isEmpty() ? null : VoucherDto.from(rawVouchers.get(0));
        List<VoucherDto> vouchers = rawVouchers.stream()
                .limit(6)
                .map(VoucherDto::from)
                .toList();

        List<DestinationDto> north = travelDestinationService.getActiveByRegion(TravelDestination.Region.NORTH)
                .stream().map(DestinationDto::from).toList();
        List<DestinationDto> central = travelDestinationService.getActiveByRegion(TravelDestination.Region.CENTRAL)
                .stream().map(DestinationDto::from).toList();
        List<DestinationDto> south = travelDestinationService.getActiveByRegion(TravelDestination.Region.SOUTH)
                .stream().map(DestinationDto::from).toList();

        List<AccommodationSummaryDto> featured = accommodationService.searchHotels("").stream()
                .limit(8)
                .map(AccommodationSummaryDto::from)
                .toList();

        List<TourSummaryDto> featuredTours = tourService != null
                ? tourService.searchActiveTours(new TourSearchCriteria(
                        null, null, null, null, null, null, null, null, null, null, null, true, null, "FEATURED"))
                .stream()
                .limit(6)
                .toList()
                : List.of();

        return ResponseEntity.ok(ApiResponse.ok(new HomeResponse(
                heroVoucher, vouchers, north, central, south, featured, featuredTours)));
    }

    @GetMapping("/vouchers")
    public ResponseEntity<ApiResponse<List<VoucherDto>>> publicVouchers() {
        List<VoucherDto> vouchers = voucherService.getVoucherStoreVouchersForUsers().stream()
                .map(VoucherDto::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(vouchers));
    }

    @GetMapping("/home/rmi-status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> rmiStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        boolean enabled = rmiLifecycleManager != null && rmiLifecycleManager.isEnabled();
        status.put("enabled", enabled);
        status.put("serializationActive", enabled);
        if (rmiLifecycleManager != null) {
            status.put("mode", rmiLifecycleManager.getMode());
            status.put("host", rmiLifecycleManager.getHost());
            status.put("port", rmiLifecycleManager.getActivePort());
            status.put("registryRunning", rmiLifecycleManager.isRegistryRunning());
        }
        RoomContentionStats stats = rmiBookingClient != null ? rmiBookingClient.getContentionStats() : null;
        if (stats != null) {
            status.put("stats", stats);
        }
        return ResponseEntity.ok(ApiResponse.ok(status));
    }
}
