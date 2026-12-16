-- Migration 04: Profile fields (date_of_birth, gender), JWT token revocation (token_version),
-- safe account deletion timestamp (deleted_at), and user_travel_preferences table.

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS date_of_birth DATE NULL,
    ADD COLUMN IF NOT EXISTS gender VARCHAR(25) NULL,
    ADD COLUMN IF NOT EXISTS token_version INT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS deleted_at DATETIME NULL;

CREATE TABLE IF NOT EXISTS user_travel_preferences (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    preferred_star_ratings VARCHAR(50) NULL,
    preferred_travel_styles VARCHAR(255) NULL,
    preferred_property_types VARCHAR(120) NULL,
    preferred_companions VARCHAR(120) NULL,
    preferred_amenity_ids VARCHAR(255) NULL,
    updated_at DATETIME NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_travel_preferences_user UNIQUE (user_id),
    CONSTRAINT fk_user_travel_preferences_user FOREIGN KEY (user_id) REFERENCES users (id)
);
