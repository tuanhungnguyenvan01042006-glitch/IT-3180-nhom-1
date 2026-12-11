ALTER TABLE payments
    DROP CHECK ck_payments_amount_positive,
    ADD COLUMN original_amount DECIMAL(19,2) NULL AFTER amount,
    ADD COLUMN status VARCHAR(12) NOT NULL DEFAULT 'ACTIVE' AFTER request_hash,
    ADD COLUMN adjusted_at DATETIME(6) NULL AFTER status,
    ADD COLUMN adjusted_by BIGINT NULL AFTER adjusted_at,
    ADD CONSTRAINT fk_payments_adjusted_by FOREIGN KEY (adjusted_by)
        REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT ck_payments_status CHECK (status IN ('ACTIVE', 'ADJUSTED', 'CANCELLED'));

UPDATE payments SET original_amount = amount;

ALTER TABLE payments
    MODIFY COLUMN original_amount DECIMAL(19,2) NOT NULL,
    ADD CONSTRAINT ck_payments_amount_positive CHECK (status = 'CANCELLED' OR amount > 0),
    ADD CONSTRAINT ck_payments_original_amount_positive CHECK (original_amount > 0);

CREATE TABLE payment_adjustments (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_id BIGINT NOT NULL,
    action VARCHAR(12) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    performed_by BIGINT NOT NULL,
    performed_at DATETIME(6) NOT NULL,
    before_amount DECIMAL(19,2) NOT NULL,
    after_amount DECIMAL(19,2) NOT NULL,
    before_status VARCHAR(12) NOT NULL,
    after_status VARCHAR(12) NOT NULL,
    before_state JSON NOT NULL,
    after_state JSON NOT NULL,
    CONSTRAINT ck_payment_adjustments_action CHECK (action IN ('ADJUST', 'CANCEL')),
    CONSTRAINT ck_payment_adjustments_reason CHECK (CHAR_LENGTH(TRIM(reason)) > 0),
    CONSTRAINT fk_payment_adjustments_payment FOREIGN KEY (payment_id)
        REFERENCES payments (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_payment_adjustments_actor FOREIGN KEY (performed_by)
        REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT
);

CREATE INDEX ix_payment_adjustments_payment
    ON payment_adjustments (payment_id, performed_at, id);
