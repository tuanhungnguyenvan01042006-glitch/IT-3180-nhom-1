CREATE TABLE temporary_guests (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    identity_number VARCHAR(12) NOT NULL,
    CONSTRAINT uq_temporary_guest_identity UNIQUE (identity_number)
);

ALTER TABLE residence_records
    MODIFY COLUMN resident_id BIGINT NULL,
    ADD COLUMN guest_id BIGINT NULL,
    ADD COLUMN guest_name VARCHAR(120) NULL,
    ADD COLUMN guest_birth_date DATE NULL,
    ADD CONSTRAINT fk_residence_guest FOREIGN KEY (guest_id) REFERENCES temporary_guests(id) ON DELETE RESTRICT,
    ADD CONSTRAINT ck_residence_subject CHECK (
        (resident_id IS NOT NULL AND guest_id IS NULL AND guest_name IS NULL AND guest_birth_date IS NULL)
        OR (resident_id IS NULL AND guest_id IS NOT NULL AND guest_name IS NOT NULL AND guest_birth_date IS NOT NULL AND type = 'TEMPORARY_STAY' AND end_date IS NOT NULL)
    );
CREATE INDEX ix_residence_guest_dates ON residence_records(guest_id, start_date, end_date);
