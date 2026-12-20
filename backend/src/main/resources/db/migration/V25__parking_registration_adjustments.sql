CREATE TABLE parking_fee_adjustments (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 household_fee_id BIGINT NOT NULL,
 vehicle_id BIGINT NOT NULL,
 actor_id BIGINT NOT NULL,
 action VARCHAR(12) NOT NULL,
 previous_amount DECIMAL(15,2) NOT NULL,
 new_amount DECIMAL(15,2) NOT NULL,
 adjusted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY (household_fee_id) REFERENCES household_fees(id),
 UNIQUE (household_fee_id, vehicle_id, action),
 FOREIGN KEY (vehicle_id) REFERENCES parking_vehicles(id),
 FOREIGN KEY (actor_id) REFERENCES users(id)
);
