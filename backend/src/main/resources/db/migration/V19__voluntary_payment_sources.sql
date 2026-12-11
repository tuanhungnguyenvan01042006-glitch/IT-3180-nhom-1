-- Voluntary receipts share the payment ledger without creating household debt.
ALTER TABLE payments
    MODIFY COLUMN household_fee_id BIGINT NULL,
    ADD COLUMN voluntary_fee_id BIGINT NULL,
    ADD COLUMN voluntary_household_id BIGINT NULL,
    ADD CONSTRAINT fk_payments_voluntary_fee FOREIGN KEY (voluntary_fee_id)
        REFERENCES fees(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_payments_voluntary_household FOREIGN KEY (voluntary_household_id)
        REFERENCES households(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT ck_payments_source CHECK (
        (household_fee_id IS NOT NULL AND voluntary_fee_id IS NULL AND voluntary_household_id IS NULL)
        OR (household_fee_id IS NULL AND voluntary_fee_id IS NOT NULL AND voluntary_household_id IS NOT NULL)
    );
CREATE INDEX ix_payments_voluntary_fee ON payments(voluntary_fee_id, voluntary_household_id, recorded_at);
