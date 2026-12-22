ALTER TABLE apartments DROP CHECK ck_apartments_status;
UPDATE apartments SET status = 'MAINTENANCE' WHERE status = 'INACTIVE';
ALTER TABLE apartments ADD CONSTRAINT ck_apartments_status CHECK (status IN ('ACTIVE', 'MAINTENANCE'));
