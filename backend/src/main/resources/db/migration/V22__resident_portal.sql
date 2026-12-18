-- Account linkage is explicit and is never inferred from a phone number.
INSERT INTO roles(name) VALUES ('RESIDENT');
CREATE TABLE resident_account_households (
    user_id BIGINT NOT NULL PRIMARY KEY,
    household_id BIGINT NOT NULL UNIQUE,
    CONSTRAINT fk_resident_account_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_resident_account_household FOREIGN KEY (household_id) REFERENCES households(id)
);
