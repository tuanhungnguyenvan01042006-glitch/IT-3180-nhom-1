ALTER TABLE parking_batches
 ADD COLUMN due_date DATE NULL,
 ADD COLUMN name VARCHAR(160) NULL,
 ADD COLUMN description VARCHAR(500) NULL;

UPDATE parking_batches b JOIN fees f ON f.id=b.fee_id
 SET b.due_date=f.due_date,b.name=f.name,b.description=f.description
 WHERE b.fee_id IS NOT NULL;
