CREATE TABLE payments (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    household_fee_id BIGINT NOT NULL,
    amount DECIMAL(19,2) NOT NULL,
    recorded_at DATETIME(6) NOT NULL,
    recorded_by BIGINT NOT NULL,
    idempotency_key CHAR(36) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    CONSTRAINT ck_payments_amount_positive CHECK (amount > 0),
    CONSTRAINT uk_payments_actor_idempotency UNIQUE (recorded_by, idempotency_key),
    CONSTRAINT fk_payments_household_fee FOREIGN KEY (household_fee_id)
        REFERENCES household_fees (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_payments_actor FOREIGN KEY (recorded_by)
        REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT
);

CREATE INDEX ix_payments_household_fee_recorded
    ON payments (household_fee_id, recorded_at, id);
