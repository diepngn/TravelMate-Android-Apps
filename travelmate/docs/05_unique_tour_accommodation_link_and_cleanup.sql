-- Migration 05: Backup, clean up duplicate tour_accommodation_links,
-- and prevent duplicate accommodation links per tour stay segment.

-- 1. Sao lưu các bản ghi liên kết trùng lặp hoặc segment_id NULL dư thừa trên Tour đã có chặng
CREATE TABLE IF NOT EXISTS tour_accommodation_links_backup_20261212 AS
SELECT l.*
FROM tour_accommodation_links l
WHERE 1 = 0;

INSERT INTO tour_accommodation_links_backup_20261212
SELECT l.*
FROM tour_accommodation_links l
WHERE (
    l.segment_id IS NULL
    AND EXISTS (
        SELECT 1 FROM tour_stay_segments s WHERE s.tour_id = l.tour_id
    )
    AND EXISTS (
        SELECT 1 FROM tour_accommodation_links l2
        WHERE l2.tour_id = l.tour_id
          AND l2.accommodation_id = l.accommodation_id
          AND l2.segment_id IS NOT NULL
    )
)
OR EXISTS (
    SELECT 1 FROM tour_accommodation_links l2
    WHERE l2.tour_id = l.tour_id
      AND COALESCE(l2.segment_id, 0) = COALESCE(l.segment_id, 0)
      AND l2.accommodation_id = l.accommodation_id
      AND (
          (l2.active > l.active)
          OR (l2.active = l.active AND l2.recommended > l.recommended)
          OR (l2.active = l.active AND l2.recommended = l.recommended AND l2.id < l.id)
      )
);

-- 2. Xóa các bản ghi liên kết dư thừa đã sao lưu (không ảnh hưởng bảng bookings/trip_orders/accommodations/rooms)
DELETE l FROM tour_accommodation_links l
JOIN tour_accommodation_links_backup_20261212 b ON b.id = l.id;

-- 3. Bổ sung ràng buộc duy nhất cho mỗi cơ sở lưu trú trong cùng một chặng (hoặc chung của Tour nếu segment_id NULL)
ALTER TABLE tour_accommodation_links
    ADD COLUMN IF NOT EXISTS segment_scope_key BIGINT GENERATED ALWAYS AS (COALESCE(segment_id, 0)) STORED,
    ADD CONSTRAINT uk_tal_tour_segscope_acc UNIQUE (tour_id, segment_scope_key, accommodation_id);
