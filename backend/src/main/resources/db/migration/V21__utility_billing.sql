INSERT INTO fee_types(code,name,mandatory,calculation_method,unit_price,active) VALUES
('ELECTRICITY_V2','Phí điện',TRUE,'MANUAL',NULL,TRUE),
('WATER_V2','Phí nước',TRUE,'MANUAL',NULL,TRUE),
('INTERNET_V2','Phí Internet',TRUE,'MANUAL',NULL,TRUE);
CREATE TABLE utility_invoices (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 service_type VARCHAR(12) NOT NULL,
 period_month DATE NOT NULL,
 reference_code VARCHAR(100) NOT NULL,
 issued_on DATE NOT NULL,
 due_on DATE NOT NULL,
 total_amount DECIMAL(19,2) NOT NULL,
 note VARCHAR(500),
 fee_id BIGINT UNIQUE,
 UNIQUE(service_type,period_month),
 FOREIGN KEY (fee_id) REFERENCES fees(id)
);
CREATE TABLE utility_lines (
 invoice_id BIGINT NOT NULL,
 household_id BIGINT NOT NULL,
 amount DECIMAL(19,2) NOT NULL,
 PRIMARY KEY(invoice_id,household_id),
 FOREIGN KEY(invoice_id) REFERENCES utility_invoices(id),
 FOREIGN KEY(household_id) REFERENCES households(id)
);
CREATE TABLE utility_adjustments (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 invoice_id BIGINT NOT NULL,
 household_id BIGINT NOT NULL,
 old_amount DECIMAL(19,2) NOT NULL,
 new_amount DECIMAL(19,2) NOT NULL,
 reason VARCHAR(500) NOT NULL,
 actor_id BIGINT NOT NULL,
 recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(invoice_id) REFERENCES utility_invoices(id),
 FOREIGN KEY(household_id) REFERENCES households(id),
 FOREIGN KEY(actor_id) REFERENCES users(id)
);
