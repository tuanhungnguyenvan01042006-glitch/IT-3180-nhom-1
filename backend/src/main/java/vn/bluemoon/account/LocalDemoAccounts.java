package vn.bluemoon.account;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import javax.sql.DataSource;

/** Explicit opt-in for disposable local databases only. */
@Configuration
@Profile("local-demo & !production")
class LocalDemoAccounts {
    @Bean
    ApplicationRunner createLocalDemoAccounts(JdbcTemplate jdbc, DataSource dataSource, TransactionTemplate transactions) {
        return args -> {
            String url;
            try (var connection = dataSource.getConnection()) { url = connection.getMetaData().getURL(); }
            if (!url.matches("jdbc:mysql://(localhost|127\\.0\\.0\\.1)(:[0-9]+)?/bluemoon_demo(\\?.*)?"))
                throw new IllegalStateException("local-demo requires the local bluemoon_demo database");
            transactions.executeWithoutResult(status -> {
                Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
                if (count == null || count != 0) return;
                var encoder = new BCryptPasswordEncoder();
                for (var account : new String[][] {
                    {"demo_admin", "Admin dùng thử", "0900000001", "ADMIN"},
                    {"demo_manager", "Quản lý dùng thử", "0900000002", "MANAGER"}
                }) {
                    jdbc.update("INSERT INTO users(username,full_name,phone_number,password_hash,status) VALUES (?,?,?,?,?)", account[0], account[1], account[2], encoder.encode("BlueMoon@123"), "ACTIVE");
                    int inserted = jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT u.id,r.id FROM users u JOIN roles r ON r.name=? WHERE u.username=?", account[3], account[0]);
                    if (inserted != 1) throw new IllegalStateException("Missing demo role: " + account[3]);
                }
            });
        };
    }
}
