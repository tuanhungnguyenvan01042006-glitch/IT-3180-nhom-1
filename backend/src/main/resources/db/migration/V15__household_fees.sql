ALTER TABLE fees ADD COLUMN published BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE household_fees (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 fee_id BIGINT NOT NULL,
 household_id BIGINT NOT NULL,
 area_snapshot DECIMAL(10,2) NOT NULL,
 unit_price_snapshot DECIMAL(15,2) NOT NULL,
 amount DECIMAL(19,2) NOT NULL,
 CONSTRAINT uk_household_fee UNIQUE (fee_id, household_id),
 CONSTRAINT fk_household_fee_fee FOREIGN KEY (fee_id) REFERENCES fees(id),
 CONSTRAINT fk_household_fee_household FOREIGN KEY (household_id) REFERENCES households(id)
);
