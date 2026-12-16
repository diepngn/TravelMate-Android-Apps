-- =============================================
-- TravelMate AI AR Navigation - Giai đoạn 1
-- Bổ sung cột tọa độ WGS84 & cờ xác thực cho accommodations và tour_departures
-- Quy tắc: KHÔNG sinh hoặc hardcode tọa độ giả cho dữ liệu cũ; mặc định NULL / FALSE.
-- =============================================

ALTER TABLE accommodations
    ADD COLUMN IF NOT EXISTS latitude DOUBLE NULL,
    ADD COLUMN IF NOT EXISTS longitude DOUBLE NULL,
    ADD COLUMN IF NOT EXISTS entrance_latitude DOUBLE NULL,
    ADD COLUMN IF NOT EXISTS entrance_longitude DOUBLE NULL,
    ADD COLUMN IF NOT EXISTS coordinate_verified BIT(1) NULL DEFAULT b'0';

ALTER TABLE tour_departures
    ADD COLUMN IF NOT EXISTS meeting_latitude DOUBLE NULL,
    ADD COLUMN IF NOT EXISTS meeting_longitude DOUBLE NULL,
    ADD COLUMN IF NOT EXISTS meeting_coordinate_verified BIT(1) NULL DEFAULT b'0';
