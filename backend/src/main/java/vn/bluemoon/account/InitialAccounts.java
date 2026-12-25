package vn.bluemoon.account;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

/** Explicit, one-time provisioning for a fresh installation. */
@Configuration
@ConditionalOnProperty(name = "bluemoon.bootstrap.enabled", havingValue = "true")
class InitialAccounts {
    private static final List<String> ROLES = List.of("ADMIN", "MANAGER", "PARKING_MANAGER", "RESIDENT");

    @Bean
    ApplicationRunner provisionInitialAccounts(JdbcTemplate jdbc, TransactionTemplate transactions, Environment env) {
        return args -> transactions.executeWithoutResult(status -> {
            if (env.matchesProfiles("local-demo")) throw new IllegalStateException("Do not combine bootstrap with local-demo");
            // Serialize concurrent first starts before checking whether provisioning is necessary.
            jdbc.queryForObject("SELECT id FROM roles WHERE name='ADMIN' FOR UPDATE", Long.class);
            if (jdbc.queryForObject("SELECT COUNT(*) FROM users", Long.class) != 0) return;
            if (jdbc.queryForObject("SELECT COUNT(*) FROM households", Long.class) != 0
                    || jdbc.queryForObject("SELECT COUNT(*) FROM apartments", Long.class) != 0)
                throw new IllegalStateException("Initial accounts require an empty installation, including apartments and households");

            var phones = new HashSet<String>();
            var passwords = new HashSet<String>();
            for (String role : ROLES) {
                String phone = required(env, role, "PHONE");
                String password = required(env, role, "PASSWORD");
                int bytes = password.getBytes(StandardCharsets.UTF_8).length;
                if (!phone.matches("[0-9]{10,15}") || !phones.add(phone))
                    throw new IllegalStateException("Bootstrap requires a distinct valid phone number for each role");
                if (password.length() < 8 || bytes > 72 || !passwords.add(password))
                    throw new IllegalStateException("Bootstrap requires distinct passwords of at least 8 characters and at most 72 UTF-8 bytes");
            }
            LocalDate start = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).withDayOfMonth(1);
            jdbc.update("INSERT INTO apartments(code,apartment_number,floor,area,status,created_at,updated_at) VALUES ('BOOTSTRAP-DEMO','DEMO-01',6,70.00,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            long apartment = jdbc.queryForObject("SELECT id FROM apartments WHERE code='BOOTSTRAP-DEMO'", Long.class);
            jdbc.update("INSERT INTO households(code,apartment_id,status,note,created_at,updated_at) VALUES ('BOOTSTRAP-DEMO',?,'DRAFT','Dữ liệu mẫu khởi tạo',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)", apartment);
            long household = jdbc.queryForObject("SELECT id FROM households WHERE code='BOOTSTRAP-DEMO'", Long.class);
            jdbc.update("INSERT INTO residents(household_id,full_name,date_of_birth,gender,relationship,status,created_at,updated_at) VALUES (?,'Cư dân mẫu','1990-01-01','UNSPECIFIED','HEAD','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)", household);
            long resident = jdbc.queryForObject("SELECT id FROM residents WHERE household_id=?", Long.class, household);
            jdbc.update("UPDATE households SET head_resident_id=?,status='ACTIVE',started_on=? WHERE id=?", resident, start, household);
            jdbc.update("INSERT INTO apartment_occupancies(apartment_id,household_id,start_month,head_resident_id,area_snapshot) VALUES (?,?,?,?,70.00)", apartment, household, start, resident);
            var encoder = new BCryptPasswordEncoder();
            for (String role : ROLES) {
                String username = "initial_" + role.toLowerCase(java.util.Locale.ROOT);
                String name = switch (role) { case "ADMIN" -> "Admin ban đầu"; case "MANAGER" -> "Quản lý ban đầu"; case "PARKING_MANAGER" -> "Quản lý nhà xe ban đầu"; default -> "Cư dân mẫu"; };
                jdbc.update("INSERT INTO users(username,full_name,phone_number,password_hash,status) VALUES (?,?,?,?, 'ACTIVE')", username, name, required(env, role, "PHONE"), encoder.encode(required(env, role, "PASSWORD")));
                long user = jdbc.queryForObject("SELECT id FROM users WHERE username=?", Long.class, username);
                if (jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT ?,id FROM roles WHERE name=?", user, role) != 1)
                    throw new IllegalStateException("Required bootstrap role is missing: " + role);
                if (role.equals("RESIDENT")) jdbc.update("INSERT INTO resident_account_households(user_id,household_id) VALUES (?,?)", user, household);
            }
        });
    }

    private static String required(Environment env, String role, String field) {
        String name = "BLUEMOON_BOOTSTRAP_" + role + "_" + field;
        String value = env.getProperty(name);
        if (value == null || value.isBlank()) throw new IllegalStateException("Missing bootstrap configuration: " + name);
        return value;
    }
}
