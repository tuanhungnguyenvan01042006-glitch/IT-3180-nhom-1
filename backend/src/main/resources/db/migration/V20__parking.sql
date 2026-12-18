CREATE TABLE parking_vehicles (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 household_id BIGINT NOT NULL,
 plate VARCHAR(20) NOT NULL,
 vehicle_type VARCHAR(12) NOT NULL,
 starts_on DATE NOT NULL,
 ends_on DATE,
 active_plate VARCHAR(20) UNIQUE,
 version BIGINT NOT NULL DEFAULT 0,
 FOREIGN KEY (household_id) REFERENCES households(id)
);
CREATE TABLE parking_rates (
 vehicle_type VARCHAR(12) PRIMARY KEY,
 amount DECIMAL(15,2) NOT NULL
);
INSERT INTO fee_types(code,name,mandatory,calculation_method,unit_price,active)
VALUES ('PARKING_V2','Phí gửi xe',TRUE,'VEHICLE',NULL,TRUE);
INSERT INTO parking_rates VALUES ('MOTORBIKE',70000),('CAR',1200000);
CREATE TABLE parking_batches (
 period_month DATE PRIMARY KEY,
 cutoff_date DATE NOT NULL,
 fee_id BIGINT UNIQUE,
 FOREIGN KEY (fee_id) REFERENCES fees(id)
);
CREATE TABLE parking_snapshots (
 household_fee_id BIGINT NOT NULL,
 vehicle_type VARCHAR(12) NOT NULL,
 vehicle_count INT NOT NULL,
 unit_price DECIMAL(15,2) NOT NULL,
 PRIMARY KEY (household_fee_id, vehicle_type),
 FOREIGN KEY (household_fee_id) REFERENCES household_fees(id)
);
