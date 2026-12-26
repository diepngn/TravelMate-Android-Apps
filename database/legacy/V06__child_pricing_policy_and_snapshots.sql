-- ============================================================================
-- TravelMate Child Pricing Policy & Snapshot Migration (V1.0)
-- Safe idempotent MySQL 8+ migration preserving historical bookings & orders.
-- IMPORTANT: Does NOT retroactively set unconfigured rooms/tours to 0 VND free,
-- and does NOT recalculate any previously created or paid orders.
-- Rollback statements provided (commented) at the end of this script.
-- ============================================================================

-- 1. Ordered child age-tier rules per Room
CREATE TABLE IF NOT EXISTS room_child_age_rules (
    id BIGINT NOT NULL AUTO_INCREMENT,
    room_id BIGINT NOT NULL,
    min_age_inclusive INT NOT NULL DEFAULT 0,
    max_age_exclusive INT NULL,
    pricing_type VARCHAR(30) NOT NULL DEFAULT 'FREE',
    fee_value DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    charge_unit VARCHAR(20) NOT NULL DEFAULT 'PER_NIGHT',
    bedding_condition VARCHAR(30) NOT NULL DEFAULT 'ANY',
    counts_toward_free_quota BIT(1) NOT NULL DEFAULT b'1',
    PRIMARY KEY (id),
    KEY idx_rcar_room_min_age (room_id, min_age_inclusive),
    CONSTRAINT fk_rcar_room FOREIGN KEY (room_id) REFERENCES rooms(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Helper procedure for idempotent column additions
DROP PROCEDURE IF EXISTS tm_add_col_if_missing;
DELIMITER $$
CREATE PROCEDURE tm_add_col_if_missing(
    IN p_table VARCHAR(64),
    IN p_col VARCHAR(64),
    IN p_def TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_col
    ) THEN
        SET @sql = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_col, '` ', p_def);
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

-- 3. Room occupancy & child policy columns
CALL tm_add_col_if_missing('rooms', 'included_adults', 'INT NULL');
CALL tm_add_col_if_missing('rooms', 'included_children', 'INT NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('rooms', 'max_adults', 'INT NULL');
CALL tm_add_col_if_missing('rooms', 'max_children', 'INT NULL');
CALL tm_add_col_if_missing('rooms', 'max_occupancy', 'INT NULL');
CALL tm_add_col_if_missing('rooms', 'extra_adult_fee', 'DECIMAL(15,0) NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('rooms', 'max_free_children', 'INT NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('rooms', 'free_child_max_age', 'INT NULL');
CALL tm_add_col_if_missing('rooms', 'adult_age_threshold', 'INT NOT NULL DEFAULT 12');
CALL tm_add_col_if_missing('rooms', 'child_policy_mode', 'VARCHAR(30) NULL');
CALL tm_add_col_if_missing('rooms', 'child_fee_value', 'DECIMAL(15,2) NOT NULL DEFAULT 0.00');
CALL tm_add_col_if_missing('rooms', 'extra_bed_available', 'BIT(1) NOT NULL DEFAULT b\'0\'');
CALL tm_add_col_if_missing('rooms', 'extra_bed_fee', 'DECIMAL(15,0) NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('rooms', 'child_policy_configured', 'BIT(1) NOT NULL DEFAULT b\'0\'');
CALL tm_add_col_if_missing('rooms', 'child_policy_version', 'INT NOT NULL DEFAULT 1');

-- 4. Tour & TourDeparture child/infant policy columns (NULL on override = inherit Tour)
CALL tm_add_col_if_missing('tours', 'base_infant_price', 'DECIMAL(15,0) NULL');
CALL tm_add_col_if_missing('tours', 'child_pricing_type', 'VARCHAR(30) NOT NULL DEFAULT \'FIXED_AMOUNT\'');
CALL tm_add_col_if_missing('tours', 'child_price_percentage', 'DECIMAL(5,2) NULL');
CALL tm_add_col_if_missing('tours', 'infant_price_percentage', 'DECIMAL(5,2) NULL');
CALL tm_add_col_if_missing('tours', 'infant_max_age', 'INT NOT NULL DEFAULT 2');
CALL tm_add_col_if_missing('tours', 'child_min_age', 'INT NOT NULL DEFAULT 2');
CALL tm_add_col_if_missing('tours', 'adult_min_age', 'INT NOT NULL DEFAULT 12');
CALL tm_add_col_if_missing('tours', 'infant_consumes_slot', 'BIT(1) NOT NULL DEFAULT b\'1\'');
CALL tm_add_col_if_missing('tours', 'child_consumes_slot', 'BIT(1) NOT NULL DEFAULT b\'1\'');
CALL tm_add_col_if_missing('tours', 'child_policy_configured', 'BIT(1) NOT NULL DEFAULT b\'0\'');
CALL tm_add_col_if_missing('tours', 'policy_version', 'INT NOT NULL DEFAULT 1');

CALL tm_add_col_if_missing('tour_departures', 'infant_price', 'DECIMAL(15,0) NULL');
CALL tm_add_col_if_missing('tour_departures', 'adult_price_override', 'DECIMAL(15,0) NULL');
CALL tm_add_col_if_missing('tour_departures', 'child_price_override', 'DECIMAL(15,0) NULL');
CALL tm_add_col_if_missing('tour_departures', 'infant_price_override', 'DECIMAL(15,0) NULL');
CALL tm_add_col_if_missing('tour_departures', 'child_price_percentage_override', 'DECIMAL(5,2) NULL');

-- 5. Booking immutable pricing & passenger age snapshots
CALL tm_add_col_if_missing('bookings', 'infants', 'INT NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('bookings', 'children_ages_json', 'VARCHAR(200) NULL');
CALL tm_add_col_if_missing('bookings', 'requested_extra_beds', 'INT NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('bookings', 'unit_price_per_night_snapshot', 'DECIMAL(15,0) NULL');
CALL tm_add_col_if_missing('bookings', 'room_base_subtotal_snapshot', 'DECIMAL(15,0) NULL');
CALL tm_add_col_if_missing('bookings', 'extra_adult_count_snapshot', 'INT NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('bookings', 'extra_adult_fee_snapshot', 'DECIMAL(15,0) NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('bookings', 'charged_child_count_snapshot', 'INT NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('bookings', 'free_child_count_snapshot', 'INT NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('bookings', 'child_surcharge_snapshot', 'DECIMAL(15,0) NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('bookings', 'extra_bed_count_snapshot', 'INT NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('bookings', 'extra_bed_fee_snapshot', 'DECIMAL(15,0) NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('bookings', 'child_policy_version_snapshot', 'INT NULL');
CALL tm_add_col_if_missing('bookings', 'pricing_policy_summary_snapshot', 'VARCHAR(500) NULL');

-- 6. TourBooking, TourPassenger & TripOrder immutable breakdown snapshots
CALL tm_add_col_if_missing('tour_passengers', 'age_at_service', 'INT NULL');

CALL tm_add_col_if_missing('tour_bookings', 'infants', 'INT NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('tour_bookings', 'children_ages_json', 'VARCHAR(200) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'unit_infant_price', 'DECIMAL(15,0) NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('tour_bookings', 'adult_subtotal', 'DECIMAL(15,0) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'child_subtotal', 'DECIMAL(15,0) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'infant_subtotal', 'DECIMAL(15,0) NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('tour_bookings', 'slots_consumed', 'INT NULL');
CALL tm_add_col_if_missing('tour_bookings', 'policy_version_snapshot', 'INT NULL');
CALL tm_add_col_if_missing('tour_bookings', 'pricing_policy_summary_snapshot', 'VARCHAR(500) NULL');

CALL tm_add_col_if_missing('trip_orders', 'adults', 'INT NOT NULL DEFAULT 1');
CALL tm_add_col_if_missing('trip_orders', 'children', 'INT NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('trip_orders', 'infants', 'INT NOT NULL DEFAULT 0');
CALL tm_add_col_if_missing('trip_orders', 'children_ages_json', 'VARCHAR(200) NULL');
CALL tm_add_col_if_missing('trip_orders', 'pricing_policy_snapshot_json', 'LONGTEXT NULL');

DROP PROCEDURE IF EXISTS tm_add_col_if_missing;

-- 7. Safe non-destructive backfill for historical snapshots ONLY where snapshots are null
UPDATE bookings b
JOIN accommodations a ON b.accommodation_id = a.id
SET b.accommodation_name_snapshot = COALESCE(b.accommodation_name_snapshot, a.name),
    b.accommodation_city_snapshot = COALESCE(b.accommodation_city_snapshot, a.city)
WHERE b.accommodation_name_snapshot IS NULL;

UPDATE bookings b
JOIN rooms r ON b.room_id = r.id
SET b.room_name_snapshot = COALESCE(b.room_name_snapshot, r.room_name)
WHERE b.room_name_snapshot IS NULL;

UPDATE tour_bookings
SET adult_subtotal = COALESCE(adult_subtotal, COALESCE(unit_adult_price, 0) * COALESCE(adults, 1)),
    child_subtotal = COALESCE(child_subtotal, COALESCE(unit_child_price, 0) * COALESCE(children, 0)),
    slots_consumed = COALESCE(slots_consumed, COALESCE(total_guests, 1))
WHERE adult_subtotal IS NULL OR child_subtotal IS NULL OR slots_consumed IS NULL;

-- ============================================================================
-- ROLLBACK REFERENCE (Manual use only)
-- DROP TABLE IF EXISTS room_child_age_rules;
-- ALTER TABLE rooms DROP COLUMN ...;
-- ALTER TABLE tours DROP COLUMN ...;
-- ALTER TABLE tour_departures DROP COLUMN ...;
-- ALTER TABLE bookings DROP COLUMN ...;
-- ALTER TABLE tour_passengers DROP COLUMN age_at_service;
-- ALTER TABLE tour_bookings DROP COLUMN ...;
-- ALTER TABLE trip_orders DROP COLUMN ...;
-- ============================================================================
