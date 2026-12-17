package vn.bluemoon.account;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class AccountController {
    private static final Pattern PHONE_NUMBER = Pattern.compile("[0-9]{10,15}");
    private static final String LOGIN_REJECTED = "Thông tin đăng nhập không hợp lệ hoặc tài khoản chưa được cấp quyền.";
    private final JdbcTemplate jdbc;
    private final LoginAttemptLimiter unknownLoginAttempts;
    private final AccountLoginAttempts accountLoginAttempts;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final String dummyHash = encoder.encode(UUID.randomUUID().toString());

    AccountController(JdbcTemplate jdbc, LoginAttemptLimiter unknownLoginAttempts, AccountLoginAttempts accountLoginAttempts) {
        this.jdbc = jdbc;
        this.unknownLoginAttempts = unknownLoginAttempts;
        this.accountLoginAttempts = accountLoginAttempts;
    }

    record Login(@NotBlank @Size(max=15) String phoneNumber, @NotBlank @Size(max=72) String password) { @Override public String toString() { return "Login[redacted]"; } }
    record Profile(@NotBlank @Size(max=100) String fullName) {}
    record PasswordChange(@NotBlank @Size(max=72) String currentPassword, @NotBlank @Size(min=8, max=72) String newPassword) { @Override public String toString() { return "PasswordChange[redacted]"; } }
    record AdminUpdate(@NotBlank String status, List<String> roles) {}
    record Credentials(long id, String username, String hash, String status, long version) {
        @Override public String toString() { return "Credentials[redacted]"; }
    }

    @GetMapping("/auth/csrf") Map<String, String> csrf(CsrfToken token) { return Map.of("token", token.getToken(), "headerName", token.getHeaderName()); }

    @PostMapping("/auth/login")
    Map<String, Object> login(@Valid @RequestBody Login input, HttpServletRequest req) {
        String phoneNumber = input.phoneNumber();
        if (!PHONE_NUMBER.matcher(phoneNumber).matches()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, LOGIN_REJECTED);
        }
        var found = jdbc.query("SELECT id, username, password_hash, status, auth_version FROM users WHERE phone_number = ?",
                (rs, n) -> new Credentials(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getLong(5)),
                phoneNumber);
        var credentials = found.isEmpty() ? null : found.getFirst();
        Long accountWindow = credentials == null ? null : accountLoginAttempts.reserve(credentials.id());
        boolean allowed = credentials == null ? unknownLoginAttempts.reserve(phoneNumber) : accountWindow != null;
        if (!allowed) {
            throw throttled();
        }
        if (input.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw rejectedLogin();
        }
        boolean matches = encoder.matches(input.password(), credentials == null ? dummyHash : credentials.hash());
        if (!matches || credentials == null || !credentials.status().equals("ACTIVE") || roles(credentials.id()).isEmpty()) {
            throw rejectedLogin();
        }
        var account = profile(credentials.username());
        accountLoginAttempts.succeeded(credentials.id(), accountWindow);
        var session = req.getSession(true);
        req.changeSessionId();
        session.setAttribute(AccountSecurity.USER_ID, credentials.id());
        session.setAttribute(AccountSecurity.VERSION, credentials.version());
        return account;
    }

    private ResponseStatusException rejectedLogin() {
        // During saturation, keep failure statuses uniform for known and unknown numbers.
        if (unknownLoginAttempts.isFull()) return throttled();
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, LOGIN_REJECTED);
    }

    private ResponseStatusException throttled() {
        return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                "Đăng nhập quá nhiều lần. Vui lòng thử lại sau.");
    }

    @PostMapping("/auth/logout") void logout(HttpServletRequest req) { var session = req.getSession(false); if (session != null) session.invalidate(); }
    @GetMapping("/account/me") Map<String, Object> me(Principal principal) { return profile(principal.getName()); }

    @PutMapping("/account/me") @Transactional
    Map<String, Object> updateProfile(Principal principal, @Valid @RequestBody Profile input) {
        jdbc.update("UPDATE users SET full_name = ? WHERE username = ?", input.fullName().trim(), principal.getName());
        return profile(principal.getName());
    }

    @PostMapping("/account/password") @Transactional
    void changePassword(Principal principal, @Valid @RequestBody PasswordChange input, HttpServletRequest req) {
        if (input.newPassword().getBytes(StandardCharsets.UTF_8).length > 72 || input.currentPassword().getBytes(StandardCharsets.UTF_8).length > 72) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mật khẩu vượt quá 72 byte.");
        var row = jdbc.queryForMap("SELECT id, password_hash FROM users WHERE username = ? FOR UPDATE", principal.getName());
        if (!encoder.matches(input.currentPassword(), (String) row.get("password_hash"))) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mật khẩu hiện tại không đúng.");
        jdbc.update("UPDATE users SET password_hash = ?, auth_version = auth_version + 1 WHERE id = ?", encoder.encode(input.newPassword()), row.get("id"));
        req.getSession().invalidate();
    }

    @GetMapping("/admin/users") List<Map<String,Object>> list() {
        var users = jdbc.query("SELECT id, username, full_name, status FROM users ORDER BY id", (rs,n) -> accountRow(rs));
        users.forEach(user -> user.put("roles", roles(((Number) user.get("id")).longValue())));
        return users;
    }
    @PutMapping("/admin/users/{id}") @Transactional
    void updateUser(@PathVariable long id, @Valid @RequestBody AdminUpdate input, Principal principal) {
        if (!List.of("PENDING", "ACTIVE", "LOCKED").contains(input.status()) || input.roles() == null || input.roles().stream().anyMatch(r -> r == null || !List.of("ADMIN", "MANAGER").contains(r)) || input.roles().stream().distinct().count() != input.roles().size() || (input.status().equals("ACTIVE") && input.roles().isEmpty())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trạng thái hoặc vai trò không hợp lệ.");
        var targets = jdbc.query("SELECT username FROM users WHERE id = ? FOR UPDATE", (rs,n) -> rs.getString(1), id);
        if (targets.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (targets.get(0).equals(principal.getName())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Không thể thay đổi tài khoản của chính mình.");
        jdbc.update("UPDATE users SET status = ?, auth_version = auth_version + 1 WHERE id = ?", input.status(), id);
        jdbc.update("DELETE FROM user_roles WHERE user_id = ?", id);
        for (String role : input.roles()) jdbc.update("INSERT INTO user_roles (user_id, role_id) SELECT ?, id FROM roles WHERE name = ?", id, role);
    }
    private List<String> roles(long id) { return jdbc.query("SELECT r.name FROM roles r JOIN user_roles ur ON ur.role_id = r.id WHERE ur.user_id = ? ORDER BY r.name", (rs,n) -> rs.getString(1), id); }
    private Map<String,Object> profile(String username) {
        var result = jdbc.queryForObject("SELECT id, username, full_name, status, phone_number FROM users WHERE username = ?", (rs,n) -> {
            var account = accountRow(rs);
            account.put("phone_number", rs.getString("phone_number"));
            return account;
        }, username);
        if (result == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        result.put("roles", roles(((Number) result.get("id")).longValue()));
        return result;
    }
    private Map<String,Object> accountRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        var result = new java.util.HashMap<String,Object>();
        result.put("id", rs.getLong("id")); result.put("username", rs.getString("username"));
        result.put("full_name", rs.getString("full_name")); result.put("status", rs.getString("status"));
        return result;
    }
}
