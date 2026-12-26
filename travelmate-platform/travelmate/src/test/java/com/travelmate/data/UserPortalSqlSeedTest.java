package com.travelmate.data;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TravelMate.sql — Bộ dữ liệu MySQL đầy đủ duy nhất (35 bảng)")
class UserPortalSqlSeedTest {

    private static final Path DB_SQL = Path.of("../database/TravelMate.sql");
    private static final Path BACKUP_SCRIPT = Path.of("../database/scripts/backup-mysql.ps1");
    private static final Path RESTORE_SCRIPT = Path.of("../database/scripts/restore-mysql.ps1");
    private static final Path VERIFY_SCRIPT = Path.of("../database/scripts/verify-mysql.ps1");

    @Test
    @DisplayName("File SQL chính chứa đủ 35 bảng nghiệp vụ bao gồm Tour, Giá trẻ em và Tùy chọn người dùng")
    void masterSqlContainsAll35EcosystemTablesWithoutTempTables() throws IOException {
        String lower = Files.readString(DB_SQL).toLowerCase(Locale.ROOT);

        List<String> expectedTables = List.of(
                "accommodations", "admin_action_logs", "amenities", "bookings",
                "data_migration_flags", "notifications", "partner_settlements",
                "partner_wallet_transactions", "partner_wallets", "partner_withdrawal_requests",
                "password_reset_tokens", "payments", "reviews", "room_amenities",
                "room_child_age_rules", "room_images", "room_voucher_assignments", "rooms",
                "support_tickets", "tour_accommodation_links", "tour_bookings",
                "tour_categories", "tour_departures", "tour_destinations",
                "tour_itinerary_days", "tour_passengers", "tour_reviews",
                "tour_stay_segments", "tours", "travel_destinations",
                "travel_posts", "trip_orders", "user_travel_preferences",
                "users", "vouchers"
        );

        for (String table : expectedTables) {
            assertThat(lower)
                    .as("Master SQL must define table %s", table)
                    .contains("create table `" + table + "`");
        }
        assertThat(lower).doesNotContain("tour_accommodation_links_backup_20261212");
        assertThat(lower).contains("insert into `room_voucher_assignments`");
        assertThat(lower).contains("insert into `room_images`");
        assertThat(lower).contains("insert into `room_child_age_rules`");
        assertThat(lower).contains("insert into `tours`");
        assertThat(lower).contains("insert into `tour_departures`");
    }

    @Test
    @DisplayName("Dữ liệu voucher dùng mô hình Admin phát hành, Partner gắn phòng/căn")
    void sqlSeedsAdminIssuedPartnerRoomVouchers() throws IOException {
        String sql = Files.readString(DB_SQL);

        assertThat(sql).contains("'USER_GLOBAL'");
        assertThat(sql).contains("'PARTNER_ROOM'");
        assertThat(sql).contains("STAYFLEX100", "HOTEL10", "WEEKEND15", "ROOM100K", "STAY150K", "STAY200K", "LATA20", "ANAM15");
        assertThat(sql).doesNotContain(
                "Demo Partner",
                "'PV5'",
                "'PV9'",
                "'PV10'",
                "'PV11'",
                "'PV15'",
                "'PARTNER_ACCOMMODATION'");
    }

    @Test
    @DisplayName("SQL chính đủ cột Booking/Payment VNPAY và unique index chống trùng")
    void sqlSchemaContainsBookingPaymentColumnsAndIdempotencyIndexes() throws IOException {
        String lower = Files.readString(DB_SQL).toLowerCase(Locale.ROOT);

        assertThat(lower).contains(
                "`expire_at`",
                "`commission_rate_snapshot`",
                "`commission_source_snapshot`",
                "`commission_base_amount`",
                "`commission_amount_snapshot`",
                "`online_paid_amount_snapshot`",
                "`onsite_amount_snapshot`",
                "`partner_payout_snapshot`",
                "`refund_amount`",
                "`cancellation_fee`",
                "`gateway`",
                "`vnp_txn_ref`",
                "`vnp_transaction_no`",
                "`vnp_bank_code`",
                "`vnp_response_code`",
                "`vnp_pay_date`",
                "`raw_return_payload`",
                "`raw_ipn_payload`",
                "`confirmed_from_gateway_at`",
                "uk_settlement_partner_period",
                "uk_wallet_tx_settlement_credit",
                "uk_wallet_tx_withdrawal_type");
    }

    @Test
    @DisplayName("Settlement trong SQL là kỳ tháng và đúng công thức payout")
    void sqlSeedUsesMonthlySettlementAndCorrectPayoutFormula() throws IOException {
        String sql = Files.readString(DB_SQL);
        Matcher blockMatcher = Pattern.compile("INSERT INTO `partner_settlements` VALUES ([\\s\\S]*?);").matcher(sql);
        assertThat(blockMatcher.find()).isTrue();
        String valuesBlock = blockMatcher.group(1);

        Pattern rowPattern = Pattern.compile(
                "\\(\\d+,\\d+,'(\\d{4}-\\d{2}-\\d{2})','(\\d{4}-\\d{2}-\\d{2})',(\\d+(?:\\.\\d+)?),(\\d+(?:\\.\\d+)?),(\\d+(?:\\.\\d+)?),(\\d+(?:\\.\\d+)?)");
        Matcher matcher = rowPattern.matcher(valuesBlock);
        int total = 0;

        while (matcher.find()) {
            LocalDate start = LocalDate.parse(matcher.group(1));
            LocalDate end = LocalDate.parse(matcher.group(2));
            long days = ChronoUnit.DAYS.between(start, end) + 1;
            long gross = Math.round(Double.parseDouble(matcher.group(3)));
            long commission = Math.round(Double.parseDouble(matcher.group(4)));
            long voucherDeduction = Math.round(Double.parseDouble(matcher.group(5)));
            long payout = Math.round(Double.parseDouble(matcher.group(6)));

            assertThat(days).isGreaterThanOrEqualTo(28);
            assertThat(payout).isEqualTo(gross - commission - voucherDeduction);
            total++;
        }

        assertThat(total).isGreaterThan(0);
    }

    @Test
    @DisplayName("SQL chính không lộ Gmail cá nhân, API key hoặc wording nhạy cảm")
    void sqlSeedDoesNotExposePersonalEmailsSecretsOrSensitiveWording() throws IOException {
        String lower = Files.readString(DB_SQL).toLowerCase(Locale.ROOT);

        assertThat(lower).doesNotContain(
                "@gmail.com",
                "lh3.googleusercontent.com",
                "gocspx-",
                "gsk_",
                "ai seed",
                "chatgpt",
                "giảng viên thấy",
                "thầy thấy",
                "dữ liệu giả");
    }

    @Test
    @DisplayName("Script quản trị MySQL (backup/restore/verify) trỏ đúng TravelMate.sql và SQL dùng /media/")
    void singleSqlFileAndScriptsUseMediaStoragePaths() throws IOException {
        String backup = Files.readString(BACKUP_SCRIPT);
        String restore = Files.readString(RESTORE_SCRIPT);
        String verify = Files.readString(VERIFY_SCRIPT);
        String sql = Files.readString(DB_SQL);

        assertThat(backup).contains("TravelMate.sql");
        assertThat(restore).contains("TravelMate.sql");
        assertThat(verify).contains("legacy_assets_urls_remaining", "partner_settlements");
        assertThat(sql).contains("/media/accommodations/demo/", "/media/rooms/demo/");
        assertThat(sql).doesNotContain("/assets/images/");
    }
}
