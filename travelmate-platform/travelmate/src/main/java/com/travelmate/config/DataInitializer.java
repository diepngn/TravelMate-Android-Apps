package com.travelmate.config;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Room;
import com.travelmate.entity.RoomChildAgeRule;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.ChildPricingType;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.entity.PartnerSettlement;
import com.travelmate.entity.enums.RoomCategory;
import com.travelmate.entity.enums.SettlementStatus;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.PartnerSettlementRepository;
import com.travelmate.repository.RoomChildAgeRuleRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * DataInitializer — Khởi tạo dữ liệu mẫu khi app khởi động.
 *
 * Rule:
 *   - partner1 (HOTEL)    → sở hữu Hotel
 *   - partner2 (RESORT)   → sở hữu Resort
 *   - partner3 (VILLA)    → sở hữu Villa
 *   - partner4 (HOMESTAY) → sở hữu Homestay
 */
@Configuration
public class DataInitializer {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Bean
    public CommandLineRunner initDefaultData(UserRepository userRepository,
                                          AccommodationRepository accommodationRepository,
                                          RoomRepository roomRepository,
                                          RoomChildAgeRuleRepository roomChildAgeRuleRepository,
                                          PartnerSettlementRepository settlementRepository,
                                          JdbcTemplate jdbcTemplate,
                                          PasswordEncoder passwordEncoder) {
        return args -> {
            cleanupLegacySeedWalletData(jdbcTemplate);
            deactivateLegacyPartnerIssuedVouchers(jdbcTemplate);
            deduplicateAmenities(jdbcTemplate);
            ensureDatabaseConstraints(jdbcTemplate);
            normalizeLegacyPaymentMethods(jdbcTemplate);
            normalizeVisibleSeedLabels(jdbcTemplate);
            normalizeLegacyBookingHoldNotes(jdbcTemplate);
            normalizeOnlineDepositCommissionSnapshots(jdbcTemplate);
            normalizeOnlineFullPaymentCommissionSnapshots(jdbcTemplate);
            normalizeLegacyReviewRatings(jdbcTemplate);

            // ── ADMIN ────────────────────────────────────────────────────────
            var adminOpt = userRepository.findByEmail("admin@travelmate.vn");
            if (adminOpt.isEmpty()) {
                User admin = new User();
                admin.setEmail("admin@travelmate.vn");
                admin.setPassword(passwordEncoder.encode("admin123"));
                admin.setName("Admin TravelMate");
                admin.setShortName("Admin");
                admin.setPhone("0901 234 567");
                admin.setRole(User.Role.ADMIN);
                admin.setStatus("ACTIVE");
                userRepository.save(admin);
            } else {
                // ❗ Chỉ cập nhật role để đảm bảo quyền admin, KHÔNG reset status/password
                User admin = adminOpt.get();
                admin.setRole(User.Role.ADMIN);
                // Giữ nguyên status — admin không nên bị reset ACTIVE mỗi khi restart
                userRepository.save(admin);
            }

            // ── USER ─────────────────────────────────────────────────────────
            var userOpt = userRepository.findByEmail("user@travelmate.vn");
            if (userOpt.isEmpty()) {
                User user = new User();
                user.setEmail("user@travelmate.vn");
                user.setPassword(passwordEncoder.encode("user123"));
                user.setName("Nguyễn Văn An");
                user.setShortName("An");
                user.setPhone("0912 345 678");
                user.setRole(User.Role.USER);
                user.setStatus("ACTIVE");
                userRepository.save(user);
            }
            // ❗ Không cập nhật user đã tồn tại — giữ nguyên status (tránh reset sau khi admin khóa)

            // ── PARTNER 1 — HOTEL ────────────────────────────────────────────
            User partnerHotel;
            var p1Opt = userRepository.findByEmail("partner@travelmate.vn");
            if (p1Opt.isEmpty()) {
                partnerHotel = new User();
                partnerHotel.setEmail("partner@travelmate.vn");
                partnerHotel.setPassword(passwordEncoder.encode("partner123"));
                partnerHotel.setName("Sunrise Sapa Lodge");
                partnerHotel.setShortName("Sunrise");
                partnerHotel.setPhone("0933 456 789");
                partnerHotel.setRole(User.Role.PARTNER);
                partnerHotel.setStatus("ACTIVE");
                partnerHotel.setPartnerPropertyType(PropertyType.HOTEL);
                partnerHotel.setBankAccountNumber("0123456789");
                partnerHotel.setBankName("MB Bank");
                partnerHotel.setBankAccountHolder("NGUYEN VAN A");
                partnerHotel.setBankBranch("TP.HCM");
                partnerHotel = userRepository.save(partnerHotel);
            } else {
                // Chỉ đảm bảo role + bank info, KHÔNG reset status
                partnerHotel = p1Opt.get();
                partnerHotel.setRole(User.Role.PARTNER);
                partnerHotel.setPartnerPropertyType(PropertyType.HOTEL);
                if (partnerHotel.getBankAccountNumber() == null) {
                    partnerHotel.setBankAccountNumber("0123456789");
                    partnerHotel.setBankName("MB Bank");
                    partnerHotel.setBankAccountHolder("NGUYEN VAN A");
                    partnerHotel.setBankBranch("TP.HCM");
                }
                partnerHotel = userRepository.save(partnerHotel);
            }

            // ── PARTNER 2 — RESORT ───────────────────────────────────────────
            User partnerResort;
            var p2Opt = userRepository.findByEmail("partner2@travelmate.vn");
            if (p2Opt.isEmpty()) {
                partnerResort = new User();
                partnerResort.setEmail("partner2@travelmate.vn");
                partnerResort.setPassword(passwordEncoder.encode("partner123"));
                partnerResort.setName("Blue Ocean Resort");
                partnerResort.setShortName("BlueOcean");
                partnerResort.setPhone("0944 567 890");
                partnerResort.setRole(User.Role.PARTNER);
                partnerResort.setStatus("ACTIVE");
                partnerResort.setPartnerPropertyType(PropertyType.RESORT);
                partnerResort.setBankAccountNumber("9876543210");
                partnerResort.setBankName("Vietcombank");
                partnerResort.setBankAccountHolder("TRAN THI B");
                partnerResort.setBankBranch("Đà Nẵng");
                partnerResort = userRepository.save(partnerResort);
            } else {
                // Chỉ đảm bảo role + bank info, KHÔNG reset status
                partnerResort = p2Opt.get();
                partnerResort.setRole(User.Role.PARTNER);
                partnerResort.setPartnerPropertyType(PropertyType.RESORT);
                if (partnerResort.getBankAccountNumber() == null) {
                    partnerResort.setBankAccountNumber("9876543210");
                    partnerResort.setBankName("Vietcombank");
                    partnerResort.setBankAccountHolder("TRAN THI B");
                    partnerResort.setBankBranch("Đà Nẵng");
                }
                partnerResort = userRepository.save(partnerResort);
            }

            // ── PARTNER 3 — VILLA ────────────────────────────────────────────
            User partnerVilla;
            var p3Opt = userRepository.findByEmail("partner3@travelmate.vn");
            if (p3Opt.isEmpty()) {
                partnerVilla = new User();
                partnerVilla.setEmail("partner3@travelmate.vn");
                partnerVilla.setPassword(passwordEncoder.encode("partner123"));
                partnerVilla.setName("Green Hills Villa");
                partnerVilla.setShortName("GreenHills");
                partnerVilla.setPhone("0955 678 901");
                partnerVilla.setRole(User.Role.PARTNER);
                partnerVilla.setStatus("ACTIVE");
                partnerVilla.setPartnerPropertyType(PropertyType.VILLA);
                partnerVilla.setBankAccountNumber("1122334455");
                partnerVilla.setBankName("Techcombank");
                partnerVilla.setBankAccountHolder("LE VAN C");
                partnerVilla.setBankBranch("Hà Nội");
                partnerVilla = userRepository.save(partnerVilla);
            } else {
                // Chỉ đảm bảo role + bank info, KHÔNG reset status
                partnerVilla = p3Opt.get();
                partnerVilla.setRole(User.Role.PARTNER);
                partnerVilla.setPartnerPropertyType(PropertyType.VILLA);
                if (partnerVilla.getBankAccountNumber() == null) {
                    partnerVilla.setBankAccountNumber("1122334455");
                    partnerVilla.setBankName("Techcombank");
                    partnerVilla.setBankAccountHolder("LE VAN C");
                    partnerVilla.setBankBranch("Hà Nội");
                }
                partnerVilla = userRepository.save(partnerVilla);
            }

            // ── PARTNER 4 — HOMESTAY ─────────────────────────────────────────
            User partnerHomestay;
            var p4Opt = userRepository.findByEmail("partner4@travelmate.vn");
            if (p4Opt.isEmpty()) {
                partnerHomestay = new User();
                partnerHomestay.setEmail("partner4@travelmate.vn");
                partnerHomestay.setPassword(passwordEncoder.encode("partner123"));
                partnerHomestay.setName("Mekong Homestay");
                partnerHomestay.setShortName("Mekong");
                partnerHomestay.setPhone("0966 789 012");
                partnerHomestay.setRole(User.Role.PARTNER);
                partnerHomestay.setStatus("ACTIVE");
                partnerHomestay.setPartnerPropertyType(PropertyType.HOMESTAY);
                partnerHomestay.setBankAccountNumber("5544332211");
                partnerHomestay.setBankName("Agribank");
                partnerHomestay.setBankAccountHolder("PHAM THI D");
                partnerHomestay.setBankBranch("Cần Thơ");
                partnerHomestay = userRepository.save(partnerHomestay);
            } else {
                // Chỉ đảm bảo role + bank info, KHÔNG reset status
                partnerHomestay = p4Opt.get();
                partnerHomestay.setRole(User.Role.PARTNER);
                partnerHomestay.setPartnerPropertyType(PropertyType.HOMESTAY);
                if (partnerHomestay.getBankAccountNumber() == null) {
                    partnerHomestay.setBankAccountNumber("5544332211");
                    partnerHomestay.setBankName("Agribank");
                    partnerHomestay.setBankAccountHolder("PHAM THI D");
                    partnerHomestay.setBankBranch("Cần Thơ");
                }
                partnerHomestay = userRepository.save(partnerHomestay);
            }

            // ── BACKFILL: gán đúng owner theo propertyType ────────────────────
            backfillOwnerByType(accommodationRepository, partnerHotel,    PropertyType.HOTEL);
            backfillOwnerByType(accommodationRepository, partnerResort,   PropertyType.RESORT);
            backfillOwnerByType(accommodationRepository, partnerVilla,    PropertyType.VILLA);
            backfillOwnerByType(accommodationRepository, partnerHomestay, PropertyType.HOMESTAY);

            // ── FIX: reassign accommodation bị gán nhầm owner (tất cả combo) ──
            // partnerHotel có thể sở hữu Villa/Homestay/Resort sai → chuyển lại
            reassignWrongOwner(accommodationRepository, partnerHotel, partnerVilla,    PropertyType.VILLA);
            reassignWrongOwner(accommodationRepository, partnerHotel, partnerHomestay, PropertyType.HOMESTAY);
            reassignWrongOwner(accommodationRepository, partnerHotel, partnerResort,   PropertyType.RESORT);
            // partnerResort có thể sở hữu Hotel/Villa/Homestay sai → chuyển lại
            reassignWrongOwner(accommodationRepository, partnerResort, partnerHotel,    PropertyType.HOTEL);
            reassignWrongOwner(accommodationRepository, partnerResort, partnerVilla,    PropertyType.VILLA);
            reassignWrongOwner(accommodationRepository, partnerResort, partnerHomestay, PropertyType.HOMESTAY);
            // partnerVilla có thể sở hữu Hotel/Resort/Homestay sai → chuyển lại
            reassignWrongOwner(accommodationRepository, partnerVilla, partnerHotel,    PropertyType.HOTEL);
            reassignWrongOwner(accommodationRepository, partnerVilla, partnerResort,   PropertyType.RESORT);
            reassignWrongOwner(accommodationRepository, partnerVilla, partnerHomestay, PropertyType.HOMESTAY);
            // partnerHomestay có thể sở hữu Hotel/Resort/Villa sai → chuyển lại
            reassignWrongOwner(accommodationRepository, partnerHomestay, partnerHotel,  PropertyType.HOTEL);
            reassignWrongOwner(accommodationRepository, partnerHomestay, partnerResort, PropertyType.RESORT);
            reassignWrongOwner(accommodationRepository, partnerHomestay, partnerVilla,  PropertyType.VILLA);

            // ── BACKFILL: approval status cho room cũ ────────────────────────
            backfillRoomApprovalStatusIfMissing(roomRepository);

            // ── BACKFILL: room category + commission ─────────────────────────
            backfillRoomCategoryAndCommission(roomRepository);

            // ── KHỞI TẠO HOTEL (nếu chưa có) ──────────────────────────────────
            long hotelCount = accommodationRepository.countByPropertyType(PropertyType.HOTEL);
            if (hotelCount == 0) {
                initHotels(accommodationRepository, partnerHotel);
            }

            // ── KHỞI TẠO VILLA (nếu chưa có) ──────────────────────────────────
            long villaCount = accommodationRepository.countByPropertyType(PropertyType.VILLA);
            if (villaCount == 0) {
                initVillas(accommodationRepository, partnerVilla);
            }

            // ── KHỞI TẠO HOMESTAY (nếu chưa có) ───────────────────────────────
            long homestayCount = accommodationRepository.countByPropertyType(PropertyType.HOMESTAY);
            if (homestayCount == 0) {
                initHomestays(accommodationRepository, partnerHomestay);
            }

            // ── KHỞI TẠO RESORT (nếu chưa có) ─────────────────────────────────
            long resortCount = accommodationRepository.countByPropertyType(PropertyType.RESORT);
            if (resortCount == 0) {
                initResorts(accommodationRepository, partnerResort);
            }

            // ── KHỞI TẠO BỔ SUNG: đủ điểm lưu trú theo loại hình, idempotent theo name/roomCode ──
            initMissingDefaultAccommodations(accommodationRepository, roomRepository,
                    partnerHotel, partnerResort, partnerVilla, partnerHomestay);

            // ── Voucher kho Partner dùng cho trang booking và luồng đặt cọc 30% ──
            ensurePartnerVoucherCatalogData(jdbcTemplate);

            // ── FIX: ảnh demo phải tách riêng theo từng nơi lưu trú và từng phòng/căn ──
            normalizeSeedImageUrls(jdbcTemplate);

            // ── BACKFILL: dữ liệu quyết toán để Admin/Partner có màn hình kiểm tra trên DB mới ──
            ensureDefaultSettlementData(settlementRepository,
                    partnerHotel, partnerResort, partnerVilla, partnerHomestay);

            // ── FIX: Cập nhật settlement notes khớp đúng với partner ─────────
            fixSettlementNotes(settlementRepository, partnerHotel, partnerResort, partnerVilla, partnerHomestay);

            // ── Chính sách trẻ em & sức chứa mặc định cho phòng demo chưa cấu hình ──
            normalizeDemoRoomChildPoliciesIfUnconfigured(roomRepository, roomChildAgeRuleRepository);

            log.info("[DataInitializer] Initial data completed.");
        };
    }

    private void normalizeDemoRoomChildPoliciesIfUnconfigured(RoomRepository roomRepository,
                                                              RoomChildAgeRuleRepository ruleRepository) {
        List<Room> rooms = roomRepository.findAllWithAccommodationOrderByIdDesc();
        int updated = 0;
        for (Room room : rooms) {
            if (Boolean.TRUE.equals(room.getChildPolicyConfigured())) {
                continue;
            }
            if (room.getCapacity() == null || room.getCapacity() < 1) {
                continue;
            }
            PropertyType type = room.getAccommodation() != null && room.getAccommodation().getPropertyType() != null
                    ? room.getAccommodation().getPropertyType()
                    : PropertyType.HOTEL;
            int cap = room.getCapacity();
            int extraCapAllowance = cap >= 4 ? 2 : 1;
            int maxOcc = cap + extraCapAllowance;
            int includedAdults = cap;
            int maxAdults = Math.min(maxOcc, cap + 1);
            int maxChildren = Math.min(3, Math.max(1, cap));
            int maxFreeChildren = cap >= 4 ? 2 : 1;
            int freeMaxAge = type == PropertyType.RESORT ? 6 : 6;
            int adultThreshold = 16;

            BigDecimal childSurcharge;
            BigDecimal extraAdultFee;
            BigDecimal extraBedFee;
            switch (type) {
                case RESORT -> {
                    childSurcharge = new BigDecimal("200000");
                    extraAdultFee = new BigDecimal("350000");
                    extraBedFee = new BigDecimal("400000");
                }
                case VILLA -> {
                    childSurcharge = new BigDecimal("250000");
                    extraAdultFee = new BigDecimal("300000");
                    extraBedFee = new BigDecimal("350000");
                }
                case HOMESTAY -> {
                    childSurcharge = new BigDecimal("120000");
                    extraAdultFee = new BigDecimal("180000");
                    extraBedFee = new BigDecimal("200000");
                }
                default -> {
                    childSurcharge = new BigDecimal("150000");
                    extraAdultFee = new BigDecimal("250000");
                    extraBedFee = new BigDecimal("250000");
                }
            }

            room.setIncludedAdults(includedAdults);
            room.setIncludedChildren(0);
            room.setMaxAdults(maxAdults);
            room.setMaxChildren(maxChildren);
            room.setMaxOccupancy(maxOcc);
            room.setExtraAdultFee(extraAdultFee);
            room.setMaxFreeChildren(maxFreeChildren);
            room.setFreeChildMaxAge(freeMaxAge);
            room.setAdultAgeThreshold(adultThreshold);
            room.setChildPolicyMode(ChildPricingType.FIXED_AMOUNT);
            room.setChildFeeValue(childSurcharge);
            room.setExtraBedAvailable(true);
            room.setExtraBedFee(extraBedFee);
            room.setChildPolicyConfigured(true);
            if (room.getChildPolicyVersion() == null) {
                room.setChildPolicyVersion(1);
            }
            Room saved = roomRepository.save(room);

            if (ruleRepository.findByRoom_IdOrderByMinAgeInclusiveAsc(saved.getId()).isEmpty()) {
                RoomChildAgeRule freeRule = new RoomChildAgeRule();
                freeRule.setRoom(saved);
                freeRule.setMinAgeInclusive(0);
                freeRule.setMaxAgeExclusive(freeMaxAge);
                freeRule.setPricingType(ChildPricingType.FREE);
                freeRule.setFeeValue(BigDecimal.ZERO);
                freeRule.setChargeUnit("PER_NIGHT");
                freeRule.setBeddingCondition("SHARED_BED");
                freeRule.setCountsTowardFreeQuota(true);

                RoomChildAgeRule childRule = new RoomChildAgeRule();
                childRule.setRoom(saved);
                childRule.setMinAgeInclusive(freeMaxAge);
                childRule.setMaxAgeExclusive(adultThreshold);
                childRule.setPricingType(ChildPricingType.FIXED_AMOUNT);
                childRule.setFeeValue(childSurcharge);
                childRule.setChargeUnit("PER_NIGHT");
                childRule.setBeddingCondition("ANY");
                childRule.setCountsTowardFreeQuota(false);

                ruleRepository.saveAll(List.of(freeRule, childRule));
            }
            updated++;
        }
        if (updated > 0) {
            log.info("[DataInitializer] Normalized default child pricing policies for {} unconfigured rooms.", updated);
        }
    }

    // ── INITIALIZATION METHODS ───────────────────────────────────────────────

    private void ensureDefaultSettlementData(PartnerSettlementRepository repo,
                                             User partnerHotel,
                                             User partnerResort,
                                             User partnerVilla,
                                             User partnerHomestay) {
        if (repo.count() > 0) {
            return;
        }

        List<PartnerSettlement> settlements = List.of(
                createSettlement(
                        partnerHotel,
                        "2026-04-01",
                        "2026-04-30",
                        "8360000",
                        "1254000",
                        "0",
                        "7106000",
                        "2026-05-10",
                        SettlementStatus.PAID,
                        "2026-05-10T09:00:00",
                        "Tháng 04/2026: Sunrise Sapa Lodge và Tulip Hotel đã đối soát, Admin đã ghi nhận chi trả."
                ),
                createSettlement(
                        partnerResort,
                        "2026-05-01",
                        "2026-05-31",
                        "17460000",
                        "3142800",
                        "0",
                        "14317200",
                        "2026-06-10",
                        SettlementStatus.PENDING,
                        null,
                        "Tháng 05/2026 đang chờ: Blue Ocean Resort, VNPAY/TravelMate đã ghi nhận thanh toán, chờ chi trả."
                ),
                createSettlement(
                        partnerVilla,
                        "2026-05-01",
                        "2026-05-31",
                        "24100000",
                        "2892000",
                        "0",
                        "21208000",
                        "2026-06-10",
                        SettlementStatus.PENDING,
                        null,
                        "Tháng 05/2026 đang chờ: Green Hills Villa, các booking đủ điều kiện đã gom vào kỳ tháng."
                ),
                createSettlement(
                        partnerHomestay,
                        "2026-04-01",
                        "2026-04-30",
                        "3860000",
                        "386000",
                        "50000",
                        "3424000",
                        "2026-05-10",
                        SettlementStatus.PAID,
                        "2026-05-10T09:15:00",
                        "Tháng 04/2026: Mekong Homestay có voucher do Partner chịu 50.000đ, Admin đã ghi nhận chi trả."
                )
        );

        repo.saveAll(settlements);
        log.info("[DataInitializer] Created {} default partner settlements for a fresh database.", settlements.size());
    }

    private PartnerSettlement createSettlement(User partner,
                                               String periodStart,
                                               String periodEnd,
                                               String grossAmount,
                                               String commissionAmount,
                                               String voucherDeductionAmount,
                                               String payoutAmount,
                                               String scheduledPayoutDate,
                                               SettlementStatus status,
                                               String settlementDate,
                                               String note) {
        PartnerSettlement settlement = new PartnerSettlement();
        settlement.setPartner(partner);
        settlement.setPeriodStart(LocalDate.parse(periodStart));
        settlement.setPeriodEnd(LocalDate.parse(periodEnd));
        settlement.setGrossAmount(new BigDecimal(grossAmount));
        settlement.setCommissionAmount(new BigDecimal(commissionAmount));
        settlement.setVoucherDeductionAmount(new BigDecimal(voucherDeductionAmount));
        settlement.setPayoutAmount(new BigDecimal(payoutAmount));
        settlement.setScheduledPayoutDate(LocalDate.parse(scheduledPayoutDate));
        settlement.setSettlementStatus(status);
        if (settlementDate != null) {
            settlement.setSettlementDate(LocalDateTime.parse(settlementDate));
        }
        settlement.setNote(note);
        return settlement;
    }

    private void cleanupLegacySeedWalletData(JdbcTemplate jdbcTemplate) {
        String seedEmails = "('seeduser_wallet@travelmate.vn','seedpartner_wallet@travelmate.vn','seedpartner_nobank@travelmate.vn')";
        try {
            jdbcTemplate.execute("SET FOREIGN_KEY_CHECKS = 0");
            int deleted = 0;
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM partner_wallet_transactions " +
                            "WHERE transaction_code LIKE 'WTX-SEED-%' " +
                            "OR partner_id IN (SELECT id FROM users WHERE email IN " + seedEmails + ") " +
                            "OR settlement_id IN (SELECT ps.id FROM partner_settlements ps JOIN users u ON u.id = ps.partner_id WHERE u.email IN " + seedEmails + ") " +
                            "OR withdrawal_request_id IN (SELECT wr.id FROM partner_withdrawal_requests wr WHERE wr.request_code LIKE 'WD-SEED-%')");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM partner_withdrawal_requests " +
                            "WHERE request_code LIKE 'WD-SEED-%' " +
                            "OR partner_id IN (SELECT id FROM users WHERE email IN " + seedEmails + ")");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM partner_wallets WHERE partner_id IN (SELECT id FROM users WHERE email IN " + seedEmails + ")");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM partner_settlements WHERE partner_id IN (SELECT id FROM users WHERE email IN " + seedEmails + ") " +
                            "OR note LIKE 'SEED:%'");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM payments WHERE transaction_code LIKE 'TXN-SEED-WALLET-%' " +
                            "OR booking_id IN (SELECT id FROM bookings WHERE booking_code LIKE 'BK-SEED-WALLET-%')");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM reviews WHERE booking_id IN (SELECT id FROM bookings WHERE booking_code LIKE 'BK-SEED-WALLET-%') " +
                            "OR user_id IN (SELECT id FROM users WHERE email IN " + seedEmails + ")");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM bookings WHERE booking_code LIKE 'BK-SEED-WALLET-%' " +
                            "OR customer_email IN ('seeduser_wallet@travelmate.vn')");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM room_voucher_assignments WHERE room_id IN (SELECT id FROM rooms WHERE room_code = 'SEED-WALLET-STD')");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM room_images WHERE room_id IN (SELECT id FROM rooms WHERE room_code = 'SEED-WALLET-STD')");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM room_amenities WHERE room_id IN (SELECT id FROM rooms WHERE room_code = 'SEED-WALLET-STD')");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM vouchers WHERE code LIKE 'SEED%' " +
                            "OR owner_id IN (SELECT id FROM users WHERE email IN " + seedEmails + ") " +
                            "OR accommodation_id IN (SELECT id FROM accommodations WHERE name LIKE '[SEED WALLET]%' OR name LIKE '%Settlement Hotel%') " +
                            "OR room_id IN (SELECT id FROM rooms WHERE room_code = 'SEED-WALLET-STD')");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM rooms WHERE room_code = 'SEED-WALLET-STD' " +
                            "OR room_name LIKE '%Seed%Settlement%Room%'");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM accommodations WHERE name LIKE '[SEED WALLET]%' OR name LIKE '%Settlement Hotel%'");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM notifications WHERE user_id IN (SELECT id FROM users WHERE email IN " + seedEmails + ")");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM support_tickets WHERE requester_email IN " + seedEmails +
                            " OR partner_id IN (SELECT id FROM users WHERE email IN " + seedEmails + ")" +
                            " OR user_id IN (SELECT id FROM users WHERE email IN " + seedEmails + ")");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM admin_action_logs WHERE details LIKE '%SEED-WALLET%' OR details LIKE '%Settlement Room%'");
            deleted += updateQuietly(jdbcTemplate,
                    "DELETE FROM users WHERE email IN " + seedEmails);
            if (deleted > 0) {
                log.info("[DataInitializer] Removed {} legacy seed wallet/settlement rows.", deleted);
            }
        } catch (Exception e) {
            log.warn("[DataInitializer] Could not cleanup legacy seed wallet data: {}", e.getMessage());
        } finally {
            try {
                jdbcTemplate.execute("SET FOREIGN_KEY_CHECKS = 1");
            } catch (Exception ignored) {
            }
        }
    }

    private void deduplicateAmenities(JdbcTemplate jdbcTemplate) {
        try {
            jdbcTemplate.update("UPDATE amenities SET name = TRIM(name), category = COALESCE(NULLIF(TRIM(category), ''), 'Khác')");
            jdbcTemplate.execute("DROP TEMPORARY TABLE IF EXISTS tm_amenity_keep");
            jdbcTemplate.execute(
                    "CREATE TEMPORARY TABLE tm_amenity_keep AS " +
                            "SELECT MIN(id) AS keep_id, LOWER(TRIM(name)) AS normalized_name, " +
                            "LOWER(TRIM(COALESCE(category, ''))) AS normalized_category " +
                            "FROM amenities " +
                            "GROUP BY LOWER(TRIM(name)), LOWER(TRIM(COALESCE(category, '')))");
            int restoredLinks = jdbcTemplate.update(
                    "INSERT IGNORE INTO room_amenities (room_id, amenity_id) " +
                            "SELECT DISTINCT ra.room_id, k.keep_id " +
                            "FROM room_amenities ra " +
                            "JOIN amenities a ON a.id = ra.amenity_id " +
                            "JOIN tm_amenity_keep k ON k.normalized_name = LOWER(TRIM(a.name)) " +
                            "AND k.normalized_category = LOWER(TRIM(COALESCE(a.category, ''))) " +
                            "WHERE ra.amenity_id <> k.keep_id");
            int removedLinks = jdbcTemplate.update(
                    "DELETE ra FROM room_amenities ra " +
                            "JOIN amenities a ON a.id = ra.amenity_id " +
                            "JOIN tm_amenity_keep k ON k.normalized_name = LOWER(TRIM(a.name)) " +
                            "AND k.normalized_category = LOWER(TRIM(COALESCE(a.category, ''))) " +
                            "WHERE a.id <> k.keep_id");
            int removedAmenities = jdbcTemplate.update(
                    "DELETE a FROM amenities a " +
                            "JOIN tm_amenity_keep k ON k.normalized_name = LOWER(TRIM(a.name)) " +
                            "AND k.normalized_category = LOWER(TRIM(COALESCE(a.category, ''))) " +
                            "WHERE a.id <> k.keep_id");
            jdbcTemplate.execute("DROP TEMPORARY TABLE IF EXISTS tm_amenity_keep");
            if (restoredLinks + removedLinks + removedAmenities > 0) {
                log.info("[DataInitializer] Amenity cleanup: kept links={}, removed duplicate links={}, removed duplicate amenities={}.",
                        restoredLinks, removedLinks, removedAmenities);
            }
        } catch (Exception e) {
            log.warn("[DataInitializer] Could not deduplicate amenities: {}", e.getMessage());
        }
    }

    private void deactivateLegacyPartnerIssuedVouchers(JdbcTemplate jdbcTemplate) {
        int updated = updateQuietly(jdbcTemplate,
                "UPDATE vouchers SET active = 0 " +
                        "WHERE owner_id IS NOT NULL " +
                        "AND voucher_scope IN ('PARTNER_ROOM', 'PARTNER_ACCOMMODATION')");
        if (updated > 0) {
            log.info("[DataInitializer] Deactivated {} legacy partner-issued vouchers; Admin catalog assignments remain supported.",
                    updated);
        }
    }

    private void ensureDatabaseConstraints(JdbcTemplate jdbcTemplate) {
        updateQuietly(jdbcTemplate,
                "ALTER TABLE amenities ADD UNIQUE KEY uk_amenity_name_category (name, category)");
        updateQuietly(jdbcTemplate,
                "ALTER TABLE rooms ADD UNIQUE KEY uk_rooms_room_code (room_code)");
    }

    private void ensurePartnerVoucherCatalogData(JdbcTemplate jdbcTemplate) {
        try {
            String[] legacyCodes = {"PV5", "PV9", "PV10", "PV11", "PV15", "PF239", "PF240", "PF241"};
            String[] currentCodes = {"HOTEL10", "EARLY10", "STAY10", "WEEKEND15", "FAMILY15",
                    "ROOM100K", "STAY150K", "STAY200K"};
            int migratedCodes = 0;
            for (int i = 0; i < legacyCodes.length; i++) {
                migratedCodes += updateQuietly(jdbcTemplate,
                        "UPDATE IGNORE vouchers SET code = ? WHERE code = ?",
                        currentCodes[i], legacyCodes[i]);
            }

            int vouchers = jdbcTemplate.update("""
                    INSERT INTO vouchers (code, name, description, discount_type, discount_value,
                        max_discount_amount, min_order_amount, start_date, end_date,
                        active, voucher_scope, property_type, cost_bearer, owner_id, created_at)
                    VALUES
                    ('HOTEL10',  'Ưu đãi khách sạn 10%',  'Giảm 10% cho phòng khách sạn được đối tác chọn áp dụng.',
                        'PERCENT', 10.00, 500000, 500000,
                        CURDATE(), DATE_ADD(CURDATE(), INTERVAL 90 DAY), 1, 'PARTNER_ROOM', NULL, 'PARTNER', NULL, NOW()),
                    ('EARLY10',  'Đặt sớm tiết kiệm 10%',  'Giảm 10% cho khách đặt phòng trước ngày lưu trú.',
                        'PERCENT', 10.00, 500000, 500000,
                        CURDATE(), DATE_ADD(CURDATE(), INTERVAL 90 DAY), 1, 'PARTNER_ROOM', NULL, 'PARTNER', NULL, NOW()),
                    ('STAY10', 'Kỳ nghỉ linh hoạt 10%', 'Giảm 10% cho phòng/căn được đối tác bật khuyến mãi.',
                        'PERCENT', 10.00, 500000, 500000,
                        CURDATE(), DATE_ADD(CURDATE(), INTERVAL 90 DAY), 1, 'PARTNER_ROOM', NULL, 'PARTNER', NULL, NOW()),
                    ('WEEKEND15', 'Cuối tuần giảm 15%', 'Giảm 15% cho lịch lưu trú cuối tuần tại phòng/căn được chọn.',
                        'PERCENT', 15.00, 600000, 500000,
                        CURDATE(), DATE_ADD(CURDATE(), INTERVAL 90 DAY), 1, 'PARTNER_ROOM', NULL, 'PARTNER', NULL, NOW()),
                    ('FAMILY15', 'Gia đình vui hè 15%', 'Giảm 15% cho nhóm khách gia đình đặt phòng/căn phù hợp.',
                        'PERCENT', 15.00, 600000, 500000,
                        CURDATE(), DATE_ADD(CURDATE(), INTERVAL 90 DAY), 1, 'PARTNER_ROOM', NULL, 'PARTNER', NULL, NOW()),
                    ('ROOM100K', 'Giảm 100K đặt phòng', 'Giảm trực tiếp 100.000đ cho đơn đặt phòng đủ điều kiện.',
                        'FIXED_AMOUNT', 100000, NULL, 500000,
                        CURDATE(), DATE_ADD(CURDATE(), INTERVAL 90 DAY), 1, 'PARTNER_ROOM', NULL, 'PARTNER', NULL, NOW()),
                    ('STAY150K', 'Ở 2 đêm giảm 150K', 'Giảm trực tiếp 150.000đ cho kỳ nghỉ từ 2 đêm.',
                        'FIXED_AMOUNT', 150000, NULL, 500000,
                        CURDATE(), DATE_ADD(CURDATE(), INTERVAL 90 DAY), 1, 'PARTNER_ROOM', NULL, 'PARTNER', NULL, NOW()),
                    ('STAY200K', 'Kỳ nghỉ cao cấp giảm 200K', 'Giảm trực tiếp 200.000đ cho đơn đặt phòng/căn giá trị cao.',
                        'FIXED_AMOUNT', 200000, NULL, 500000,
                        CURDATE(), DATE_ADD(CURDATE(), INTERVAL 90 DAY), 1, 'PARTNER_ROOM', NULL, 'PARTNER', NULL, NOW())
                    ON DUPLICATE KEY UPDATE
                        name = VALUES(name),
                        description = VALUES(description),
                        discount_type = VALUES(discount_type),
                        discount_value = VALUES(discount_value),
                        max_discount_amount = VALUES(max_discount_amount),
                        min_order_amount = VALUES(min_order_amount),
                        start_date = VALUES(start_date),
                        end_date = VALUES(end_date),
                        active = VALUES(active),
                        voucher_scope = VALUES(voucher_scope),
                        property_type = VALUES(property_type),
                        cost_bearer = VALUES(cost_bearer)
                    """);

            int migratedAssignments = updateQuietly(jdbcTemplate, """
                    INSERT IGNORE INTO room_voucher_assignments
                        (voucher_id, room_id, assigned_by_partner_id, active, assigned_at)
                    SELECT current_v.id, rva.room_id, rva.assigned_by_partner_id, rva.active, COALESCE(rva.assigned_at, NOW())
                    FROM room_voucher_assignments rva
                    JOIN vouchers legacy_v ON legacy_v.id = rva.voucher_id
                    JOIN vouchers current_v ON current_v.code = CASE legacy_v.code
                        WHEN 'PV5' THEN 'HOTEL10'
                        WHEN 'PV9' THEN 'EARLY10'
                        WHEN 'PV10' THEN 'STAY10'
                        WHEN 'PV11' THEN 'WEEKEND15'
                        WHEN 'PV15' THEN 'FAMILY15'
                        WHEN 'PF239' THEN 'ROOM100K'
                        WHEN 'PF240' THEN 'STAY150K'
                        WHEN 'PF241' THEN 'STAY200K'
                    END
                    WHERE legacy_v.code IN ('PV5', 'PV9', 'PV10', 'PV11', 'PV15', 'PF239', 'PF240', 'PF241')
                    """);

            int assignments = jdbcTemplate.update("""
                    INSERT IGNORE INTO room_voucher_assignments
                        (voucher_id, room_id, assigned_by_partner_id, active, assigned_at)
                    SELECT v.id, r.id, a.owner_id, 1, NOW()
                    FROM vouchers v
                    JOIN rooms r ON r.room_code IN ('LATA-STD', 'TLP-VIP', 'TMG-DLX', 'ANM-GDN', 'HLR-STD', 'VNT-DLX')
                    JOIN accommodations a ON a.id = r.accommodation_id
                    WHERE v.code IN ('HOTEL10', 'EARLY10', 'STAY10', 'WEEKEND15', 'FAMILY15',
                                     'ROOM100K', 'STAY150K', 'STAY200K')
                      AND a.owner_id IS NOT NULL
                    """);

            int retiredLegacy = updateQuietly(jdbcTemplate,
                    "UPDATE vouchers SET active = 0, name = 'Chương trình đã thay thế', " +
                            "description = 'Mã cũ đã được chuyển sang bộ voucher vận hành thực tế.' " +
                            "WHERE code IN ('PV5', 'PV9', 'PV10', 'PV11', 'PV15', 'PF239', 'PF240', 'PF241')");

            updateQuietly(jdbcTemplate,
                    "UPDATE vouchers SET image_url = '/media/vouchers/demo/summer10.jpg' WHERE code = 'SUMMER10' AND (image_url IS NULL OR image_url = '')");
            updateQuietly(jdbcTemplate,
                    "UPDATE vouchers SET image_url = '/media/vouchers/demo/welcome50.jpg' WHERE code = 'WELCOME50' AND (image_url IS NULL OR image_url = '')");
            updateQuietly(jdbcTemplate,
                    "UPDATE vouchers SET image_url = '/media/vouchers/demo/travel15.jpg' WHERE code = 'TRAVEL15' AND (image_url IS NULL OR image_url = '')");

            if (migratedCodes > 0 || vouchers > 0 || migratedAssignments > 0 || assignments > 0 || retiredLegacy > 0) {
                log.info("[DataInitializer] Ensured partner voucher catalog: migratedCodes={}, vouchers={}, migratedAssignments={}, assignments={}, retiredLegacy={}.",
                        migratedCodes, vouchers, migratedAssignments, assignments, retiredLegacy);
            }
        } catch (Exception e) {
            log.debug("[DataInitializer] Skip partner voucher catalog data: {}", e.getMessage());
        }
    }

    private int updateQuietly(JdbcTemplate jdbcTemplate, String sql) {
        try {
            return jdbcTemplate.update(sql);
        } catch (Exception e) {
            log.debug("[DataInitializer] Skip SQL maintenance step: {}", e.getMessage());
            return 0;
        }
    }

    private int updateQuietly(JdbcTemplate jdbcTemplate, String sql, Object... args) {
        try {
            return jdbcTemplate.update(sql, args);
        } catch (Exception e) {
            log.debug("[DataInitializer] Skip SQL maintenance step: {}", e.getMessage());
            return 0;
        }
    }

    private void normalizeLegacyPaymentMethods(JdbcTemplate jdbcTemplate) {
        try {
            String oldVnpayMethod = "VNPAY_" + "DEMO";
            int updated = jdbcTemplate.update(
                    "UPDATE payments SET payment_method = ? WHERE payment_method = ?",
                    "VNPAY", oldVnpayMethod);
            if (updated > 0) {
                log.info("[DataInitializer] Normalized {} old payment method rows.", updated);
            }
        } catch (Exception e) {
            log.debug("[DataInitializer] Skip payment method normalization: {}", e.getMessage());
        }
    }

    private void normalizeVisibleSeedLabels(JdbcTemplate jdbcTemplate) {
        try {
            int updated = 0;
            updated += jdbcTemplate.update(
                    "UPDATE accommodations SET name = 'Da Lat Mountain Boutique Hotel' " +
                            "WHERE name = '[PENDING DEMO] Da Lat Mountain Boutique Hotel'");
            updated += jdbcTemplate.update(
                    "UPDATE accommodations SET name = 'Da Lat Sunrise Guesthouse', " +
                            "description = 'Listing bị Admin từ chối do ảnh đại diện và thông tin pháp lý chưa đạt yêu cầu.', " +
                            "address = '12 Đường Hoa Ban, Phường 3' " +
                            "WHERE name = '[REJECTED DEMO] Da Lat Fake Hotel' OR name = 'Da Lat Fake Hotel'");
            updated += jdbcTemplate.update(
                    "UPDATE rooms SET commission_rate_override = 20.00 " +
                            "WHERE room_code IN ('TLP-VIP', 'TMG-PRE') AND (commission_rate_override IS NULL OR commission_rate_override <> 20.00)");
            updated += jdbcTemplate.update(
                    "UPDATE admin_action_logs SET details = REPLACE(details, 'Da Lat Fake Hotel', 'Da Lat Sunrise Guesthouse') " +
                            "WHERE details LIKE '%Da Lat Fake Hotel%'");
            updated += jdbcTemplate.update(
                    "UPDATE support_tickets SET subject = 'Muốn gắn voucher nhưng không thấy phòng/căn của tôi', " +
                            "description = 'Tôi vào /partner/vouchers để gắn voucher do Admin phát hành, nhưng không thấy phòng/căn phù hợp. ' " +
                            "WHERE subject = 'Muốn tạo voucher nhưng không thấy Cơ sở lưu trú của tôi' " +
                            "OR description LIKE '%Voucher theo cơ sở%'");
            if (updated > 0) {
                log.info("[DataInitializer] Normalized {} visible demo labels/commission examples.", updated);
            }
        } catch (Exception e) {
            log.debug("[DataInitializer] Skip visible label normalization: {}", e.getMessage());
        }
    }

    private void normalizeLegacyBookingHoldNotes(JdbcTemplate jdbcTemplate) {
        try {
            int updated = 0;
            String bookingNote = "VNPAY đã ghi nhận thanh toán. TravelMate đã giữ phòng/căn trên hệ thống.";
            String paymentNote = "VNPAY ghi nhận thành công. TravelMate đã giữ phòng/căn trên hệ thống.";
            String legacyHoldWhere =
                    "note IS NOT NULL AND (" +
                    "note LIKE '%Xác nhận giữ phòng%' " +
                    "OR note LIKE '%Xác nh%n gi% ph%' " +
                    "OR note LIKE '%Partner%đã giữ phòng%' " +
                    "OR note LIKE '%partner%đã giữ phòng%'" +
                    ")";

            updated += jdbcTemplate.update(
                    "UPDATE bookings SET note = ? WHERE " + legacyHoldWhere,
                    bookingNote);
            updated += jdbcTemplate.update(
                    "UPDATE payments SET note = ? WHERE " + legacyHoldWhere,
                    paymentNote);

            if (updated > 0) {
                log.info("[DataInitializer] Normalized {} legacy booking hold notes.", updated);
            }
        } catch (Exception e) {
            log.debug("[DataInitializer] Skip legacy booking hold note normalization: {}", e.getMessage());
        }
    }

    private void normalizeSeedImageUrls(JdbcTemplate jdbcTemplate) {
        try {
            int updated = 0;
            List<SeedRoomGallery> roomGalleries = seedRoomImageGalleries();
            for (SeedImagePatch patch : seedAccommodationImagePatches()) {
                updated += jdbcTemplate.update(
                        "UPDATE accommodations SET thumbnail_url = ? " +
                                "WHERE name = ? AND (thumbnail_url IS NULL OR thumbnail_url <> ?)",
                        patch.imageUrl(), patch.key(), patch.imageUrl());
            }
            for (SeedRoomGallery gallery : roomGalleries) {
                String primaryImageUrl = gallery.imageUrls().get(0);
                updated += jdbcTemplate.update(
                        "UPDATE rooms SET image_url = ? " +
                                "WHERE room_code = ? AND (image_url IS NULL OR image_url <> ?)",
                        primaryImageUrl, gallery.key(), primaryImageUrl);
            }

            String roomCodes = sqlInListForRoomGalleries(roomGalleries);
            updated += updateQuietly(jdbcTemplate,
                    "DELETE ri FROM room_images ri " +
                            "JOIN rooms r ON r.id = ri.room_id " +
                            "WHERE r.room_code IN (" + roomCodes + ")");
            for (SeedRoomGallery gallery : roomGalleries) {
                for (int i = 0; i < gallery.imageUrls().size(); i++) {
                    updated += updateQuietly(jdbcTemplate,
                            "INSERT INTO room_images (room_id, image_url, caption, sort_order, is_primary, created_at, updated_at) " +
                                    "SELECT r.id, ?, CONCAT(r.room_name, ' - ảnh ', ?), ?, ?, NOW(), NOW() " +
                                    "FROM rooms r WHERE r.room_code = ?",
                            gallery.imageUrls().get(i), i + 1, i, i == 0 ? 1 : 0, gallery.key());
                }
            }
            if (updated > 0) {
                log.info("[DataInitializer] Normalized {} seed accommodation/room gallery image links.", updated);
            }
        } catch (Exception e) {
            log.debug("[DataInitializer] Skip seed image normalization: {}", e.getMessage());
        }
    }

    private List<SeedImagePatch> seedAccommodationImagePatches() {
        return List.of(
                new SeedImagePatch("Tulip Hotel 2 Dalat", "/media/accommodations/demo/resort-exterior.jpg"),
                new SeedImagePatch("TravelMate Grand Hotel", "/media/accommodations/demo/travelmate-grand-hotel-cover.jpg"),
                new SeedImagePatch("Da Lat Mountain Boutique Hotel", "/media/accommodations/demo/da-lat-mountain-boutique-hotel-cover.jpg"),
                new SeedImagePatch("Da Lat Sunrise Guesthouse", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg"),
                new SeedImagePatch("InterContinental Nha Trang", "/media/amenities/demo/hotel-bedroom.jpg"),
                new SeedImagePatch("Novotel Đà Nẵng Premier", "/media/accommodations/demo/novotel-da-nang-premier-cover.jpg"),
                new SeedImagePatch("La Siesta Hội An Resort & Spa", "/media/accommodations/demo/la-siesta-hoi-an-resort-spa-cover.jpg"),
                new SeedImagePatch("Sofitel Legend Metropole Hà Nội", "/media/accommodations/demo/sofitel-legend-metropole-ha-noi-cover.jpg"),
                new SeedImagePatch("Sapa Cloud Valley Hotel", "/media/accommodations/demo/sapa-cloud-valley-hotel-cover.jpg"),
                new SeedImagePatch("New World Sài Gòn Hotel", "/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg"),
                new SeedImagePatch("Pullman Vũng Tàu", "/media/accommodations/demo/pullman-vung-tau-cover.jpg"),
                new SeedImagePatch("The Anam Villa Nha Trang", "/media/accommodations/demo/the-anam-villa-nha-trang-cover.jpg"),
                new SeedImagePatch("Ba Na Hills Forest Villa", "/media/accommodations/demo/ba-na-hills-forest-villa-cover.jpg"),
                new SeedImagePatch("Pine Hill Villa Đà Lạt", "/media/accommodations/demo/pine-hill-villa-da-lat-cover.jpg"),
                new SeedImagePatch("Sunset Beach Villa Phú Quốc", "/media/accommodations/demo/sapa-valley-homestay-cover.jpg"),
                new SeedImagePatch("Hoa Lư Riverside Homestay", "/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg"),
                new SeedImagePatch("Hoa Lu Riverside Homestay", "/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg"),
                new SeedImagePatch("Mộc Nhiên Garden Homestay Đà Lạt", "/media/accommodations/demo/moc-nhien-garden-homestay-da-lat-cover.jpg"),
                new SeedImagePatch("Tam Cốc Garden Homestay", "/media/accommodations/demo/tam-coc-garden-homestay-cover.jpg"),
                new SeedImagePatch("Sapa Valley Homestay", "/media/accommodations/demo/sapa-valley-homestay-cover.jpg"),
                new SeedImagePatch("Vinpearl Resort & Spa Nha Trang", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg"),
                new SeedImagePatch("Furama Resort Đà Nẵng", "/media/accommodations/demo/furama-resort-da-nang-cover.jpg"),
                new SeedImagePatch("Sunset Pearl Resort Phú Quốc", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg"),
                new SeedImagePatch("Legacy Bay Resort Hạ Long", "/media/accommodations/demo/legacy-bay-resort-ha-long-cover.jpg"),
                new SeedImagePatch("Azerai Cần Thơ Resort", "/media/accommodations/demo/azerai-can-tho-resort-cover.jpg"),
                new SeedImagePatch("TTC Resort Mũi Né", "/media/accommodations/demo/ttc-resort-mui-ne-cover.jpg")
        );
    }

    private List<SeedImagePatch> seedRoomImagePatches() {
        return List.of(
                new SeedImagePatch("TLP-STD", "/media/rooms/demo/tulip-hotel-2-dalat-r201.jpg"),
                new SeedImagePatch("TLP-SUP", "/media/rooms/demo/tulip-hotel-2-dalat-r204.jpg"),
                new SeedImagePatch("TLP-FAM", "/media/rooms/demo/tulip-hotel-2-dalat-tlp-fam.jpg"),
                new SeedImagePatch("TLP-VIP", "/media/accommodations/demo/sofitel-legend-metropole-ha-noi-cover.jpg"),
                new SeedImagePatch("R201", "/media/rooms/demo/tulip-hotel-2-dalat-r201.jpg"),
                new SeedImagePatch("R202", "/media/rooms/demo/tulip-hotel-2-dalat-r202.jpg"),
                new SeedImagePatch("R203", "/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg"),
                new SeedImagePatch("R204", "/media/rooms/demo/tulip-hotel-2-dalat-r204.jpg"),
                new SeedImagePatch("TMG-DLX", "/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg"),
                new SeedImagePatch("TMG-PRE", "/media/rooms/demo/tulip-hotel-2-dalat-r202.jpg"),
                new SeedImagePatch("TMG-FAM", "/media/accommodations/demo/hotel-exterior.jpg"),
                new SeedImagePatch("TMG-PRE2", "/media/rooms/demo/pullman-vung-tau-pvt-std.jpg"),
                new SeedImagePatch("R301", "/media/accommodations/demo/da-lat-mountain-boutique-hotel-cover.jpg"),
                new SeedImagePatch("R302", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg"),
                new SeedImagePatch("R303", "/media/amenities/demo/hotel-bedroom.jpg"),
                new SeedImagePatch("R304", "/media/rooms/demo/travelmate-grand-hotel-r304.jpg"),
                new SeedImagePatch("ICN-STD", "/media/rooms/demo/tulip-hotel-2-dalat-r201.jpg"),
                new SeedImagePatch("ICN-DLX", "/media/rooms/demo/travelmate-grand-hotel-r304.jpg"),
                new SeedImagePatch("ICN-SUI", "/media/rooms/demo/tulip-hotel-2-dalat-r202.jpg"),
                new SeedImagePatch("NVD-STD", "/media/rooms/demo/novotel-da-nang-premier-nvd-std.jpg"),
                new SeedImagePatch("NVD-DLX", "/media/amenities/demo/hotel-pool.jpg"),
                new SeedImagePatch("NVD-FAM", "/media/rooms/demo/novotel-da-nang-premier-nvd-fam.jpg"),
                new SeedImagePatch("LSH-STD", "/media/rooms/demo/la-siesta-hoi-an-resort-spa-lsh-std.jpg"),
                new SeedImagePatch("LSH-DLX", "/media/rooms/demo/la-siesta-hoi-an-resort-spa-lsh-dlx.jpg"),
                new SeedImagePatch("LSH-SUI", "/media/rooms/demo/la-siesta-hoi-an-resort-spa-lsh-sui.jpg"),
                new SeedImagePatch("SLM-PRE", "/media/accommodations/demo/hotel-exterior.jpg"),
                new SeedImagePatch("SLM-GRA", "/media/accommodations/demo/lata-shared-dining-area.jpg"),
                new SeedImagePatch("SLM-FAM", "/media/accommodations/demo/lata-shared-corridor.jpg"),
                new SeedImagePatch("SPC-STD", "/media/accommodations/demo/resort-exterior.jpg"),
                new SeedImagePatch("SPC-DLX", "/media/accommodations/demo/lata-cover-room-hero.jpg"),
                new SeedImagePatch("NWS-STD", "/media/rooms/demo/tulip-hotel-2-dalat-tlp-fam.jpg"),
                new SeedImagePatch("NWS-DLX", "/media/rooms/demo/tulip-hotel-2-dalat-r204.jpg"),
                new SeedImagePatch("PVT-STD", "/media/rooms/demo/pullman-vung-tau-pvt-std.jpg"),
                new SeedImagePatch("PVT-DLX", "/media/rooms/demo/pullman-vung-tau-pvt-dlx.jpg"),
                new SeedImagePatch("ANM-GDN", "/media/rooms/demo/the-anam-villa-nha-trang-anm-gdn.jpg"),
                new SeedImagePatch("ANM-BCH", "/media/rooms/demo/ba-na-hills-forest-villa-v101.jpg"),
                new SeedImagePatch("ANM-FAM", "/media/rooms/demo/sapa-valley-homestay-svh-dlx.jpg"),
                new SeedImagePatch("BNH-BNG", "/media/amenities/demo/homestay-garden.jpg"),
                new SeedImagePatch("BNH-TWN", "/media/accommodations/demo/villa-exterior.jpg"),
                new SeedImagePatch("BNH-SUI", "/media/rooms/demo/ba-na-hills-forest-villa-v102.jpg"),
                new SeedImagePatch("V101", "/media/rooms/demo/ba-na-hills-forest-villa-v101.jpg"),
                new SeedImagePatch("V102", "/media/rooms/demo/ba-na-hills-forest-villa-v102.jpg"),
                new SeedImagePatch("PHV-DLX", "/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg"),
                new SeedImagePatch("PHV-FAM", "/media/amenities/demo/homestay-garden.jpg"),
                new SeedImagePatch("SBV-SEA", "/media/rooms/demo/sunset-beach-villa-phu-quoc-sbv-sea.jpg"),
                new SeedImagePatch("SBV-POOL", "/media/rooms/demo/sunset-beach-villa-phu-quoc-sbv-pool.jpg"),
                new SeedImagePatch("HLR-STD", "/media/rooms/demo/sapa-valley-homestay-svh-dlx.jpg"),
                new SeedImagePatch("HLR-DLX", "/media/rooms/demo/sapa-valley-homestay-svh-std.jpg"),
                new SeedImagePatch("HLR-FAM", "/media/rooms/demo/hoa-lu-riverside-homestay-hlr-fam.jpg"),
                new SeedImagePatch("HS101", "/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg"),
                new SeedImagePatch("HS102", "/media/amenities/demo/homestay-garden.jpg"),
                new SeedImagePatch("MND-STD", "/media/rooms/demo/tam-coc-garden-homestay-tcg-fam.jpg"),
                new SeedImagePatch("MND-ATT", "/media/accommodations/demo/homestay-exterior.jpg"),
                new SeedImagePatch("MND-FAM", "/media/rooms/demo/tam-coc-garden-homestay-tcg-std.jpg"),
                new SeedImagePatch("TCG-STD", "/media/rooms/demo/tam-coc-garden-homestay-tcg-std.jpg"),
                new SeedImagePatch("TCG-FAM", "/media/rooms/demo/tam-coc-garden-homestay-tcg-fam.jpg"),
                new SeedImagePatch("SVH-STD", "/media/rooms/demo/sapa-valley-homestay-svh-std.jpg"),
                new SeedImagePatch("SVH-DLX", "/media/rooms/demo/sapa-valley-homestay-svh-dlx.jpg"),
                new SeedImagePatch("VNT-DLX", "/media/rooms/demo/sunset-pearl-resort-phu-quoc-spq-sea.jpg"),
                new SeedImagePatch("VNT-SUI", "/media/accommodations/demo/ttc-resort-mui-ne-cover.jpg"),
                new SeedImagePatch("VNT-VIL", "/media/rooms/demo/ttc-resort-mui-ne-ttc-dlx.jpg"),
                new SeedImagePatch("FDN-DLX", "/media/accommodations/demo/novotel-da-nang-premier-cover.jpg"),
                new SeedImagePatch("FDN-BCH", "/media/rooms/demo/resort-room.jpg"),
                new SeedImagePatch("FDN-FAM", "/media/amenities/demo/hotel-pool.jpg"),
                new SeedImagePatch("RS101", "/media/amenities/demo/hotel-pool.jpg"),
                new SeedImagePatch("RS102", "/media/rooms/demo/furama-resort-da-nang-rs102.jpg"),
                new SeedImagePatch("SPQ-DLX", "/media/accommodations/demo/travelmate-grand-hotel-cover.jpg"),
                new SeedImagePatch("SPQ-SEA", "/media/rooms/demo/sunset-pearl-resort-phu-quoc-spq-sea.jpg"),
                new SeedImagePatch("LBR-DLX", "/media/accommodations/demo/sapa-cloud-valley-hotel-cover.jpg"),
                new SeedImagePatch("LBR-SUI", "/media/rooms/demo/legacy-bay-resort-ha-long-lbr-sui.jpg"),
                new SeedImagePatch("AZC-DLX", "/media/accommodations/demo/novotel-da-nang-premier-cover.jpg"),
                new SeedImagePatch("AZC-SUI", "/media/accommodations/demo/furama-resort-da-nang-cover.jpg"),
                new SeedImagePatch("TTC-DLX", "/media/rooms/demo/ttc-resort-mui-ne-ttc-dlx.jpg"),
                new SeedImagePatch("TTC-FAM", "/media/accommodations/demo/resort-exterior.jpg")
        );
    }

    private List<SeedRoomGallery> seedRoomImageGalleries() {
        return List.of(
                new SeedRoomGallery("TLP-STD", List.of("/media/rooms/demo/tulip-hotel-2-dalat-r201.jpg", "/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r204.jpg")),
                new SeedRoomGallery("TLP-SUP", List.of("/media/rooms/demo/tulip-hotel-2-dalat-r204.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r201.jpg", "/media/accommodations/demo/sofitel-legend-metropole-ha-noi-cover.jpg")),
                new SeedRoomGallery("TLP-FAM", List.of("/media/rooms/demo/tulip-hotel-2-dalat-tlp-fam.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r202.jpg", "/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg")),
                new SeedRoomGallery("TLP-VIP", List.of("/media/accommodations/demo/sofitel-legend-metropole-ha-noi-cover.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-tlp-fam.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r201.jpg")),
                new SeedRoomGallery("R201", List.of("/media/rooms/demo/tulip-hotel-2-dalat-r201.jpg", "/media/accommodations/demo/resort-exterior.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r202.jpg")),
                new SeedRoomGallery("R202", List.of("/media/rooms/demo/tulip-hotel-2-dalat-r202.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r204.jpg", "/media/accommodations/demo/sofitel-legend-metropole-ha-noi-cover.jpg")),
                new SeedRoomGallery("R203", List.of("/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg", "/media/accommodations/demo/sofitel-legend-metropole-ha-noi-cover.jpg", "/media/accommodations/demo/resort-exterior.jpg")),
                new SeedRoomGallery("R204", List.of("/media/rooms/demo/tulip-hotel-2-dalat-r204.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-tlp-fam.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r201.jpg")),
                new SeedRoomGallery("TMG-DLX", List.of("/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg", "/media/rooms/demo/pullman-vung-tau-pvt-std.jpg", "/media/accommodations/demo/travelmate-grand-hotel-cover.jpg")),
                new SeedRoomGallery("TMG-PRE", List.of("/media/rooms/demo/tulip-hotel-2-dalat-r202.jpg", "/media/accommodations/demo/travelmate-grand-hotel-cover.jpg", "/media/accommodations/demo/da-lat-mountain-boutique-hotel-cover.jpg")),
                new SeedRoomGallery("TMG-FAM", List.of("/media/accommodations/demo/hotel-exterior.jpg", "/media/rooms/demo/travelmate-grand-hotel-r304.jpg", "/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg")),
                new SeedRoomGallery("TMG-PRE2", List.of("/media/rooms/demo/pullman-vung-tau-pvt-std.jpg", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg", "/media/amenities/demo/hotel-bedroom.jpg")),
                new SeedRoomGallery("R301", List.of("/media/accommodations/demo/da-lat-mountain-boutique-hotel-cover.jpg", "/media/rooms/demo/travelmate-grand-hotel-r304.jpg", "/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg")),
                new SeedRoomGallery("R302", List.of("/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg", "/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg", "/media/accommodations/demo/hotel-exterior.jpg")),
                new SeedRoomGallery("R303", List.of("/media/amenities/demo/hotel-bedroom.jpg", "/media/accommodations/demo/travelmate-grand-hotel-cover.jpg", "/media/accommodations/demo/da-lat-mountain-boutique-hotel-cover.jpg")),
                new SeedRoomGallery("R304", List.of("/media/rooms/demo/travelmate-grand-hotel-r304.jpg", "/media/accommodations/demo/hotel-exterior.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r202.jpg")),
                new SeedRoomGallery("ICN-STD", List.of("/media/rooms/demo/tulip-hotel-2-dalat-r201.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r202.jpg", "/media/amenities/demo/hotel-bedroom.jpg")),
                new SeedRoomGallery("ICN-DLX", List.of("/media/rooms/demo/travelmate-grand-hotel-r304.jpg", "/media/amenities/demo/hotel-bedroom.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r201.jpg")),
                new SeedRoomGallery("ICN-SUI", List.of("/media/rooms/demo/tulip-hotel-2-dalat-r202.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r201.jpg", "/media/amenities/demo/hotel-bedroom.jpg")),
                new SeedRoomGallery("NVD-STD", List.of("/media/rooms/demo/novotel-da-nang-premier-nvd-std.jpg", "/media/rooms/demo/novotel-da-nang-premier-nvd-fam.jpg", "/media/accommodations/demo/novotel-da-nang-premier-cover.jpg")),
                new SeedRoomGallery("NVD-DLX", List.of("/media/amenities/demo/hotel-pool.jpg", "/media/accommodations/demo/novotel-da-nang-premier-cover.jpg", "/media/rooms/demo/novotel-da-nang-premier-nvd-fam.jpg")),
                new SeedRoomGallery("NVD-FAM", List.of("/media/rooms/demo/novotel-da-nang-premier-nvd-fam.jpg", "/media/amenities/demo/hotel-pool.jpg", "/media/rooms/demo/novotel-da-nang-premier-nvd-std.jpg")),
                new SeedRoomGallery("LSH-STD", List.of("/media/rooms/demo/la-siesta-hoi-an-resort-spa-lsh-std.jpg", "/media/rooms/demo/la-siesta-hoi-an-resort-spa-lsh-sui.jpg", "/media/accommodations/demo/la-siesta-hoi-an-resort-spa-cover.jpg")),
                new SeedRoomGallery("LSH-DLX", List.of("/media/rooms/demo/la-siesta-hoi-an-resort-spa-lsh-dlx.jpg", "/media/rooms/demo/la-siesta-hoi-an-resort-spa-lsh-sui.jpg", "/media/accommodations/demo/la-siesta-hoi-an-resort-spa-cover.jpg")),
                new SeedRoomGallery("LSH-SUI", List.of("/media/rooms/demo/la-siesta-hoi-an-resort-spa-lsh-sui.jpg", "/media/rooms/demo/la-siesta-hoi-an-resort-spa-lsh-dlx.jpg", "/media/rooms/demo/la-siesta-hoi-an-resort-spa-lsh-std.jpg")),
                new SeedRoomGallery("SLM-PRE", List.of("/media/accommodations/demo/hotel-exterior.jpg", "/media/accommodations/demo/sofitel-legend-metropole-ha-noi-cover.jpg", "/media/accommodations/demo/lata-shared-corridor.jpg")),
                new SeedRoomGallery("SLM-GRA", List.of("/media/accommodations/demo/lata-shared-dining-area.jpg", "/media/accommodations/demo/sofitel-legend-metropole-ha-noi-cover.jpg", "/media/accommodations/demo/lata-shared-corridor.jpg")),
                new SeedRoomGallery("SLM-FAM", List.of("/media/accommodations/demo/lata-shared-corridor.jpg", "/media/accommodations/demo/lata-shared-dining-area.jpg", "/media/accommodations/demo/hotel-exterior.jpg")),
                new SeedRoomGallery("SPC-STD", List.of("/media/accommodations/demo/resort-exterior.jpg", "/media/accommodations/demo/sapa-cloud-valley-hotel-cover.jpg", "/media/accommodations/demo/lata-cover-room-hero.jpg")),
                new SeedRoomGallery("SPC-DLX", List.of("/media/accommodations/demo/lata-cover-room-hero.jpg", "/media/accommodations/demo/resort-exterior.jpg", "/media/accommodations/demo/sapa-cloud-valley-hotel-cover.jpg")),
                new SeedRoomGallery("NWS-STD", List.of("/media/rooms/demo/tulip-hotel-2-dalat-tlp-fam.jpg", "/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-r204.jpg")),
                new SeedRoomGallery("NWS-DLX", List.of("/media/rooms/demo/tulip-hotel-2-dalat-r204.jpg", "/media/rooms/demo/tulip-hotel-2-dalat-tlp-fam.jpg", "/media/accommodations/demo/new-world-sai-gon-hotel-cover.jpg")),
                new SeedRoomGallery("PVT-STD", List.of("/media/rooms/demo/pullman-vung-tau-pvt-std.jpg", "/media/accommodations/demo/pullman-vung-tau-cover.jpg", "/media/rooms/demo/pullman-vung-tau-pvt-dlx.jpg")),
                new SeedRoomGallery("PVT-DLX", List.of("/media/rooms/demo/pullman-vung-tau-pvt-dlx.jpg", "/media/accommodations/demo/pullman-vung-tau-cover.jpg", "/media/rooms/demo/pullman-vung-tau-pvt-std.jpg")),
                new SeedRoomGallery("ANM-GDN", List.of("/media/rooms/demo/the-anam-villa-nha-trang-anm-gdn.jpg", "/media/accommodations/demo/the-anam-villa-nha-trang-cover.jpg", "/media/rooms/demo/ba-na-hills-forest-villa-v101.jpg")),
                new SeedRoomGallery("ANM-BCH", List.of("/media/rooms/demo/ba-na-hills-forest-villa-v101.jpg", "/media/rooms/demo/sapa-valley-homestay-svh-dlx.jpg", "/media/rooms/demo/the-anam-villa-nha-trang-anm-gdn.jpg")),
                new SeedRoomGallery("ANM-FAM", List.of("/media/rooms/demo/sapa-valley-homestay-svh-dlx.jpg", "/media/rooms/demo/the-anam-villa-nha-trang-anm-gdn.jpg", "/media/accommodations/demo/the-anam-villa-nha-trang-cover.jpg")),
                new SeedRoomGallery("BNH-BNG", List.of("/media/amenities/demo/homestay-garden.jpg", "/media/rooms/demo/ba-na-hills-forest-villa-v102.jpg", "/media/accommodations/demo/villa-exterior.jpg")),
                new SeedRoomGallery("BNH-TWN", List.of("/media/accommodations/demo/villa-exterior.jpg", "/media/accommodations/demo/ba-na-hills-forest-villa-cover.jpg", "/media/amenities/demo/homestay-garden.jpg")),
                new SeedRoomGallery("BNH-SUI", List.of("/media/rooms/demo/ba-na-hills-forest-villa-v102.jpg", "/media/amenities/demo/homestay-garden.jpg", "/media/accommodations/demo/villa-exterior.jpg")),
                new SeedRoomGallery("V101", List.of("/media/rooms/demo/ba-na-hills-forest-villa-v101.jpg", "/media/accommodations/demo/villa-exterior.jpg", "/media/rooms/demo/ba-na-hills-forest-villa-v102.jpg")),
                new SeedRoomGallery("V102", List.of("/media/rooms/demo/ba-na-hills-forest-villa-v102.jpg", "/media/accommodations/demo/villa-exterior.jpg", "/media/rooms/demo/ba-na-hills-forest-villa-v101.jpg")),
                new SeedRoomGallery("PHV-DLX", List.of("/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg", "/media/accommodations/demo/pine-hill-villa-da-lat-cover.jpg", "/media/amenities/demo/homestay-garden.jpg")),
                new SeedRoomGallery("PHV-FAM", List.of("/media/amenities/demo/homestay-garden.jpg", "/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg", "/media/accommodations/demo/pine-hill-villa-da-lat-cover.jpg")),
                new SeedRoomGallery("SBV-SEA", List.of("/media/rooms/demo/sunset-beach-villa-phu-quoc-sbv-sea.jpg", "/media/accommodations/demo/sapa-valley-homestay-cover.jpg", "/media/rooms/demo/sunset-beach-villa-phu-quoc-sbv-pool.jpg")),
                new SeedRoomGallery("SBV-POOL", List.of("/media/rooms/demo/sunset-beach-villa-phu-quoc-sbv-pool.jpg", "/media/rooms/demo/sunset-beach-villa-phu-quoc-sbv-sea.jpg", "/media/accommodations/demo/sapa-valley-homestay-cover.jpg")),
                new SeedRoomGallery("HLR-STD", List.of("/media/rooms/demo/sapa-valley-homestay-svh-dlx.jpg", "/media/amenities/demo/homestay-garden.jpg", "/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg")),
                new SeedRoomGallery("HLR-DLX", List.of("/media/rooms/demo/sapa-valley-homestay-svh-std.jpg", "/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg", "/media/amenities/demo/homestay-garden.jpg")),
                new SeedRoomGallery("HLR-FAM", List.of("/media/rooms/demo/hoa-lu-riverside-homestay-hlr-fam.jpg", "/media/amenities/demo/homestay-garden.jpg", "/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg")),
                new SeedRoomGallery("HS101", List.of("/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg", "/media/rooms/demo/sapa-valley-homestay-svh-dlx.jpg", "/media/amenities/demo/homestay-garden.jpg")),
                new SeedRoomGallery("HS102", List.of("/media/amenities/demo/homestay-garden.jpg", "/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg", "/media/accommodations/demo/hoa-lu-riverside-homestay-cover.jpg")),
                new SeedRoomGallery("MND-STD", List.of("/media/rooms/demo/tam-coc-garden-homestay-tcg-fam.jpg", "/media/accommodations/demo/moc-nhien-garden-homestay-da-lat-cover.jpg", "/media/accommodations/demo/homestay-exterior.jpg")),
                new SeedRoomGallery("MND-ATT", List.of("/media/accommodations/demo/homestay-exterior.jpg", "/media/accommodations/demo/moc-nhien-garden-homestay-da-lat-cover.jpg", "/media/rooms/demo/tam-coc-garden-homestay-tcg-std.jpg")),
                new SeedRoomGallery("MND-FAM", List.of("/media/rooms/demo/tam-coc-garden-homestay-tcg-std.jpg", "/media/accommodations/demo/moc-nhien-garden-homestay-da-lat-cover.jpg", "/media/accommodations/demo/homestay-exterior.jpg")),
                new SeedRoomGallery("TCG-STD", List.of("/media/rooms/demo/tam-coc-garden-homestay-tcg-std.jpg", "/media/rooms/demo/tam-coc-garden-homestay-tcg-fam.jpg", "/media/accommodations/demo/tam-coc-garden-homestay-cover.jpg")),
                new SeedRoomGallery("TCG-FAM", List.of("/media/rooms/demo/tam-coc-garden-homestay-tcg-fam.jpg", "/media/rooms/demo/tam-coc-garden-homestay-tcg-std.jpg", "/media/accommodations/demo/tam-coc-garden-homestay-cover.jpg")),
                new SeedRoomGallery("SVH-STD", List.of("/media/rooms/demo/sapa-valley-homestay-svh-std.jpg", "/media/rooms/demo/sapa-valley-homestay-svh-dlx.jpg", "/media/accommodations/demo/sapa-valley-homestay-cover.jpg")),
                new SeedRoomGallery("SVH-DLX", List.of("/media/rooms/demo/sapa-valley-homestay-svh-dlx.jpg", "/media/accommodations/demo/sapa-valley-homestay-cover.jpg", "/media/rooms/demo/sapa-valley-homestay-svh-std.jpg")),
                new SeedRoomGallery("VNT-DLX", List.of("/media/rooms/demo/sunset-pearl-resort-phu-quoc-spq-sea.jpg", "/media/accommodations/demo/ttc-resort-mui-ne-cover.jpg", "/media/rooms/demo/ttc-resort-mui-ne-ttc-dlx.jpg")),
                new SeedRoomGallery("VNT-SUI", List.of("/media/accommodations/demo/ttc-resort-mui-ne-cover.jpg", "/media/rooms/demo/sunset-pearl-resort-phu-quoc-spq-sea.jpg", "/media/rooms/demo/ttc-resort-mui-ne-ttc-dlx.jpg")),
                new SeedRoomGallery("VNT-VIL", List.of("/media/rooms/demo/ttc-resort-mui-ne-ttc-dlx.jpg", "/media/accommodations/demo/ttc-resort-mui-ne-cover.jpg", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg")),
                new SeedRoomGallery("FDN-DLX", List.of("/media/accommodations/demo/novotel-da-nang-premier-cover.jpg", "/media/rooms/demo/furama-resort-da-nang-rs102.jpg", "/media/accommodations/demo/furama-resort-da-nang-cover.jpg")),
                new SeedRoomGallery("FDN-BCH", List.of("/media/rooms/demo/resort-room.jpg", "/media/accommodations/demo/novotel-da-nang-premier-cover.jpg", "/media/amenities/demo/hotel-pool.jpg")),
                new SeedRoomGallery("FDN-FAM", List.of("/media/amenities/demo/hotel-pool.jpg", "/media/rooms/demo/resort-room.jpg", "/media/accommodations/demo/novotel-da-nang-premier-cover.jpg")),
                new SeedRoomGallery("RS101", List.of("/media/amenities/demo/hotel-pool.jpg", "/media/amenities/demo/hotel-pool.jpg", "/media/rooms/demo/furama-resort-da-nang-rs102.jpg")),
                new SeedRoomGallery("RS102", List.of("/media/rooms/demo/furama-resort-da-nang-rs102.jpg", "/media/rooms/demo/resort-room.jpg", "/media/accommodations/demo/novotel-da-nang-premier-cover.jpg")),
                new SeedRoomGallery("SPQ-DLX", List.of("/media/accommodations/demo/travelmate-grand-hotel-cover.jpg", "/media/rooms/demo/sunset-pearl-resort-phu-quoc-spq-sea.jpg", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg")),
                new SeedRoomGallery("SPQ-SEA", List.of("/media/rooms/demo/sunset-pearl-resort-phu-quoc-spq-sea.jpg", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg", "/media/accommodations/demo/travelmate-grand-hotel-cover.jpg")),
                new SeedRoomGallery("LBR-DLX", List.of("/media/accommodations/demo/sapa-cloud-valley-hotel-cover.jpg", "/media/rooms/demo/legacy-bay-resort-ha-long-lbr-sui.jpg", "/media/accommodations/demo/legacy-bay-resort-ha-long-cover.jpg")),
                new SeedRoomGallery("LBR-SUI", List.of("/media/rooms/demo/legacy-bay-resort-ha-long-lbr-sui.jpg", "/media/accommodations/demo/legacy-bay-resort-ha-long-cover.jpg", "/media/accommodations/demo/sapa-cloud-valley-hotel-cover.jpg")),
                new SeedRoomGallery("AZC-DLX", List.of("/media/accommodations/demo/novotel-da-nang-premier-cover.jpg", "/media/accommodations/demo/furama-resort-da-nang-cover.jpg", "/media/accommodations/demo/azerai-can-tho-resort-cover.jpg")),
                new SeedRoomGallery("AZC-SUI", List.of("/media/accommodations/demo/furama-resort-da-nang-cover.jpg", "/media/accommodations/demo/azerai-can-tho-resort-cover.jpg", "/media/accommodations/demo/novotel-da-nang-premier-cover.jpg")),
                new SeedRoomGallery("TTC-DLX", List.of("/media/rooms/demo/ttc-resort-mui-ne-ttc-dlx.jpg", "/media/accommodations/demo/ttc-resort-mui-ne-cover.jpg", "/media/accommodations/demo/resort-exterior.jpg")),
                new SeedRoomGallery("TTC-FAM", List.of("/media/accommodations/demo/resort-exterior.jpg", "/media/rooms/demo/ttc-resort-mui-ne-ttc-dlx.jpg", "/media/accommodations/demo/ttc-resort-mui-ne-cover.jpg")),
                new SeedRoomGallery("LATA-STD", List.of("/media/amenities/demo/hotel-bedroom.jpg", "/media/rooms/demo/novotel-da-nang-premier-nvd-std.jpg", "/media/accommodations/demo/pullman-vung-tau-cover.jpg")),
                new SeedRoomGallery("LATA-DLX", List.of("/media/accommodations/demo/da-lat-mountain-boutique-hotel-cover.jpg", "/media/rooms/demo/pullman-vung-tau-pvt-dlx.jpg", "/media/rooms/demo/pullman-vung-tau-pvt-std.jpg")),
                new SeedRoomGallery("LATA-FAM", List.of("/media/rooms/demo/travelmate-grand-hotel-r304.jpg", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg", "/media/amenities/demo/hotel-bedroom.jpg")),
                new SeedRoomGallery("LATA-SUI", List.of("/media/accommodations/demo/lata-shared-dining-area.jpg", "/media/accommodations/demo/da-lat-mountain-boutique-hotel-cover.jpg", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg")),
                new SeedRoomGallery("R101", List.of("/media/amenities/demo/hotel-bedroom.jpg", "/media/rooms/demo/novotel-da-nang-premier-nvd-std.jpg", "/media/accommodations/demo/pullman-vung-tau-cover.jpg")),
                new SeedRoomGallery("R102", List.of("/media/accommodations/demo/da-lat-mountain-boutique-hotel-cover.jpg", "/media/rooms/demo/pullman-vung-tau-pvt-dlx.jpg", "/media/rooms/demo/pullman-vung-tau-pvt-std.jpg")),
                new SeedRoomGallery("R103", List.of("/media/rooms/demo/travelmate-grand-hotel-r304.jpg", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg", "/media/amenities/demo/hotel-bedroom.jpg")),
                new SeedRoomGallery("R104", List.of("/media/accommodations/demo/lata-shared-dining-area.jpg", "/media/accommodations/demo/da-lat-mountain-boutique-hotel-cover.jpg", "/media/accommodations/demo/da-lat-sunrise-guesthouse-cover.jpg"))
        );
    }

    private String sqlInListForRoomGalleries(List<SeedRoomGallery> galleries) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < galleries.size(); i++) {
            if (i > 0) {
                builder.append(", ");
            }
            builder.append(sqlLiteral(galleries.get(i).key()));
        }
        return builder.toString();
    }

    private String sqlLiteral(String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    private record SeedImagePatch(String key, String imageUrl) {
    }

    private record SeedRoomGallery(String key, List<String> imageUrls) {
    }

    /**
     * Chuyen cac snapshot cu cua don coc ve quy tac moi:
     * commission tinh tren tong don goc voi DEPOSIT_30, con payout van dua tren so tien online TravelMate da thu.
     * Rate da snapshot van duoc giu nguyen de khong thay doi thoa thuan cu.
     */
    private void normalizeOnlineDepositCommissionSnapshots(JdbcTemplate jdbcTemplate) {
        String effectiveRate =
                "COALESCE(b.commission_rate_snapshot, " +
                "COALESCE(r.commission_rate_override / 100, " +
                "CASE a.property_type WHEN 'HOTEL' THEN 0.15 WHEN 'RESORT' THEN 0.18 " +
                "WHEN 'VILLA' THEN 0.12 WHEN 'HOMESTAY' THEN 0.10 ELSE 0.10 END))";
        String orderTotal = "COALESCE(b.total_before_discount, b.total_amount, COALESCE(b.paid_amount, 0))";
        String commissionBase = orderTotal;
        String partnerVoucher =
                "CASE WHEN b.voucher_cost_bearer = 'PARTNER' THEN COALESCE(b.discount_amount, 0) ELSE 0 END";
        String remaining =
                "GREATEST(" + orderTotal + " - COALESCE(b.paid_amount, 0), 0)";
        String noOnsiteCollection =
                "b.payment_status = 'DEPOSIT_FORFEITED' OR b.booking_status IN ('CANCELLED', 'NO_SHOW')";
        String normalizedRemaining =
                "CASE WHEN " + noOnsiteCollection + " THEN COALESCE(b.remaining_amount, 0) " +
                "ELSE " + remaining + " END";
        String onsite =
                "CASE WHEN " + noOnsiteCollection + " THEN 0 ELSE " + remaining + " END";
        String commission = "ROUND(" + commissionBase + " * " + effectiveRate + ", 0)";
        try {
            int updated = jdbcTemplate.update(
                    "UPDATE bookings b " +
                    "JOIN rooms r ON r.id = b.room_id " +
                    "JOIN accommodations a ON a.id = b.accommodation_id " +
                    "SET b.commission_rate_snapshot = " + effectiveRate + ", " +
                    "b.commission_source_snapshot = COALESCE(b.commission_source_snapshot, " +
                    "CASE WHEN r.commission_rate_override IS NOT NULL THEN 'ROOM_OVERRIDE' ELSE 'PROPERTY_TYPE_DEFAULT' END), " +
                    "b.commission_base_amount = " + commissionBase + ", " +
                    "b.commission_amount_snapshot = " + commission + ", " +
                    "b.partner_voucher_amount_snapshot = " + partnerVoucher + ", " +
                    "b.admin_voucher_amount_snapshot = CASE WHEN b.voucher_cost_bearer = 'ADMIN' " +
                    "THEN COALESCE(b.discount_amount, 0) ELSE 0 END, " +
                    "b.partner_payout_snapshot = COALESCE(b.paid_amount, 0) - " +
                    commission + " - " + partnerVoucher + ", " +
                    "b.remaining_amount = " + normalizedRemaining + ", " +
                    "b.online_paid_amount_snapshot = COALESCE(b.paid_amount, 0), " +
                    "b.onsite_amount_snapshot = " + onsite + " " +
                    "WHERE b.payment_option = 'DEPOSIT_30' " +
                    "AND (b.booking_source IS NULL OR b.booking_source = 'ONLINE') " +
                    "AND (b.commission_rate_snapshot IS NULL " +
                    "OR COALESCE(b.commission_base_amount, -1) <> " + commissionBase + " " +
                    "OR COALESCE(b.commission_amount_snapshot, -1) <> " + commission + " " +
                    "OR COALESCE(b.partner_payout_snapshot, -1) <> COALESCE(b.paid_amount, 0) - " +
                    commission + " - " + partnerVoucher + " " +
                    "OR COALESCE(b.remaining_amount, -1) <> " + normalizedRemaining + " " +
                    "OR COALESCE(b.online_paid_amount_snapshot, -1) <> COALESCE(b.paid_amount, 0) " +
                    "OR COALESCE(b.onsite_amount_snapshot, -1) <> " + onsite + ")");
            if (updated > 0) {
                log.info("[DataInitializer] Converted {} online deposit snapshots to gross-order commission rule.", updated);
            }
        } catch (Exception e) {
            log.debug("[DataInitializer] Skip online deposit snapshot normalization: {}", e.getMessage());
        }
    }

    /**
     * Chuyen snapshot cua don thanh toan 100% ve cung quy tac: commission tinh
     * tren tong don goc truoc voucher; remaining cua FULL_PAYMENT luon la 0.
     */
    private void normalizeOnlineFullPaymentCommissionSnapshots(JdbcTemplate jdbcTemplate) {
        String effectiveRate =
                "COALESCE(b.commission_rate_snapshot, " +
                "COALESCE(r.commission_rate_override / 100, " +
                "CASE a.property_type WHEN 'HOTEL' THEN 0.15 WHEN 'RESORT' THEN 0.18 " +
                "WHEN 'VILLA' THEN 0.12 WHEN 'HOMESTAY' THEN 0.10 ELSE 0.10 END))";
        String orderTotal = "COALESCE(b.total_before_discount, b.total_amount, COALESCE(b.paid_amount, 0))";
        String partnerVoucher =
                "CASE WHEN b.voucher_cost_bearer = 'PARTNER' THEN COALESCE(b.discount_amount, 0) ELSE 0 END";
        String commission = "ROUND(" + orderTotal + " * " + effectiveRate + ", 0)";
        try {
            int updated = jdbcTemplate.update(
                    "UPDATE bookings b " +
                    "JOIN rooms r ON r.id = b.room_id " +
                    "JOIN accommodations a ON a.id = b.accommodation_id " +
                    "SET b.commission_rate_snapshot = " + effectiveRate + ", " +
                    "b.commission_source_snapshot = COALESCE(b.commission_source_snapshot, " +
                    "CASE WHEN r.commission_rate_override IS NOT NULL THEN 'ROOM_OVERRIDE' ELSE 'PROPERTY_TYPE_DEFAULT' END), " +
                    "b.commission_base_amount = " + orderTotal + ", " +
                    "b.commission_amount_snapshot = " + commission + ", " +
                    "b.partner_voucher_amount_snapshot = " + partnerVoucher + ", " +
                    "b.admin_voucher_amount_snapshot = CASE WHEN b.voucher_cost_bearer = 'ADMIN' " +
                    "THEN COALESCE(b.discount_amount, 0) ELSE 0 END, " +
                    "b.partner_payout_snapshot = COALESCE(b.paid_amount, 0) - " +
                    commission + " - " + partnerVoucher + ", " +
                    "b.remaining_amount = 0, " +
                    "b.online_paid_amount_snapshot = COALESCE(b.paid_amount, 0), " +
                    "b.onsite_amount_snapshot = 0 " +
                    "WHERE b.payment_option = 'FULL_PAYMENT' " +
                    "AND COALESCE(b.paid_amount, 0) > 0 " +
                    "AND (b.booking_source IS NULL OR b.booking_source = 'ONLINE') " +
                    "AND (b.commission_rate_snapshot IS NULL " +
                    "OR COALESCE(b.commission_base_amount, -1) <> " + orderTotal + " " +
                    "OR COALESCE(b.commission_amount_snapshot, -1) <> " + commission + " " +
                    "OR COALESCE(b.partner_payout_snapshot, -1) <> COALESCE(b.paid_amount, 0) - " +
                    commission + " - " + partnerVoucher + " " +
                    "OR COALESCE(b.remaining_amount, -1) <> 0 " +
                    "OR COALESCE(b.online_paid_amount_snapshot, -1) <> COALESCE(b.paid_amount, 0) " +
                    "OR COALESCE(b.onsite_amount_snapshot, -1) <> 0)");
            if (updated > 0) {
                log.info("[DataInitializer] Converted {} full-payment snapshots to gross-order commission rule.", updated);
            }
        } catch (Exception e) {
            log.debug("[DataInitializer] Skip full-payment snapshot normalization: {}", e.getMessage());
        }
    }

    /**
     * Chuan hoa toan bo danh gia va diem trung binh noi luu tru ve thang thong nhat 1-5 sao.
     * Chay idempotent mot lan tren he thong cu de quy doi du lieu 10 diem truoc day ve 1-5 sao.
     */
    private void normalizeLegacyReviewRatings(JdbcTemplate jdbcTemplate) {
        final String migrationKey = "review-rating-score-to-stars-v2";
        try {
            jdbcTemplate.execute(
                    "CREATE TABLE IF NOT EXISTS data_migration_flags (" +
                    "migration_key VARCHAR(100) NOT NULL PRIMARY KEY, " +
                    "applied_at DATETIME(6) NOT NULL)");

            Integer applied = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM data_migration_flags WHERE migration_key = ?",
                    Integer.class,
                    migrationKey);
            if (applied != null && applied > 0) {
                return;
            }

            int updatedReviews = 0;
            Integer legacyReviewCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM reviews WHERE rating > 5",
                    Integer.class);
            if (legacyReviewCount != null && legacyReviewCount > 0) {
                updatedReviews = jdbcTemplate.update(
                        "UPDATE reviews SET rating = LEAST(5, GREATEST(1, ROUND(rating / 2.0))) WHERE rating > 5");
            }

            int updatedSeedRatings = 0;
            Integer legacyAccCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM accommodations WHERE rating > 5.0",
                    Integer.class);
            if (legacyAccCount != null && legacyAccCount > 0) {
                updatedSeedRatings = jdbcTemplate.update(
                        "UPDATE accommodations SET rating = ROUND(rating / 2.0, 1) WHERE rating > 5.0");
            }

            jdbcTemplate.update(
                    "UPDATE accommodations a " +
                    "JOIN (" +
                    "SELECT r.accommodation_id, " +
                    "SUM(CASE WHEN COALESCE(r.is_hidden, 0) = 0 THEN 1 ELSE 0 END) AS visible_review_count, " +
                    "ROUND(COALESCE(AVG(CASE WHEN COALESCE(r.is_hidden, 0) = 0 THEN r.rating END), 0.0), 1) AS average_rating " +
                    "FROM reviews r GROUP BY r.accommodation_id" +
                    ") s ON s.accommodation_id = a.id " +
                    "SET a.rating = s.average_rating, a.review_count = s.visible_review_count");

            if (updatedReviews > 0 || updatedSeedRatings > 0) {
                log.info("[DataInitializer] Normalized {} reviews and {} accommodation ratings to 1-5 star scale.",
                        updatedReviews, updatedSeedRatings);
            }

            jdbcTemplate.update(
                    "INSERT INTO data_migration_flags (migration_key, applied_at) VALUES (?, NOW(6))",
                    migrationKey);
        } catch (Exception e) {
            log.debug("[DataInitializer] Skip review rating normalization: {}", e.getMessage());
        }
    }

    private void initHotels(AccommodationRepository repo, User owner) {
        Accommodation h1 = new Accommodation();
        h1.setName("LATA Hotel & Apartments"); h1.setAddress("15 Phan Bội Châu, P1");
        h1.setCity("Đà Lạt"); h1.setPropertyType(PropertyType.HOTEL);
        h1.setApprovalStatus(ApprovalStatus.APPROVED); h1.setOwner(owner);
        h1.setThumbnailUrl("/media/accommodations/demo/lata-cover-room-hero.jpg"); h1.setRating(4.3);
        h1.setReviewCount(771); h1.setStarRating(4);
        h1.setDescription("Khách sạn hiện đại trung tâm Đà Lạt, cách chợ đêm 500m.");
        h1.setRooms(List.of(
            createRoom("R101","Phòng Tiêu Chuẩn King","1 giường King",2,new BigDecimal("650000"),5,"/media/amenities/demo/hotel-bedroom.jpg","Phòng tiêu chuẩn view thành phố.",h1,RoomCategory.STANDARD,null),
            createRoom("R102","Phòng Deluxe Đôi","2 giường đơn",3,new BigDecimal("850000"),4,"/media/accommodations/demo/da-lat-mountain-boutique-hotel-cover.jpg","Phòng Deluxe ban công, minibar.",h1,RoomCategory.DELUXE,null),
            createRoom("R103","Phòng Gia Đình","King + đơn",4,new BigDecimal("1200000"),3,"/media/rooms/demo/travelmate-grand-hotel-r304.jpg","Phòng rộng view núi, bồn tắm.",h1,RoomCategory.FAMILY,new BigDecimal("12.00")),
            createRoom("R104","Suite Cao Cấp","1 King size",2,new BigDecimal("1800000"),2,"/media/accommodations/demo/lata-shared-dining-area.jpg","Suite jacuzzi, view toàn cảnh.",h1,RoomCategory.SUITE,new BigDecimal("20.00"))
        ));
        repo.save(h1);

        Accommodation h2 = new Accommodation();
        h2.setName("Tulip Hotel 2 Dalat"); h2.setAddress("56 Bùi Thị Xuân, P2");
        h2.setCity("Đà Lạt"); h2.setPropertyType(PropertyType.HOTEL);
        h2.setApprovalStatus(ApprovalStatus.APPROVED); h2.setOwner(owner);
        h2.setThumbnailUrl("/media/accommodations/demo/hotel-exterior.jpg"); h2.setRating(4.1);
        h2.setReviewCount(456); h2.setStarRating(3);
        h2.setDescription("Khách sạn 3 sao phong cách Châu Âu, gần hồ Xuân Hương.");
        h2.setRooms(List.of(
            createRoom("R201","Standard Twin","2 giường đơn",2,new BigDecimal("480000"),6,"/media/amenities/demo/hotel-bedroom.jpg","Phòng sạch sẽ, wifi.",h2,RoomCategory.STANDARD,null),
            createRoom("R202","Superior Double","1 giường đôi",2,new BigDecimal("620000"),5,"/media/amenities/demo/hotel-bedroom.jpg","Ban công nhỏ nhìn ra phố.",h2,RoomCategory.DELUXE,null),
            createRoom("R203","Gia Đình Rộng","Đôi + 2 đơn",5,new BigDecimal("1050000"),3,"/media/amenities/demo/hotel-bedroom.jpg","Phòng lớn 4-5 người.",h2,RoomCategory.FAMILY,new BigDecimal("12.00")),
            createRoom("R204","VIP Panorama","1 King",2,new BigDecimal("1500000"),2,"/media/amenities/demo/hotel-bedroom.jpg","View 360, bồn tắm nóng.",h2,RoomCategory.VIP,new BigDecimal("20.00"))
        ));
        repo.save(h2);

        Accommodation h3 = new Accommodation();
        h3.setName("TravelMate Grand Hotel"); h3.setAddress("88 Nguyễn Chí Thanh, P6");
        h3.setCity("Đà Lạt"); h3.setPropertyType(PropertyType.HOTEL);
        h3.setApprovalStatus(ApprovalStatus.APPROVED); h3.setOwner(owner);
        h3.setThumbnailUrl("/media/accommodations/demo/hotel-exterior.jpg"); h3.setRating(4.6);
        h3.setReviewCount(1205); h3.setStarRating(5);
        h3.setDescription("Khách sạn 5 sao sang trọng trên đồi thông, spa cao cấp.");
        h3.setRooms(List.of(
            createRoom("R301","Deluxe Garden View","1 King",2,new BigDecimal("1200000"),8,"/media/amenities/demo/hotel-bedroom.jpg","View vườn thông, ban công.",h3,RoomCategory.DELUXE,null),
            createRoom("R302","Premium Valley View","King/2đơn",3,new BigDecimal("1650000"),5,"/media/amenities/demo/hotel-bedroom.jpg","View thung lũng, phòng tắm kính.",h3,RoomCategory.VIP,new BigDecimal("20.00")),
            createRoom("R303","Family Grand Suite","2 King",5,new BigDecimal("2800000"),3,"/media/amenities/demo/hotel-bedroom.jpg","2 phòng ngủ, bếp đầy đủ.",h3,RoomCategory.FAMILY,new BigDecimal("12.00")),
            createRoom("R304","Presidential Suite","1 King lớn",2,new BigDecimal("5500000"),1,"/media/amenities/demo/hotel-bedroom.jpg","Suite lớn nhất, jacuzzi, xông hơi.",h3,RoomCategory.SUITE,new BigDecimal("20.00"))
        ));
        repo.save(h3);
        log.info("[DataInitializer] Initialized 3 hotels for HOTEL partner.");
    }

    private void initVillas(AccommodationRepository repo, User owner) {
        Accommodation v1 = new Accommodation();
        v1.setName("Ba Na Hills Forest Villa"); v1.setAddress("Núi Chúa, Hòa Ninh");
        v1.setCity("Đà Nẵng"); v1.setPropertyType(PropertyType.VILLA);
        v1.setApprovalStatus(ApprovalStatus.APPROVED); v1.setOwner(owner);
        v1.setThumbnailUrl("/media/accommodations/demo/villa-exterior.jpg"); v1.setRating(4.5);
        v1.setReviewCount(320); v1.setStarRating(5);
        v1.setDescription("Villa rừng thông tuyệt đẹp tại Bà Nà Hills, view núi hùng vĩ.");
        v1.setRooms(List.of(
            createRoom("V101","Phòng ngủ đôi Villa","1 King",2,new BigDecimal("2500000"),3,"/media/amenities/demo/villa-bedroom.jpg","Phòng ngủ riêng view rừng.",v1,RoomCategory.DELUXE,null),
            createRoom("V102","Villa Master Suite","1 King lớn",4,new BigDecimal("4500000"),2,"/media/amenities/demo/villa-bedroom.jpg","Suite riêng hồ bơi, spa.",v1,RoomCategory.SUITE,new BigDecimal("10.00"))
        ));
        repo.save(v1);
        log.info("[DataInitializer] Initialized 1 villa for VILLA partner.");
    }

    private void initHomestays(AccommodationRepository repo, User owner) {
        Accommodation hs1 = new Accommodation();
        hs1.setName("Hoa Lu Riverside Homestay"); hs1.setAddress("Thôn Hoa Lư, xã Ninh Hải");
        hs1.setCity("Ninh Bình"); hs1.setPropertyType(PropertyType.HOMESTAY);
        hs1.setApprovalStatus(ApprovalStatus.APPROVED); hs1.setOwner(owner);
        hs1.setThumbnailUrl("/media/accommodations/demo/homestay-exterior.jpg"); hs1.setRating(4.4);
        hs1.setReviewCount(215); hs1.setStarRating(3);
        hs1.setDescription("Homestay ven sông Hoàng Long, không khí trong lành, ăn sáng miễn phí.");
        hs1.setRooms(List.of(
            createRoom("HS101","Phòng Deluxe Riêng","1 Queen",2,new BigDecimal("650000"),4,"/media/amenities/demo/homestay-bedroom.jpg","Phòng riêng view sông.",hs1,RoomCategory.DELUXE,null),
            createRoom("HS102","Phòng Gia Đình","2 tầng",5,new BigDecimal("950000"),2,"/media/amenities/demo/homestay-bedroom.jpg","Phòng gia đình bếp nhỏ.",hs1,RoomCategory.FAMILY,null)
        ));
        repo.save(hs1);
        log.info("[DataInitializer] Initialized 1 homestay for HOMESTAY partner.");
    }

    private void initResorts(AccommodationRepository repo, User owner) {
        Accommodation r1 = new Accommodation();
        r1.setName("Furama Resort Đà Nẵng"); r1.setAddress("68 Hồ Xuân Hương, Mỹ An");
        r1.setCity("Đà Nẵng"); r1.setPropertyType(PropertyType.RESORT);
        r1.setApprovalStatus(ApprovalStatus.APPROVED); r1.setOwner(owner);
        r1.setThumbnailUrl("/media/accommodations/demo/resort-exterior.jpg"); r1.setRating(4.6);
        r1.setReviewCount(890); r1.setStarRating(5);
        r1.setDescription("Resort 5 sao bên bờ biển Mỹ Khê, hồ bơi vô cực, spa đẳng cấp.");
        r1.setRooms(List.of(
            createRoom("RS101","Deluxe Ocean View","1 King",2,new BigDecimal("3200000"),6,"/media/rooms/demo/resort-room.jpg","View biển, bãi tắm riêng.",r1,RoomCategory.DELUXE,null),
            createRoom("RS102","Premium Pool Villa","1 King",2,new BigDecimal("5800000"),3,"/media/rooms/demo/resort-room.jpg","Villa hồ bơi riêng.",r1,RoomCategory.VIP,new BigDecimal("12.00"))
        ));
        repo.save(r1);
        log.info("[DataInitializer] Initialized 1 resort for RESORT partner.");
    }

    private void initMissingDefaultAccommodations(AccommodationRepository accommodationRepository,
                                               RoomRepository roomRepository,
                                               User partnerHotel,
                                               User partnerResort,
                                               User partnerVilla,
                                               User partnerHomestay) {
        initDefaultAccommodationIfMissing(accommodationRepository, roomRepository, partnerHotel,
                "InterContinental Nha Trang",
                "32-34 Trần Phú, Lộc Thọ", "Nha Trang",
                "Khách sạn 5 sao quốc tế tọa lạc ngay trung tâm bãi biển Trần Phú, view biển toàn cảnh.",
                "/media/accommodations/demo/hotel-exterior.jpg",
                PropertyType.HOTEL, 5, 4.5, 1456,
                List.of(
                        new RoomSpec("ICN-STD", "Superior City View", "1 giường King", 2, "1850000", 10,
                                "Phòng 32m² hướng thành phố, tiện nghi chuẩn 5 sao.", "/media/amenities/demo/hotel-bedroom.jpg", RoomCategory.STANDARD),
                        new RoomSpec("ICN-DLX", "Deluxe Ocean Front", "1 giường King cỡ lớn", 2, "3200000", 6,
                                "Phòng 42m² hướng biển, ban công riêng ngắm bình minh trên vịnh Nha Trang.", "/media/amenities/demo/hotel-bedroom.jpg", RoomCategory.DELUXE)
                ));

        initDefaultAccommodationIfMissing(accommodationRepository, roomRepository, partnerHotel,
                "Novotel Đà Nẵng Premier",
                "36 Bạch Đằng, Hải Châu", "Đà Nẵng",
                "Khách sạn 4 sao hiện đại tọa lạc bên sông Hàn, cách bãi biển Mỹ Khê 5 phút.",
                "/media/accommodations/demo/hotel-exterior.jpg",
                PropertyType.HOTEL, 4, 4.4, 2103,
                List.of(
                        new RoomSpec("NVD-STD", "Standard River View", "1 giường Queen", 2, "1100000", 12,
                                "Phòng 28m² hướng sông Hàn, view cầu Rồng lung linh về đêm.", "/media/amenities/demo/hotel-bedroom.jpg", RoomCategory.STANDARD),
                        new RoomSpec("NVD-DLX", "Deluxe Premium", "1 giường King", 2, "1650000", 8,
                                "Phòng 35m², tầng cao, bao gồm bữa sáng buffet.", "/media/amenities/demo/hotel-bedroom.jpg", RoomCategory.DELUXE)
                ));

        initDefaultAccommodationIfMissing(accommodationRepository, roomRepository, partnerHotel,
                "Sofitel Legend Metropole Hà Nội",
                "15 Ngô Quyền, Tràng Tiền, Hoàn Kiếm", "Hà Nội",
                "Khách sạn lịch sử 5 sao nằm tại trung tâm quận Hoàn Kiếm, kiến trúc Pháp cổ điển.",
                "/media/accommodations/demo/hotel-exterior.jpg",
                PropertyType.HOTEL, 5, 4.7, 3201,
                List.of(
                        new RoomSpec("SLM-PRE", "Premium Room", "1 giường King", 2, "4500000", 8,
                                "Phòng 32m² khu Historical Wing, nội thất gỗ cổ điển.", "/media/amenities/demo/hotel-bedroom.jpg", RoomCategory.DELUXE),
                        new RoomSpec("SLM-FAM", "Family Heritage", "2 giường Queen", 4, "7800000", 2,
                                "Phòng gia đình 52m², hai phòng ngủ, view Hồ Hoàn Kiếm.", "/media/amenities/demo/hotel-bedroom.jpg", RoomCategory.FAMILY)
                ));

        initDefaultAccommodationIfMissing(accommodationRepository, roomRepository, partnerVilla,
                "Pine Hill Villa Đà Lạt",
                "12 Hoàng Hoa Thám, Phường 10", "Đà Lạt",
                "Villa riêng giữa đồi thông Đà Lạt, có bếp, sân BBQ và phòng khách rộng cho nhóm gia đình.",
                "/media/accommodations/demo/villa-exterior.jpg",
                PropertyType.VILLA, 4, 4.5, 216,
                List.of(
                        new RoomSpec("PHV-DLX", "Deluxe Pine Villa", "2 giường Queen", 4, "2400000", 3,
                                "Căn villa 2 phòng ngủ nhìn ra đồi thông, phù hợp gia đình nhỏ.", "/media/amenities/demo/villa-bedroom.jpg", RoomCategory.DELUXE),
                        new RoomSpec("PHV-FAM", "Family BBQ Villa", "3 giường Queen", 6, "3600000", 2,
                                "Căn villa sân vườn, bếp riêng và khu BBQ ngoài trời.", "/media/amenities/demo/villa-bedroom.jpg", RoomCategory.FAMILY)
                ));

        initDefaultAccommodationIfMissing(accommodationRepository, roomRepository, partnerVilla,
                "Sunset Beach Villa Phú Quốc",
                "Bãi Trường, Dương Tơ", "Phú Quốc",
                "Villa biển phía tây Phú Quốc, thích hợp nhóm bạn và gia đình muốn nghỉ dưỡng riêng tư.",
                "/media/accommodations/demo/villa-exterior.jpg",
                PropertyType.VILLA, 5, 4.6, 334,
                List.of(
                        new RoomSpec("SBV-SEA", "Sea Breeze Villa", "2 giường King", 4, "4200000", 3,
                                "Villa hai phòng ngủ gần biển, có ban công ngắm hoàng hôn.", "/media/amenities/demo/villa-bedroom.jpg", RoomCategory.VIP),
                        new RoomSpec("SBV-POOL", "Private Pool Villa", "3 giường King", 6, "6800000", 1,
                                "Villa hồ bơi riêng cho nhóm lớn, có bếp và phòng khách.", "/media/amenities/demo/villa-bedroom.jpg", RoomCategory.SUITE)
                ));

        initDefaultAccommodationIfMissing(accommodationRepository, roomRepository, partnerHomestay,
                "Tam Cốc Garden Homestay",
                "Đội 3, Văn Lâm, Ninh Hải", "Ninh Bình",
                "Homestay gần bến Tam Cốc, view núi đá vôi, có xe đạp miễn phí và bữa sáng địa phương.",
                "/media/accommodations/demo/homestay-exterior.jpg",
                PropertyType.HOMESTAY, 3, 4.4, 189,
                List.of(
                        new RoomSpec("TCG-STD", "Phòng Vườn Tiêu Chuẩn", "1 giường Queen", 2, "420000", 5,
                                "Phòng riêng nhìn ra vườn, phù hợp khách đi cặp đôi.", "/media/amenities/demo/homestay-bedroom.jpg", RoomCategory.STANDARD),
                        new RoomSpec("TCG-FAM", "Phòng Gia Đình Tam Cốc", "2 giường Queen", 4, "720000", 3,
                                "Phòng gia đình rộng, có ban công nhìn núi đá vôi.", "/media/amenities/demo/homestay-bedroom.jpg", RoomCategory.FAMILY)
                ));

        initDefaultAccommodationIfMissing(accommodationRepository, roomRepository, partnerHomestay,
                "Sapa Valley Homestay",
                "Lao Chải, Sa Pa", "Sa Pa",
                "Homestay bản làng nhìn ra thung lũng Mường Hoa, phù hợp du khách thích trekking và trải nghiệm địa phương.",
                "/media/accommodations/demo/homestay-exterior.jpg",
                PropertyType.HOMESTAY, 3, 4.4, 241,
                List.of(
                        new RoomSpec("SVH-STD", "Phòng Gỗ View Núi", "1 giường đôi", 2, "380000", 6,
                                "Phòng gỗ đơn giản, có cửa sổ nhìn ruộng bậc thang.", "/media/amenities/demo/homestay-bedroom.jpg", RoomCategory.STANDARD),
                        new RoomSpec("SVH-DLX", "Deluxe Valley Room", "1 giường King", 2, "620000", 4,
                                "Phòng có ban công riêng, bao gồm bữa sáng địa phương.", "/media/amenities/demo/homestay-bedroom.jpg", RoomCategory.DELUXE)
                ));

        initDefaultAccommodationIfMissing(accommodationRepository, roomRepository, partnerResort,
                "Sunset Pearl Resort Phú Quốc",
                "Bãi Trường, Dương Tơ", "Phú Quốc",
                "Resort ven biển phía tây đảo Phú Quốc, có hồ bơi ngoài trời và nhà hàng hải sản.",
                "/media/accommodations/demo/resort-exterior.jpg",
                PropertyType.RESORT, 5, 4.6, 876,
                List.of(
                        new RoomSpec("SPQ-DLX", "Deluxe Garden Room", "1 giường King", 2, "2100000", 8,
                                "Phòng 38m² hướng vườn nhiệt đới, bao gồm bữa sáng buffet.", "/media/rooms/demo/resort-room.jpg", RoomCategory.DELUXE),
                        new RoomSpec("SPQ-SEA", "Ocean Sunset Suite", "1 giường King cỡ lớn", 2, "3900000", 4,
                                "Suite 58m² hướng biển, ban công riêng ngắm hoàng hôn.", "/media/rooms/demo/resort-room.jpg", RoomCategory.SUITE)
                ));

        initDefaultAccommodationIfMissing(accommodationRepository, roomRepository, partnerResort,
                "Legacy Bay Resort Hạ Long",
                "Bãi Cháy, Hạ Long", "Quảng Ninh",
                "Resort nghỉ dưỡng bên vịnh Hạ Long, phù hợp khách tìm Quảng Ninh hoặc Hạ Long.",
                "/media/accommodations/demo/resort-exterior.jpg",
                PropertyType.RESORT, 5, 4.5, 512,
                List.of(
                        new RoomSpec("LBR-DLX", "Deluxe Bay View", "1 giường King", 2, "2600000", 7,
                                "Phòng hướng vịnh, ban công riêng và bữa sáng buffet.", "/media/rooms/demo/resort-room.jpg", RoomCategory.DELUXE),
                        new RoomSpec("LBR-SUI", "Heritage Bay Suite", "1 giường King cỡ lớn", 2, "4800000", 3,
                                "Suite tầng cao nhìn toàn cảnh vịnh Hạ Long, có phòng khách riêng.", "/media/rooms/demo/resort-room.jpg", RoomCategory.SUITE)
                ));
    }

    private void initDefaultAccommodationIfMissing(AccommodationRepository accommodationRepository,
                                                RoomRepository roomRepository,
                                                User owner,
                                                String name,
                                                String address,
                                                String city,
                                                String description,
                                                String thumbnailUrl,
                                                PropertyType propertyType,
                                                Integer starRating,
                                                Double rating,
                                                Integer reviewCount,
                                                List<RoomSpec> roomSpecs) {
        Accommodation accommodation = accommodationRepository.findFirstByNameIgnoreCase(name)
                .orElseGet(() -> {
                    Accommodation acc = new Accommodation();
                    acc.setName(name);
                    acc.setAddress(address);
                    acc.setCity(city);
                    acc.setDescription(description);
                    acc.setThumbnailUrl(thumbnailUrl);
                    acc.setPropertyType(propertyType);
                    acc.setApprovalStatus(ApprovalStatus.APPROVED);
                    acc.setOwner(owner);
                    acc.setStarRating(starRating);
                    acc.setRating(rating);
                    acc.setReviewCount(reviewCount);
                    return accommodationRepository.save(acc);
                });

        for (RoomSpec roomSpec : roomSpecs) {
            if (roomRepository.existsByRoomCode(roomSpec.code())) {
                continue;
            }
            Room room = createRoom(
                    roomSpec.code(),
                    roomSpec.name(),
                    roomSpec.bedType(),
                    roomSpec.capacity(),
                    new BigDecimal(roomSpec.price()),
                    roomSpec.availableQuantity(),
                    roomSpec.imageUrl(),
                    roomSpec.description(),
                    accommodation,
                    roomSpec.category(),
                    null);
            roomRepository.save(room);
        }
    }

    private record RoomSpec(String code, String name, String bedType, int capacity,
                            String price, int availableQuantity, String description,
                            String imageUrl, RoomCategory category) {
    }

    // ── BACKFILL HELPERS ────────────────────────────────────────────────────

    /**
     * Gán owner cho accommodation chưa có owner, theo đúng propertyType.
     */
    private void backfillOwnerByType(AccommodationRepository repo, User owner, PropertyType type) {
        List<Accommodation> unowned = repo.findByOwnerIsNullAndPropertyType(type);
        if (!unowned.isEmpty()) {
            unowned.forEach(a -> a.setOwner(owner));
            repo.saveAll(unowned);
            log.info("[DataInitializer] Backfill owner for {} {} accommodations.", unowned.size(), type.name());
        }
    }

    /**
     * Reassign accommodation bị gán nhầm owner (sai loại) về đúng partner.
     * VD: Villa bị gán vào partnerHotel → chuyển sang partnerVilla.
     */
    private void reassignWrongOwner(AccommodationRepository repo,
                                     User wrongOwner, User correctOwner, PropertyType type) {
        List<Accommodation> all = repo.findByOwner(wrongOwner);
        List<Accommodation> wrong = all.stream()
                .filter(a -> a.getPropertyType() == type)
                .toList();
        if (!wrong.isEmpty()) {
            wrong.forEach(a -> a.setOwner(correctOwner));
            repo.saveAll(wrong);
            log.info("[DataInitializer] Reassign {} {} accommodations from {} to {}.",
                    wrong.size(), type.name(), wrongOwner.getEmail(), correctOwner.getEmail());
        }
    }

    private void backfillRoomApprovalStatusIfMissing(RoomRepository roomRepository) {
        List<Room> nullStatusRooms = roomRepository.findByApprovalStatusIsNull();
        if (!nullStatusRooms.isEmpty()) {
            nullStatusRooms.forEach(r -> r.setApprovalStatus(ApprovalStatus.APPROVED));
            roomRepository.saveAll(nullStatusRooms);
            log.info("[DataInitializer] Backfill APPROVED status for {} rooms.", nullStatusRooms.size());
        }
    }

    private void backfillRoomCategoryAndCommission(RoomRepository roomRepository) {
        List<Room> rooms = roomRepository.findAll();
        long count = 0;
        for (Room r : rooms) {
            if (r.getRoomCategory() != null) continue;
            String name = r.getRoomName() != null ? r.getRoomName().toLowerCase() : "";
            if (name.contains("vip")) {
                r.setRoomCategory(RoomCategory.VIP);
                if (r.getCommissionRateOverride() == null) r.setCommissionRateOverride(new BigDecimal("20.00"));
            } else if (name.contains("suite") || name.contains("presidential")) {
                r.setRoomCategory(RoomCategory.SUITE);
                if (r.getCommissionRateOverride() == null) r.setCommissionRateOverride(new BigDecimal("20.00"));
            } else if (name.contains("gia đình") || name.contains("family") || name.contains("grand")) {
                r.setRoomCategory(RoomCategory.FAMILY);
            } else if (name.contains("deluxe") || name.contains("premium") || name.contains("superior")) {
                r.setRoomCategory(RoomCategory.DELUXE);
            } else {
                r.setRoomCategory(RoomCategory.STANDARD);
            }
            count++;
        }
        if (count > 0) {
            roomRepository.saveAll(rooms);
            log.info("[DataInitializer] Backfill RoomCategory for {} rooms.", count);
        }
    }

    private Room createRoom(String roomCode, String roomName, String bedType,
                             int capacity, BigDecimal pricePerNight, int availableQuantity,
                             String imageUrl, String description, Accommodation accommodation,
                             RoomCategory roomCategory, BigDecimal commissionRateOverride) {
        Room room = new Room();
        room.setRoomCode(roomCode);
        room.setRoomName(roomName);
        room.setBedType(bedType);
        room.setCapacity(capacity);
        room.setPricePerNight(pricePerNight);
        room.setAvailableQuantity(availableQuantity);
        room.setImageUrl(imageUrl);
        room.setDescription(description);
        room.setAccommodation(accommodation);
        room.setApprovalStatus(ApprovalStatus.APPROVED);
        room.setRoomCategory(roomCategory != null ? roomCategory : RoomCategory.STANDARD);
        room.setCommissionRateOverride(commissionRateOverride);
        return room;
    }

    /**
     * Fix settlement notes: cập nhật ghi chú quyết toán PAID theo đúng partner.
     * Loại bỏ tình trạng note ghi "Hoa Lu Homestay" nhưng partner là RESORT.
     */
    private void fixSettlementNotes(PartnerSettlementRepository repo,
                                    User partnerHotel, User partnerResort,
                                    User partnerVilla, User partnerHomestay) {
        java.util.Map<User, String[]> partnerAccomNames = new java.util.HashMap<>();

        // Tên đúng cho từng partner (Hotel)
        partnerAccomNames.put(partnerHotel, new String[]{
            "LATA Hotel", "Tulip Hotel", "TravelMate Grand Hotel",
            "Sunrise Grand Hotel", "Mường Thanh Grand", "InterContinental", "Sofitel"
        });
        // Tên đúng cho Resort
        partnerAccomNames.put(partnerResort, new String[]{
            "Vinpearl Resort", "Furama Resort", "Blue Ocean Resort", "Sunset Pearl Resort",
            "Legacy Bay Resort", "Azerai Cần Thơ Resort", "TTC Resort"
        });
        // Tên đúng cho Villa
        partnerAccomNames.put(partnerVilla, new String[]{
            "Anam Villas", "La Siesta Villa", "Ba Na Hills Forest Villa", "Green Hills Villa"
        });
        // Tên đúng cho Homestay
        partnerAccomNames.put(partnerHomestay, new String[]{
            "Hoa Lu Riverside Homestay", "Mộc Nhiên Homestay", "Mekong Homestay", "Sapa Valley Homestay"
        });

        // Tên gợi ý tốt nhất để dùng trong note cho từng partner type
        java.util.Map<User, String> partnerRepresentative = new java.util.HashMap<>();
        partnerRepresentative.put(partnerHotel, "LATA Hotel 1 booking");
        partnerRepresentative.put(partnerResort, "Vinpearl Resort 1 booking");
        partnerRepresentative.put(partnerVilla, "Anam Villas 1 booking");
        partnerRepresentative.put(partnerHomestay, "Hoa Lu Riverside Homestay 1 booking");

        java.util.List<PartnerSettlement> all = repo.findAllByOrderByCreatedAtDesc();
        int fixCount = 0;

        for (PartnerSettlement s : all) {
            User partner = s.getPartner();
            if (partner == null) continue;

            String[] correctNames = partnerAccomNames.get(partner);
            if (correctNames == null) continue;

            String note = s.getNote();
            if (note == null || note.isBlank()) continue;

            // Kiểm tra note có tên của loại lưu trú KHÁC không
            boolean contaminated = false;
            for (java.util.Map.Entry<User, String[]> entry : partnerAccomNames.entrySet()) {
                if (entry.getKey().getId().equals(partner.getId())) continue;
                for (String wrongName : entry.getValue()) {
                    if (note.contains(wrongName)) {
                        contaminated = true;
                        break;
                    }
                }
                if (contaminated) break;
            }

            if (contaminated) {
                // Tạo note mới sạch, thay thế note sai bằng ghi chú hợp lệ cho đối tác này
                String typeName = partner.getPartnerPropertyType() != null
                    ? partner.getPartnerPropertyType().name() : "property";
                s.setNote("Đã ghi nhận chi trả ngoài hệ thống cho đối tác " + partner.getName() + " (" + typeName + ").");
                fixCount++;
            }
        }

        if (fixCount > 0) {
            repo.saveAll(java.util.Collections.unmodifiableList(all));
            log.info("[DataInitializer] Fixed {} settlement notes with mismatched property data.", fixCount);
        }
    }
}

