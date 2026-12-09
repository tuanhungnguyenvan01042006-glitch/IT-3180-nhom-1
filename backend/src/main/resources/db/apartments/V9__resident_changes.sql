CREATE TABLE resident_changes (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    change_type VARCHAR(24) NOT NULL,
    effective_on DATE NOT NULL,
    from_household_id BIGINT NULL,
    to_household_id BIGINT NULL,
    recorded_by BIGINT NOT NULL,
    recorded_at DATETIME(6) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    before_state JSON NULL,
    after_state JSON NOT NULL,
    operation_id CHAR(36) NOT NULL,
    command_key CHAR(36) NULL,
    request_hash CHAR(64) NOT NULL,
    CONSTRAINT fk_changes_resident FOREIGN KEY (resident_id) REFERENCES residents(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_changes_from_household FOREIGN KEY (from_household_id) REFERENCES households(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_changes_to_household FOREIGN KEY (to_household_id) REFERENCES households(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_changes_actor FOREIGN KEY (recorded_by) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_changes_type CHECK (change_type IN ('ADD','MOVE_IN','MOVE_OUT','TRANSFER','HEAD_CHANGE','SPLIT')),
    CONSTRAINT ck_changes_reason CHECK (CHAR_LENGTH(TRIM(reason)) > 0),
    CONSTRAINT uk_changes_command_key UNIQUE (command_key),
    CONSTRAINT uk_changes_operation_resident_type UNIQUE (operation_id, resident_id, change_type)
);
CREATE INDEX ix_changes_resident_effective ON resident_changes(resident_id, effective_on, id);
CREATE INDEX ix_changes_from_effective ON resident_changes(from_household_id, effective_on);
CREATE INDEX ix_changes_to_effective ON resident_changes(to_household_id, effective_on);
CREATE INDEX ix_changes_actor ON resident_changes(recorded_by);
