CREATE TABLE apartment_occupancies (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 apartment_id BIGINT NOT NULL,
 household_id BIGINT NOT NULL,
 start_month DATE NULL,
 end_month DATE NULL,
 head_resident_id BIGINT NULL,
 area_snapshot DECIMAL(10,2) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_occupancy_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
 CONSTRAINT fk_occupancy_household FOREIGN KEY (household_id) REFERENCES households(id),
 CONSTRAINT ck_occupancy_months CHECK (end_month IS NULL OR start_month IS NULL OR end_month >= start_month),
 INDEX ix_occupancy_apartment (apartment_id, start_month, end_month),
 INDEX ix_occupancy_household (household_id)
);
INSERT INTO apartment_occupancies (apartment_id, household_id, start_month, end_month, head_resident_id, area_snapshot)
SELECT h.apartment_id, h.id,
 CASE WHEN h.started_on IS NULL THEN NULL ELSE DATE_SUB(h.started_on, INTERVAL DAYOFMONTH(h.started_on)-1 DAY) END,
 CASE WHEN h.ended_on IS NULL THEN NULL ELSE DATE_SUB(h.ended_on, INTERVAL DAYOFMONTH(h.ended_on)-1 DAY) END,
 h.head_resident_id, a.area FROM households h JOIN apartments a ON a.id=h.apartment_id WHERE h.started_on IS NOT NULL AND h.status <> 'DRAFT';
