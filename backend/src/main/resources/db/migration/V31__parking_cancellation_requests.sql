ALTER TABLE parking_registration_requests
 ADD COLUMN request_kind VARCHAR(12) NOT NULL DEFAULT 'REGISTER',
 ADD CONSTRAINT ck_parking_request_kind CHECK (request_kind IN ('REGISTER','CANCEL')),
 ADD CONSTRAINT ck_parking_cancel_vehicle CHECK (request_kind='REGISTER' OR vehicle_id IS NOT NULL),
 ADD INDEX ix_parking_request_vehicle (vehicle_id,status,request_kind);
