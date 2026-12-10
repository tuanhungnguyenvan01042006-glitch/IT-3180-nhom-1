package vn.bluemoon.resident.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import vn.bluemoon.resident.repository.HouseholdRepository;

@Component
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class HouseholdCodeGenerator {
    private final JdbcTemplate jdbc;
    private final HouseholdRepository households;
    public HouseholdCodeGenerator(JdbcTemplate jdbc, HouseholdRepository households) {
        this.jdbc = jdbc;
        this.households = households;
    }
    /** Called inside the creating transaction; the counter row stays locked until commit. */
    public String next() {
        Long last = jdbc.queryForObject("SELECT last_number FROM household_code_counter WHERE id = 1 FOR UPDATE", Long.class);
        if (last == null) throw new IllegalStateException("Missing household code counter");
        long number = last;
        String code;
        do {
            number = Math.incrementExact(number);
            code = "H" + String.format(java.util.Locale.ROOT, "%04d", number);
        } while (households.existsByCode(code));
        jdbc.update("UPDATE household_code_counter SET last_number = ? WHERE id = 1", number);
        return code;
    }
}
