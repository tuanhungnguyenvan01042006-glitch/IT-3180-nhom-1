CREATE TABLE household_code_counter (
    id INTEGER NOT NULL PRIMARY KEY,
    last_number BIGINT NOT NULL,
    CONSTRAINT ck_household_code_counter_singleton CHECK (id = 1 AND last_number >= 0)
);

INSERT INTO household_code_counter (id, last_number) VALUES (1, 0);
