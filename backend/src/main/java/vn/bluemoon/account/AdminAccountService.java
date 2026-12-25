package vn.bluemoon.account;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class AdminAccountService {
    private final RegistrationService registration;
    private final JdbcTemplate jdbc;
    AdminAccountService(RegistrationService registration, JdbcTemplate jdbc) {
        this.registration = registration; this.jdbc = jdbc;
    }
    @Transactional
    public long create(RegistrationRequest account, String role, Long householdId, Long residentId) {
        boolean resident = "RESIDENT".equals(role);
        if ((!resident && !"MANAGER".equals(role) && !"PARKING_MANAGER".equals(role)) || resident != (householdId != null))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chọn Quản lý, Quản lý nhà xe hoặc Cư dân; chỉ tài khoản cư dân cần mã hộ gia đình.");
        if (resident != (residentId != null))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tài khoản cư dân phải chọn thành viên trong hộ gia đình.");
        if (resident) {
            var homes = jdbc.queryForList("SELECT id FROM households WHERE id=? AND status='ACTIVE' FOR UPDATE", householdId);
            if (homes.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hộ gia đình không tồn tại hoặc không còn hoạt động.");
            var representatives = jdbc.queryForList("SELECT u.id,u.status FROM users u JOIN resident_account_households rah ON rah.user_id=u.id WHERE rah.household_id=? FOR UPDATE", householdId);
            if (representatives.stream().anyMatch(user -> !"LOCKED".equals(user.get("status"))))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Hộ gia đình còn tài khoản đại diện chưa bị dừng hoạt động.");
            // This table holds the current representative. Keep the disabled user and its roles intact.
            if (!representatives.isEmpty()) jdbc.update("DELETE FROM resident_account_households WHERE household_id=?", householdId);
            var names = jdbc.query("SELECT full_name FROM residents WHERE id=? AND household_id=? AND status='ACTIVE' FOR UPDATE", (rs,n) -> rs.getString(1), residentId, householdId);
            if (names.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thành viên không thuộc hộ đã chọn hoặc đã ngừng cư trú. Vui lòng chọn lại.");
            if (names.getFirst().length() > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Họ tên thành viên vượt quá giới hạn 100 ký tự của tài khoản.");
            account = new RegistrationRequest(account.username(), names.getFirst(), account.phoneNumber(), account.password());
        }
        long id = registration.register(account);
        jdbc.update("UPDATE users SET status='ACTIVE' WHERE id=?", id);
        int assigned = jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT ?,id FROM roles WHERE name=?", id, role);
        if (assigned != 1) throw new IllegalStateException("Required account role is not configured");
        if (resident) jdbc.update("INSERT INTO resident_account_households(user_id,household_id) VALUES (?,?)", id, householdId);
        return id;
    }
}
