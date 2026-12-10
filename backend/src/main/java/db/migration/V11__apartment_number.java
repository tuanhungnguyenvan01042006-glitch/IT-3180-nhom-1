package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Preserve old records; reject out-of-range values before changing the schema. */
public class V11__apartment_number extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        try (var statement = context.getConnection().createStatement()) {
            try (var rows = statement.executeQuery("SELECT COUNT(*) FROM apartments WHERE floor < 6 OR floor > 30 OR area < 40 OR area > 350")) {
                rows.next();
                if (rows.getLong(1) != 0) throw new IllegalStateException("Existing apartments outside floor 6–30 or area 40–350 must be resolved before V11; no data has been changed.");
            }
            statement.execute("ALTER TABLE apartments ADD COLUMN apartment_number VARCHAR(32) NULL");
            statement.execute("ALTER TABLE apartments ADD CONSTRAINT uk_apartments_number UNIQUE (apartment_number)");
            statement.execute("ALTER TABLE apartments ADD CONSTRAINT ck_apartments_v11_values CHECK (floor BETWEEN 6 AND 30 AND area BETWEEN 40 AND 350)");
        }
    }
}
