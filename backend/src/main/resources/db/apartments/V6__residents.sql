CREATE TABLE residents (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    household_id BIGINT NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    date_of_birth DATE NOT NULL,
    gender VARCHAR(16) NOT NULL,
    identity_number VARCHAR(12) NULL,
    relationship VARCHAR(24) NOT NULL,
    status VARCHAR(16) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_residents_identity_number UNIQUE (identity_number),
    CONSTRAINT uk_residents_id_household UNIQUE (id, household_id),
    CONSTRAINT fk_residents_household FOREIGN KEY (household_id)
        REFERENCES households (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_residents_gender CHECK (gender IN ('MALE', 'FEMALE', 'OTHER', 'UNSPECIFIED')),
    CONSTRAINT ck_residents_relationship CHECK (
        relationship IN ('HEAD', 'SPOUSE', 'CHILD', 'PARENT', 'SIBLING', 'GRANDPARENT', 'GRANDCHILD', 'OTHER')
    ),
    CONSTRAINT ck_residents_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX ix_residents_household_status_id ON residents (household_id, status, id);
CREATE INDEX ix_residents_full_name_id ON residents (full_name, id);
