ALTER TABLE payment_claims
 MODIFY household_fee_id BIGINT NULL,
 ADD COLUMN voluntary_fee_id BIGINT NULL,
 ADD COLUMN voluntary_household_id BIGINT NULL,
 ADD CONSTRAINT fk_claim_voluntary_fee FOREIGN KEY (voluntary_fee_id) REFERENCES fees(id),
 ADD CONSTRAINT fk_claim_voluntary_household FOREIGN KEY (voluntary_household_id) REFERENCES households(id),
 ADD CONSTRAINT ck_claim_source CHECK (
   (household_fee_id IS NOT NULL AND voluntary_fee_id IS NULL AND voluntary_household_id IS NULL) OR
   (household_fee_id IS NULL AND voluntary_fee_id IS NOT NULL AND voluntary_household_id IS NOT NULL)
 ),
 ADD INDEX ix_claim_voluntary (voluntary_fee_id,voluntary_household_id,status);
