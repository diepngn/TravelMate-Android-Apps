-- ============================================================================
-- TravelMate Tour & TripOrder Ecosystem Migration (Stage 1: Schema + Snapshots)
-- Idempotent MySQL 8+ migration & backfill preserving all existing records.
-- Rollback section included at bottom (commented out for safety).
-- ============================================================================

-- 1. Tour Categories
CREATE TABLE IF NOT EXISTS tour_categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(60) NOT NULL,
    name VARCHAR(150) NOT NULL,
    slug VARCHAR(180) NOT NULL,
    description VARCHAR(500) NULL,
    display_order INT NOT NULL DEFAULT 0,
    active BIT(1) NOT NULL DEFAULT b'1',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_tour_category_code UNIQUE (code),
    CONSTRAINT uk_tour_category_slug UNIQUE (slug)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Ordered Multi-Destination Stops per Tour
CREATE TABLE IF NOT EXISTS tour_destinations (
    tour_id BIGINT NOT NULL,
    destination_id BIGINT NOT NULL,
    stop_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (tour_id, stop_order),
    CONSTRAINT fk_td_tour FOREIGN KEY (tour_id) REFERENCES tours(id) ON DELETE CASCADE,
    CONSTRAINT fk_td_destination FOREIGN KEY (destination_id) REFERENCES travel_destinations(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Conditional Column Additions (MySQL 8 safe via information_schema procedures)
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

CALL tm_add_col_if_missing('tours', 'category_id', 'BIGINT NULL');
CALL tm_add_col_if_missing('tour_stay_segments', 'stay_included_in_tour_price', 'BIT(1) NOT NULL DEFAULT b\'0\'');

-- Immutable snapshots & audit timestamps on trip_orders
CALL tm_add_col_if_missing('trip_orders', 'cancellation_policy_snapshot', 'VARCHAR(500) NULL');
CALL tm_add_col_if_missing('trip_orders', 'free_cancel_hours_snapshot', 'INT NULL');
CALL tm_add_col_if_missing('trip_orders', 'confirmed_at', 'DATETIME NULL');
CALL tm_add_col_if_missing('trip_orders', 'completed_at', 'DATETIME NULL');
CALL tm_add_col_if_missing('trip_orders', 'cancelled_at', 'DATETIME NULL');
CALL tm_add_col_if_missing('trip_orders', 'refunded_at', 'DATETIME NULL');
CALL tm_add_col_if_missing('trip_orders', 'refund_note', 'VARCHAR(500) NULL');

-- Immutable snapshots & lifecycle timestamps on tour_bookings
CALL tm_add_col_if_missing('tour_bookings', 'tour_code_snapshot', 'VARCHAR(50) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'tour_name_snapshot', 'VARCHAR(255) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'tour_type_snapshot', 'VARCHAR(40) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'duration_label_snapshot', 'VARCHAR(100) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'departure_location_snapshot', 'VARCHAR(160) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'destination_summary_snapshot', 'VARCHAR(255) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'departure_code_snapshot', 'VARCHAR(60) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'departure_time_snapshot', 'VARCHAR(20) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'meeting_point_snapshot', 'VARCHAR(300) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'meeting_latitude_snapshot', 'DOUBLE NULL');
CALL tm_add_col_if_missing('tour_bookings', 'meeting_longitude_snapshot', 'DOUBLE NULL');
CALL tm_add_col_if_missing('tour_bookings', 'meeting_coordinate_verified_snapshot', 'BIT(1) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'cancellation_policy_snapshot', 'VARCHAR(500) NULL');
CALL tm_add_col_if_missing('tour_bookings', 'free_cancel_hours_snapshot', 'INT NULL');
CALL tm_add_col_if_missing('tour_bookings', 'itinerary_snapshot_json', 'LONGTEXT NULL');
CALL tm_add_col_if_missing('tour_bookings', 'cancelled_at', 'DATETIME NULL');
CALL tm_add_col_if_missing('tour_bookings', 'completed_at', 'DATETIME NULL');

-- Immutable snapshots on component stay bookings
CALL tm_add_col_if_missing('bookings', 'stay_segment_title_snapshot', 'VARCHAR(200) NULL');
CALL tm_add_col_if_missing('bookings', 'accommodation_name_snapshot', 'VARCHAR(255) NULL');
CALL tm_add_col_if_missing('bookings', 'accommodation_city_snapshot', 'VARCHAR(150) NULL');
CALL tm_add_col_if_missing('bookings', 'room_name_snapshot', 'VARCHAR(255) NULL');
CALL tm_add_col_if_missing('bookings', 'stay_included_in_tour_price', 'BIT(1) NULL DEFAULT b\'0\'');

DROP PROCEDURE IF EXISTS tm_add_col_if_missing;

-- 4. Foreign Key on tours.category_id (idempotent)
DROP PROCEDURE IF EXISTS tm_add_fk_tour_category;
DELIMITER $$
CREATE PROCEDURE tm_add_fk_tour_category()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
        WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'tours' AND CONSTRAINT_NAME = 'fk_tour_category'
    ) THEN
        ALTER TABLE tours
            ADD CONSTRAINT fk_tour_category FOREIGN KEY (category_id) REFERENCES tour_categories(id);
    END IF;
END$$
DELIMITER ;
CALL tm_add_fk_tour_category();
DROP PROCEDURE IF EXISTS tm_add_fk_tour_category;

-- 5. Safe Backfill for existing historical orders
UPDATE tour_bookings tb
JOIN tours t ON tb.tour_id = t.id
LEFT JOIN tour_departures td ON tb.departure_id = td.id
SET
    tb.tour_code_snapshot = COALESCE(tb.tour_code_snapshot, t.tour_code),
    tb.tour_name_snapshot = COALESCE(tb.tour_name_snapshot, t.name),
    tb.tour_type_snapshot = COALESCE(tb.tour_type_snapshot, t.tour_type),
    tb.duration_label_snapshot = COALESCE(tb.duration_label_snapshot, t.duration_label),
    tb.departure_location_snapshot = COALESCE(tb.departure_location_snapshot, t.departure_location),
    tb.destination_summary_snapshot = COALESCE(tb.destination_summary_snapshot, t.destination_summary),
    tb.departure_code_snapshot = COALESCE(tb.departure_code_snapshot, td.departure_code),
    tb.departure_time_snapshot = COALESCE(tb.departure_time_snapshot, td.departure_time),
    tb.meeting_point_snapshot = COALESCE(tb.meeting_point_snapshot, td.meeting_point),
    tb.meeting_latitude_snapshot = COALESCE(tb.meeting_latitude_snapshot, td.meeting_latitude),
    tb.meeting_longitude_snapshot = COALESCE(tb.meeting_longitude_snapshot, td.meeting_longitude),
    tb.cancellation_policy_snapshot = COALESCE(tb.cancellation_policy_snapshot, t.cancellation_policy),
    tb.free_cancel_hours_snapshot = COALESCE(tb.free_cancel_hours_snapshot, t.free_cancel_hours_before);

UPDATE bookings b
JOIN accommodations a ON b.accommodation_id = a.id
JOIN rooms r ON b.room_id = r.id
LEFT JOIN tour_stay_segments s ON b.tour_stay_segment_id = s.id
SET
    b.stay_segment_title_snapshot = COALESCE(b.stay_segment_title_snapshot, s.title),
    b.accommodation_name_snapshot = COALESCE(b.accommodation_name_snapshot, a.name),
    b.accommodation_city_snapshot = COALESCE(b.accommodation_city_snapshot, a.city),
    b.room_name_snapshot = COALESCE(b.room_name_snapshot, r.room_name),
    b.stay_included_in_tour_price = COALESCE(b.stay_included_in_tour_price, b'0');

-- ============================================================================
-- VERIFICATION QUERIES (read-only)
-- ============================================================================
SELECT COUNT(*) AS tour_categories_count FROM tour_categories;
SELECT COUNT(*) AS tour_bookings_backfilled FROM tour_bookings WHERE tour_code_snapshot IS NOT NULL;

-- ============================================================================
-- ROLLBACK REFERENCE (run manually ONLY if reverting Stage 1 schema)
-- ============================================================================
-- ALTER TABLE tours DROP FOREIGN KEY fk_tour_category, DROP COLUMN category_id;
-- DROP TABLE IF EXISTS tour_destinations;
-- DROP TABLE IF EXISTS tour_categories;
