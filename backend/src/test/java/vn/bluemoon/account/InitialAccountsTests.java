package vn.bluemoon.account;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

class InitialAccountsTests {
    JdbcTemplate jdbc;
    TransactionTemplate tx;
    MockEnvironment env;
    @BeforeEach void setup() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:" + java.util.UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(ds); tx = new TransactionTemplate(new DataSourceTransactionManager(ds)); env = new MockEnvironment();
        jdbc.execute("CREATE TABLE roles(id BIGINT AUTO_INCREMENT PRIMARY KEY,name VARCHAR(50) UNIQUE)");
        jdbc.execute("INSERT INTO roles(name) VALUES ('ADMIN'),('MANAGER'),('PARKING_MANAGER'),('RESIDENT')");
        jdbc.execute("CREATE TABLE users(id BIGINT AUTO_INCREMENT PRIMARY KEY,username VARCHAR(50) UNIQUE,full_name VARCHAR(100),phone_number VARCHAR(15) UNIQUE,password_hash VARCHAR(100),status VARCHAR(20))");
        jdbc.execute("CREATE TABLE user_roles(user_id BIGINT,role_id BIGINT)");
        jdbc.execute("CREATE TABLE apartments(id BIGINT AUTO_INCREMENT PRIMARY KEY,code VARCHAR(32),apartment_number VARCHAR(32),floor INT,area DECIMAL(10,2),status VARCHAR(20),created_at TIMESTAMP,updated_at TIMESTAMP)");
        jdbc.execute("CREATE TABLE households(id BIGINT AUTO_INCREMENT PRIMARY KEY,code VARCHAR(32),apartment_id BIGINT,status VARCHAR(20),note VARCHAR(500),created_at TIMESTAMP,updated_at TIMESTAMP,head_resident_id BIGINT,started_on DATE)");
        jdbc.execute("CREATE TABLE residents(id BIGINT AUTO_INCREMENT PRIMARY KEY,household_id BIGINT,full_name VARCHAR(120),date_of_birth DATE,gender VARCHAR(20),relationship VARCHAR(24),status VARCHAR(20),created_at TIMESTAMP,updated_at TIMESTAMP)");
        jdbc.execute("CREATE TABLE apartment_occupancies(apartment_id BIGINT,household_id BIGINT,start_month DATE,head_resident_id BIGINT,area_snapshot DECIMAL(10,2))");
        jdbc.execute("CREATE TABLE resident_account_households(user_id BIGINT,household_id BIGINT)");
        String[] roles = {"ADMIN", "MANAGER", "PARKING_MANAGER", "RESIDENT"};
        for (int i=0;i<roles.length;i++) {
            env.setProperty("BLUEMOON_BOOTSTRAP_" + roles[i] + "_PHONE", "090000000" + i);
            env.setProperty("BLUEMOON_BOOTSTRAP_" + roles[i] + "_PASSWORD", "test-password-" + i);
        }
    }
    void run() throws Exception { new InitialAccounts().provisionInitialAccounts(jdbc, tx, env).run(null); }
    @Test void createsFourLinkedAccountsAndDoesNotChangeThemOnRestart() throws Exception {
        run(); run();
        assertEquals(4, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE status='ACTIVE'", Integer.class));
        assertEquals(4, jdbc.queryForObject("SELECT COUNT(*) FROM user_roles ur JOIN roles r ON r.id=ur.role_id JOIN users u ON u.id=ur.user_id WHERE u.username=CONCAT('initial_', LOWER(r.name))", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM resident_account_households l JOIN households h ON h.id=l.household_id JOIN apartment_occupancies o ON o.household_id=h.id WHERE h.status='ACTIVE'", Integer.class));
        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE username='initial_admin'", String.class);
        assertTrue(new BCryptPasswordEncoder().matches("test-password-0", hash));
    }
    @Test void invalidCredentialsDoNotCreatePartialData() {
        env.setProperty("BLUEMOON_BOOTSTRAP_RESIDENT_PHONE", "0900000000");
        assertThrows(IllegalStateException.class, this::run);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM apartments", Integer.class));
    }
    @Test void existingUsersAreNeverOverwritten() throws Exception {
        jdbc.update("INSERT INTO users(username,full_name,phone_number,password_hash,status) VALUES ('existing','Existing','0912345678','existing-hash','ACTIVE')");
        env = new MockEnvironment();
        run();
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
        assertEquals("existing-hash", jdbc.queryForObject("SELECT password_hash FROM users WHERE username='existing'", String.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM households", Integer.class));
    }
    @Test void refusesToCreateSamplesInExistingHousingData() {
        jdbc.update("INSERT INTO apartments(code) VALUES ('real')");
        assertThrows(IllegalStateException.class, this::run);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
    }
    @Test void failureRollsBackHouseholdAndAccounts() {
        jdbc.update("DELETE FROM roles WHERE name='RESIDENT'");
        assertThrows(IllegalStateException.class, this::run);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM apartments", Integer.class));
    }
}
