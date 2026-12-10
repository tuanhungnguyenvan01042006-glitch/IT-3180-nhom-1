CREATE TABLE fee_types (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 code VARCHAR(50) NOT NULL UNIQUE,
 name VARCHAR(120) NOT NULL,
 mandatory BOOLEAN NOT NULL,
 calculation_method VARCHAR(20) NOT NULL,
 unit_price DECIMAL(15,2),
 active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE collection_periods (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 period_month DATE,
 starts_on DATE,
 ends_on DATE
);
CREATE TABLE fees (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 fee_type_id BIGINT NOT NULL,
 collection_period_id BIGINT NOT NULL,
 name VARCHAR(160) NOT NULL,
 due_date DATE,
 unit_price DECIMAL(15,2),
 description VARCHAR(500),
 CONSTRAINT fk_fees_type FOREIGN KEY (fee_type_id) REFERENCES fee_types(id),
 CONSTRAINT fk_fees_period FOREIGN KEY (collection_period_id) REFERENCES collection_periods(id)
);
CREATE TABLE mandatory_fee_months (
 fee_type_id BIGINT NOT NULL,
 period_month DATE NOT NULL,
 fee_id BIGINT NOT NULL UNIQUE,
 PRIMARY KEY (fee_type_id, period_month),
 FOREIGN KEY (fee_type_id) REFERENCES fee_types(id),
 FOREIGN KEY (fee_id) REFERENCES fees(id)
);
INSERT INTO fee_types(code,name,mandatory,calculation_method,unit_price,active) VALUES
 ('SERVICE','Phí dịch vụ',TRUE,'AREA',2500,TRUE),
 ('MANAGEMENT','Phí quản lý',TRUE,'AREA',7000,TRUE);
