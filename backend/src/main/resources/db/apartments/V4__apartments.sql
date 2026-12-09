-- Deliberately outside the default Flyway location until Sprint 1 V2/V3 are integrated.
-- Refuse V4 before the real account schema has auth_version (V3).
SELECT auth_version FROM users WHERE 1 = 0;

CREATE TABLE apartments (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(32) NOT NULL,
    floor SMALLINT NOT NULL,
    area DECIMAL(10,2) NOT NULL,
    status VARCHAR(16) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_apartments_code UNIQUE (code),
    CONSTRAINT ck_apartments_area CHECK (area > 0),
    CONSTRAINT ck_apartments_floor CHECK (floor BETWEEN 1 AND 100),
    CONSTRAINT ck_apartments_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);
CREATE INDEX ix_apartments_status_floor_id ON apartments (status, floor, id);
