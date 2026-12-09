ALTER TABLE households
    ADD CONSTRAINT fk_households_head_member
    FOREIGN KEY (head_resident_id, id)
    REFERENCES residents (id, household_id)
    ON DELETE RESTRICT ON UPDATE RESTRICT;
