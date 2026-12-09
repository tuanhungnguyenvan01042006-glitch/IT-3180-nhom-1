CREATE TABLE households (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(32) NOT NULL,
    apartment_id BIGINT NOT NULL,
    head_resident_id BIGINT NULL,
    status VARCHAR(16) NOT NULL,
    started_on DATE NULL,
    ended_on DATE NULL,
    note VARCHAR(500) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_households_code UNIQUE (code),
    CONSTRAINT fk_households_apartment FOREIGN KEY (apartment_id)
        REFERENCES apartments (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_households_status CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE')),
    CONSTRAINT ck_households_dates CHECK (
        ended_on IS NULL OR (started_on IS NOT NULL AND ended_on >= started_on)
    ),
    CONSTRAINT ck_households_active CHECK (
        status <> 'ACTIVE' OR (head_resident_id IS NOT NULL AND started_on IS NOT NULL AND ended_on IS NULL)
    )
);

CREATE INDEX ix_households_apartment_status_id ON households (apartment_id, status, id);
CREATE INDEX ix_households_head_resident ON households (head_resident_id);
