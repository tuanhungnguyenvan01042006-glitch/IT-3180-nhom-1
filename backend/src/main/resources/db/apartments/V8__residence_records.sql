CREATE TABLE residence_records (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    household_id BIGINT NOT NULL,
    type VARCHAR(24) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    cancelled_at DATETIME(6) NULL,
    cancel_reason VARCHAR(500) NULL,
    note VARCHAR(500) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_residence_resident FOREIGN KEY (resident_id) REFERENCES residents(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_residence_household FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_residence_type CHECK (type IN ('TEMPORARY_STAY', 'TEMPORARY_ABSENCE')),
    CONSTRAINT ck_residence_dates CHECK (end_date IS NULL OR end_date >= start_date),
    CONSTRAINT ck_residence_cancel CHECK (
        (cancelled_at IS NULL AND cancel_reason IS NULL) OR
        (cancelled_at IS NOT NULL AND cancel_reason IS NOT NULL AND CHAR_LENGTH(TRIM(cancel_reason)) > 0)
    )
);
CREATE INDEX ix_residence_resident_dates ON residence_records(resident_id, start_date, end_date);
CREATE INDEX ix_residence_household_type_date ON residence_records(household_id, type, start_date);
